#!/usr/bin/env bash
# Starts the stack with Docker Compose and checks that data survives recreating the container.
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit

export APP_PASSWORD=test-password
# What the server logged is kept for the job to upload when a step fails.
trap 'docker compose logs >compose.log 2>&1 || true' ERR
base=http://localhost:8080

wait_healthy() {
  for _ in $(seq 60); do
    health=$(docker inspect -f '{{.State.Health.Status}}' task-calendar 2>/dev/null || true)
    [[ "${health}" == healthy ]] && return 0
    sleep 2
  done
  docker compose logs
  echo "Server did not become healthy" >&2
  return 1
}

login() {
  curl -fsS -X POST "${base}/api/login" -H 'Content-Type: application/json' \
    -d "{\"password\":\"${APP_PASSWORD}\"}" | jq -r .token
}

add() {
  local session
  session=$(login)
  curl -fsS -X POST "${base}/api/entries" -H "Authorization: Bearer ${session}" -H 'Content-Type: application/json' \
    -d "{\"title\":\"$1\",\"type\":\"TASK\",\"date\":\"2027-01-02\"}" >/dev/null
}
titles() {
  local session
  session=$(login)
  curl -fsS "${base}/api/due?today=2027-01-02" -H "Authorization: Bearer ${session}"
}

docker compose up -d --build
wait_healthy
found=$(curl -fsS "${base}/")
grep -q 'id="root"' <<<"${found}"

token=$(login)
curl -fsS -X POST "${base}/api/entries" -H "Authorization: Bearer ${token}" -H 'Content-Type: application/json' \
  -d '{"title":"Persistence check","type":"TASK","date":"2027-01-02"}' >/dev/null

docker compose restart
wait_healthy
found=$(curl -fsS "${base}/api/due?today=2027-01-02" -H "Authorization: Bearer ${token}")
grep -q 'Persistence check' <<<"${found}"

docker compose down
docker compose up -d
wait_healthy
found=$(titles)
grep -q 'Persistence check' <<<"${found}"

if APP_PASSWORD='' docker compose config >/dev/null 2>&1; then
  echo "Compose must refuse to start without a password" >&2
  exit 1
fi

# The backup and restore commands in README.md.
backup=$(mktemp -d)/backup
docker compose stop
docker compose cp task-calendar:/data "${backup}"
docker compose start
[[ -s "${backup}/task-calendar.db" ]]
wait_healthy
add "Added after the backup"

docker compose stop
docker compose run --rm --user root --entrypoint sh task-calendar -c 'rm -f /data/*'
docker compose cp "${backup}/." task-calendar:/data
docker compose run --rm --user root --entrypoint chown task-calendar -R app /data
docker compose start
wait_healthy
found=$(titles)
grep -q 'Persistence check' <<<"${found}"
found=$(titles)
if grep -q 'Added after the backup' <<<"${found}"; then
  echo "Restore did not replace the data" >&2
  exit 1
fi
# The restored database must still accept changes.
add "Written after the restore"
found=$(titles)
grep -q 'Written after the restore' <<<"${found}"

docker compose down -v
echo "Docker Compose check passed"
