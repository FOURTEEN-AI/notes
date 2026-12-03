#!/usr/bin/env bash
# Builds the image from build/libs/notes.jar and scans it like CI does (docs/plan.md, step 8):
# HIGH and CRITICAL vulnerabilities of OS packages with a fix, and misconfigurations of the
# Dockerfile. Needs Docker and Trivy (.devcontainer/install-trivy.sh).
# SCAN_IMAGE=<image> scans that image instead of a build, IGNOREFILE=<file> replaces
# .trivyignore (both for image-scan.test.sh).
set -euo pipefail
cd "$(dirname "$0")/.."
ignorefile=${IGNOREFILE:-.trivyignore}
image=${SCAN_IMAGE:-}
if [ -z "$image" ]; then
  image=notes:scan
  docker build -t "$image" .
fi
trivy image --scanners vuln --pkg-types os --no-progress --severity HIGH,CRITICAL --ignore-unfixed \
  --ignorefile "$ignorefile" --exit-code 1 "$image"
trivy config --severity HIGH,CRITICAL --ignorefile "$ignorefile" --exit-code 1 Dockerfile
