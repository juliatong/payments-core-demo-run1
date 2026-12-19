#!/bin/sh
# Runs a core program.
#   run-program.sh TRFCHK  <TRFIN>  <TRFOUT>    batch transfer check
#   run-program.sh STMTGEN <STMTIN> <STMTOUT>   batch statement summary
#   run-program.sh SERVE                        online access on port 8080
set -eu
case "${1:-}" in
  TRFCHK)  DD_TRFIN="$2"  DD_TRFOUT="$3"  exec /core/bin/TRFCHK ;;
  STMTGEN) DD_STMTIN="$2" DD_STMTOUT="$3" exec /core/bin/STMTGEN ;;
  SERVE)   exec python3 /core/serve.py ;;
  *) echo "usage: run-program.sh TRFCHK|STMTGEN <in> <out> | SERVE" >&2; exit 2 ;;
esac
