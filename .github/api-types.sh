#!/usr/bin/env bash
# The TypeScript types of the API are generated from the description that OpenApiSpecTest writes
# (build/openapi/openapi.json) and committed as frontend/src/api.d.ts.
#   .github/api-types.sh write   regenerates the file (after a change of the API)
#   .github/api-types.sh check   fails when the committed file differs from the generated one
# `check` is a step of `./gradlew build` (apiTypesCheck), after the tests that write the description.
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"

mode="${1:-check}"
spec=build/openapi/openapi.json
target=frontend/src/api.d.ts
bin=frontend/node_modules/.bin

if [ ! -f "$spec" ]; then
  echo "api-types: $spec is missing; run ./gradlew test first." >&2
  exit 1
fi

generate() {
  "$bin/openapi-typescript" "$spec" -o "$1" > /dev/null
  "$bin/prettier" --config frontend/.prettierrc.json --write "$1" > /dev/null
}

case "$mode" in
  write)
    generate "$target"
    echo "api-types: wrote $target"
    ;;
  check)
    tmp="$(mktemp -d)"
    trap 'rm -rf "$tmp"' EXIT
    generate "$tmp/api.d.ts"
    if ! diff -u "$target" "$tmp/api.d.ts"; then
      echo "api-types: $target is out of date. Run ./gradlew test -x frontendBuild --tests '*OpenApiSpecTest'" >&2
      echo "(-x: the frontend build fails on the old file), then .github/api-types.sh write, and commit it." >&2
      exit 1
    fi
    ;;
  *)
    echo "usage: $0 write|check" >&2
    exit 2
    ;;
esac
