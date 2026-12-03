#!/usr/bin/env bash
# Test of the ignore file of .github/image-scan.sh (docs/plan.md, step 8): an entry lets a
# finding pass until its expiry date, and only that finding. The image is an old Alpine with one
# fixable HIGH finding. Needs Docker and Trivy; pulls the image.
set -uo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
T=$(mktemp -d)
trap 'rm -rf "$T"' EXIT
export SCAN_IMAGE=alpine:3.10
cve=CVE-2021-36159

failed=0
check() { # name, ok|fail
  if [ "$2" = ok ]; then echo "ok   $1"; else echo "FAIL $1"; failed=1; fi
}
scan() { IGNOREFILE="$1" "$root/.github/image-scan.sh" > "$T/out" 2>&1; }

printf '' > "$T/empty"
name="without an entry the finding fails the scan"
scan "$T/empty"; [ $? -ne 0 ] && grep -q "$cve" "$T/out" && check "$name" ok || check "$name" fail

echo "$cve exp:$(date -u -d '+30 days' +%F)" > "$T/future"
name="an entry with a future expiry lets it pass"
scan "$T/future"; [ $? -eq 0 ] && check "$name" ok || check "$name" fail

echo "$cve exp:$(date -u -d '-1 day' +%F)" > "$T/past"
name="an entry with a past expiry fails again"
scan "$T/past"; [ $? -ne 0 ] && grep -q "$cve" "$T/out" && check "$name" ok || check "$name" fail

echo "CVE-2000-0001 exp:$(date -u -d '+30 days' +%F)" > "$T/other"
name="an entry for another finding does not hide it"
scan "$T/other"; [ $? -ne 0 ] && check "$name" ok || check "$name" fail

exit $failed
