#!/usr/bin/env bash
# Runs the device tests with the given navigation type and prints each result.
# Usage: run-app-tests.sh <gestural|threebutton> [comma-separated test classes]
# FLAVOR selects the version of the app: sync (the default) or standalone.
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit
source "$(dirname "$0")/emulator-env.sh"

finish() {
  local status=$?
  if [[ "${status}" -ne 0 ]]; then
    report_device
    # The last tests that started and finished, so that a test that hung is named.
    adb logcat -d -s TestRunner 2>/dev/null | tail -40 >&2 || true
  fi
  restore_clock
}

set_morning
trap finish EXIT
switch_navigation "$1"

arguments=(
  -Pandroid.testInstrumentationRunnerArguments.serverUrl=http://10.0.2.2:8080
  -Pandroid.testInstrumentationRunnerArguments.serverPassword=test-password
)
if [[ -n "${2:-}" ]]; then
  arguments+=("-Pandroid.testInstrumentationRunnerArguments.class=$2")
fi

rm -rf android/build/outputs/androidTest-results
flavor=${FLAVOR:-sync}
adb logcat -G 4M
# A test that hangs would hold the job until its limit, with nothing said about which one it was.
timeout 25m ./gradlew ":android:connected${flavor^}DebugAndroidTest" "${arguments[@]}"
python3 scripts/summarize-tests.py android/build/outputs/androidTest-results
