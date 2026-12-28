#!/usr/bin/env bash
# Runs the device tests with the given navigation type and prints each result.
# Usage: run-app-tests.sh <gestural|threebutton> [comma-separated test classes]
# FLAVOR selects the version of the app: sync (the default) or standalone.
set -euo pipefail
source "$(dirname "$0")/emulator-env.sh"

set_morning
trap restore_clock EXIT
adb shell cmd overlay enable-exclusive --category "com.android.internal.systemui.navbar.$1"
sleep 5
# Changing the navigation bar restarts parts of the system, and the device can drop off for a moment.
adb wait-for-device
retry adb shell pm path android >/dev/null

arguments=(
  -Pandroid.testInstrumentationRunnerArguments.serverUrl=http://10.0.2.2:8080
  -Pandroid.testInstrumentationRunnerArguments.serverPassword=test-password
)
if [[ -n "${2:-}" ]]; then
  arguments+=("-Pandroid.testInstrumentationRunnerArguments.class=$2")
fi

rm -rf android/build/outputs/androidTest-results
flavor=${FLAVOR:-sync}
./gradlew ":android:connected${flavor^}DebugAndroidTest" "${arguments[@]}"
python3 scripts/summarize-tests.py android/build/outputs/androidTest-results
