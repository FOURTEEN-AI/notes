#!/usr/bin/env bash
# Removes a preview app and its database (docs/plan.md, step 10). Only "does not exist" is fine;
# any other failure fails the run.
# Needs: FLY_API_TOKEN (org token), FLY_ORG, APP, DB. Parameter: BASE, the app that the preview is
# named after (default production), DB_APP, its database cluster (default $BASE-db).
set -euo pipefail
source "$(dirname "$0")/lib.sh"
: "${FLY_ORG:?}" "${APP:?}" "${DB:?}"
BASE=${BASE:-notes-fourteen-it}
DB_APP=${DB_APP:-$BASE-db}
[[ "$APP" =~ ^$BASE-(issue|pr)-[0-9]+$ ]] || { echo "refusing to remove $APP" >&2; exit 1; }
[[ "$DB" =~ ^(issue|pr)_[0-9]+$ ]] || { echo "refusing to drop $DB" >&2; exit 1; }

if app_exists "$APP"; then
  flyctl apps destroy "$APP" --yes
fi
flyctl ssh console --app "$DB_APP" --command \
  "sh -c 'psql postgres://postgres:\$OPERATOR_PASSWORD@localhost:5432/postgres -c \"drop database if exists $DB with (force)\" -c \"drop role if exists $DB\"'"
