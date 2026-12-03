#!/usr/bin/env bash
# Checks every feed listed in Feeds.kt and reports which ones load and how many stories each has.
# Prints a GitHub Actions annotation per feed, and fails if any feed is broken.
set -u
FEEDS_FILE="app/src/main/java/app/kshan/news/data/Feeds.kt"
UA="KshanNews/0.1 (Android; RSS reader)"
broken=0
ok_list=""
bad_list=""
summary="| Feed | HTTP | Stories |\n|---|---|---|\n"
for url in $(grep -oE 'Feed\("[^"]+", "[^"]+"\)' "$FEEDS_FILE" | sed -E 's/.*, "([^"]+)"\)/\1/'); do
  body=$(mktemp)
  code=$(curl -sL -m 25 -A "$UA" -H "Accept: application/rss+xml, application/atom+xml, application/xml, text/xml, */*" -o "$body" -w '%{http_code}' "$url" || echo 000)
  count=$(grep -oE '<(item|entry)[ >]' "$body" | wc -l | tr -d ' ')
  rm -f "$body"
  summary+="| $url | $code | $count |\n"
  if [ "$code" = "200" ] && [ "$count" -gt 0 ]; then
    echo "OK     $code $count $url"
    ok_list+="$url ($count); "
  else
    echo "BROKEN $code $count $url"
    bad_list+="$url (HTTP $code); "
    broken=$((broken + 1))
  fi
done
# One annotation each, since GitHub shows at most 10 per type per step.
[ -n "$ok_list" ] && echo "::notice title=Feeds OK::$ok_list"
[ -n "$bad_list" ] && echo "::warning title=Feeds broken::$bad_list"
[ -n "${GITHUB_STEP_SUMMARY:-}" ] && printf "$summary" >> "$GITHUB_STEP_SUMMARY"
echo "$broken broken feed(s)"
exit $(( broken > 0 ? 1 : 0 ))
