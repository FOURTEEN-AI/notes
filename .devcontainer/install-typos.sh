#!/usr/bin/env bash
# Installs typos (English spell checker for source code) into the directory given as argument
# (default ~/.local/bin). The one version is used by `./gradlew build` (`typosCheck`), the
# pre-commit hook and the `build` job in CI. The checksums are pinned here, not read from the
# release, so a replaced release asset fails the install.
set -euo pipefail

version=1.52.2
dir="${1:-$HOME/.local/bin}"

case "$(uname -m)" in
  x86_64) arch=x86_64 sha=3b13d1291281d39d01822e54035636487a7a0f228e70097899b1e33aeb0e7e93 ;;
  aarch64 | arm64) arch=aarch64 sha=f2f54b567f5f4688f000f1bf85c585ee22cce3b55befc9418bcdd4c5adc16595 ;;
  *) echo "unsupported architecture $(uname -m)" >&2; exit 1 ;;
esac

tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
curl -fsSL -o "$tmp/typos.tar.gz" \
  "https://github.com/crate-ci/typos/releases/download/v$version/typos-v$version-$arch-unknown-linux-musl.tar.gz"
echo "$sha  $tmp/typos.tar.gz" | sha256sum -c -
mkdir -p "$dir"
tar -xz -C "$dir" -f "$tmp/typos.tar.gz" ./typos
