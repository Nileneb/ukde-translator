"""Clean + dedup OPUS de-uk pairs into per-language source pools for distillation.

Output cache/distill/{de,uk}.src: unique, shuffled source sentences. Every care-domain sentence is kept
(German side contains a word from data/pflege/begriffe_de.txt), general sentences fill up to --per-lang.

WHY(OOM 2026-12-01): an in-memory version holding 31M pairs + hash sets got OOM-killed (11.5 GB RSS) and took
the desktop session with it. Everything here streams line by line; dedup/sampling run in GNU sort/shuf on disk.
"""
import argparse
import os
import re
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OPUS = ROOT / "models/cache/opus"
OUT = ROOT / "models/cache/distill"
FLORES = ROOT / "models/cache/flores200_dataset"

LATIN = re.compile(r"[A-Za-zÄÖÜäöüß]")
CYRILLIC = re.compile(r"[А-Яа-яІіЇїЄєҐґ]")
RUSSIAN_ONLY = re.compile(r"[ЫыЭэЪъЁё]")
WORD = re.compile(r"[A-Za-zÄÖÜäöüß]{5,}")
# WHY: a few hundred OPUS lines carry NUL/control bytes; GNU sort keeps them, comm truncates at NUL -> "not sorted".
CONTROL = re.compile(r"[\x00-\x08\x0b\x0c\x0e-\x1f\x7f]")
URLISH = re.compile(r"https?://|www\.|@\w+\.\w|\{|\}|<[a-z/]")


def ok_pair(de: str, uk: str) -> bool:
    if not (3 <= len(de) <= 400 and 3 <= len(uk) <= 400):
        return False
    if not 0.5 <= len(uk) / len(de) <= 2.0:
        return False
    if CONTROL.search(de) or CONTROL.search(uk) or URLISH.search(de) or URLISH.search(uk) or RUSSIAN_ONLY.search(uk):
        return False
    lat, cyr_de = len(LATIN.findall(de)), len(CYRILLIC.findall(de))
    cyr, lat_uk = len(CYRILLIC.findall(uk)), len(LATIN.findall(uk))
    return lat >= 2 and cyr_de == 0 and cyr >= 2 and lat_uk <= cyr * 0.2


def sh(cmd: str) -> None:
    # LC_ALL=C: byte-wise sort is fast and stable; -S caps sort's RAM, the rest spills to disk.
    subprocess.run(cmd, shell=True, check=True, executable="/bin/bash", env={**os.environ, "LC_ALL": "C"})


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--per-lang", type=int, default=10_000_000)
    ap.add_argument("--seed", type=int, default=1)
    ap.add_argument("--sort-mem", default="3G")
    args = ap.parse_args()

    terms = set((ROOT / "data/pflege/begriffe_de.txt").read_text(encoding="utf-8").split())
    tmp = OUT / "tmp"
    tmp.mkdir(parents=True, exist_ok=True)
    raw = {(lang, kind): (tmp / f"{lang}.{kind}.raw").open("w", encoding="utf-8")
           for lang in ("de", "uk") for kind in ("domain", "general")}
    pairs = kept = domain_n = 0
    for de_file in sorted(OPUS.glob("*.de")):
        with de_file.open(encoding="utf-8", errors="replace") as fd, \
                de_file.with_suffix(".uk").open(encoding="utf-8", errors="replace") as fu:
            for de, uk in zip(fd, fu):
                pairs += 1
                de, uk = " ".join(de.split()), " ".join(uk.split())
                if not ok_pair(de, uk):
                    continue
                kept += 1
                kind = "domain" if any(w.lower() in terms for w in WORD.findall(de)) else "general"
                domain_n += kind == "domain"
                raw["de", kind].write(de + "\n")
                raw["uk", kind].write(uk + "\n")
        print(f"{de_file.stem}: {pairs:,} pairs, {kept:,} kept, {domain_n:,} domain", flush=True)
    for f in raw.values():
        f.close()

    flores = tmp / "flores.txt"
    sh(f"cat {FLORES}/*/deu_Latn.* {FLORES}/*/ukr_Cyrl.* | sort -u > {flores}")
    for lang in ("de", "uk"):
        d, g = tmp / f"{lang}.domain", tmp / f"{lang}.general"
        sh(f"sort -u -S {args.sort_mem} --parallel=8 -T {tmp} {d}.raw | comm -23 - {flores} > {d}")
        # General sentences that also occur as domain sentences are dropped; FLORES (eval set) never enters training.
        sh(f"sort -u -S {args.sort_mem} --parallel=8 -T {tmp} {g}.raw | comm -23 - {d} | comm -23 - {flores} > {g}")
        n_dom = int(subprocess.check_output(["wc", "-l", str(d)]).split()[0])
        n_gen = max(0, args.per_lang - n_dom)
        seed = f"<(openssl enc -aes-256-ctr -pass pass:{args.seed} -nosalt </dev/zero 2>/dev/null)"
        sh(f"cat {d} <(shuf -n {n_gen} --random-source={seed} {g}) | shuf --random-source={seed} > {OUT / f'{lang}.src'}")
        sh(f"cp {d} {OUT / f'{lang}.domain'}")
        total = int(subprocess.check_output(["wc", "-l", str(OUT / f"{lang}.src")]).split()[0])
        print(f"{lang}: {n_dom:,} domain + {total - n_dom:,} general = {total:,}", flush=True)
    for f in tmp.glob("*.raw"):
        f.unlink()


if __name__ == "__main__":
    main()
