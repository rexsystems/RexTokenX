#!/usr/bin/env bash
# Puts RexTokenX on Fetch (https://fetch.rexsystems.me/plugin/rex-tokenx).
# Makes the project the first time (page, icon, the three jars, then publishes it all together),
# and afterwards sends the jars as new versions. Needs FETCH_KEY (the FETCH_TOKEN secret): a Fetch API key with
# "Write drafts" and "Publish".
set -euo pipefail
: "${FETCH_KEY:?Add a FETCH_KEY secret: a Fetch API key from Settings, Keys, with Write drafts and Publish}"
SITE=https://fetch.rexsystems.me
API=$SITE/api/v1
DIR=.github/fetch
SLUG=$(jq -r .slug $DIR/project.json)
UA="rextokenx-release (github.com/rexsystems/RexTokenX)"
AUTH=(-H "Authorization: Bearer $FETCH_KEY" -H "User-Agent: $UA")
GAMES="1.20,1.20.1,1.20.2,1.20.3,1.20.4,1.20.5,1.20.6,1.21,1.21.1,1.21.2,1.21.3,1.21.4,1.21.5,1.21.6,1.21.7,1.21.8,1.21.9,1.21.10,1.21.11,26.1,26.1.1,26.1.2,26.2,26.3,26.4,26.4.1"
BASE=$(grep -m1 -oP '(?<=<version>)[^<]+' pom.xml)
CHANGELOG=${CHANGELOG:-"RexTokenX $BASE for Paper, Spigot and Purpur (standalone or network), Velocity and BungeeCord."}

call() { # method path [curl args...] -> prints body, fails on non-2xx
  local m=$1 p=$2; shift 2; local out; out=$(mktemp)
  local code; code=$(curl -sS -o "$out" -w '%{http_code}' -X "$m" "${AUTH[@]}" "$@" "$API$p")
  if [[ $code != 2* ]]; then echo "::error::$m $p: Fetch said $code: $(jq -r '.error // .' "$out" 2>/dev/null || cat "$out")" >&2; return 1; fi
  cat "$out"
}

echo "Account: $(call GET /me | jq -r .username)"

existing=$(curl -s -o /dev/null -w '%{http_code}' "${AUTH[@]}" "$API/project/$SLUG")
new=false
if [ "$existing" = "404" ]; then
  echo "Making the project $SLUG"
  jq --rawfile body $DIR/description.md '. + {description: $body}' $DIR/project.json > /tmp/project.json
  call POST /project -H 'Content-Type: application/json' --data-binary @/tmp/project.json | jq '{id, slug, status, edit}'
  call PUT "/project/$SLUG/icon" -H 'Content-Type: image/png' --data-binary @.github/icon.png >/dev/null
  echo "Icon set"
  new=true
fi
status=$(call GET "/project/$SLUG" | jq -r .status)
publish=0; [ "$status" = "published" ] && publish=1

release() { # file number loaders
  local q; q="number=$(jq -rn --arg v "$2" '$v|@uri')&loaders=$3&versions=$GAMES&channel=release&changelog=$(jq -rn --arg v "$CHANGELOG" '$v|@uri')&name=$(basename "$1")"
  [ $publish = 1 ] && q+="&publish=1"
  echo "Sending $1 as $2 ($3)"
  call PUT "/project/$SLUG/release?$q" -T "$1" | jq -c '{status, check, findings: [.findings[]?.text]}'
}
jar() { ls $1/target/*.jar | grep -v -e original- -e sources -e javadoc | head -1; }

have=$(call GET "/project/$SLUG/versions" | jq -r '.[].number' || true)
for spec in "rextokenx-spigot:paper:paper,spigot,purpur" "rextokenx-velocity:velocity:velocity" "rextokenx-bungee:bungeecord:bungeecord,waterfall"; do
  IFS=: read -r mod tag loaders <<<"$spec"
  number="$BASE-$tag"
  if grep -qx "$number" <<<"$have"; then echo "$number is already on Fetch"; continue; fi
  release "$(jar $mod)" "$number" "$loaders"
done

if [ "$status" != "published" ]; then
  echo "Publishing the project"
  call POST "/project/$SLUG/publish" | jq -c .
fi
call GET "/project/$SLUG" | jq -c '{slug, status, url}'
