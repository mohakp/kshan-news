#!/usr/bin/env bash
# Checks every feed listed in Feeds.kt and Cities.kt and reports which ones load and how many stories each has.
# Prints GitHub Actions annotations. It warns about broken feeds but doesn't fail the run,
# because some publishers turn away GitHub's servers while still serving phones.
set -u
FEEDS_FILES="app/src/main/java/app/kshan/news/data/Feeds.kt app/src/main/java/app/kshan/news/data/Cities.kt"
UA="KshanNews/0.1 (Android; RSS reader)"
broken=0
ok_list=""
bad_list=""
summary="| Feed | HTTP | Stories |\n|---|---|---|\n"
urls="$(grep -hoE 'Feed\("[^"]+", "[^"]+"\)' $FEEDS_FILES | sed -E 's/.*, "([^"]+)"\)/\1/') ${EXTRA_URLS:-}"
for url in $urls; do
  body=$(mktemp)
  meta=$(curl -sL -m 25 -A "$UA" -H "Accept: application/rss+xml, application/atom+xml, application/xml, text/xml, */*" -o "$body" -w '%{http_code} %{content_type}' "$url" || echo "000 none")
  code=${meta%% *}
  ctype=${meta#* }
  count=$(grep -hoE '<(item|entry)[ >]' "$body" | wc -l | tr -d ' ')
  if [ "$count" = "0" ]; then
    # Say what came back instead, and any feed the page itself points to.
    alt=$(grep -oiE '<link[^>]+type="application/(rss|atom)\+xml"[^>]*>' "$body" | grep -oiE 'href="[^"]+"' | head -3 | tr '\n' ' ')
    echo "       $url returned $ctype, $(wc -c < "$body") bytes; feed links on page: ${alt:-none}"
    code="$code $ctype ${alt}"
  fi
  summary+="| $url | $code | $count |\n"
  if [ "$code" = "200" ] && [ "$count" -gt 0 ]; then
    title=$(sed -e 's/<!\[CDATA\[//g' -e 's/\]\]>//g' "$body" | grep -hoE '<title>[^<]{1,80}' | head -1 | sed 's/<title>//')
    echo "OK     $code $count $url ($title)"
    ok_list+="$url ($count); "
  else
    echo "BROKEN $code $count $url"
    bad_list+="$url (HTTP $code); "
    broken=$((broken + 1))
  fi
  rm -f "$body"
done
# One annotation each, since GitHub shows at most 10 per type per step.
[ -n "$ok_list" ] && echo "::notice title=Feeds OK::$ok_list"
[ -n "$bad_list" ] && echo "::warning title=Feeds broken::$bad_list"
[ -n "${GITHUB_STEP_SUMMARY:-}" ] && printf "$summary" >> "$GITHUB_STEP_SUMMARY"
echo "$broken broken feed(s)"
exit 0
