#!/usr/bin/env bash
# Sample data for the pictures in the README. Dates are relative to today.
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit
base=${1:-http://localhost:8080}

login=$(curl -fsS -X POST "${base}/api/login" -H 'Content-Type: application/json' -d '{"password":"test-password"}')
token=$(jq -r .token <<<"${login}")
post() { curl -fsS -X POST "${base}$1" -H "Authorization: Bearer ${token}" -H 'Content-Type: application/json' -d "$2"; }
day() { date -d "$1" +%F; }
add() { post /api/entries "$1" | jq -r .id; }
# Usage: record <entry id> <due date> <DONE|SKIPPED> <acted date> <remark>
record() {
  post "/api/entries/$1/records" "{\"dueDate\":\"$2\",\"action\":\"$3\",\"actedDate\":\"$4\",\"remark\":\"$5\"}" >/dev/null
}
weekly='"repeat":{"unit":"WEEK","interval":1},"alertTime":"12:00"'

today=$(day today)
tomorrow=$(day '+1 day')
minus_28=$(day '-28 days')
minus_21=$(day '-21 days')
minus_20=$(day '-20 days')
minus_14=$(day '-14 days')
minus_13=$(day '-13 days')
minus_10=$(day '-10 days')
minus_7=$(day '-7 days')
minus_2=$(day '-2 days')
plus_6=$(day '+6 days')
plus_9=$(day '+9 days')
plus_13=$(day '+13 days')
plus_75=$(day '+75 days')

plants=$(add "{\"title\":\"Water plants\",\"type\":\"TASK\",\"date\":\"${minus_28}\",${weekly}}")
record "${plants}" "${minus_28}" DONE "${minus_28}" ''
record "${plants}" "${minus_21}" DONE "${minus_20}" ''
record "${plants}" "${minus_14}" SKIPPED "${minus_13}" 'Away that weekend'
record "${plants}" "${minus_7}" DONE "${minus_7}" 'Added fertiliser'
add "{\"title\":\"Replace air filter\",\"type\":\"TASK\",\"date\":\"${minus_2}\",\"repeat\":{\"unit\":\"MONTH\",\"interval\":3},\"rule\":\"FROM_COMPLETION\",\"alertTime\":\"12:00\"}" >/dev/null
add "{\"title\":\"Recycling\",\"type\":\"TASK\",\"date\":\"${tomorrow}\",${weekly}}" >/dev/null
add "{\"title\":\"Back up laptop\",\"type\":\"TASK\",\"date\":\"${plus_6}\",\"repeat\":{\"unit\":\"MONTH\",\"interval\":1},\"rule\":\"FROM_COMPLETION\",\"alertTime\":\"12:00\"}" >/dev/null
add "{\"title\":\"Library\",\"type\":\"REMINDER\",\"date\":\"${today}\",\"startTime\":\"14:30\",\"endTime\":\"15:30\",\"alertTime\":\"14:00\"}" >/dev/null
add "{\"title\":\"Alex's birthday\",\"type\":\"REMINDER\",\"date\":\"${plus_9}\",\"repeat\":{\"unit\":\"YEAR\",\"interval\":1},\"alertTime\":\"12:00\"}" >/dev/null
add "{\"title\":\"Team lunch\",\"type\":\"REMINDER\",\"date\":\"${plus_13}\",\"startTime\":\"12:30\",\"alertTime\":\"12:00\"}" >/dev/null
add "{\"title\":\"Car service\",\"type\":\"TASK\",\"date\":\"${minus_10}\",\"alertTime\":\"12:00\"}" >/dev/null
synced=$(post /api/sync '{}')
car=$(jq -r '.entries[] | select(.title=="Car service") | .id' <<<"${synced}")
record "${car}" "${minus_10}" DONE "${minus_10}" ''
add "{\"title\":\"Renew passport\",\"type\":\"TASK\",\"date\":\"${plus_75}\",\"alertTime\":\"12:00\"}" >/dev/null
