#!/usr/bin/env bash
# Does the site work for a visitor? Used on every push, before a release, and on the live site on a schedule.
#   1. /api/health is UP
#   2. the page and its script load, with the security headers
#   3. the made-up sample is scored
#   4. the made-up sample PDF is read when it is uploaded
#   5. an upload that is not a statement is refused politely
# Anything failing is tried again, so a deploy's restart doesn't count as an outage.
#
# Usage: ./smoke.sh [site]        Retry settings: SMOKE_ATTEMPTS, SMOKE_WAIT (seconds)
set -uo pipefail

site="${1:-https://statementiq.ikechi.dev}"
attempts="${SMOKE_ATTEMPTS:-7}"
wait="${SMOKE_WAIT:-30}"

get() { curl -fsS --max-time 15 "$@"; }

health() { get "$site/api/health" | grep -q '"status":"UP"'; }

page() {
  local answer script
  answer=$(get -i "$site/") || return 1
  grep -qi '^content-security-policy:' <<< "$answer" || return 1
  script=$(grep -oE '/assets/[^"]+\.js' <<< "$answer" | head -1)
  [[ -n "$script" ]] && get -o /dev/null "$site$script"
}

sample() {
  local statements
  statements=$(get "$site/api/sample") || return 1
  get "$site/api/assessment" -H 'Content-Type: application/json' -d "{\"statements\":$statements}" \
    | grep -q '"score":75,'
}

pdf() {
  get "$site/api/sample.pdf" | get "$site/api/statements" -F 'files=@-;filename=sample.pdf' \
    | grep -q '"account":"CHEQUING"'
}

upload() {
  # Large enough that Nginx would have to buffer it
  head -c 2000000 /dev/zero | get "$site/api/statements" -F 'files=@-;filename=not-a-statement.pdf' \
    | grep -q 'not a PDF we can open'
}

status=0
for check in health page sample pdf upload; do
  for ((i = 1; ; i++)); do
    if "$check"; then
      echo "ok    $check"
      break
    fi
    if ((i >= attempts)); then
      echo "FAIL  $check, after $attempts attempts on $site"
      [[ -n "${GITHUB_ACTIONS:-}" ]] && echo "::error::$site: the $check check failed"
      status=1
      break
    fi
    sleep "$wait"
  done
done
exit "$status"
