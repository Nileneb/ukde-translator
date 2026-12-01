# Offline-Übersetzer Ukrainisch ↔ Deutsch (Android)

Text, Sprache, Kamera und Vorlesen, alles auf dem Gerät und ohne Netz. Übersetzt wird direkt UK↔DE, ohne Umweg über Englisch.

| Stufe | Engine | Modell | Größe |
|---|---|---|---|
| Übersetzung | CTranslate2 int8 (ruy) | OPUS-MT tc-big `zle-de` / `de-zle` | 2× 246 MB |
| Sprache → Text | sherpa-onnx (NeMo-Transducer) | Parakeet-TDT 0.6B v3 int8 | 640 MB |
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

### Galaxy A56 (Exynos 1580), `DeviceBenchmark`

| Spracherkennung | WER uk | WER de | 3-s-Äußerung |
|---|---|---|---|
| Whisper small q5_1 (verworfen) | ~20 % | ~10 % | ~2.400 ms |
| NeMo FastConformer int8 (133 MB, Option für schwache Geräte) | 16,2 % | 8,9 % | ~100 ms |
| **Parakeet-TDT 0.6B v3 int8** | **9,7 %** | **5,8 %** | **~290 ms** |

Übersetzung auf dem Handy mit 4 Threads und FLORES-Sätzen von ~20 Wörtern: base liegt im Median bei 0,9 s, tc-big bei 1,6–1,9 s. Kurze Alltagssätze brauchen mit tc-big ~350–450 ms. Das destillierte Modell (Phase 4) soll diese Zeit deutlich senken.

## Setup
```bash
scripts/setup_android_sdk.sh            # JDK 21, SDK 37.1, NDK r27c, CMake
cd models && uv sync && uv run python convert.py && cd ..
scripts/fetch_device_models.sh          # device-models/ (~1,25 GB) + sherpa-onnx.aar
source scripts/env.sh
cd android && ./gradlew assembleDebug   # Emulator: -Pabis=arm64-v8a,x86_64
adb install -g app/build/outputs/apk/debug/app-debug.apk
../scripts/push_models.sh               # Modelle nach Android/data/games.linn.translator/files/models
./gradlew connectedDebugAndroidTest     # MT, OCR, TTS, TTS→Whisper-Rundlauf
```

## Bekannte Einschränkungen
- Lizenzen: piper-phonemize/espeak-ng steht unter GPL-3.0, OPUS-MT unter CC-BY 4.0, die Piper-Stimmen unter CC0 bzw. CC-BY. Vor einer Veröffentlichung prüfen.
- Der Modell-Download (~1,25 GB, `-PmodelsUrl=…`) braucht noch einen Hosting-Ort. Bis dahin kommen die Modelle per `scripts/push_models.sh` aufs Gerät.

## Nächster Schritt
Ein eigenes destilliertes Modell (Lehrer NLLB-3.3B, Schüler Marian im Kleinformat, 15–25 MB) soll die Qualität von tc-big bei der Geschwindigkeit von base erreichen. Plan: Phase 4.
