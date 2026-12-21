#!/usr/bin/env bash
# Brings the platform up and checks each live route through the gateway.
# Then moves cell-1's transfer check to the new service, switches the
# NEW_PAYEE_COOLING rule on and off there, and moves the cell back to legacy, all
# without restarting anything, to show the routing control, the rule switch and
# their rollback work.
set -euo pipefail
cd "$(dirname "$0")/.."
# shellcheck source=deploy/scripts/cells.sh
source scripts/cells.sh
compose="docker compose -f docker-compose.yml"
port="${GATEWAY_PORT:-8080}"
export CONFIG_DIR
CONFIG_DIR="$(mktemp -d)"
cp cells.yaml transfer-check-rules.properties "$CONFIG_DIR/"
chmod -R a+rX "$CONFIG_DIR"
trap '$compose down -v >/dev/null 2>&1; rm -rf "$CONFIG_DIR"' EXIT

$compose up -d --build --quiet-pull >/dev/null
for _ in $(seq 1 60); do
  curl -sf "localhost:$port/health" >/dev/null && break
  sleep 2
done

fail=0
check() {  # name, cell, expected served-by, expected body substring, curl args...
  local name="$1" cell="$2" want_by="$3" want_body="$4"; shift 4
  local headers body by
  headers="$(mktemp)"
  body="$(curl -s -D "$headers" -H "X-Cell: $cell" "$@")"
  by="$(awk -F': ' 'tolower($1)=="x-served-by"{print $2}' "$headers" | tr -d '\r')"
  rm -f "$headers"
  if [[ "$by" == "$want_by" && "$body" == *"$want_body"* ]]; then
    echo "ok   $name [$cell] (served by $by)"
  else
    echo "FAIL $name [$cell]: served by '$by', body: $body"; fail=1
  fi
}

inputs=../legacy/fixtures/input/sample-2026-11.dat
golden="$(cat ../legacy/fixtures/expected/sample-2026-11.out)"
cooling="$(cat ../services/transfer-check/src/test/resources/new-payee-cooling/sample-2026-11.out)"
transfers() {  # cell, expected served-by, [expected body]
  local want="${3:-$golden}"
  for path in /mobile/v2/transfers /ibanking/v1/transfers /wallet/v1/p2p/send; do
    check "POST $path" "$1" "$2" "$want" -X POST --data-binary "@$inputs" "localhost:$port$path"
  done
}

echo "-- as deployed: every cell on legacy"
transfers cell-1 legacy
transfers cell-2 legacy
check "GET statements" cell-1 statements '"account":"A000000101"' "localhost:$port/mobile/v2/statements/A000000101"

echo "-- cell-1 moved to the service (no restart)"
set_slice "$CONFIG_DIR/cells.yaml" cell-1 transfer-check service
transfers cell-1 transfer-check
transfers cell-2 legacy

echo "-- NEW_PAYEE_COOLING switched on in cell-1 (no restart)"
set_rule "$CONFIG_DIR/transfer-check-rules.properties" cell-1 new-payee-cooling on
transfers cell-1 transfer-check "$cooling"
transfers cell-2 legacy

echo "-- NEW_PAYEE_COOLING switched off in cell-1 (no restart)"
set_rule "$CONFIG_DIR/transfer-check-rules.properties" cell-1 new-payee-cooling off
transfers cell-1 transfer-check

echo "-- rollback: cell-1 back to legacy (no restart)"
set_slice "$CONFIG_DIR/cells.yaml" cell-1 transfer-check legacy
transfers cell-1 legacy
check "GET statements" cell-1 statements '"account":"A000000101"' "localhost:$port/mobile/v2/statements/A000000101"
exit "$fail"
