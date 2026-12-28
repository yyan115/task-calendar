#!/usr/bin/env bash
# Explores the installed app with random input, and fails on a crash or a frozen screen.
# Usage: monkey.sh [seed]
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit
export PATH="${ANDROID_HOME:?}/platform-tools:${PATH}"

readonly EVENTS=20000
seed=${1:-$(date +%j)}
echo "Seed ${seed}"
adb shell pm grant app.taskcalendar android.permission.POST_NOTIFICATIONS
adb logcat -c
if ! adb shell monkey -p app.taskcalendar -s "${seed}" --throttle 50 --pct-syskeys 0 \
  --monitor-native-crashes -v "${EVENTS}" >monkey.log 2>&1; then
  tail -60 monkey.log
  adb logcat -d -s AndroidRuntime
  echo "The app crashed or froze, seed ${seed}" >&2
  exit 1
fi
echo "No crash in ${EVENTS} events"
