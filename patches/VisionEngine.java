package tw.skyradar.ar;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import ai.onnxruntime.*;
import java.io.*;
import java.nio.FloatBuffer;
import java.util.*;

/** On-device COCO airplane detection. All bounds are in normalized source-image coordinates. */
final class VisionEngine implements AutoCloseable {
    static final class Detection {
        final float l,t,r,b,score;
        final String model;
        Detection(float l,float t,float r,float b,float score,String model){
            this.l=l;this.t=t;this.r=r;this.b=b;this.score=score;this.model=model;
        }
    }
    static final class Frame {
        final List<Detection> detections;
        final float[] pose;
        final long captured,latency;
        final String status;
        Frame(List<Detection> d,float[] p,long c,long ms,String s){
            detections=Collections.unmodifiableList(new ArrayList<>(d));pose=p;captured=c;latency=ms;status=s;
        }
        boolean fresh(float[] current,long now){
            if(now-captured>3000||now<captured||pose==null||current==null)return false;
            double dot=0;
            for(int i=0;i<9;i++)dot+=(double)pose[i]*current[i];
            return dot>1+2*Math.cos(Math.toRadians(3));
        }
    }
    private final Context app;
    private OrtEnvironment env;
    private Model primary,backup;
    private int misses;
    private long primaryRetry=0,backupRetry=0;
    VisionEngine(Context context){app=context.getApplicationContext();}
    private final class Model implements AutoCloseable{
        final OrtSession session;
        final String input,name;
        final int size;
        final boolean rf;
        Model(String asset,boolean rf) throws Exception{
            this.rf=rf;name=rf?"RF-DETR Nano":"RTMDet-tiny";
            if(env==null)env=OrtEnvironment.getEnvironment();
            File file=new File(app.getCacheDir(),"vision203_"+asset);
            if(!file.isFile()||file.length()<1000000){
                File tmp=new File(file.getPath()+".part");
                try(InputStream in=app.getAssets().open(asset);FileOutputStream out=new FileOutputStream(tmp)){
                    byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
                }
                if(!tmp.renameTo(file)){tmp.delete();throw new IOException("Model cache write failed");}
            }
            OrtSession created=null;
            try(OrtSession.SessionOptions opts=new OrtSession.SessionOptions()){
                opts.setIntraOpNumThreads(2);
                opts.setInterOpNumThreads(1);
                opts.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT);
                created=env.createSession(file.getAbsolutePath(),opts);
            }
            String inName;int side;
            try{
                if(created.getInputNames().size()!=1)throw new IOException("Unexpected model input count");
                inName=created.getInputNames().iterator().next();
                TensorInfo info=(TensorInfo)created.getInputInfo().get(inName).getInfo();
                long[] shape=info.getShape();
                if(shape.length!=4||shape[1]!=3||shape[2]!=shape[3])throw new IOException("Unexpected model input");
                side=shape[2]>0?(int)shape[2]:(rf?384:640);
                if(side<256||side>1024)throw new IOException("Unexpected model resolution");
            }catch(Exception e){created.close();throw e;}
            session=created;input=inName;size=side;
        }
        public void close() {try{session.close();}catch(Exception ignored){}}
        List<Detection> infer(Bitmap source,Rect region)throws Exception{
            int rw=region.width(),rh=region.height();
            float scale=rf?0:Math.min(size/(float)rw,size/(float)rh);
            int dw=rf?size:Math.max(1,(int)(rw*scale)),dh=rf?size:Math.max(1,(int)(rh*scale));
            Bitmap resized=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
            int[] pixels=new int[size*size];
            try{
                Canvas canvas=new Canvas(resized);canvas.drawColor(Color.BLACK);
                canvas.drawBitmap(source,region,new Rect(0,0,dw,dh),new Paint(Paint.FILTER_BITMAP_FLAG));
                resized.getPixels(pixels,0,size,0,0,size,size);
            }finally{resized.recycle();}
            int n=size*size;float[] data=new float[3*n];
            for(int k=0;k<n;k++){
                int c=pixels[k];float r=(c>>16)&255,g=(c>>8)&255,b=c&255;
                data[k]=(r-123.675f)/58.395f;
                data[n+k]=(g-116.28f)/57.12f;
                data[2*n+k]=(b-103.53f)/57.375f;
                // ImageNet RGB normalization is equivalent in 0..255 or 0..1.
            }
            ArrayList<Detection> out=new ArrayList<>();
            try(OnnxTensor tensor=OnnxTensor.createTensor(env,FloatBuffer.wrap(data),new long[]{1,3,size,size});
                OrtSession.Result result=session.run(Collections.singletonMap(input,tensor))){
                if(rf){
                    float[][] boxes=null,logits=null;
                    for(int k=0;k<result.size();k++){
                        Object val=result.get(k).getValue();
                        if(val instanceof float[][][]){
                            float[][] a=((float[][][])val)[0];
                            if(a.length==0)continue;
                            if(a[0].length==4)boxes=a;
                            else if(a[0].length==91)logits=a;
                        }
                    }
                    if(boxes==null||logits==null||boxes.length!=logits.length)throw new IOException("RF-DETR output mismatch");
                    for(int k=0;k<boxes.length;k++){
                        float[] logit=logits[k];float airplane=logit[5];int best=1;
                        for(int c=2;c<logit.length;c++)if(logit[c]>logit[best])best=c;
                        if(best!=5)continue;
                        float confidence=(float)(1/(1+Math.exp(-airplane)));
                        if(confidence<.30f)continue;
                        float[] a=boxes[k];float x=a[0],y=a[1],w=a[2],h=a[3];
                        add(out,region,source,(x-w/2)*rw,(y-h/2)*rh,(x+w/2)*rw,(y+h/2)*rh,confidence,name);
                    }
                }else{
                    float[][] boxes=null;Object labels=null;
                    for(int k=0;k<result.size();k++){
                        Object val=result.get(k).getValue();
                        if(val instanceof float[][][]){
                            float[][] a=((float[][][])val)[0];if(a.length>0&&a[0].length==5)boxes=a;
                        }else if(val instanceof long[][]||val instanceof int[][]||val instanceof float[][])labels=val;
                    }
                    if(boxes==null||labels==null)throw new IOException("RTMDet output mismatch");
                    for(int k=0;k<boxes.length;k++){
                        long cls=labels instanceof long[][]?((long[][])labels)[0][k]:
                                labels instanceof int[][]?((int[][])labels)[0][k]:(long)((float[][])labels)[0][k];
                        float[] a=boxes[k];
                        if(cls!=4||a[4]<.28f)continue;
                        add(out,region,source,a[0]/scale,a[1]/scale,a[2]/scale,a[3]/scale,a[4],name);
                    }
                }
            }
            return suppress(out);
        }
    }
    private static void add(List<Detection> out,Rect region,Bitmap src,float l,float t,float r,float b,float score,String model){
        if(!Float.isFinite(l)||!Float.isFinite(t)||!Float.isFinite(r)||!Float.isFinite(b)||!Float.isFinite(score)||score>1)return;
        l=Math.max(0,l);t=Math.max(0,t);r=Math.min(region.width(),r);b=Math.min(region.height(),b);
        if(r-l<2||b-t<2)return;
        out.add(new Detection((l+region.left)/src.getWidth(),(t+region.top)/src.getHeight(),
                (r+region.left)/src.getWidth(),(b+region.top)/src.getHeight(),score,model));
    }
    static float overlap(Detection a,Detection b){
        float i=Math.max(0,Math.min(a.r,b.r)-Math.max(a.l,b.l))*Math.max(0,Math.min(a.b,b.b)-Math.max(a.t,b.t));
        float u=(a.r-a.l)*(a.b-a.t)+(b.r-b.l)*(b.b-b.t)-i;
        return u>0?i/u:0;
    }
    private static List<Detection> suppress(List<Detection> input){
        input.sort((a,b)->Float.compare(b.score,a.score));ArrayList<Detection> keep=new ArrayList<>();
        outer:for(Detection d:input){for(Detection k:keep)if(overlap(d,k)>.45f)continue outer;keep.add(d);if(keep.size()==12)break;}
        return keep;
    }
    Frame detect(Bitmap image,float[] pose,long captured,float aimX,float aimY,boolean allowBackup,boolean thermalSlow){
        long start=SystemClock.elapsedRealtime();
        ArrayList<Detection> results=new ArrayList<>();
        String note="RTMDet-tiny";
        Rect all=new Rect(0,0,image.getWidth(),image.getHeight());
        int cropW=Math.max(1,Math.round(image.getWidth()*.48f)),cropH=Math.max(1,Math.round(image.getHeight()*.48f));
        int left=Math.max(0,Math.min(image.getWidth()-cropW,Math.round(aimX*image.getWidth()-cropW*.5f)));
        int top=Math.max(0,Math.min(image.getHeight()-cropH,Math.round(aimY*image.getHeight()-cropH*.5f)));
        Rect roi=new Rect(left,top,left+cropW,top+cropH);
        try{
            if(primary==null&&start>=primaryRetry)primary=new Model("rtmdet_tiny.onnx",false);
            if(primary!=null){
                // High-resolution region first, full preview on alternate misses.
                results.addAll(primary.infer(image,misses%2==0?roi:all));
            }else note="主模型暫不可用";
        }catch(Exception|LinkageError e){if(primary!=null){primary.close();primary=null;}primaryRetry=start+30000;note="RTMDet 暫不可用";}
        if(results.isEmpty())misses++;else misses=0;
        if(allowBackup&&!thermalSlow&&results.isEmpty()&&(primary==null||misses%3==0)){
            try{
                if(backup==null&&start>=backupRetry)backup=new Model("rfdetr_nano.onnx",true);
                if(backup!=null){results.addAll(backup.infer(image,roi));note=primary==null?"RF-DETR Nano 備援":"RF-DETR Nano 複查";}
            }catch(Exception|LinkageError e){if(backup!=null){backup.close();backup=null;}backupRetry=start+60000;note+=" · 備援暫不可用";}
        }
        return new Frame(suppress(results),pose,captured,SystemClock.elapsedRealtime()-start,note);
    }
    @Override public void close(){if(primary!=null)primary.close();if(backup!=null)backup.close();primary=backup=null;}
}
