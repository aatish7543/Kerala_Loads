#!/usr/bin/env bash
# Run while the app is up:  bash smoke-test.sh
set -euo pipefail
BASE=${BASE:-http://localhost:8080}
USER_NAME="demo$(date +%s)"
BODY="{\"username\":\"$USER_NAME\",\"password\":\"Secret123!\"}"

status() { curl -s -o /dev/null -w '%{http_code}' "$@"; }
check()  { [ "$2" = "$3" ] && echo "PASS $1" || { echo "FAIL $1: expected $2, got $3"; exit 1; }; }
post()   { status -X POST "$BASE$1" -H 'Content-Type: application/json' -d "$2"; }

check "swagger docs"       200 "$(status "$BASE/v3/api-docs")"
check "register"           201 "$(post /api/auth/register "$BODY")"
check "duplicate register" 409 "$(post /api/auth/register "$BODY")"
check "wrong password"     401 "$(post /api/auth/login "{\"username\":\"$USER_NAME\",\"password\":\"nope\"}")"
check "invalid input"      400 "$(post /api/auth/register '{"username":"a","password":"1"}')"

TOKEN=$(curl -s -X POST "$BASE/api/auth/login" -H 'Content-Type: application/json' -d "$BODY" \
        | sed -n 's/.*"accessToken":"\([^"]*\)".*/\1/p')
[ -n "$TOKEN" ] && echo "PASS login returns token" || { echo "FAIL no token"; exit 1; }

check "me without token" 401 "$(status "$BASE/api/me")"
check "me with token"    200 "$(status "$BASE/api/me" -H "Authorization: Bearer $TOKEN")"
