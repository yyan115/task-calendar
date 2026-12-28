#!/usr/bin/env bash
# Installs the signed release APK on the emulator and checks that it starts and stays running.
# Usage: check-release.sh <apk>
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit
export PATH="${ANDROID_HOME:?}/platform-tools:${PATH}"
pkg=app.taskcalendar

build_tools=$(find "${ANDROID_HOME}/build-tools" -mindepth 1 -maxdepth 1 | sort -V | tail -1)
"${build_tools}/apksigner" verify --print-certs "$1"
manifest=$("${build_tools}/aapt2" dump xmltree --file AndroidManifest.xml "$1")
grep -q 'ActionReceiver' <<<"${manifest}" || { echo "Could not read the manifest" >&2; exit 1; }
if grep -qE 'DebugReceiver|android:debuggable' <<<"${manifest}"; then
  echo "The release contains debug-only parts" >&2
  exit 1
fi
adb uninstall "${pkg}" >/dev/null 2>&1 || true
adb install "$1"
adb shell pm grant "${pkg}" android.permission.POST_NOTIFICATIONS
adb logcat -c
adb shell am start -W -n "${pkg}/.ui.MainActivity"
sleep 15
pid=$(adb shell pidof "${pkg}" || true)
[[ -n "${pid}" ]] || { adb logcat -d -s AndroidRuntime; echo "App is not running" >&2; exit 1; }
found=$(adb logcat -d -s AndroidRuntime)
if grep -q 'FATAL EXCEPTION' <<<"${found}"; then
  adb logcat -d -s AndroidRuntime
  exit 1
fi
found=$(adb shell dumpsys activity activities | grep -E 'ResumedActivity')
grep -q "${pkg}" <<<"${found}"
echo "Release check passed"
