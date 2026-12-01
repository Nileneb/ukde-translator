"""Score CT2 bundles on the care-domain test set (data/pflege/testset.tsv), both directions."""
import argparse
from pathlib import Path

import sacrebleu

from eval import Bundle

ROOT = Path(__file__).parent


def load() -> tuple[list[str], list[str]]:
    rows = [l.split("\t") for l in (ROOT.parent / "data/pflege/testset.tsv").read_text(encoding="utf-8").splitlines()
            if l and not l.startswith("#")]
    return [r[1] for r in rows], [r[2] for r in rows]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("names", nargs="+")
    ap.add_argument("--show", type=int, default=0, help="print N example translations")
    args = ap.parse_args()
    de, uk = load()
    print("| model | dir | chrF | BLEU |\n|---|---|---|---|")
    for name in args.names:
        b = Bundle(ROOT / "out" / name, "cpu", 8)
        src, ref = (de, uk) if b.manifest["direction"] == "de-uk" else (uk, de)
        hyp = b.translate(src, beam=2)
        print(f"| {name} | {b.manifest['direction']} | {sacrebleu.corpus_chrf(hyp, [ref]).score:.1f} | "
              f"{sacrebleu.corpus_bleu(hyp, [ref]).score:.1f} |", flush=True)
        for s, h, r in list(zip(src, hyp, ref))[: args.show]:
            print(f"  {s}\n  → {h}\n  ≈ {r}")


if __name__ == "__main__":
    main()
