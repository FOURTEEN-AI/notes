# shellcheck shell=bash
# Shared by the scripts in infra/ (docs/plan.md, step 10). Source it after `set -euo pipefail`.

# The Fly API sometimes answers 401 "failed to get organization" to a valid token (seen in the
# integration test and in a nightly run). Every script here is "ensure X", so a call that failed
# with exactly that is repeated, three times at most; any other failure stops at once.
flyctl() {
  local err attempt=1 status
  err=$(mktemp)
  while :; do
    if command flyctl "$@" 2> "$err"; then status=0; else status=$?; fi
    cat "$err" >&2
    if [ "$status" -eq 0 ] || [ "$attempt" -ge 3 ] || ! grep -q 'status 401' "$err"; then break; fi
    attempt=$((attempt + 1)); sleep "${FLYCTL_RETRY_DELAY:-10}"
  done
  rm -f "$err"
  return "$status"
}

# app_exists <app>: succeeds if the app is in the org. Stops the script when flyctl itself fails: a
# pipe into jq inside an `if` would take a failing flyctl for "does not exist" and go on.
app_exists() {
  local json
  json=$(flyctl apps list --org "$FLY_ORG" --json) || { echo "flyctl apps list failed" >&2; exit 1; }
  jq -e --arg a "$1" 'any(.[]; (.Name // .name) == $a)' <<< "$json" > /dev/null
}
