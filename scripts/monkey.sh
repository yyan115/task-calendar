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
status=0
adb shell monkey -p app.taskcalendar -s "${seed}" --throttle 50 --pct-syskeys 0 --ignore-crashes \
  --ignore-timeouts --ignore-native-crashes --monitor-native-crashes -v "${EVENTS}" >monkey.log 2>&1 || status=$?
# Another part of the emulator can crash under random input. Only a fault of the app counts.
faults=$(grep -E '^// (CRASH|NOT RESPONDING): app\.taskcalendar' monkey.log || true)
dumps=$(adb logcat -d -s DEBUG)
native=$(grep '>>> app\.taskcalendar' <<<"${dumps}" || true)
injected=$(grep -c "Events injected: ${EVENTS}" monkey.log || true)
if [[ "${status}" -ne 0 || -n "${faults}${native}" || "${injected}" -eq 0 ]]; then
  grep -A 30 -E '^// (CRASH|NOT RESPONDING): app\.taskcalendar' monkey.log | head -80 || true
  tail -30 monkey.log
  adb logcat -d -s AndroidRuntime
  echo "The app crashed or froze, seed ${seed}" >&2
  exit 1
fi
echo "No crash of the app in ${EVENTS} events"
