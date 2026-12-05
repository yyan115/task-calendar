#!/usr/bin/env bash
# Starts the stack with Docker Compose and checks that data survives recreating the container.
set -euo pipefail

export APP_PASSWORD=test-password
base=http://localhost:8080

wait_healthy() {
  for _ in $(seq 60); do
    [ "$(docker inspect -f '{{.State.Health.Status}}' task-calendar 2>/dev/null)" = healthy ] && return 0
    sleep 2
  done
  docker compose logs
  echo "Server did not become healthy" >&2
  return 1
}

login() {
  curl -fsS -X POST "$base/api/login" -H 'Content-Type: application/json' \
    -d "{\"password\":\"$APP_PASSWORD\"}" | jq -r .token
}

docker compose up -d --build
wait_healthy
curl -fsS "$base/" | grep -q 'id="root"'

token=$(login)
curl -fsS -X POST "$base/api/entries" -H "Authorization: Bearer $token" -H 'Content-Type: application/json' \
  -d '{"title":"Persistence check","type":"TASK","date":"2027-01-02"}' >/dev/null

docker compose restart
wait_healthy
curl -fsS "$base/api/due?today=2027-01-02" -H "Authorization: Bearer $token" | grep -q 'Persistence check'

docker compose down
docker compose up -d
wait_healthy
curl -fsS "$base/api/due?today=2027-01-02" -H "Authorization: Bearer $(login)" | grep -q 'Persistence check'

if APP_PASSWORD= docker compose config >/dev/null 2>&1; then
  echo "Compose must refuse to start without a password" >&2
  exit 1
fi

docker compose down -v
echo "Docker Compose check passed"
