#!/usr/bin/env bash
# Installs the debug app and its tests on the running emulator. The system can be busy for a while after
# it starts, so each install is tried again.
set -euo pipefail
source "$(dirname "$0")/emulator-env.sh"

for apk in android/build/outputs/apk/sync/debug/android-sync-debug.apk \
  android/build/outputs/apk/androidTest/sync/debug/android-sync-debug-androidTest.apk; do
  retry adb install -r "${apk}"
done
