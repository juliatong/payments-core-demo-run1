#!/usr/bin/env bash
# Builds the legacy image and runs TRFCHK over every golden-master
# input in legacy/fixtures/input, comparing with legacy/fixtures/expected.
#   --record   write the outputs to fixtures/expected instead of comparing
set -euo pipefail
cd "$(dirname "$0")/.."

image="payments-core/legacy:local"
docker build -q -t "$image" . >/dev/null

out_dir="$(mktemp -d)"
trap 'rm -rf "$out_dir"' EXIT
chmod 777 "$out_dir"

status=0
for input in fixtures/input/*.dat; do
  name="$(basename "$input" .dat)"
  docker run --rm \
    -v "$PWD/fixtures/input:/in:ro" \
    -v "$out_dir:/out" \
    "$image" TRFCHK "/in/$name.dat" "/out/$name.out"

  if [[ "${1:-}" == "--record" ]]; then
    cp "$out_dir/$name.out" "fixtures/expected/$name.out"
    echo "recorded fixtures/expected/$name.out"
  elif diff -u "fixtures/expected/$name.out" "$out_dir/$name.out"; then
    echo "match: $name ($(wc -l < "$input" | tr -d ' ') records)"
  else
    status=1
  fi
done
exit "$status"
