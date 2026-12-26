#!/usr/bin/env bash
# Fails when the server log lacks any of the expected lines, or shows RexTokenX errors.
# Usage: check-log.sh <log> <expected line>...
LOG="$1"; shift
FAIL=0
for WANT in "$@"; do
  if grep -qF "$WANT" "$LOG"; then echo "ok: $WANT"; else echo "::error::Missing in log: $WANT"; FAIL=1; fi
done
if grep -nE 'Error occurred while enabling|Could not load .*rextokenx|Could not pass event|NoClassDefFoundError|NoSuchMethodError|ClassNotFoundException' "$LOG" | grep -i 'rextokenx\|rexsystems'; then
  echo "::error::RexTokenX errors in the log"; FAIL=1
fi
if grep -nE '\[(RexTokenX|rextokenx)\].*(ERROR|SEVERE|Exception)|(ERROR|SEVERE)\].*(RexTokenX|rextokenx)' "$LOG"; then
  echo "::error::RexTokenX logged an error"; FAIL=1
fi
exit $FAIL
