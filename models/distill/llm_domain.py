"""Synthetic care-domain parallel data with a local LLM (Ollama), terminology pinned by data/pflege/glossar.tsv.

  generate  -> cache/distill/llm/<model>/de.txt   German sentences a nurse would say/write
  translate -> cache/distill/llm/<model>/pairs.tsv German<TAB>Ukrainian, glossary terms enforced per sentence

The care test set (data/pflege/testset.tsv) is never shown to the LLM and is filtered out of the output.
"""
import argparse
import concurrent.futures as cf
import json
import random
import re
import time
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PFLEGE = ROOT / "data/pflege"
OUT_ROOT = ROOT / "models/cache/distill/llm"
OLLAMA = "http://localhost:11434/api/generate"

SITUATIONS = [
    "Schichtübergabe zwischen zwei Pflegekräften", "Gespräch der Pflegekraft mit einer Bewohnerin",
    "Gespräch der Pflegekraft mit einem Patienten", "Eintrag im Pflegebericht", "Anruf beim Hausarzt",
    "Gespräch mit Angehörigen", "Anleitung einer neuen Kollegin", "Arztvisite auf Station",
    "Notfallsituation", "Absprache im Team über den Dienstplan", "Erklärung einer Pflegemaßnahme für den Patienten",
]


def load_glossary() -> list[tuple[str, list[str], str, str]]:
    rows = []
    for line in (PFLEGE / "glossar.tsv").read_text(encoding="utf-8").splitlines():
        if not line or line.startswith("#"):
            continue
        cols = line.split("\t")
        area, de, uk = cols[0], cols[1], cols[2]
        note = cols[3] if len(cols) > 3 else ""
        variants = [v.strip() for v in re.split(r"/|\(|\)|–", de) if len(v.strip()) > 2]
        rows.append((area, variants, de, uk + (f" ({note})" if note else "")))
    return rows


def stems(text: str) -> set[str]:
    return {w[:max(5, len(w) - 2)] for w in re.findall(r"[a-zäöüß]{4,}", text.lower())}


def matching_terms(sentence: str, glossary) -> list[str]:
    s = sentence.lower()
    s_stems = stems(sentence)
    hits = []
    for _, variants, de, uk in glossary:
        for v in variants:
            v_stems = stems(v)
            if v.lower() in s or (v_stems and v_stems <= s_stems):
                hits.append(f"- {de} → {uk}")
                break
    return hits


def ask(model: str, prompt: str, temperature: float, schema: dict | None = None) -> str:
    body = {"model": model, "prompt": prompt, "stream": False, "think": False, "keep_alive": "30m",
            "options": {"temperature": temperature, "num_ctx": 4096}}
    if schema:
        body["format"] = schema
    req = urllib.request.Request(OLLAMA, data=json.dumps(body).encode(), headers={"Content-Type": "application/json"})
    for attempt in range(5):
        try:
            with urllib.request.urlopen(req, timeout=600) as r:
                return json.load(r)["response"]
        except Exception as e:  # noqa: BLE001 — retried, then re-raised below
            if attempt == 4:
                raise
            print(f"retry after {e!r}", flush=True)
            time.sleep(5 * (attempt + 1))
    raise AssertionError("unreachable")


LIST_SCHEMA = {"type": "object", "properties": {"saetze": {"type": "array", "items": {"type": "string"}}},
               "required": ["saetze"]}


def generate(args):
    glossary = load_glossary()
    phrases = (PFLEGE / "phrasen_de.txt").read_text(encoding="utf-8").splitlines()
    out = OUT_ROOT / args.model.replace("/", "_").replace(":", "_") / "de.txt"
    out.parent.mkdir(parents=True, exist_ok=True)
    have = set(out.read_text(encoding="utf-8").splitlines()) if out.exists() else set()
    rng = random.Random(len(have))

    def one_call(_):
        terms = [g[2] for g in rng.sample(glossary, 3)] + rng.sample(phrases, 2)
        prompt = (f"Situation: {rng.choice(SITUATIONS)} in einem deutschen Pflegeheim oder Krankenhaus.\n"
                  f"Schreibe {args.per_call} unterschiedliche, natürliche deutsche Sätze, wie sie in dieser Situation "
                  f"wirklich gesagt oder geschrieben werden. Verwende mehrere dieser Begriffe: {'; '.join(terms)}.\n"
                  "Mische kurze und längere Sätze, Fragen und Anweisungen, Du- und Sie-Form. Erfinde Namen, Zimmer, "
                  "Uhrzeiten und Messwerte. Keine Nummerierung. Antworte als JSON {\"saetze\": [...]}.")
        try:
            return json.loads(ask(args.model, prompt, 0.9, LIST_SCHEMA)).get("saetze", [])
        except json.JSONDecodeError:
            return []

    test = {l.split("\t")[1] for l in (PFLEGE / "testset.tsv").read_text(encoding="utf-8").splitlines()
            if l and not l.startswith("#")}
    t0, calls = time.time(), (args.target - len(have)) // args.per_call + 1
    with cf.ThreadPoolExecutor(args.workers) as pool, out.open("a", encoding="utf-8") as f:
        for i, sents in enumerate(pool.map(one_call, range(max(0, calls)))):
            for s in sents:
                s = " ".join(str(s).split())
                if 8 <= len(s) <= 300 and s not in have and s not in test:
                    have.add(s)
                    f.write(s + "\n")
            if i % 20 == 0:
                f.flush()
                print(f"{len(have):,} sentences, {len(have) / (time.time() - t0):.1f}/s", flush=True)
            if len(have) >= args.target:
                break


