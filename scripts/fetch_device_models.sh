#!/usr/bin/env bash
# Assembles device-models/ (pushed to the phone) and the sherpa-onnx AAR (needed to build).
# Requires models/out/{uk-de,de-uk}-big from models/convert.py.
set -euo pipefail
cd "$(dirname "$0")/.."

SHERPA_VERSION="2.0.3"
MT_VARIANT="${MT_VARIANT:-big}"
OUT=device-models
REL=https://github.com/k2-fsa/sherpa-onnx/releases/download

aar=android/app/libs/sherpa-onnx.aar
[ -f "$aar" ] || curl -sSfL -o "$aar" "$REL/v$SHERPA_VERSION/sherpa-onnx-$SHERPA_VERSION.aar"

mkdir -p "$OUT"/{mt,asr,tts,vad,tessdata}
rm -rf "$OUT/stt"
for dir in uk-de de-uk; do
  rm -rf "$OUT/mt/$dir"
  cp -r "models/out/$dir-$MT_VARIANT" "$OUT/mt/$dir"
  rm -f "$OUT/mt/$dir/flores.hyp"
done

# Parakeet-TDT 0.6B v3: on a Galaxy A56 9.7 % / 5.8 % WER (uk/de), 3 s utterance in ~0.3 s (DeviceBenchmark).
ASR=sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8
if [ ! -f "$OUT/asr/encoder.int8.onnx" ]; then
  tmp="$(mktemp -d)"
  curl -sSfL "$REL/asr-models/$ASR.tar.bz2" | tar xj -C "$tmp"
  cp "$tmp/$ASR"/{encoder,decoder,joiner}.int8.onnx "$tmp/$ASR/tokens.txt" "$OUT/asr/"
  rm -rf "$tmp"
fi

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
