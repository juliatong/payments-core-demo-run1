#!/usr/bin/env bash
# Sends the same generated transfer requests through the gateway to a cell on legacy
# TRFCHK and a cell on the transfer-check service, and compares the replies.
# Every rule TRFCHK does not have is switched off, so the replies must be identical.
#   parity.sh [records] [seed]
# Writes a report to stdout and, in GitHub Actions, to the job summary.
set -euo pipefail
cd "$(dirname "$0")/.."
# shellcheck source=deploy/scripts/cells.sh
source scripts/cells.sh
records="${1:-100000}" seed="${2:-4}"
compose="docker compose -f docker-compose.yml"
port="${GATEWAY_PORT:-8080}"
export CONFIG_DIR
CONFIG_DIR="$(mktemp -d)"
work="$(mktemp -d)"
cp cells.yaml transfer-check-rules.properties "$CONFIG_DIR/"
set_slice "$CONFIG_DIR/cells.yaml" cell-1 transfer-check service
set_slice "$CONFIG_DIR/cells.yaml" cell-2 transfer-check legacy
set_rule "$CONFIG_DIR/transfer-check-rules.properties" cell-1 new-payee-cooling off
set_rule "$CONFIG_DIR/transfer-check-rules.properties" cell-2 new-payee-cooling off
chmod -R a+rX "$CONFIG_DIR"
trap '$compose down -v >/dev/null 2>&1; rm -rf "$CONFIG_DIR" "$work"' EXIT

$compose up -d --build --quiet-pull >/dev/null
for _ in $(seq 1 60); do
  curl -sf "localhost:$port/health" >/dev/null && break
  sleep 2
done

python3 scripts/gen_trfreq.py "$records" "$seed" > "$work/in.dat"
for inputs in "$work/in.dat" ../legacy/fixtures/input/*.dat; do
  name="$(basename "$inputs" .dat)"
  for cell in cell-1 cell-2; do
    curl -sf -D "$work/$name.$cell.h" -H "X-Cell: $cell" --data-binary "@$inputs" \
      "localhost:$port/mobile/v2/transfers" > "$work/$name.$cell.out"
  done
done

status=0
report="| Input | Records | Legacy served by | Service served by | Differences |"$'\n'"|---|---|---|---|---|"
for inputs in "$work/in.dat" ../legacy/fixtures/input/*.dat; do
  name="$(basename "$inputs" .dat)"
  by() { awk -F': ' 'tolower($1)=="x-served-by"{print $2}' "$work/$name.$1.h" | tr -d '\r'; }
  legacy_by="$(by cell-2)" service_by="$(by cell-1)"
  diffs="$(diff "$work/$name.cell-2.out" "$work/$name.cell-1.out" | grep -c '^>' || true)"
  label="$name"; [[ "$name" == in ]] && label="generated (seed $seed)"
  report+=$'\n'"| $label | $(wc -l < "$inputs" | tr -d ' ') | $legacy_by | $service_by | $diffs |"
  if [[ "$legacy_by" != legacy || "$service_by" != transfer-check || "$diffs" != 0 ]]; then
    status=1
    diff "$work/$name.cell-2.out" "$work/$name.cell-1.out" | head -20 || true
  fi
done

decisions="$(cut -c14-42 "$work/in.cell-2.out" | sort | uniq -c | awk '{c=$1; $1=""; printf "| %s | %s |\n", substr($0,2), c}')"
out="### Parity: legacy TRFCHK vs transfer-check service, through the gateway"$'\n\n'"$report"$'\n\n'"Decisions in the generated input (legacy):"$'\n\n'"| Decision and reason | Records |"$'\n'"|---|---|"$'\n'"$decisions"
echo "$out"
[[ -n "${GITHUB_STEP_SUMMARY:-}" ]] && echo "$out" >> "$GITHUB_STEP_SUMMARY"
[[ "$status" == 0 ]] && echo "Parity: identical." || echo "Parity: DIFFERENCES FOUND."
exit "$status"
