"""Train a small Marian student on teacher translations, then export it as a CTranslate2 bundle.

  uv run python distill/train.py vocab                # joint SentencePiece over both languages
  uv run python distill/train.py encode de-uk         # teacher shards -> token arrays
  uv run python distill/train.py train de-uk          # resumable training (checkpoints in cache/distill/student/)
  uv run python distill/train.py export de-uk         # -> out/de-uk-student (same bundle layout as convert.py)

Runs in its own process: torch here is CUDA 13, ctranslate2 GPU needs CUDA 12 (see cuda12.py).
"""
import argparse
import json
import math
import random
import shutil
import time
from pathlib import Path

import os

import numpy as np

ROOT = Path(__file__).resolve().parents[2]
DISTILL = Path(os.environ.get("DISTILL_DIR", ROOT / "models/cache/distill"))
VOCAB = DISTILL / "vocab"
FLORES_DEV = ROOT / "models/cache/flores200_dataset/dev"
FLORES_CODE = {"de": "deu_Latn", "uk": "ukr_Cyrl"}
VOCAB_SIZE = int(os.environ.get("VOCAB_SIZE", 32_000))
# WHY: Marian/CTranslate2 convention — </s>=0, <unk>=1, <pad>=last id. CT2 strips the trailing <pad> row and
# starts the decoder from a zero embedding, which equals HF Marian's padding_idx start token.
EOS, UNK, PAD = 0, 1, VOCAB_SIZE - 1
# d512 / 6 encoder / 2 decoder layers: decoder depth and output vocab dominate per-token latency on phones.
ARCH = dict(d_model=512, encoder_layers=6, decoder_layers=2, encoder_attention_heads=8, decoder_attention_heads=8,
            encoder_ffn_dim=2048, decoder_ffn_dim=2048)


def build_vocab(args):
    import sentencepiece as spm
    VOCAB.mkdir(parents=True, exist_ok=True)
    sample = VOCAB / "sample.txt"
    rng = random.Random(0)
    with sample.open("w", encoding="utf-8") as out:
        for lang in ("de", "uk"):
            lines = (DISTILL / f"{lang}.src").read_text(encoding="utf-8").splitlines()
            for line in rng.sample(lines, min(len(lines), args.sample)):
                out.write(line + "\n")
    spm.SentencePieceTrainer.train(
        input=str(sample), model_prefix=str(VOCAB / "joint"), vocab_size=VOCAB_SIZE, model_type="unigram",
        character_coverage=0.9999, pad_id=PAD, eos_id=EOS, unk_id=UNK, bos_id=-1,
        pad_piece="<pad>", eos_piece="</s>", unk_piece="<unk>", input_sentence_size=args.sample * 2,
        shuffle_input_sentence=True, num_threads=16, byte_fallback=False, normalization_rule_name="nmt_nfkc")
    print("vocab ->", VOCAB / "joint.model")


def encode(args):
    """Teacher shards (+ upsampled domain pairs) -> flat uint16 token arrays. Streams into typed arrays (~2 B/token)
    instead of Python lists, which needed >10 GB for 10M pairs."""
    from array import array

    import sentencepiece as spm
    sp = spm.SentencePieceProcessor(model_file=str(VOCAB / "joint.model"))
    out_dir = DISTILL / "encoded" / args.direction
    out_dir.mkdir(parents=True, exist_ok=True)
    tokens = {"src": array("H"), "tgt": array("H")}
    lengths = {"src": array("I"), "tgt": array("I")}

    def add(batch_src: list[str], batch_tgt: list[str]):
        for name, texts in (("src", batch_src), ("tgt", batch_tgt)):
            for ids in sp.encode(texts, num_threads=16):
                ids = ids[:200] + [EOS]
                tokens[name].extend(ids)
                lengths[name].append(len(ids))

    for hyp in sorted((DISTILL / "teacher" / args.direction).glob("*.hyp")):
        src = hyp.with_suffix(".src").read_text(encoding="utf-8").splitlines()
        tgt = hyp.read_text(encoding="utf-8").splitlines()
        assert len(src) == len(tgt), hyp
        keep = [i for i, t in enumerate(tgt) if t.strip()]
        add([src[i] for i in keep], [tgt[i] for i in keep])
        print(hyp.name, len(lengths["src"]), flush=True)
    # Care-domain pairs (LLM + glossary, see llm_domain.py) are few but decisive: repeat them so they carry weight.
    for tsv in args.extra:
        rows = [l.split("\t") for l in Path(tsv).read_text(encoding="utf-8").splitlines() if l.count("\t") == 1]
        cols = list(zip(*rows)) if rows else [[], []]
        de, uk = list(cols[0]), list(cols[1])
        for _ in range(args.extra_repeat):
            add(*((de, uk) if args.direction == "de-uk" else (uk, de)))
        print(f"+ {len(rows):,} domain pairs x{args.extra_repeat} from {tsv}", flush=True)
    for name in ("src", "tgt"):
        np.save(out_dir / f"{name}.tokens.npy", np.frombuffer(tokens[name], dtype=np.uint16))
        offsets = np.zeros(len(lengths[name]) + 1, dtype=np.int64)
        np.cumsum(np.frombuffer(lengths[name], dtype=np.uint32), out=offsets[1:])
        np.save(out_dir / f"{name}.offsets.npy", offsets)
    print(f"{len(lengths['src']):,} pairs -> {out_dir}")