TRANS_SCHEMA = {"type": "object", "properties": {"uk": {"type": "string"}}, "required": ["uk"]}


def translate(args):
    glossary = load_glossary()
    d = OUT_ROOT / args.model.replace("/", "_").replace(":", "_")
    src = d / "de.txt" if args.source is None else Path(args.source)
    out = d / "pairs.tsv"
    done = {l.split("\t")[0] for l in out.read_text(encoding="utf-8").splitlines()} if out.exists() else set()
    todo = [s for s in src.read_text(encoding="utf-8").splitlines() if s and s not in done]

    def one(sentence):
        terms = matching_terms(sentence, glossary)
        hint = ("Verwende für diese Fachbegriffe genau diese Übersetzungen:\n" + "\n".join(terms) + "\n") if terms else ""
        prompt = ("Du bist Fachübersetzer für Pflege und Medizin. Übersetze den deutschen Satz ins Ukrainische, "
                  "so wie eine ukrainische Pflegekraft ihn natürlich sagen würde. Behalte Namen, Zahlen, Einheiten und "
                  "die Anrede (du/Sie → ти/Ви) bei. Füge nichts hinzu und lass nichts weg.\n"
                  f"{hint}Satz: {sentence}\nAntworte als JSON {{\"uk\": \"...\"}}.")
        try:
            uk = json.loads(ask(args.model, prompt, 0.0, TRANS_SCHEMA)).get("uk", "")
        except json.JSONDecodeError:
            return sentence, ""
        return sentence, " ".join(uk.split())

    t0 = time.time()
    with cf.ThreadPoolExecutor(args.workers) as pool, out.open("a", encoding="utf-8") as f:
        for i, (de, uk) in enumerate(pool.map(one, todo)):
            # Reject empty, untranslated (Latin-heavy) or runaway outputs.
            cyr = len(re.findall(r"[А-Яа-яІіЇїЄєҐґ]", uk))
            if uk and cyr > len(uk) * 0.5 and 0.5 <= len(uk) / len(de) <= 2.2:
                f.write(f"{de}\t{uk}\n")
            if i % 50 == 0:
                f.flush()
                print(f"{i + 1:,}/{len(todo):,} translated, {(i + 1) / (time.time() - t0):.2f}/s", flush=True)


def evaltest(args):
    """chrF of the LLM (with glossary hints) on the care test set — picks the best teacher LLM."""
    import sacrebleu
    rows = [l.split("\t") for l in (PFLEGE / "testset.tsv").read_text(encoding="utf-8").splitlines()
            if l and not l.startswith("#")]
    tmp = OUT_ROOT / "_eval" / (args.model.replace("/", "_").replace(":", "_") + ".de")
    tmp.parent.mkdir(parents=True, exist_ok=True)
    tmp.write_text("\n".join(r[1] for r in rows) + "\n", encoding="utf-8")
    pairs_file = OUT_ROOT / args.model.replace("/", "_").replace(":", "_") / "pairs.tsv"
    backup = pairs_file.read_text(encoding="utf-8") if pairs_file.exists() else None
    pairs_file.parent.mkdir(parents=True, exist_ok=True)
    pairs_file.write_text("", encoding="utf-8")
    t = time.time()
    args.source = str(tmp)
    translate(args)
    got = dict(l.split("\t") for l in pairs_file.read_text(encoding="utf-8").splitlines() if "\t" in l)
    if backup is not None:
        pairs_file.write_text(backup, encoding="utf-8")
    else:
        pairs_file.unlink()
    hyps = [got.get(r[1], "") for r in rows]
    print(f"{args.model}: chrF {sacrebleu.corpus_chrf(hyps, [[r[2] for r in rows]]).score:.1f} "
          f"({sum(1 for h in hyps if h)}/{len(rows)} ok, {time.time() - t:.0f}s)")
    for r, h in list(zip(rows, hyps))[:args.show]:
        print(f"  {r[1]}\n   → {h}")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("cmd", choices=["generate", "translate", "evaltest"])
    ap.add_argument("--show", type=int, default=0)
    ap.add_argument("--model", required=True)
    ap.add_argument("--target", type=int, default=40_000)
    ap.add_argument("--per-call", type=int, default=12)
    ap.add_argument("--workers", type=int, default=6)
    ap.add_argument("--source", help="German sentences to translate (default: generated de.txt)")
    args = ap.parse_args()
    {"generate": generate, "translate": translate, "evaltest": evaltest}[args.cmd](args)


if __name__ == "__main__":
    main()
