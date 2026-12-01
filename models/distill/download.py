"""Fetch the OPUS de-uk parallel corpora used for distillation into cache/opus/<corpus>.{de,uk}."""
import io
import json
import subprocess
import urllib.request
import zipfile
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "cache" / "opus"
# Entity lists, software UI strings and tiny sets add little for full sentences.
SKIP = {"XLEnt", "KDE4", "GNOME", "Ubuntu", "wikimedia"}
MIN_PAIRS = 10_000


def corpora() -> list[dict]:
    url = "https://opus.nlpl.eu/opusapi/?source=de&target=uk&preprocessing=moses&version=latest"
    with urllib.request.urlopen(url, timeout=60) as r:
        return [c for c in json.load(r)["corpora"]
                if c["corpus"] not in SKIP and (c.get("alignment_pairs") or 0) >= MIN_PAIRS]


def fetch(c: dict) -> None:
    name = c["corpus"]
    de, uk = OUT / f"{name}.de", OUT / f"{name}.uk"
    if de.exists() and uk.exists():
        print(f"skip {name}")
        return
    print(f"get {name} ({c['alignment_pairs']:,} pairs)", flush=True)
    tmp = OUT / f"{name}.zip"
    # WHY: the OPUS object store drops long transfers; curl resumes (-C -) and retries.
    subprocess.run(["curl", "-sSfL", "--retry", "20", "--retry-all-errors", "-C", "-", "-o", str(tmp), c["url"]],
                   check=True)
    with zipfile.ZipFile(tmp) as z:
        for member in z.namelist():
            for lang, dst in (("de", de), ("uk", uk)):
                if member.endswith(f".{lang}"):
                    with z.open(member) as src, dst.open("wb") as out:
                        while chunk := src.read(1 << 24):
                            out.write(chunk)
    tmp.unlink()


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    for c in sorted(corpora(), key=lambda c: c["alignment_pairs"]):
        fetch(c)
    for f in sorted(OUT.glob("*.de")):
        print(f.stem, sum(1 for _ in f.open("rb")))
