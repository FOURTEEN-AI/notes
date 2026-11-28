#!/usr/bin/env bash
# Renders every ```mermaid block of the tracked Markdown files with mermaid-cli (frontend/node_modules)
# and fails with file:line and the parser's message for a block that does not render.
# Used by `./gradlew diagramCheck` (a step of `build`), .githooks/pre-commit and the coding agent.
# Needs a Chrome or Chromium: PUPPETEER_EXECUTABLE_PATH, or one on PATH, or Playwright's. Without
# one it is skipped with a warning; in CI (CI=true) a missing browser fails.
# Usage: .github/diagrams.sh [file.md ...]   (default: all tracked *.md)
set -uo pipefail
cd "$(git rev-parse --show-toplevel)"

mmdc=frontend/node_modules/.bin/mmdc
if [ ! -x "$mmdc" ]; then
  echo "diagrams: mermaid-cli is not installed (pnpm install in frontend/)." >&2
  [ "${CI:-}" = true ] && exit 1
  exit 0
fi

browser="${PUPPETEER_EXECUTABLE_PATH:-}"
if [ -z "$browser" ]; then
  for c in google-chrome chromium chromium-browser chrome; do
    if command -v "$c" > /dev/null; then browser="$(command -v "$c")"; break; fi
  done
fi
if [ -z "$browser" ]; then
  browser="$(find "$HOME/.cache/ms-playwright" -type f \( -name chrome -o -name headless_shell \) -perm -u+x 2> /dev/null | sort | tail -1)"
fi
if [ -z "$browser" ]; then
  echo "diagrams: no Chrome or Chromium found (set PUPPETEER_EXECUTABLE_PATH)." >&2
  [ "${CI:-}" = true ] && exit 1
  echo "diagrams: skipped; CI checks anyway." >&2
  exit 0
fi

if [ "$#" -gt 0 ]; then files=("$@"); else mapfile -t files < <(git ls-files '*.md'); fi

tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
# The sandbox of Chrome does not work in containers and on CI runners.
printf '{"executablePath":"%s","args":["--no-sandbox"]}\n' "$browser" > "$tmp/puppeteer.json"

failed=0
count=0
for f in "${files[@]}"; do
  [ -f "$f" ] || continue
  # One file per block: blocks/<start line>.mmd
  mkdir -p "$tmp/blocks"
  rm -f "$tmp/blocks"/*
  awk -v dir="$tmp/blocks" '
    /^[ ]{0,3}(```|~~~)[ ]*mermaid[ ]*$/ { inside = 1; out = dir "/" NR ".mmd"; next }
    inside && /^[ ]{0,3}(```|~~~)[ ]*$/ { inside = 0; close(out); next }
    inside { print > out }
  ' "$f"
  for b in "$tmp/blocks"/*.mmd; do
    [ -e "$b" ] || continue
    line="$(basename "$b" .mmd)"
    count=$((count + 1))
    if ! out="$("$mmdc" --quiet --puppeteerConfigFile "$tmp/puppeteer.json" -i "$b" -o "$tmp/out.svg" 2>&1)"; then
      echo "$f:$line: mermaid diagram does not render" >&2
      # Only the parser's message, not the stack trace.
      echo "$out" | sed -n '/^\s*\(Parser\.\|at \)/q;/./p' | sed 's/^/    /' >&2
      failed=1
    fi
  done
done

[ "$failed" -eq 0 ] && echo "diagrams: $count diagram(s) render."
exit "$failed"
