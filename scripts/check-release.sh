#!/usr/bin/env bash
# Installs the signed release APK on the emulator and checks that it starts and stays running.
# Usage: check-release.sh <apk>
set -euo pipefail
export PATH="$ANDROID_HOME/platform-tools:$PATH"
pkg=app.taskcalendar

"$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)/apksigner" verify --print-certs "$1"
adb install "$1"
adb shell pm grant "$pkg" android.permission.POST_NOTIFICATIONS
adb logcat -c
adb shell am start -W -n "$pkg/.ui.MainActivity"
sleep 15
[ -n "$(adb shell pidof "$pkg")" ] || { adb logcat -d -s AndroidRuntime; echo "App is not running" >&2; exit 1; }
if adb logcat -d -s AndroidRuntime | grep -q 'FATAL EXCEPTION'; then
  adb logcat -d -s AndroidRuntime
  exit 1
fi
adb shell dumpsys activity activities | grep -E 'ResumedActivity' | grep -q "$pkg"
echo "Release check passed"
