#!/bin/sh
# Runs a core batch program with its DD files mapped from arguments.
#   run-program.sh TRFCHK  <TRFIN>  <TRFOUT>
#   run-program.sh STMTGEN <STMTIN> <STMTOUT>
set -eu
prog="$1"; in="$2"; out="$3"
case "$prog" in
  TRFCHK)  DD_TRFIN="$in"  DD_TRFOUT="$out"  exec /core/bin/TRFCHK ;;
  STMTGEN) DD_STMTIN="$in" DD_STMTOUT="$out" exec /core/bin/STMTGEN ;;
  *) echo "unknown program: $prog" >&2; exit 2 ;;
esac
