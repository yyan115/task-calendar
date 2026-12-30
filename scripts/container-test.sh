#!/usr/bin/env bash
# The server as a container: health, restore, little memory, a crash during writes, too many
# requests, the log level, and moving to this version from the previous release and back.
# Usage: container-test.sh <previous tag>
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit

previous=$1
export APP_PASSWORD=test-password
readonly PORT=8095 NAME=container-test
readonly SMALL_MEMORY=192m BIG_ENTRIES=300 NOTE_BYTES=4000
readonly WRITES_BEFORE_CRASH=40 LOAD_REQUESTS=600 LOAD_PARALLEL=60
base=http://localhost:${PORT}
work=$(mktemp -d)
volume=container-test-data

clean() {
  docker rm -f "${NAME}" >/dev/null 2>&1 || true
  docker volume rm -f "${volume}" >/dev/null 2>&1 || true
}
trap 'docker logs "${NAME}" >compose.log 2>&1 || true' ERR
trap 'clean; git worktree remove --force "${work}/previous" >/dev/null 2>&1 || true' EXIT

wait_healthy() {
  local health
  for _ in $(seq 60); do
    health=$(docker inspect -f '{{.State.Health.Status}}' "${NAME}" 2>/dev/null || true)
    [[ "${health}" == healthy ]] && return 0
    sleep 2
  done
  docker logs "${NAME}"
  echo "Server did not become healthy" >&2
  return 1
}

# Usage: start <image> [docker run options]
start() {
  local image=$1
  shift
  docker rm -f "${NAME}" >/dev/null 2>&1 || true
  docker run -d --name "${NAME}" -p "${PORT}:8080" -e APP_PASSWORD -v "${volume}:/data" "$@" "${image}" >/dev/null
  wait_healthy
}

token() {
  curl -fsS -X POST "${base}/api/login" -H 'Content-Type: application/json' \
    -d "{\"password\":\"${APP_PASSWORD}\"}" | jq -r .token
}
api() {
  curl -fsS -H "Authorization: Bearer ${session}" -H 'Content-Type: application/json' "$@"
}
add() { api -X POST "${base}/api/entries" -d "$1" | jq -r .id; }
titles() { api -X POST "${base}/api/sync" -d '{}' | jq -r '.entries[] | select(.deleted | not) | .title'; }
snapshot() {
  api -X POST "${base}/api/sync" -d '{}' |
    jq -S '{entries: (.entries | sort_by(.id)), records: (.records | sort_by(.entryId, .dueDate))}'
}

health() {
  start task-calendar
  curl -fsS "${base}/api/health" | jq -e '.status == "ok"' >/dev/null
}

restore() {
  clean
  start task-calendar
  session=$(token)
  add '{"title":"Restored entry","type":"TASK","date":"2027-01-02"}' >/dev/null
  docker stop "${NAME}" >/dev/null
  docker cp "${NAME}:/data" "${work}/backup"
  docker rm "${NAME}" >/dev/null
  docker volume rm "${volume}" >/dev/null
  docker create --name "${NAME}" -v "${volume}:/data" task-calendar >/dev/null
  docker cp "${work}/backup/." "${NAME}:/data"
  docker rm "${NAME}" >/dev/null
  docker run --rm --user root --entrypoint chown -v "${volume}:/data" task-calendar -R app /data
  start task-calendar
  session=$(token)
  local found
  found=$(titles)
  grep -q 'Restored entry' <<<"${found}"
}

# Little memory: the server keeps answering, and the system never has to end it.
memory() {
  clean
  start task-calendar --memory "${SMALL_MEMORY}" --memory-swap "${SMALL_MEMORY}"
  session=$(token)
  local notes count
  notes=$(head -c "${NOTE_BYTES}" /dev/zero | tr '\0' n)
  for index in $(seq "${BIG_ENTRIES}"); do
    add "{\"title\":\"Large ${index}\",\"type\":\"TASK\",\"date\":\"2027-01-02\",\"notes\":\"${notes}\"}" >/dev/null
  done
  count=$(titles | wc -l)
  [[ "${count}" -eq "${BIG_ENTRIES}" ]]
  local state
  state=$(docker inspect -f '{{.State.OOMKilled}} {{.RestartCount}}' "${NAME}")
  [[ "${state}" == 'false 0' ]]
}

