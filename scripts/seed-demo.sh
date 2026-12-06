#!/usr/bin/env bash
# Sample data for the pictures in the README. Dates are relative to today.
set -euo pipefail
base=${1:-http://localhost:8080}

token=$(curl -fsS -X POST "$base/api/login" -H 'Content-Type: application/json' -d '{"password":"test-password"}' | jq -r .token)
post() { curl -fsS -X POST "$base$1" -H "Authorization: Bearer $token" -H 'Content-Type: application/json' -d "$2"; }
day() { date -d "$1" +%F; }
add() { post /api/entries "$1" | jq -r .id; }
record() { post "/api/entries/$1/records" "{\"dueDate\":\"$(day "$2")\",\"action\":\"$3\",\"actedDate\":\"$(day "$4")\",\"remark\":\"$5\"}" >/dev/null; }
weekly='"repeat":{"unit":"WEEK","interval":1},"alertTime":"12:00"'

plants=$(add "{\"title\":\"Water plants\",\"type\":\"TASK\",\"date\":\"$(day '-28 days')\",$weekly}")
record "$plants" '-28 days' DONE '-28 days' ''
record "$plants" '-21 days' DONE '-20 days' ''
record "$plants" '-14 days' SKIPPED '-13 days' 'Away that weekend'
record "$plants" '-7 days' DONE '-7 days' 'Added fertiliser'
add "{\"title\":\"Replace air filter\",\"type\":\"TASK\",\"date\":\"$(day '-2 days')\",\"repeat\":{\"unit\":\"MONTH\",\"interval\":3},\"rule\":\"FROM_COMPLETION\",\"alertTime\":\"12:00\"}" >/dev/null
add "{\"title\":\"Recycling\",\"type\":\"TASK\",\"date\":\"$(day '+1 day')\",$weekly}" >/dev/null
add "{\"title\":\"Back up laptop\",\"type\":\"TASK\",\"date\":\"$(day '+6 days')\",\"repeat\":{\"unit\":\"MONTH\",\"interval\":1},\"rule\":\"FROM_COMPLETION\",\"alertTime\":\"12:00\"}" >/dev/null
add "{\"title\":\"Library\",\"type\":\"REMINDER\",\"date\":\"$(day today)\",\"startTime\":\"14:30\",\"endTime\":\"15:30\",\"alertTime\":\"14:00\"}" >/dev/null
add "{\"title\":\"Alex's birthday\",\"type\":\"REMINDER\",\"date\":\"$(day '+9 days')\",\"repeat\":{\"unit\":\"YEAR\",\"interval\":1},\"alertTime\":\"12:00\"}" >/dev/null
add "{\"title\":\"Team lunch\",\"type\":\"REMINDER\",\"date\":\"$(day '+13 days')\",\"startTime\":\"12:30\",\"alertTime\":\"12:00\"}" >/dev/null
add "{\"title\":\"Car service\",\"type\":\"TASK\",\"date\":\"$(day '-10 days')\",\"alertTime\":\"12:00\"}" >/dev/null
car=$(post /api/sync '{}' | jq -r '.entries[] | select(.title=="Car service") | .id')
record "$car" '-10 days' DONE '-10 days' ''
add "{\"title\":\"Renew passport\",\"type\":\"TASK\",\"date\":\"$(day '+75 days')\",\"alertTime\":\"12:00\"}" >/dev/null
