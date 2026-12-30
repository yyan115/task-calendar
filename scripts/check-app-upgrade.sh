#!/usr/bin/env bash
# Installs the previous release, fills it, installs the new build over it and checks that
# nothing is lost: synced data, a change never sent to the server, and, in the version with server
# sync, the sign in. A test server must be running.
# Usage: check-app-upgrade.sh <previous.apk> <new.apk> <sync|standalone>
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit
source "$(dirname "$0")/emulator-env.sh"
source "$(dirname "$0")/device-lib.sh"

previous=$1
new=$2
version=$3
# Each run adds its own entry, because the test server keeps what an earlier run sent.
local_title=LocalOnly${version}
base=http://localhost:8080
ui() { python3 "$(dirname "$0")/ui.py" "$@"; }

token() {
  curl -fsS -X POST "${base}"/api/login -H 'Content-Type: application/json' -d '{"password":"test-password"}' | jq -r .token
}
api() {
  local session
  session=$(token)
  curl -fsS -H "Authorization: Bearer ${session}" -H 'Content-Type: application/json' "$@"
}
server_titles() { api -X POST "${base}"/api/sync -d '{}' | jq -r '.entries[] | select(.deleted | not) | .title'; }

today=$(date +%F)
api -X POST "${base}"/api/entries -d "{\"title\":\"ServerTask\",\"type\":\"TASK\",\"date\":\"${today}\"}" >/dev/null

step "Install the previous release and sign in"
adb uninstall "${pkg}" >/dev/null 2>&1 || true
adb install "${previous}" >/dev/null
allow_notifications
adb shell am start -W -n "${pkg}/.ui.MainActivity" >/dev/null
sleep 5
# The page that asks for permissions comes first, and Continue leaves it without answering.
ui tap Continue
ui tap Settings
ui tap Server
ui tap Address
ui type "http://10.0.2.2:8080"
ui tap Password
ui type "test-password"
ui back
ui tap "Sign in"
# A password manager may ask to keep the password. Back closes the question.
sleep 3
found=$(adb shell dumpsys activity activities | grep -E 'ResumedActivity')
if ! grep -q "${pkg}" <<<"${found}"; then adb shell input keyevent KEYCODE_BACK; fi
ui expect "Last sync*"
# Settings remembers its page, so go back to the list before leaving.
ui tap Back

step "Add an entry that has not been sent"
adb shell cmd connectivity airplane-mode enable
sleep 5
ui tap Calendar
ui tap Add
ui tap Title
ui type "${local_title}"
ui tap Save
ui tap Schedule
ui expect "${local_title}"
ui expect ServerTask

step "Install the new version over it"
adb install -r "${new}" >/dev/null
adb shell am start -W -n "${pkg}/.ui.MainActivity" >/dev/null
sleep 5
ui tap Schedule
ui expect "${local_title}"
ui expect ServerTask
found=$(server_titles)
if grep -qx "${local_title}" <<<"${found}"; then fail "the server had the local entry already"; fi

if [[ "${version}" == standalone ]]; then
  step "The version without server keeps the data and cannot use the network"
  found=$(adb shell dumpsys package "${pkg}")
  if grep -q 'android.permission.INTERNET' <<<"${found}"; then
    fail "the app can use the network"
  fi
  adb shell cmd connectivity airplane-mode disable
  echo "App update check passed"
  exit 0
fi
ui tap Settings
ui tap Server
ui expect "Last sync*"

step "The kept entry reaches the server"
adb shell cmd connectivity airplane-mode disable
sleep 10
ui tap "Sync now"
for _ in $(seq 60); do
  found=$(server_titles)
  grep -qx "${local_title}" <<<"${found}" && break
  sleep 2
done
found=$(server_titles)
grep -qx "${local_title}" <<<"${found}" || fail "the local entry never reached the server"

echo "App update check passed"
