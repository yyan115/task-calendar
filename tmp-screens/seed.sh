#!/usr/bin/env bash
# Sample data for screenshots.
set -euo pipefail
base=http://localhost:8080
token=$(curl -fsS -X POST $base/api/login -H 'Content-Type: application/json' -d '{"password":"test-password"}' | jq -r .token)
day() { date -d "$1" +%F; }
post() { curl -fsS -X POST "$base$1" -H "Authorization: Bearer $token" -H 'Content-Type: application/json' -d "$2"; }
add() { post /api/entries "$1" | jq -r .id; }
weekly='"repeat":{"unit":"WEEK","interval":1},"alertTime":"12:00"'
a=$(add "{\"title\":\"Water plants\",\"type\":\"TASK\",\"date\":\"$(day '-14 days')\",$weekly}")
post /api/entries/$a/records "{\"dueDate\":\"$(day '-14 days')\",\"action\":\"DONE\",\"actedDate\":\"$(day '-14 days')\",\"remark\":\"\"}" >/dev/null
post /api/entries/$a/records "{\"dueDate\":\"$(day '-7 days')\",\"action\":\"SKIPPED\",\"actedDate\":\"$(day '-6 days')\",\"remark\":\"Away that week\"}" >/dev/null
add "{\"title\":\"Replace air filter\",\"type\":\"TASK\",\"date\":\"$(day '-3 days')\",\"repeat\":{\"unit\":\"MONTH\",\"interval\":3},\"rule\":\"FROM_COMPLETION\",\"alertTime\":\"12:00\"}" >/dev/null
add "{\"title\":\"Take out recycling\",\"type\":\"TASK\",\"date\":\"$(day today)\",$weekly}" >/dev/null
add "{\"title\":\"Library visit\",\"type\":\"REMINDER\",\"date\":\"$(day today)\",\"startTime\":\"14:30\",\"endTime\":\"15:30\",\"alertTime\":\"14:00\",\"notes\":\"Return two books\"}" >/dev/null
add "{\"title\":\"Anniversary\",\"type\":\"REMINDER\",\"date\":\"$(day '+5 days')\",\"repeat\":{\"unit\":\"YEAR\",\"interval\":1},\"alertTime\":\"12:00\"}" >/dev/null
add "{\"title\":\"Annual checkup with a deliberately long title to test wrapping\",\"type\":\"TASK\",\"date\":\"$(day '+40 days')\",\"repeat\":{\"unit\":\"YEAR\",\"interval\":1},\"rule\":\"FROM_COMPLETION\",\"alertTime\":\"12:00\"}" >/dev/null