# A crash during writes: every write that was answered is there afterwards.
crash() {
  clean
  start task-calendar
  session=$(token)
  : >"${work}/answered"
  (
    for index in $(seq 100000); do
      add "{\"title\":\"Write ${index}\",\"type\":\"TASK\",\"date\":\"2027-01-02\"}" >/dev/null 2>&1 || break
      echo "Write ${index}" >>"${work}/answered"
    done
  ) &
  local writer=$! answered
  for _ in $(seq 600); do
    answered=$(wc -l <"${work}/answered")
    [[ "${answered}" -ge "${WRITES_BEFORE_CRASH}" ]] && break
    sleep 0.1
  done
  docker kill --signal KILL "${NAME}" >/dev/null
  wait "${writer}" || true
  docker start "${NAME}" >/dev/null
  wait_healthy
  session=$(token)
  local missing
  titles | sort >"${work}/stored"
  missing=$(sort "${work}/answered" | comm -23 - "${work}/stored")
  [[ -z "${missing}" ]] || { echo "Answered writes are lost: ${missing}" >&2; return 1; }
}

# Overload: extra requests are refused as too many, none fails otherwise, and the server recovers.
load() {
  clean
  start task-calendar
  session=$(token)
  seq "${LOAD_REQUESTS}" |
    xargs -P "${LOAD_PARALLEL}" -I {} curl -s -o /dev/null -w '%{http_code}\n' \
      -H "Authorization: Bearer ${session}" "${base}/api/due?today=2027-01-02" >"${work}/codes"
  local others
  others=$(grep -vxE '200|429' "${work}/codes" || true)
  [[ -z "${others}" ]] || { echo "Unexpected answers under load: ${others}" >&2; return 1; }
  wait_healthy
}

# The level of the log is set from outside, without a change of the code.
log_level() {
  clean
  start task-calendar
  local written
  written=$(docker logs "${NAME}" 2>&1)
  grep -q ' INFO ' <<<"${written}"
  start task-calendar -e LOG_LEVEL=WARN
  written=$(docker logs "${NAME}" 2>&1)
  if grep -q ' INFO ' <<<"${written}"; then
    echo "LOG_LEVEL=WARN still writes INFO lines" >&2
    return 1
  fi
}

# Data of the previous release is read, its requests are still taken, and going back works.
upgrade_and_rollback() {
  clean
  git worktree add --detach "${work}/previous" "${previous}" >/dev/null
  docker build -q -t task-calendar:previous "${work}/previous" >/dev/null
  start task-calendar:previous
  session=$(token)
  local task before
  task=$(add '{"title":"Weekly task","type":"TASK","date":"2027-01-02","repeat":{"unit":"WEEK","interval":1},"notes":"Kept"}')
  api -X POST "${base}/api/entries/${task}/records" \
    -d '{"dueDate":"2027-01-02","action":"SKIPPED","actedDate":"2027-01-03","remark":"Kept remark"}' >/dev/null
  before=$(snapshot)

  # upgrade: this version on the data of the previous one, then requests of an older client.
  start task-calendar
  session=$(token)
  local after
  after=$(snapshot)
  diff <(echo "${before}") <(echo "${after}")
  add '{"title":"From an older phone","type":"TASK","date":"2027-01-02"}' >/dev/null

  # rollback: the previous release on the data that this version wrote.
  start task-calendar:previous
  session=$(token)
  local found
  found=$(titles)
  grep -q 'From an older phone' <<<"${found}"
  grep -q 'Weekly task' <<<"${found}"
}

docker build -q -t task-calendar . >/dev/null
for part in health restore memory crash load log_level upgrade_and_rollback; do
  echo "== ${part}"
  "${part}"
done
echo "Container test passed"
