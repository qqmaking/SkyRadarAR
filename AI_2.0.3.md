# SkyRadar AR 2.0.3 AI upgrade

Build the original verified 2.0.1 archive with the 2.0.2 and 2.0.3 patches in order. The 2.0.3 patch adds on-device RTMDet-tiny airplane detection, RF-DETR Nano backup, ARM64-only ONNX Runtime, local ROI inference, conservative geometric association, ambiguous-match suppression and thermal throttling. Source weights are pinned by SHA-256. CI downloads and tests model inference on public COCO aircraft examples and a blank sky. Camera images are never uploaded by the app. A visual match indicates spatial agreement only, not a guaranteed flight identity. Fine-grained MobileNetV3 aircraft classification and IMM-UKF are not implemented here; routes and type remain based on ADS-B and route data. Phone performance and far-distance detection must be tested. The original 20 exploration functions are retained.

Model sources:
- https://huggingface.co/bukuroo/RTMDet-ONNX
- https://huggingface.co/PierreMarieCurie/rf-detr-onnx
- https://github.com/open-mmlab/mmdetection
- https://github.com/roboflow/rf-detr
- https://github.com/microsoft/onnxruntime

No API key, signing password or private keystore is committed.
