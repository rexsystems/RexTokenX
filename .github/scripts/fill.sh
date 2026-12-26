#!/usr/bin/env bash
# Downloads the newest stable build of a PaperMC project (paper, velocity) from the Fill API.
# Usage: fill.sh <project> <output file>
set -euo pipefail
PROJECT="$1"; OUT="$2"
API="https://fill.papermc.io/v3/projects/$PROJECT"
UA="rextokenx-ci (https://github.com/rexsystems/rextokenx)"
mkdir -p "$(dirname "$OUT")"
VERSIONS=$(curl -fsSL -A "$UA" "$API" | jq -r '.versions | to_entries[] | .value[]' | grep -viE 'pre|rc|snapshot|alpha|beta' | sort -rV)
for V in $VERSIONS; do
  URL=$(curl -fsSL -A "$UA" "$API/versions/$V/builds" \
    | jq -r '[.[] | select(.channel == "STABLE")] | sort_by(.id) | last | .downloads."server:default".url // empty' || true)
  if [ -n "$URL" ]; then
    echo "Using $PROJECT $V: $URL"
    echo "version=$V" >> "${GITHUB_OUTPUT:-/dev/null}"
    curl -fsSL -A "$UA" -o "$OUT" "$URL"
    exit 0
  fi
  echo "No stable build for $PROJECT $V, trying the next version"
done
echo "::error::No stable $PROJECT build found"
exit 1
