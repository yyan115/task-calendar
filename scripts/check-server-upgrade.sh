#!/usr/bin/env bash
# A database written by the previous release is read by this version without loss.
# Usage: check-server-upgrade.sh <previous tag>
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit

previous=$1
work=$(mktemp -d)
base=http://localhost:8091
export APP_PASSWORD=test-password PORT=8091 DATA_DIR="${work}/data"

git worktree add --detach "${work}/previous" "${previous}" >/dev/null
(cd "${work}/previous" && ./gradlew -q -PskipAndroid :server:installDist)
./gradlew -q -PskipAndroid :server:installDist

server_pid=
start() {
  "$1/server/build/install/server/bin/server" >"${work}/server.log" 2>&1 &
  server_pid=$!
  for _ in $(seq 60); do
    curl -fsS "${base}"/api/health >/dev/null 2>&1 && return
    sleep 1
  done
  cat "${work}/server.log"
  exit 1
}
stop() {
  kill "${server_pid}"
  wait "${server_pid}" 2>/dev/null || true
}
trap '[ -n "$server_pid" ] && kill "$server_pid" 2>/dev/null; git worktree remove --force "$work/previous" || true' EXIT

token() {
  curl -fsS -X POST "${base}"/api/login -H 'Content-Type: application/json' -d '{"password":"test-password"}' | jq -r .token
}
api() {
  local session
  session=$(token)
  curl -fsS -H "Authorization: Bearer ${session}" -H 'Content-Type: application/json' "$@"
}
add() { api -X POST "${base}"/api/entries -d "$1" | jq -r .id; }
snapshot() {
  api -X POST "${base}"/api/sync -d '{}' |
    jq -S '{entries: (.entries | sort_by(.id)), records: (.records | sort_by(.entryId, .dueDate))}'
}

start "${work}/previous"
task=$(add '{"title":"Weekly task","type":"TASK","date":"2027-01-02","repeat":{"unit":"WEEK","interval":1},"alertTime":"12:00","notes":"Kept"}')
api -X POST "${base}/api/entries/${task}/records" \
  -d '{"dueDate":"2027-01-02","action":"SKIPPED","actedDate":"2027-01-03","remark":"Kept remark"}' >/dev/null
add '{"title":"Timed event","type":"REMINDER","date":"2027-02-01","startTime":"14:30","endTime":"15:30","repeat":{"unit":"YEAR","interval":1}}' >/dev/null
deleted=$(add '{"title":"Deleted","type":"TASK","date":"2027-01-02"}')
api -X DELETE "${base}/api/entries/${deleted}" >/dev/null
snapshot >"${work}/before.json"
stop

start .
snapshot >"${work}/after.json"
diff "${work}/before.json" "${work}/after.json"
api "${base}/api/due?today=2027-01-03" | jq -e '[.upcoming[].title] | index("Weekly task") and index("Timed event")' >/dev/null
api "${base}/api/entries/${task}" | jq -e '.records[0].remark == "Kept remark" and .pending == "2027-01-09"' >/dev/null
echo "Server update check passed"
