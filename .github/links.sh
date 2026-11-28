#!/usr/bin/env bash
# Checks the links of the Markdown files (docs/plan.md, step 12). Needs lychee
# (.devcontainer/install-lychee.sh).
#   links.sh offline [file...]  relative links and #anchors, no network (a step of `build`)
#   links.sh online [file...]   also every URL, and the live app (the nightly workflow)
# Without files: every Markdown file of the repository. Online, the live app (LIVE_URL, the page
# and the JGiven report) is checked too, logged in with LIVE_LOGIN_NAME and LIVE_LOGIN_PASSWORD
# (basic auth, which lychee sends only to the host of LIVE_URL; empty LIVE_URL skips it). Of the
# report only its address is checked, its pages are an Angular template. The
# findings are written to $REPORT (default build/links-report.md). Exit status 0: all links work.
set -euo pipefail
cd "$(dirname "$0")/.."

mode="${1:?usage: links.sh offline|online [file...]}"
shift || true
files=("$@")
[ ${#files[@]} -gt 0 ] || mapfile -t files < <(git ls-files '*.md')
report="${REPORT:-build/links-report.md}"
mkdir -p "$(dirname "$report")"
live="${LIVE_URL-https://notes.fourteen-it.de}"

args=(--config .lychee.toml --format markdown --output "$report")
inputs=("${files[@]}")
case "$mode" in
  offline) args+=(--offline) ;;
  online)
    if [ -n "$live" ]; then
      # The report is an Angular template full of `{{...}}` and `#/` links, so only its address is
      # checked, as a link, not its content.
      auth="$(mktemp)"
      pages="$(mktemp --suffix .md)"
      trap 'rm -f "$auth" "$pages"' EXIT
      echo "[report]($live/jgiven/index.html)" > "$pages"
      inputs+=("$live/" "$pages")
      printf 'basic_auth = ["%s %s:%s"]\n' "$live" "${LIVE_LOGIN_NAME:?}" "${LIVE_LOGIN_PASSWORD:?}" > "$auth"
      args+=(--config "$auth")
    fi
    ;;
  *) echo "unknown mode $mode" >&2; exit 1 ;;
esac

lychee "${args[@]}" "${inputs[@]}"
