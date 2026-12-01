"""Build the German care-domain vocabulary from an OPCare checkout.

Outputs (data/pflege/):
  phrasen_de.txt  care phrases (measures, observation labels/values, SIS topics, assessments) for test sets/ASR
  begriffe_de.txt domain words (lowercase) used to score and up-weight training sentences
"""
import argparse
import collections
import csv
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "data" / "pflege"
PHP_STRING = re.compile(r"'([A-Za-zÄÖÜäöüß][^'\\]{2,150})'")
WORD = re.compile(r"[A-Za-zÄÖÜäöüß]{5,}")
PHP_SOURCES = [
    "app/Domains/Masterdata/Support/StatusObservationCatalog.php",
    "app/Domains/CarePlanning/Support/SisAreaCatalog.php",
    "app/Domains/Assessment/Database/Seeders/InstrumentSeeder.php",
    "app/Domains/Medication/Database/Seeders/MedicationReferenceSeeder.php",
]


def php_phrases(path: Path) -> list[str]:
    out = []
    for s in PHP_STRING.findall(path.read_text(encoding="utf-8")):
        # Array keys / config identifiers are snake_case or single lowercase tokens; keep human text only.
        if "_" in s or "\\" in s or s.startswith("http") or re.search(r"[a-zäöü][A-ZÄÖÜ]", s) \
                or (s.islower() and " " not in s and len(s) < 12):
            continue
        out.append(s.strip())
    return out


def general_frequent_words(corpus_files: list[Path], top: int) -> set[str]:
    counts = collections.Counter()
    for f in corpus_files:
        with f.open(encoding="utf-8", errors="ignore") as fh:
            for i, line in enumerate(fh):
                if i >= 2_000_000:
                    break
                counts.update(w.lower() for w in WORD.findall(line))
    return {w for w, _ in counts.most_common(top)}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("opcare", type=Path, help="path to an OPCare checkout")
    ap.add_argument("--general", nargs="+", type=Path,
                    default=sorted((ROOT / "models/cache/opus").glob("*.de")), help="general German text")
    ap.add_argument("--stop-top", type=int, default=4000)
    args = ap.parse_args()

    phrases = []
    with (args.opcare / "database/data/measures/pflege_massnahmen.csv").open(encoding="utf-8") as f:
        # "Teilwäsche Oberkörper, VÜ" -> drop the support-level suffix (A/TÜ/VÜ/...)
        phrases += [re.sub(r",\s*[A-ZÜ]{1,3}$", "", line.strip()) for line in f if line.strip()]
    for rel in PHP_SOURCES:
        p = args.opcare / rel
        if p.exists():
            phrases += php_phrases(p)
    phrases = sorted(set(p for p in phrases if len(p) > 3))

    icd = []
    with (args.opcare / "database/data/icd/icd10gm_2017_kodes.csv").open(encoding="utf-8") as f:
        icd = [row[1] for row in csv.reader(f, delimiter=";") if len(row) > 1]

    stop = general_frequent_words(args.general, args.stop_top)
    words = collections.Counter(w.lower() for t in phrases + icd for w in WORD.findall(t))
    terms = sorted(w for w in words if w not in stop)

    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / "phrasen_de.txt").write_text("\n".join(phrases) + "\n", encoding="utf-8")
    (OUT / "begriffe_de.txt").write_text("\n".join(terms) + "\n", encoding="utf-8")
    print(f"{len(phrases)} phrases, {len(terms)} domain words (stoplist {len(stop)})")


if __name__ == "__main__":
    main()
