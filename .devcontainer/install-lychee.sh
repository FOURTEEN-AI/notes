#!/usr/bin/env bash
# Installs lychee into the directory given as argument (default ~/.local/bin). The one version is
# used by `build`, the nightly link check in CI and can be run locally in the devcontainer. The
# checksums are pinned here, not read from the release, so a replaced release asset fails the
# install.
set -euo pipefail

version=0.24.2
dir="${1:-$HOME/.local/bin}"

case "$(uname -m)" in
  x86_64) arch=x86_64 sha=1f4e0ef7f6554a6ed33dd7ac144fb2e1bbed98598e7af973042fc5cd43951c9a ;;
  aarch64 | arm64) arch=aarch64 sha=91a7bd65685da41b90ccb9bc867a3d649a7818042dae04ff405e55a25bddee4c ;;
  *) echo "unsupported architecture $(uname -m)" >&2; exit 1 ;;
esac

tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
curl -fsSL -o "$tmp/lychee.tar.gz" \
  "https://github.com/lycheeverse/lychee/releases/download/lychee-v$version/lychee-$arch-unknown-linux-gnu.tar.gz"
echo "$sha  $tmp/lychee.tar.gz" | sha256sum -c -
mkdir -p "$dir"
tar -xz -C "$dir" --strip-components=1 -f "$tmp/lychee.tar.gz" "lychee-$arch-unknown-linux-gnu/lychee"
