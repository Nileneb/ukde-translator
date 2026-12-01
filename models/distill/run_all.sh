#!/usr/bin/env bash
# Full distillation run (~40 h on an RTX 3060). Every step resumes where it stopped; rerun after any crash:
#   setsid nohup distill/run_all.sh >> cache/distill/run.log 2>&1 &
set -euo pipefail
cd "$(dirname "$0")/.."
LLM="${LLM:-gemma4:e4b}"
LLM_DIR="cache/distill/llm/${LLM//[:\/]/_}"
log() { echo "[$(date '+%F %T')] $*"; }

log "1/6 care sentences (German) with $LLM"
uv run python distill/llm_domain.py generate --model "$LLM" --target "${DOMAIN_SENTENCES:-40000}" --workers 6
log "2/6 care translations (glossary-pinned) with $LLM"
uv run python distill/llm_domain.py translate --model "$LLM" --workers 6
ollama stop "$LLM" || true

for src in de uk; do
  log "3/6 teacher translations ($src source)"
  uv run python distill/teacher.py "$src"
done

[ -f cache/distill/vocab/joint.model ] || { log "4/6 joint vocabulary"; uv run python distill/train.py vocab; }

for dir in de-uk uk-de; do
  if [ ! -f "cache/distill/encoded/$dir/tgt.offsets.npy" ]; then
    log "5/6 encode $dir"
    uv run python distill/train.py encode "$dir" --extra "$LLM_DIR/pairs.tsv" --extra-repeat 8
  fi
  log "5/6 train $dir"
  uv run python distill/train.py train "$dir"
  uv run python distill/train.py export "$dir"
done

log "6/6 evaluation"
uv run python eval.py de-uk-student uk-de-student de-uk-big uk-de-big --latency-n 50
uv run python eval_pflege.py de-uk-student uk-de-student de-uk-big uk-de-big
log "done"
