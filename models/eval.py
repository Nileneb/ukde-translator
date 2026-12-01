"""Evaluate CTranslate2 bundles on FLORES-200 devtest (deu_Latn <-> ukr_Cyrl).

Reports chrF/BLEU (+COMET with --comet) and single-sentence latency
(batch 1, like the app) at a phone-like thread count.
"""
import argparse
import json
import statistics
import time
from pathlib import Path

import ctranslate2
import sacrebleu
import sentencepiece as spm

ROOT = Path(__file__).parent
FLORES = ROOT / "cache" / "flores200_dataset" / "devtest"
LANG_FILE = {"de": "deu_Latn.devtest", "uk": "ukr_Cyrl.devtest"}


class Bundle:
    def __init__(self, path: Path, device: str, threads: int):
        self.manifest = json.loads((path / "manifest.json").read_text())
        self.src_sp = spm.SentencePieceProcessor(model_file=str(path / "source.spm"))
        self.tgt_sp = spm.SentencePieceProcessor(model_file=str(path / "target.spm"))
        self.model = ctranslate2.Translator(str(path), device=device, intra_threads=threads)

    def encode(self, text: str) -> list[str]:
        prefix = self.manifest.get("source_prefix")
        # WHY: Marian was trained with </s> terminating every source; omitting it degrades output.
        return ([prefix] if prefix else []) + self.src_sp.encode(text, out_type=str) + ["</s>"]

    def translate(self, texts: list[str], beam: int, batch: int = 32) -> list[str]:
        res = self.model.translate_batch(
            [self.encode(t) for t in texts], beam_size=beam, max_batch_size=batch, max_decoding_length=256
        )
        return [self.tgt_sp.decode(r.hypotheses[0]) for r in res]


def load_pair(direction: str) -> tuple[list[str], list[str]]:
    src, tgt = direction.split("-")
    read = lambda l: (FLORES / LANG_FILE[l]).read_text().splitlines()
    return read(src), read(tgt)


def latency_ms(b: Bundle, sents: list[str], beam: int) -> tuple[float, float]:
    b.translate(sents[:3], beam, batch=1)
    times = []
    for s in sents:
        t = time.perf_counter()
        b.translate([s], beam, batch=1)
        times.append((time.perf_counter() - t) * 1000)
    times.sort()
    return statistics.median(times), times[int(len(times) * 0.95)]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("names", nargs="*")
    ap.add_argument("--beam", type=int, default=2)
    ap.add_argument("--threads", type=int, default=4)
    ap.add_argument("--latency-n", type=int, default=100)
    # WHY: unbabel-comet pins numpy<2 which breaks pyarrow; use: uv run --with unbabel-comet eval.py --comet
    ap.add_argument("--comet", action="store_true")
    args = ap.parse_args()

    names = args.names or sorted(p.name for p in (ROOT / "out").iterdir() if (p / "manifest.json").exists())
    comet = None
    if args.comet:
        from comet import download_model, load_from_checkpoint
        comet = load_from_checkpoint(download_model("Unbabel/wmt22-comet-da"))

    rows = []
    for name in names:
        b = Bundle(ROOT / "out" / name, "cpu", args.threads)
        srcs, refs = load_pair(b.manifest["direction"])
        hyps = b.translate(srcs, args.beam)
        (ROOT / "out" / name / "flores.hyp").write_text("\n".join(hyps) + "\n")
        row = {
            "model": name,
            "dir": b.manifest["direction"],
            "chrF": round(sacrebleu.corpus_chrf(hyps, [refs]).score, 1),
            "BLEU": round(sacrebleu.corpus_bleu(hyps, [refs]).score, 1),
        }
        if comet:
            data = [{"src": s, "mt": h, "ref": r} for s, h, r in zip(srcs, hyps, refs)]
            row["COMET"] = round(comet.predict(data, batch_size=32, gpus=1, progress_bar=False).system_score, 4)
        row["p50_ms"], row["p95_ms"] = (round(x) for x in latency_ms(b, srcs[: args.latency_n], args.beam))
        rows.append(row)
        print(row, flush=True)

    cols = list(rows[0])
    print("\n| " + " | ".join(cols) + " |\n|" + "---|" * len(cols))
    for r in rows:
        print("| " + " | ".join(str(r.get(c, "")) for c in cols) + " |")


if __name__ == "__main__":
    main()