class TokenBatches:
    """Length-bucketed batches of at most `max_tokens` (padded) tokens, reshuffled every epoch."""

    def __init__(self, directory: Path, max_tokens: int, seed: int):
        self.src = np.load(directory / "src.tokens.npy", mmap_mode="r")
        self.src_off = np.load(directory / "src.offsets.npy")
        self.tgt = np.load(directory / "tgt.tokens.npy", mmap_mode="r")
        self.tgt_off = np.load(directory / "tgt.offsets.npy")
        self.n = len(self.src_off) - 1
        self.max_tokens = max_tokens
        self.rng = np.random.default_rng(seed)
        self.lengths = np.maximum(np.diff(self.src_off), np.diff(self.tgt_off))

    def epoch(self):
        order = self.rng.permutation(self.n)
        # Sort within large random windows: similar lengths per batch without a global length order.
        window = 1_000_000
        batches = []
        for w in range(0, self.n, window):
            idx = order[w:w + window]
            idx = idx[np.argsort(self.lengths[idx], kind="stable")]
            start = 0
            while start < len(idx):
                longest, end = 0, start
                while end < len(idx):
                    longest = max(longest, self.lengths[idx[end]])
                    if longest * (end - start + 1) > self.max_tokens:
                        break
                    end += 1
                end = max(end, start + 1)
                batches.append(idx[start:end])
                start = end
        self.rng.shuffle(batches)
        return batches

    def collate(self, idx):
        import torch

        def pad(tokens, off):
            seqs = [tokens[off[i]:off[i + 1]] for i in idx]
            out = torch.full((len(seqs), max(len(s) for s in seqs)), PAD, dtype=torch.long)
            for j, s in enumerate(seqs):
                out[j, :len(s)] = torch.from_numpy(s.astype(np.int64))
            return out

        return pad(self.src, self.src_off), pad(self.tgt, self.tgt_off)


def make_model():
    from transformers import MarianConfig, MarianMTModel
    cfg = MarianConfig(vocab_size=VOCAB_SIZE, pad_token_id=PAD, eos_token_id=EOS, decoder_start_token_id=PAD,
                       forced_eos_token_id=EOS, max_position_embeddings=256, share_encoder_decoder_embeddings=True,
                       scale_embedding=True, dropout=0.1, attention_dropout=0.0, activation_function="relu",
                       max_length=256, num_beams=1, **ARCH)
    return MarianMTModel(cfg)


@__import__("functools").lru_cache
def dev_set(direction: str):
    s, t = direction.split("-")
    read = lambda l: (FLORES_DEV / f"{FLORES_CODE[l]}.dev").read_text(encoding="utf-8").splitlines()
    return read(s), read(t)


