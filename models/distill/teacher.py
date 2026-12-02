"""Translate distill sources with the teacher (tc-big CT2) on GPU, in resumable shards.

cache/distill/<src>.src -> cache/distill/teacher/<src>-<tgt>/NNNN.{src,hyp}
"""
import argparse
import json
import time
from pathlib import Path

import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))  # WHY: cuda12.py lives in models/, script runs from distill/
import cuda12  # noqa: F401  (must precede ctranslate2)
import ctranslate2
import sentencepiece as spm

ROOT = Path(__file__).resolve().parents[2]
DISTILL = ROOT / "models/cache/distill"
TEACHER = {"de": ROOT / "models/out/de-uk-big", "uk": ROOT / "models/out/uk-de-big"}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("src", choices=["de", "uk"])
    ap.add_argument("--shard", type=int, default=200_000)
    ap.add_argument("--beam", type=int, default=4)
    ap.add_argument("--batch-tokens", type=int, default=8_000)
    args = ap.parse_args()

    bundle = TEACHER[args.src]
    manifest = json.loads((bundle / "manifest.json").read_text())
    prefix = [manifest["source_prefix"]] if manifest.get("source_prefix") else []
    src_sp = spm.SentencePieceProcessor(model_file=str(bundle / "source.spm"))
    tgt_sp = spm.SentencePieceProcessor(model_file=str(bundle / "target.spm"))
    model = ctranslate2.Translator(str(bundle), device="cuda", compute_type="int8_float16")

    out_dir = DISTILL / "teacher" / manifest["direction"]
    out_dir.mkdir(parents=True, exist_ok=True)
    lines = (DISTILL / f"{args.src}.src").read_text(encoding="utf-8").splitlines()
    n_shards = (len(lines) + args.shard - 1) // args.shard
    for i in range(n_shards):
        hyp_file = out_dir / f"{i:04d}.hyp"
        if hyp_file.exists():
            continue
        chunk = lines[i * args.shard:(i + 1) * args.shard]
        t = time.perf_counter()
        toks = [prefix + src_sp.encode(s, out_type=str) + ["</s>"] for s in chunk]
        # batch_type="tokens" + length-sorted batches inside CT2 keeps the GPU full with mixed lengths.
        batch_tokens = args.batch_tokens
        while True:
            try:
                res = model.translate_batch(toks, beam_size=args.beam, max_batch_size=batch_tokens,
                                            batch_type="tokens", max_decoding_length=256)
                break
            # WHY(OOM 2026-12-01, shard 2): this GPU also serves prod Ollama (bge-m3 etc.), so free VRAM varies;
            # long sentences x beam 4 then fail with OOM or, after a failed allocation, "invalid device ordinal".
            except RuntimeError as e:
                if not ("out of memory" in str(e) or "cudaError" in str(e)) or batch_tokens <= 1_000:
                    raise
                batch_tokens //= 2
                print(f"shard {i + 1}: {e}; retrying in 30 s with {batch_tokens} batch tokens", flush=True)
                time.sleep(30)
        hyps = [tgt_sp.decode(r.hypotheses[0]).replace("\n", " ") for r in res]
        (out_dir / f"{i:04d}.src").write_text("\n".join(chunk) + "\n", encoding="utf-8")
        tmp = hyp_file.with_suffix(".tmp")
        tmp.write_text("\n".join(hyps) + "\n", encoding="utf-8")
        tmp.rename(hyp_file)
        dt = time.perf_counter() - t
        print(f"{manifest['direction']} shard {i + 1}/{n_shards}: {len(chunk) / dt:.0f} sent/s", flush=True)


if __name__ == "__main__":
    main()
