# Offline-Übersetzer Ukrainisch ↔ Deutsch (Android)

Text, Sprache, Kamera und Vorlesen, alles auf dem Gerät und ohne Netz. Übersetzt wird direkt UK↔DE, ohne Umweg über Englisch.

| Stufe | Engine | Modell | Größe |
|---|---|---|---|
| Übersetzung | CTranslate2 int8 (ruy) | OPUS-MT tc-big `zle-de` / `de-zle` | 2× 246 MB |
| Sprache → Text | whisper.cpp, adaptiver `audio_ctx` | `small` q5_1 | 182 MB |
| Sprachende | Silero VAD (sherpa-onnx) | | 0,6 MB |
| Text → Sprache | Piper über sherpa-onnx | `uk_UA-ukrainian_tts`, `de_DE-thorsten` | 134 MB |
| Kamera | Tesseract 5 LSTM | `ukr`, `deu` (tessdata_fast) | 5 MB |

## Messwerte

FLORES-200 devtest, Beam 2. Latenz auf dem Laptop-CPU mit 4 Threads, Batch 1 (`models/eval.py`):

| Modell | Richtung | chrF | BLEU | p50 ms |
|---|---|---|---|---|
| base | uk→de | 46.9 | 16.6 | 83 |
| **tc-big** | uk→de | **56.8** | **27.7** | 261 |
| base | de→uk | 42.4 | 14.5 | 87 |
| **tc-big** | de→uk | **52.9** | **23.7** | 304 |

Whisper auf FLEURS-Test (30 Sätze, `models/eval_stt.py`): `small` q5_1 liegt bei 20 % WER (uk) und 10 % (de). `base` kommt für Ukrainisch auf 46 % und ist damit unbrauchbar.

## Setup
```bash
scripts/setup_android_sdk.sh            # JDK 21, SDK 37.1, NDK r27c, CMake
cd models && uv sync && uv run python convert.py && cd ..
# whisper.cpp nach models/cache bauen + small-q5_1 quantisieren (siehe eval_stt.py)
scripts/fetch_device_models.sh          # device-models/ (~830 MB) + sherpa-onnx.aar
source scripts/env.sh
cd android && ./gradlew assembleDebug   # Emulator: -Pabis=arm64-v8a,x86_64
adb install -g app/build/outputs/apk/debug/app-debug.apk
../scripts/push_models.sh               # Modelle nach Android/data/games.linn.translator/files/models
./gradlew connectedDebugAndroidTest     # MT, OCR, TTS, TTS→Whisper-Rundlauf
```

## Bekannte Einschränkungen
- whisper/ggml wird für ARMv8.2 mit dotprod gebaut. Reine Cortex-A53-Geräte stürzen deshalb bei der Spracheingabe ab.
- Die ukrainische Piper-Stimme liest nur Buchstaben. Ziffern werden noch nicht ausgeschrieben.
- Lizenzen: piper-phonemize/espeak-ng steht unter GPL-3.0, OPUS-MT unter CC-BY 4.0, die Piper-Stimmen unter CC0 bzw. CC-BY. Vor einer Veröffentlichung prüfen.
- Die Modelle werden noch per `adb` aufs Gerät gebracht. Ein Download beim ersten Start fehlt.

## Nächster Schritt
Ein eigenes destilliertes Modell (Lehrer NLLB-3.3B, Schüler Marian im Kleinformat, 15–25 MB) soll die Qualität von tc-big bei der Geschwindigkeit von base erreichen. Plan: Phase 4.
