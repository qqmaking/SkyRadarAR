#!/usr/bin/env python3
"""Reuse the exact model bytes validated by the successful 2.0.3 CI run."""
from pathlib import Path
import hashlib
import zipfile
from io import BytesIO
import sys
assets=Path("SkyRadarAR/app/src/main/assets")
assets.mkdir(parents=True,exist_ok=True)
hashes={
    "rtmdet_tiny.onnx":"f25bab7abb4ccfba4f785b90e8bc1bf1dec432e8878a9ecef9a79e3f6f9a62a5",
    "rfdetr_nano.onnx":"b42615b527f00e97c0c226efc3f9d3c6640fbecf939ecff439b851f67f660430",
}
candidates=list(Path("/tmp/skyradar-verified-203").rglob("*.apk"))
if len(candidates)!=1:
    raise RuntimeError("Previous verified APK unavailable")
with zipfile.ZipFile(candidates[0]) as apk:
    payload={name:apk.read("assets/"+name) for name in hashes}
    for name,data in payload.items():
        if hashlib.sha256(data).hexdigest()!=hashes[name]:
            raise RuntimeError("Prior model digest mismatch: "+name)
    provenance=apk.read("assets/model_provenance.txt")
for name,data in payload.items():
    (assets/name).write_bytes(data)
    print(name,len(data),hashes[name],flush=True)
(assets/"model_provenance.txt").write_bytes(provenance)
print("Reused byte-identical models verified in 2.0.3 CI run 47387936754.")
