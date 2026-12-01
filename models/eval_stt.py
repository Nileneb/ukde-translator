"""Benchmark whisper.cpp models on FLEURS test (uk_ua, de_de): WER + real-time factor."""
import argparse
import io
import re
import subprocess
import time
from pathlib import Path

import numpy as np
import pandas as pd
import soundfile as sf
import requests
from huggingface_hub import get_token

ROOT = Path(__file__).parent
WHISPER = ROOT / "cache" / "whisper.cpp"
FLEURS = {"uk": "uk_ua", "de": "de_de"}


def norm(t: str) -> list[str]:
    return re.sub(r"[^\w\s']", " ", t.lower()).split()


def wer(ref: list[str], hyp: list[str]) -> tuple[int, int]:
    d = np.arange(len(hyp) + 1)
    for i, r in enumerate(ref, 1):
        prev, d[0] = d.copy(), i
        for j, h in enumerate(hyp, 1):
            d[j] = min(prev[j] + 1, d[j - 1] + 1, prev[j - 1] + (r != h))
    return int(d[-1]), len(ref)


def audio_ctx(seconds: float) -> int:
    """Mirror of whisper_jni.cpp: 50 encoder frames per second plus headroom, capped at the full 30 s window."""
    return min(1500, int(seconds * 50) + 128)


def samples(lang: str, n: int, out: Path) -> list[tuple[Path, str, float]]:
    pq = out / f"{lang}.parquet"
    if not pq.exists():
        out.mkdir(parents=True, exist_ok=True)
        r = requests.get(f"https://huggingface.co/api/datasets/google/fleurs/parquet/{FLEURS[lang]}/test/0.parquet",
                         headers={"Authorization": f"Bearer {get_token()}"}, timeout=600)
        r.raise_for_status()
        pq.write_bytes(r.content)
    df = pd.read_parquet(pq).head(n)
    out.mkdir(parents=True, exist_ok=True)
    res = []
    for i, row in df.iterrows():
        audio, sr = sf.read(io.BytesIO(row["audio"]["bytes"]))
        assert sr == 16000, sr
        p = out / f"{lang}_{i}.wav"
        sf.write(p, audio, 16000, subtype="PCM_16")
        res.append((p, row["transcription"], len(audio) / sr))
    return res


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--models", nargs="+", default=["base-q5_1", "small-q5_1"])
    ap.add_argument("-n", type=int, default=30)
    ap.add_argument("--threads", type=int, default=4)
    ap.add_argument("--adaptive-ctx", action="store_true", help="encoder context sized to the clip, like the app")
    args = ap.parse_args()

    print("| model | lang | WER | RTF |\n|---|---|---|---|")
    for lang in FLEURS:
        data = samples(lang, args.n, ROOT / "cache" / "fleurs")
        audio_s = sum(d for _, _, d in data)
        for m in args.models:
            errs = words = 0
            t0 = time.perf_counter()
            for wav, ref, dur in data:
                ctx = ["-ac", str(audio_ctx(dur))] if args.adaptive_ctx else []
                hyp = subprocess.run(
                    [WHISPER / "build/bin/whisper-cli", "-m", WHISPER / f"models/ggml-{m}.bin", "-l", lang,
                     "-t", str(args.threads), "-nt", "-np", "-bs", "1", *ctx, "-f", wav],
                    capture_output=True, text=True, check=True,
                ).stdout
                e, w = wer(norm(ref), norm(hyp))
                errs, words = errs + e, words + w
            rtf = (time.perf_counter() - t0) / audio_s
            print(f"| {m}{' ctx' if args.adaptive_ctx else ''} | {lang} | {errs / words:.1%} | {rtf:.3f} |", flush=True)


if __name__ == "__main__":
    main()
