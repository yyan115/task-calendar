#!/usr/bin/env bash
# Starts the built server in the background for browser and device tests.
# Usage: start-test-server.sh [web-directory]
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit

data=$(mktemp -d)
APP_PASSWORD=${APP_PASSWORD:-test-password} DATA_DIR="${data}" WEB_DIR="${1:-}" \
  nohup server/build/install/server/bin/server >server.log 2>&1 &

for _ in $(seq 60); do
  curl -fsS http://localhost:8080/api/health >/dev/null 2>&1 && exit 0
  sleep 1
done
cat server.log
echo "Test server did not start" >&2
exit 1