def evaluate(model, sp, direction: str, device, limit: int = 400) -> float:
    import sacrebleu
    import torch
    srcs, refs = dev_set(direction)
    srcs, refs = srcs[:limit], refs[:limit]
    model.eval()
    hyps = []
    with torch.no_grad(), torch.autocast("cuda", dtype=torch.bfloat16):
        for i in range(0, len(srcs), 64):
            batch = [sp.encode(s)[:200] + [EOS] for s in srcs[i:i + 64]]
            x = torch.full((len(batch), max(map(len, batch))), PAD, dtype=torch.long)
            for j, b in enumerate(batch):
                x[j, :len(b)] = torch.tensor(b)
            x = x.to(device)
            out = model.generate(input_ids=x, attention_mask=(x != PAD), num_beams=1, max_new_tokens=200,
                                 suppress_tokens=[PAD])
            hyps += [sp.decode([t for t in o.tolist() if t not in (PAD, EOS, UNK)]) for o in out]
    model.train()
    return sacrebleu.corpus_chrf(hyps, [refs]).score


def train(args):
    import sentencepiece as spm
    import torch
    torch.backends.cuda.matmul.allow_tf32 = True
    device = torch.device("cuda")
    sp = spm.SentencePieceProcessor(model_file=str(VOCAB / "joint.model"))
    data = TokenBatches(DISTILL / "encoded" / args.direction, args.max_tokens, args.seed)
    ckpt_dir = DISTILL / "student" / args.direction
    ckpt_dir.mkdir(parents=True, exist_ok=True)

    model = make_model().to(device)
    opt = torch.optim.AdamW(model.parameters(), lr=args.lr, betas=(0.9, 0.98), eps=1e-9, weight_decay=0.0)
    lr_at = lambda step: args.lr * min((step + 1) / args.warmup, math.sqrt(args.warmup / (step + 1)))
    step, epoch, best = 0, 0, -1.0
    last = ckpt_dir / "last.pt"
    if last.exists():
        state = torch.load(last, map_location=device)
        model.load_state_dict(state["model"]); opt.load_state_dict(state["opt"])
        step, epoch, best = state["step"], state["epoch"], state["best"]
        print(f"resumed at step {step}, epoch {epoch}, best chrF {best:.1f}")
    n_params = sum(p.numel() for p in model.parameters())
    print(f"{n_params / 1e6:.1f}M params, {data.n:,} pairs")

    loss_fn = torch.nn.CrossEntropyLoss(ignore_index=PAD, label_smoothing=0.1, reduction="sum")

    def forward_backward(src, tgt, n_tokens):
        src, tgt = src.to(device, non_blocking=True), tgt.to(device, non_blocking=True)
        dec_in = torch.cat([torch.full((tgt.size(0), 1), PAD, dtype=torch.long, device=device), tgt[:, :-1]], 1)
        with torch.autocast("cuda", dtype=torch.bfloat16):
            logits = model(input_ids=src, attention_mask=(src != PAD), decoder_input_ids=dec_in).logits.float()
            # CT2 drops the <pad> output row; exclude it from the softmax so both normalise identically. PAD is the
            # last id, so slicing removes it; masking with -inf instead makes the label-smoothing term infinite.
            logits = logits[..., :PAD]
            loss = loss_fn(logits.reshape(-1, logits.size(-1)), tgt.view(-1)) / n_tokens
        loss.backward()
        return loss.item()

    model.train()
    t0, tokens_seen, loss_acc = time.time(), 0, 0.0
    # WHY(OOM 2026-12-03, step 0): the GPU also serves prod Ollama, whose models (up to ~5 GB) load at any time.
    # On OOM the same batch is split into more micro-batches; gradients are summed, so the update is unchanged.
    micro = 1
    while step < args.steps:
        for idx in data.epoch():
            src, tgt = data.collate(idx)
            n_tokens = int((tgt != PAD).sum())
            for g in opt.param_groups:
                g["lr"] = lr_at(step)
            while True:
                opt.zero_grad(set_to_none=True)
                try:
                    loss = sum(forward_backward(s, t, n_tokens)
                               for s, t in zip(src.tensor_split(micro), tgt.tensor_split(micro)))
                    break
                except torch.OutOfMemoryError as e:
                    if micro >= src.size(0):
                        raise
                    oom = str(e).splitlines()[0]
                # Outside the except block, so the traceback no longer pins the failed step's activations.
                micro *= 2
                opt.zero_grad(set_to_none=True)
                torch.cuda.empty_cache()
                print(f"step {step}: OOM ({oom}); retrying in 30 s with {micro} micro-batches", flush=True)
                time.sleep(30)
            torch.nn.utils.clip_grad_norm_(model.parameters(), 1.0)
            opt.step()
            # WHY: tied embeddings let the output layer push gradients into the <pad> row, but CT2 starts the
            # decoder from an all-zero embedding — keep HF's start embedding identical (verified 4/4 outputs).
            with torch.no_grad():
                model.model.shared.weight[PAD].zero_()
            step += 1
            tokens_seen += n_tokens
            loss_acc += loss
            if step % 200 == 0:
                dt = time.time() - t0
                print(f"step {step} ep {epoch} loss {loss_acc / 200:.3f} lr {lr_at(step):.2e} {tokens_seen / dt:,.0f} tgt-tok/s",
                      flush=True)
                t0, tokens_seen, loss_acc = time.time(), 0, 0.0
            if step % args.eval_every == 0 or step >= args.steps:
                chrf = evaluate(model, sp, args.direction, device)
                if chrf > best:
                    best = chrf
                    torch.save({"model": model.state_dict()}, ckpt_dir / "best.pt")
                torch.save({"model": model.state_dict(), "opt": opt.state_dict(), "step": step, "epoch": epoch,
                            "best": best}, last)
                print(f"== step {step}: FLORES-dev chrF {chrf:.1f} (best {best:.1f})", flush=True)
            if step >= args.steps:
                break
        epoch += 1


