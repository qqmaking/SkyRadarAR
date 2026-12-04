#!/usr/bin/env python3
"""Fetch pinned model weights, check provenance, run real image inference and package backup."""
from pathlib import Path
import hashlib, subprocess, shutil
import numpy as np
from PIL import Image
import onnxruntime as ort
from onnxruntime.quantization import quantize_dynamic, QuantType

assets=Path("SkyRadarAR/app/src/main/assets")
assets.mkdir(parents=True,exist_ok=True)
cache=Path("/tmp/skyradar-models")
cache.mkdir(exist_ok=True)
def download(url,p,sha=None):
    subprocess.run(["curl","--fail","--location","--retry","3","--connect-timeout","20","--max-time","180","--output",str(p),url],check=True)
    if sha:
        actual=hashlib.sha256(p.read_bytes()).hexdigest()
        if actual!=sha: raise RuntimeError("SHA-256 mismatch: "+str(p))
    return p
rtm=download("https://huggingface.co/bukuroo/RTMDet-ONNX/resolve/main/rtmdet-tiny-coco.onnx",assets/"rtmdet_tiny.onnx","f25bab7abb4ccfba4f785b90e8bc1bf1dec432e8878a9ecef9a79e3f6f9a62a5")
rf=download("https://huggingface.co/PierreMarieCurie/rf-detr-onnx/resolve/main/rf-detr-nano.onnx",cache/"rf_fp32.onnx","3fcbba0f68bad4939fdf1c38f432783b95691e2869af3be369780aa5be67abb2")
images=[]
for ident in ["000000096549","000000452122","000000044652"]:
    try:
        p=download("https://images.cocodataset.org/val2017/"+ident+".jpg",cache/(ident+".jpg"))
        images.append(Image.open(p).convert("RGB"))
    except Exception as e: print("Sample unavailable",ident,type(e).__name__)
if not images: raise RuntimeError("No positive aircraft test image available")
def verify(path,is_rf):
    options=ort.SessionOptions()
    options.intra_op_num_threads=2;options.inter_op_num_threads=1
    sess=ort.InferenceSession(str(path),sess_options=options,providers=["CPUExecutionProvider"])
    inp=sess.get_inputs()
    if len(inp)!=1:raise RuntimeError("Unexpected model input")
    side=inp[0].shape[2] if isinstance(inp[0].shape[2],int) else (384 if is_rf else 640)
    print(path,[(x.name,x.shape,x.type) for x in inp],[(x.name,x.shape,x.type) for x in sess.get_outputs()],flush=True)
    scores=[]
    for image in images+[Image.new("RGB",(640,640),(130,180,220))]:
        if is_rf: im=image.resize((side,side),Image.Resampling.BILINEAR)
        else:
            w,h=image.size;ratio=min(side/w,side/h)
            im=Image.new("RGB",(side,side));im.paste(image.resize((max(1,int(w*ratio)),max(1,int(h*ratio))),Image.Resampling.BILINEAR),(0,0))
        data=((np.asarray(im,dtype=np.float32)-np.array([123.675,116.28,103.53],np.float32))/np.array([58.395,57.12,57.375],np.float32)).transpose(2,0,1)[None].copy()
        outputs=sess.run(None,{inp[0].name:data})
        if is_rf:
            boxes=next(x for x in outputs if x.ndim==3 and x.shape[-1]==4)
            logits=next(x for x in outputs if x.ndim==3 and x.shape[-1]==91)
            assert boxes.shape[:2]==logits.shape[:2]
            assert np.isfinite(boxes).all() and np.isfinite(logits).all()
            score=1/(1+np.exp(-np.clip(logits[0,:,5],-60,60)))
            valid=(np.argmax(logits[0,:,1:],axis=-1)+1==5)&(boxes[0,:,2]>0)&(boxes[0,:,3]>0)
        else:
            boxes=next(x for x in outputs if x.ndim==3 and x.shape[-1]==5)
            labels=next(x for x in outputs if x.ndim==2)
            assert boxes.shape[:2]==labels.shape
            score=boxes[0,:,4]
            valid=(labels[0]==4)&(boxes[0,:,2]>boxes[0,:,0])&(boxes[0,:,3]>boxes[0,:,1])
        scores.append(float(np.max(score[valid])) if np.any(valid) else 0.)
    print("Aircraft-positive scores and blank negative:",scores,flush=True)
    assert max(scores[:-1])>=(.30 if is_rf else .28),"Airplane positive test failed"
    assert scores[-1]<(.30 if is_rf else .28),"Blank sky negative test failed"
    return scores
verify(rtm,False)
verify(rf,True)
dest=assets/"rfdetr_nano.onnx"
try:
    quantize_dynamic(str(rf),str(dest),op_types_to_quantize=["MatMul","Gemm"],weight_type=QuantType.QInt8)
    verify(dest,True)
    print("RF-DETR verified using dynamic INT8 weight quantization.")
except Exception as e:
    print("RF-DETR quantization validation failed, preserving verified FP32:",type(e).__name__,str(e)[:200])
    shutil.copyfile(rf,dest)
    verify(dest,True)
for f in (rtm,dest):
    print(f.name,f.stat().st_size,hashlib.sha256(f.read_bytes()).hexdigest())
(assets/"model_provenance.txt").write_text("RTMDet-tiny COCO: OpenMMLab, ONNX export bukuroo/RTMDet-ONNX; Apache-2.0.\nRF-DETR Nano COCO: Roboflow, ONNX export PierreMarieCurie/rf-detr-onnx; Apache-2.0.\nONNX Runtime: Microsoft, MIT.\nSource weights verified by SHA-256, model inference verified on COCO images during CI. Not a fine-grained aircraft type classifier.\n",encoding="utf-8")
