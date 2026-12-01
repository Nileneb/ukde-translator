"""Convert OPUS-MT Marian checkpoints to CTranslate2 int8 bundles for the app.

Bundle layout (what the Android TranslatorEngine loads):
  out/<name>/model.bin, config.json, shared_vocabulary.json
  out/<name>/source.spm, target.spm
  out/<name>/manifest.json   # {"hf_id", "direction", "target_prefix"}
"""
import argparse
import json
import shutil
from pathlib import Path

import ctranslate2.converters
from huggingface_hub import snapshot_download

MODELS = {
    "uk-de-base": ("Helsinki-NLP/opus-mt-uk-de", "uk-de", None),
    "de-uk-base": ("Helsinki-NLP/opus-mt-de-uk", "de-uk", None),
    "uk-de-big": ("Helsinki-NLP/opus-mt-tc-big-zle-de", "uk-de", None),
    # WHY: multi-target zle model selects the output language via a source-side token.
    "de-uk-big": ("Helsinki-NLP/opus-mt-tc-big-de-zle", "de-uk", ">>ukr<<"),
}

OUT = Path(__file__).parent / "out"


def convert(name: str, quantization: str, force: bool) -> Path:
    hf_id, direction, src_prefix = MODELS[name]
    dst = OUT / name
    if dst.exists() and not force:
        print(f"skip {name} (exists)")
        return dst
    src = Path(snapshot_download(hf_id, allow_patterns=["*.json", "*.spm", "*.bin", "*.safetensors", "*.txt"]))
    ctranslate2.converters.TransformersConverter(str(src)).convert(
        str(dst), quantization=quantization, force=True
    )
    shutil.copy(src / "source.spm", dst / "source.spm")
    shutil.copy(src / "target.spm", dst / "target.spm")
    (dst / "manifest.json").write_text(json.dumps(
        {"name": name, "hf_id": hf_id, "direction": direction, "source_prefix": src_prefix},
        indent=2,
    ))
    size = sum(f.stat().st_size for f in dst.iterdir()) / 1e6
    print(f"{name}: {size:.1f} MB -> {dst}")
    return dst


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("names", nargs="*", default=list(MODELS))
    ap.add_argument("--quantization", default="int8")
    ap.add_argument("--force", action="store_true")
    args = ap.parse_args()
    for n in args.names:
        convert(n, args.quantization, args.force)