def export(args):
    import torch
    from transformers import MarianTokenizer
    ckpt = DISTILL / "student" / args.direction / "best.pt"
    hf_dir = DISTILL / "student" / args.direction / "hf"
    model = make_model()
    model.load_state_dict(torch.load(ckpt, map_location="cpu")["model"])
    model.save_pretrained(hf_dir)
    import sentencepiece as spm
    sp = spm.SentencePieceProcessor(model_file=str(VOCAB / "joint.model"))
    (hf_dir / "vocab.json").write_text(json.dumps({sp.id_to_piece(i): i for i in range(sp.get_piece_size())},
                                                  ensure_ascii=False), encoding="utf-8")
    for name in ("source.spm", "target.spm"):
        shutil.copy(VOCAB / "joint.model", hf_dir / name)
    MarianTokenizer(vocab=str(hf_dir / "vocab.json"), source_spm=str(hf_dir / "source.spm"),
                    target_spm=str(hf_dir / "target.spm"), unk_token="<unk>", eos_token="</s>",
                    pad_token="<pad>").save_pretrained(hf_dir)

    import ctranslate2.converters
    out = Path(os.environ.get("STUDENT_OUT", ROOT / f"models/out/{args.direction}-student"))
    ctranslate2.converters.TransformersConverter(str(hf_dir)).convert(str(out), quantization="int8", force=True)
    for name in ("source.spm", "target.spm"):
        shutil.copy(VOCAB / "joint.model", out / name)
    (out / "manifest.json").write_text(json.dumps(
        {"name": out.name, "hf_id": None, "direction": args.direction, "source_prefix": None}, indent=2))
    size = sum(f.stat().st_size for f in out.iterdir()) / 1e6
    print(f"ct2 -> {out} ({size:.1f} MB)")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("cmd", choices=["vocab", "encode", "train", "export"])
    ap.add_argument("direction", nargs="?", choices=["de-uk", "uk-de"])
    ap.add_argument("--sample", type=int, default=2_000_000)
    ap.add_argument("--max-tokens", type=int, default=12_000)
    ap.add_argument("--lr", type=float, default=7e-4)
    ap.add_argument("--warmup", type=int, default=8_000)
    ap.add_argument("--steps", type=int, default=200_000)
    ap.add_argument("--eval-every", type=int, default=5_000)
    ap.add_argument("--seed", type=int, default=1)
    ap.add_argument("--extra", nargs="*", default=[], help="German<TAB>Ukrainian domain pairs to mix in (encode)")
    ap.add_argument("--extra-repeat", type=int, default=8)
    args = ap.parse_args()
    {"vocab": build_vocab, "encode": encode, "train": train, "export": export}[args.cmd](args)


if __name__ == "__main__":
    main()
