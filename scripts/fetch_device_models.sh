#!/usr/bin/env bash
# Assembles device-models/ (pushed to the phone) and the sherpa-onnx AAR (needed to build).
# Requires models/out/{uk-de,de-uk}-big from models/convert.py and whisper small-q5_1 from models/cache.
set -euo pipefail
cd "$(dirname "$0")/.."

SHERPA_VERSION="2.0.3"
MT_VARIANT="${MT_VARIANT:-big}"
OUT=device-models
REL=https://github.com/k2-fsa/sherpa-onnx/releases/download

aar=android/app/libs/sherpa-onnx.aar
[ -f "$aar" ] || curl -sSfL -o "$aar" "$REL/v$SHERPA_VERSION/sherpa-onnx-$SHERPA_VERSION.aar"

mkdir -p "$OUT"/{mt,stt,tts,vad,tessdata}
for dir in uk-de de-uk; do
  rm -rf "$OUT/mt/$dir"
  cp -r "models/out/$dir-$MT_VARIANT" "$OUT/mt/$dir"
  rm -f "$OUT/mt/$dir/flores.hyp"
done

cp -u models/cache/whisper.cpp/models/ggml-small-q5_1.bin "$OUT/stt/"

for v in uk:uk_UA-ukrainian_tts-medium de:de_DE-thorsten-medium; do
  lang="${v%%:*}" name="vits-piper-${v#*:}"
  if [ ! -d "$OUT/tts/$lang" ]; then
    curl -sSfL "$REL/tts-models/$name.tar.bz2" | tar xj -C "$OUT/tts"
    mv "$OUT/tts/$name" "$OUT/tts/$lang"
    # WHY: sherpa-onnx >=2.0 ignores it; phonemization comes from piper-phonemize's bundled data.
    rm -rf "$OUT/tts/$lang/espeak-ng-data"
  fi
done

[ -f "$OUT/vad/silero_vad.onnx" ] || curl -sSfL -o "$OUT/vad/silero_vad.onnx" "$REL/asr-models/silero_vad.onnx"
for l in ukr deu; do
  [ -f "$OUT/tessdata/$l.traineddata" ] || curl -sSfL -o "$OUT/tessdata/$l.traineddata" \
    "https://github.com/tesseract-ocr/tessdata_fast/raw/main/$l.traineddata"
done

du -sh "$OUT"/* "$aar"
