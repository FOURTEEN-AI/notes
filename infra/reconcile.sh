#!/usr/bin/env bash
# Builds production from nothing and repairs what drifted (docs/plan.md, step 10). Every step is
# "ensure X" and safe to run again. Appends one line per change to REPORT.
# Needs: FLY_API_TOKEN (org token), FLY_ORG, LOGIN_NAME, LOGIN_PASSWORD, APP_GITHUB_TOKEN,
# IONOS_API_KEY. Parameters, so that a copy can be built next to production: APP, DOMAIN
# (empty = no DNS and certificate), REPORT.
set -euo pipefail
cd "$(dirname "$0")/.."
source infra/lib.sh
: "${FLY_ORG:?}" "${LOGIN_NAME:?}" "${LOGIN_PASSWORD:?}" "${APP_GITHUB_TOKEN:?}"
APP=${APP:-notes-fourteen-it}
DB_APP=$APP-db
DOMAIN=${DOMAIN-notes.fourteen-it.de}
REGION=${REGION:-fra}
REPORT=${REPORT:-/dev/null}
changed() { echo "$*"; echo "- $*" >> "$REPORT"; }

# 1. The app.
if ! app_exists "$APP"; then
  flyctl apps create "$APP" --org "$FLY_ORG"
  changed "created app $APP"
fi

# 2. The Postgres cluster: one small machine, 1 GB volume, 512 MB RAM, snapshots for 30 days.
# The output holds credentials, so it is dropped; the app gets its own user in step 3.
if ! app_exists "$DB_APP"; then
  flyctl postgres create --name "$DB_APP" --org "$FLY_ORG" --region "$REGION" \
    --initial-cluster-size 1 --vm-size shared-cpu-1x --volume-size 1 > /dev/null
  changed "created Postgres $DB_APP"
fi
machine=$(flyctl machines list --app "$DB_APP" --json | jq -r 'first | .id')
if [ "$(flyctl machines list --app "$DB_APP" --json | jq -r 'first | .config.guest.memory_mb')" != 512 ]; then
  flyctl machine update "$machine" --app "$DB_APP" --vm-memory 512 --yes
  changed "set the memory of $DB_APP to 512 MB"
fi
volumes=$(flyctl volumes list --app "$DB_APP" --json)
volume=$(jq -r 'first | .id' <<< "$volumes")
if [ "$(jq -r 'first | .snapshot_retention // empty' <<< "$volumes")" != 30 ]; then
  flyctl volumes update "$volume" --app "$DB_APP" --scheduled-snapshots --snapshot-retention 30 > /dev/null
  changed "set the snapshot retention of $DB_APP to 30 days"
fi

# 3. The connection and the secrets. GitHub is the one place a secret is changed; staged secrets
# take effect with the next deploy.
secrets=$(flyctl secrets list --app "$APP" --json)
if ! jq -e 'any(.[]; (.Name // .name) == "DATABASE_URL")' <<< "$secrets" > /dev/null; then
  flyctl postgres attach "$DB_APP" --app "$APP" > /dev/null  # the output holds DATABASE_URL
  changed "attached $APP to $DB_APP"
fi
# A value cannot be read back, so only a missing secret is reported; a rotation is not drift.
for name in SPRING_SECURITY_USER_NAME SPRING_SECURITY_USER_PASSWORD GITHUB_TOKEN; do
  if ! jq -e --arg n "$name" 'any(.[]; (.Name // .name) == $n)' <<< "$secrets" > /dev/null; then
    changed "$name was not set on $APP"
  fi
done
flyctl secrets set --app "$APP" --stage \
  SPRING_SECURITY_USER_NAME="$LOGIN_NAME" SPRING_SECURITY_USER_PASSWORD="$LOGIN_PASSWORD" \
  GITHUB_TOKEN="$APP_GITHUB_TOKEN" > /dev/null

# 4. The DNS record and the certificate.
if [ -n "$DOMAIN" ]; then
  out=$(DOMAIN="$DOMAIN" TARGET="$APP.fly.dev" infra/dns.sh)
  [ -z "$out" ] || changed "$out"
  certs=$(flyctl certs list --app "$APP" --json)
  if ! jq -e --arg d "$DOMAIN" 'any(.[]; (.hostname // .Hostname) == $d)' <<< "$certs" > /dev/null; then
    flyctl certs add "$DOMAIN" --app "$APP"
    flyctl certs check "$DOMAIN" --app "$APP" > /dev/null  # asks Fly to look at the DNS record now
    changed "added the certificate for $DOMAIN"
  fi
fi

# 5. Exactly one app machine. A deploy with --ha=false creates one (tested), so an extra one is
# drift, e.g. made by hand. The oldest stays.
# Runs in the concurrency group of the deploy, so no rolling deploy is under way.
ids=$(flyctl machines list --app "$APP" --json | jq -r 'sort_by(.created_at) | .[1:][] | .id')
for id in $ids; do
  flyctl machines destroy "$id" --app "$APP" --force
  changed "destroyed the extra machine $id of $APP"
done
