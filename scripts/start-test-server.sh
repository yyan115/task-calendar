#!/usr/bin/env bash
# Starts the built server in the background for browser and device tests.
# Usage: start-test-server.sh [web-directory]
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit

data=$(mktemp -d)
# DEBUG writes each request, which shows whether one that got no answer had arrived.
APP_PASSWORD=${APP_PASSWORD:-test-password} DATA_DIR="${data}" WEB_DIR="${1:-}" LOG_LEVEL=DEBUG \
  nohup server/build/install/server/bin/server >server.log 2>&1 &

# A second server, whose certificate the app must refuse.
openssl req -x509 -newkey rsa:2048 -nodes -days 1 -subj /CN=10.0.2.2 -addext subjectAltName=IP:10.0.2.2 \
  -keyout "${data}/tls.key" -out "${data}/tls.crt" 2>/dev/null
nohup python3 scripts/tls-stub.py "${data}/tls.crt" "${data}/tls.key" >>server.log 2>&1 &

for _ in $(seq 60); do
  curl -fsS http://localhost:8080/api/health >/dev/null 2>&1 && exit 0
  sleep 1
done
cat server.log
echo "Test server did not start" >&2
exit 1
