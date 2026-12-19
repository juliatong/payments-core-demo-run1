#!/usr/bin/env bash
# Brings the platform up and checks each live route through the gateway.
set -euo pipefail
cd "$(dirname "$0")/.."
compose="docker compose -f docker-compose.yml"
port="${GATEWAY_PORT:-8080}"
trap '$compose down -v >/dev/null 2>&1' EXIT

$compose up -d --build --quiet-pull >/dev/null
for _ in $(seq 1 60); do
  curl -sf localhost:$port/health >/dev/null && break
  sleep 2
done

fail=0
check() {  # name, expected served-by, expected body substring, curl args...
  local name="$1" want_by="$2" want_body="$3"; shift 3
  local headers body by
  headers="$(mktemp)"
  body="$(curl -s -D "$headers" -H "X-Cell: cell-1" "$@")"
  by="$(awk -F': ' 'tolower($1)=="x-served-by"{print $2}' "$headers" | tr -d '\r')"
  rm -f "$headers"
  if [[ "$by" == "$want_by" && "$body" == *"$want_body"* ]]; then
    echo "ok   $name (served by $by)"
  else
    echo "FAIL $name: served by '$by', body: $body"; fail=1
  fi
}

req="$(head -1 ../legacy/fixtures/input/sample-2026-11.dat)"
want="$(head -1 ../legacy/fixtures/expected/sample-2026-11.out)"
for path in /mobile/v2/transfers /ibanking/v1/transfers /wallet/v1/p2p/send; do
  check "POST $path" legacy "$want" -X POST --data-binary "$req" "localhost:$port$path"
done
check "GET statements" statements '"account":"A000000101"' localhost:$port/mobile/v2/statements/A000000101
exit "$fail"
