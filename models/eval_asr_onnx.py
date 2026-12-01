"""Compare sherpa-onnx ASR models against whisper on the same FLEURS clips (eval_stt.py prepares them)."""
import argparse
import time
from pathlib import Path

import sherpa_onnx
import soundfile as sf

from eval_stt import norm, samples, wer

ROOT = Path(__file__).parent
ASR = ROOT / "cache" / "asr"


def build(name: str, threads: int) -> sherpa_onnx.OfflineRecognizer:
    d = ASR / name
    tokens = str(d / "tokens.txt")
    if (d / "model.int8.onnx").exists():
        return sherpa_onnx.OfflineRecognizer.from_nemo_ctc(
            model=str(d / "model.int8.onnx"), tokens=tokens, num_threads=threads)
    return sherpa_onnx.OfflineRecognizer.from_transducer(
        encoder=str(d / "encoder.int8.onnx"), decoder=str(d / "decoder.int8.onnx"),
        joiner=str(d / "joiner.int8.onnx"), tokens=tokens, num_threads=threads, model_type="nemo_transducer")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--models", nargs="+", default=sorted(p.name for p in ASR.iterdir() if p.is_dir()))
    ap.add_argument("-n", type=int, default=30)
    ap.add_argument("--threads", type=int, default=4)
    args = ap.parse_args()

    print("| model | lang | WER | RTF |\n|---|---|---|---|")
    for lang in ("uk", "de"):
        data = samples(lang, args.n, ROOT / "cache" / "fleurs")
        audio_s = sum(d for _, _, d in data)
        for m in args.models:
            rec = build(m, args.threads)
            errs = words = 0
            t0 = time.perf_counter()
            for wav, ref, _ in data:
                audio, sr = sf.read(wav, dtype="float32")
                s = rec.create_stream()
                s.accept_waveform(sr, audio)
                rec.decode_stream(s)
                e, w = wer(norm(ref), norm(s.result.text))
                errs, words = errs + e, words + w
            rtf = (time.perf_counter() - t0) / audio_s
            short = m.replace("sherpa-onnx-nemo-", "").replace("-be-de-en-es-fr-hr-it-pl-ru-uk-20k", "")
            print(f"| {short} | {lang} | {errs / words:.1%} | {rtf:.3f} |", flush=True)


if __name__ == "__main__":
    main()
