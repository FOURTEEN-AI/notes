#!/usr/bin/env bash
# Test of .github/links.sh (docs/plan.md, step 11): a fixture with working and dead links against
# local servers. The script must report exactly the dead ones, and send the login only to the
# live app. Needs lychee and node; no network, no secrets.
set -uo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
T=$(mktemp -d)
trap 'kill $(jobs -p) 2>/dev/null; rm -rf "$T"' EXIT

# live: needs the login (user:secret), serves a page with a good and a dead link, one to the
# external site and the report. external: free, records whether a login arrived.
cat > "$T/servers.mjs" <<'JS'
import http from "node:http";
import fs from "node:fs";
const [dir, livePort, extPort] = process.argv.slice(2);
const login = "Basic " + Buffer.from("user:secret").toString("base64");
http.createServer((req, res) => {
  if (req.headers.authorization !== login) { res.writeHead(401).end(); return; }
  const pages = {
    "/": `<a href="/jgiven/index.html">report</a> <a href="/missing">dead</a> <a href="http://127.0.0.1:${extPort}/ok">ext</a>`,
    "/jgiven/index.html": "<p>report</p>",
  };
  if (pages[req.url]) res.writeHead(200, { "content-type": "text/html" }).end(pages[req.url]);
  else res.writeHead(404).end();
}).listen(Number(livePort), "127.0.0.1");
http.createServer((req, res) => {
  if (req.headers.authorization) fs.writeFileSync(`${dir}/leaked`, "yes");
  res.writeHead(req.url === "/ok" ? 200 : 404, { "content-type": "text/html" }).end("<p>ok</p>");
}).listen(Number(extPort), "127.0.0.1");
JS
live=18431 ext=18432
node "$T/servers.mjs" "$T" $live $ext &
for _ in $(seq 50); do curl -s -o /dev/null "http://127.0.0.1:$ext/ok" && break; sleep 0.1; done

mkdir -p "$T/docs"
printf '# Title\n\n## Section\n' > "$T/docs/other.md"
cat > "$T/docs/a.md" <<MD
# A

[good file](other.md) [good anchor](other.md#section) [good own anchor](#a)
[dead file](nowhere.md) [dead anchor](other.md#missing)
[good url](http://127.0.0.1:$ext/ok) [dead url](http://127.0.0.1:$ext/gone)
MD

failed=0
check() { # name, ok|fail
  if [ "$2" = ok ]; then echo "ok   $1"; else echo "FAIL $1"; failed=1; fi
}
has() { grep -qF -- "$1" "$REPORT"; }
export REPORT="$T/report.md"

name="offline reports exactly the dead file and the dead anchor"
LIVE_URL= "$root/.github/links.sh" offline "$T/docs/a.md" "$T/docs/other.md" > /dev/null; status=$?
[ $status -ne 0 ] && has nowhere.md && has '#missing' && ! has '/gone' && ! has 'other.md#section' && check "$name" ok || check "$name" fail

name="online adds the dead URL and not the good one"
LIVE_URL= "$root/.github/links.sh" online "$T/docs/a.md" "$T/docs/other.md" > /dev/null; status=$?
[ $status -ne 0 ] && has nowhere.md && has '#missing' && has '/gone' && ! has '/ok' && check "$name" ok || check "$name" fail

name="live app: logged in, only its dead link is reported"
rm -f "$T/leaked"
LIVE_URL="http://127.0.0.1:$live" LIVE_LOGIN_NAME=user LIVE_LOGIN_PASSWORD=secret \
  "$root/.github/links.sh" online "$T/docs/other.md" > /dev/null; status=$?
[ $status -ne 0 ] && has '/missing' && ! has 'jgiven' && ! has '/ok' && ! has 401 && check "$name" ok || check "$name" fail

name="the login is not sent to another host"
[ ! -e "$T/leaked" ] && check "$name" ok || check "$name" fail

name="a clean file passes"
LIVE_URL= "$root/.github/links.sh" offline "$T/docs/other.md" > /dev/null; status=$?
[ $status -eq 0 ] && check "$name" ok || check "$name" fail

exit $failed
