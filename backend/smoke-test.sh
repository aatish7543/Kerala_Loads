#!/usr/bin/env bash
# Run while the app is up (needs curl and jq):  bash smoke-test.sh
# Uses new accounts and new loads each run. Set DISPATCHER_PASSWORD to also check the dispatcher.
set -euo pipefail
B=${BASE:-http://localhost:8080}/api
N=$(date +%s)

check()  { [ "$2" = "$3" ] && echo "PASS $1" || { echo "FAIL $1: expected $2, got $3"; exit 1; }; }
call()   { curl -s -o /dev/null -w '%{http_code}' -X "$1" "$B$2" -H 'Content-Type: application/json' \
             ${3:+-H "Authorization: Bearer $3"} ${4:+-d "$4"}; }
get()    { curl -sf "$B$1" -H "Authorization: Bearer $2"; }
reg()    { echo "{\"username\":\"$1\",\"password\":\"Secret123!\",\"name\":\"$1\",\"phone\":\"$2\",\"homeTown\":\"TVM\",\"role\":\"$3\"$4}"; }
login()  { curl -sf "$B/auth/login" -H 'Content-Type: application/json' \
             -d "{\"username\":\"$1\",\"password\":\"${2:-Secret123!}\"}" | jq -r .accessToken; }

check "register customer"  201 "$(call POST /auth/register '' "$(reg c$N 1$N CUSTOMER '')")"
check "register driver"    201 "$(call POST /auth/register '' "$(reg d$N 2$N DRIVER ',"bodyType":"dry","capacityTonnes":10')")"
check "duplicate register" 409 "$(call POST /auth/register '' "$(reg c$N 3$N CUSTOMER '')")"
check "wrong password"     401 "$(call POST /auth/login '' "{\"username\":\"c$N\",\"password\":\"nope\"}")"
C=$(login c$N); D=$(login d$N)
check "me without token"   401 "$(call GET /me)"
check "me with token"      200 "$(call GET /me "$C")"
check "wrong role"         403 "$(call GET /driver/trips "$C")"
check "post going load"    201 "$(call POST /customer/loads "$C" '{"from":"TVM","to":"EKM","cargoTypeId":3,"tonnes":5,"price":9000}')"
check "post return load"   201 "$(call POST /customer/loads "$C" '{"from":"EKM","to":"TVM","cargoTypeId":1,"tonnes":6,"price":9000}')"
BODY=$(get '/driver/suggestion?destination=EKM' "$D" |
  jq -c '{destination:"EKM",outLoadIds:[.trip.out.loads[].id],backLoadIds:[.trip.back.loads[].id]}')
check "accept trip"        201 "$(call POST /driver/trips "$D" "$BODY")"
T=$(get /driver/trips "$D" | jq '.[0].id')
# A small extra return load can be added to the trip already under way
check "post extra load"    201 "$(call POST /customer/loads "$C" '{"from":"EKM","to":"TVM","cargoTypeId":1,"tonnes":2,"price":5000}')"
H=$(get /driver/homeward "$D")
check "more loads found"   true "$(echo "$H" | jq .found)"
check "add return load"    201 "$(call POST /driver/homeward "$D" "$(echo "$H" | jq -c '{tripId,loadIds:[.leg.loads[].id]}')")"
check "deliver going leg"  200 "$(call POST /driver/trips/$T/deliver "$D" '{"leg":"OUT"}')"
check "deliver return leg" 200 "$(call POST /driver/trips/$T/deliver "$D" '{"leg":"BACK"}')"
# Away from home with no trip: a return-only trip, even at a loss
check "post away load"     201 "$(call POST /customer/loads "$C" '{"from":"EKM","to":"TVM","cargoTypeId":1,"tonnes":2,"price":3000}')"
H=$(get '/driver/homeward?from=EKM' "$D")
check "way home found"     true "$(echo "$H" | jq .found)"
check "take way home"      201 "$(call POST /driver/homeward "$D" "$(echo "$H" | jq -c '{from,loadIds:[.leg.loads[].id]}')")"
if [ -n "${DISPATCHER_PASSWORD:-}" ]; then
  A=$(login dispatch "$DISPATCHER_PASSWORD")
  check "dispatcher loads"  200 "$(call GET /dispatcher/loads "$A")"
  check "dispatcher rates"  200 "$(call GET /dispatcher/rates "$A")"
  check "dispatcher club"   200 "$(call POST /dispatcher/club "$A")"
fi
