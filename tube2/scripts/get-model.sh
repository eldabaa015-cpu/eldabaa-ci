#!/usr/bin/env bash
# بينزّل موديل شيل الموسيقى (Spleeter صوتين fp16 من sherpa-onnx) ويتأكد من البصمة قبل ما يحطه في التطبيق.
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p models app/src/main/assets/spleeter
T=models/spleeter.tar.bz2
if [ ! -f models/sherpa-onnx-spleeter-2stems-fp16/vocals.fp16.onnx ]; then
  for i in 1 2 3; do curl -fsSL -o "$T" https://github.com/k2-fsa/sherpa-onnx/releases/download/source-separation-models/sherpa-onnx-spleeter-2stems-fp16.tar.bz2 && break; sleep 5; done
  echo "d54561979bd2e08a51e7dbd99ac36bb47564e089eefd403636dbca93e811bba2  $T" | sha256sum -c -
  tar xjf "$T" -C models
fi
cd models/sherpa-onnx-spleeter-2stems-fp16
printf '%s\n' "24cef84aedcd1fe87c0b743ef3370ad34dc1fabf6c9014d6128a75a538c7b668  vocals.fp16.onnx" "d14cea55793cc531a5875f5f4da08207d1c5ab9292e8e0099a104eecb014fcc0  accompaniment.fp16.onnx" | sha256sum -c -
cp vocals.fp16.onnx accompaniment.fp16.onnx ../../app/src/main/assets/spleeter/
echo "الموديل جاهز: $(pwd)"
