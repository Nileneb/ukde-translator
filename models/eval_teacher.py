"""Score NLLB teacher candidates on FLORES-200 devtest (GPU), same metrics as eval.py."""
import argparse
import time
from pathlib import Path

import ctypes
import glob
import sys

# WHY: the ctranslate2 wheel needs the CUDA 12 runtime/cuBLAS while torch here ships CUDA 13; preload the cu12 copies.
for lib in ("cuda_runtime/lib/libcudart.so.12", "cublas/lib/libcublasLt.so.12", "cublas/lib/libcublas.so.12"):
    for path in glob.glob(f"{sys.prefix}/lib/python*/site-packages/nvidia/{lib}"):
        ctypes.CDLL(path, mode=ctypes.RTLD_GLOBAL)

import ctranslate2
import sacrebleu
import sentencepiece as spm
from huggingface_hub import hf_hub_download

from eval import load_pair

ROOT = Path(__file__).parent
NLLB_CODE = {"de": "deu_Latn", "uk": "ukr_Cyrl"}


class Nllb:
    def __init__(self, ct2_dir: Path, hf_id: str, device: str = "cuda"):
        self.model = ctranslate2.Translator(str(ct2_dir), device=device, compute_type="int8_float16")
        # WHY: not transformers' tokenizer — importing it pulls torch (CUDA 13), which breaks ctranslate2's CUDA 12.
        self.sp = spm.SentencePieceProcessor(model_file=hf_hub_download(hf_id, "sentencepiece.bpe.model"))

    def translate(self, texts: list[str], src: str, tgt: str, beam: int = 4, batch: int = 16) -> list[str]:
        source = [[NLLB_CODE[src]] + self.sp.encode(t, out_type=str) + ["</s>"] for t in texts]
        res = self.model.translate_batch(source, target_prefix=[[NLLB_CODE[tgt]]] * len(texts), beam_size=beam,
                                         max_batch_size=batch, max_decoding_length=256)
        return [self.sp.decode(r.hypotheses[0][1:]) for r in res]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--ct2", default=str(ROOT / "cache" / "nllb-3.3b-ct2"))
    ap.add_argument("--hf", default="facebook/nllb-200-3.3B")
    ap.add_argument("--beam", type=int, default=4)
    args = ap.parse_args()
    m = Nllb(Path(args.ct2), args.hf)
    print("| model | dir | chrF | BLEU | sent/s |\n|---|---|---|---|---|")
    for direction in ("uk-de", "de-uk"):
        srcs, refs = load_pair(direction)
        t = time.perf_counter()
        hyps = m.translate(srcs, *direction.split("-"), beam=args.beam)
        rate = len(srcs) / (time.perf_counter() - t)
        chrf = sacrebleu.corpus_chrf(hyps, [refs]).score
        bleu = sacrebleu.corpus_bleu(hyps, [refs]).score
        print(f"| {Path(args.ct2).name} | {direction} | {chrf:.1f} | {bleu:.1f} | {rate:.0f} |", flush=True)


if __name__ == "__main__":
    main()
