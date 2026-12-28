#!/usr/bin/env bash
# Takes the app and widget pictures for the README on a running emulator, with the test
# server running and the debug app and its tests built. Usage: capture-screenshots.sh <folder>
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit
source "$(dirname "$0")/emulator-env.sh"
source "$(dirname "$0")/device-lib.sh"
out=$1
mkdir -p "${out}"
ui() { python3 "$(dirname "$0")/ui.py" "$@"; }
shot() { sleep 2; adb exec-out screencap -p >"${out}/$1.png"; }
demo() { retry adb shell am broadcast -a com.android.systemui.demo -e command "$@" >/dev/null; }

# The screen stays on, which the pictures need.
retry adb shell svc power stayon true
retry adb shell input keyevent KEYCODE_WAKEUP
retry adb shell wm dismiss-keyguard

# A tidy status bar.
retry adb shell settings put global sysui_demo_allowed 1
demo enter
demo clock -e hhmm 1000
demo battery -e level 100 -e plugged false
demo network -e wifi hide -e mobile show -e level 4 -e datatype null -e fully true
demo notifications -e visible false

scripts/seed-demo.sh
fresh_install allowed
start_app
sleep 5
ui tap Settings
ui tap Server
ui tap Address
ui type "http://10.0.2.2:8080"
ui tap Password
ui type "test-password"
ui back
ui tap "Sign in"
ui expect "Last sync*"
# Settings remembers its page, so go back to the list before leaving.
ui tap Back
ui tap Calendar
shot calendar
for scheme in no yes; do
  adb shell cmd uimode night "${scheme}" >/dev/null
  sleep 3
  ui tap Calendar
  suffix=$([[ "${scheme}" == yes ]] && echo -dark || echo "")
  [[ "${scheme}" == yes ]] && shot calendar"${suffix}"
  ui tap View
  ui tap Week
  sleep 2
  shot week"${suffix}"
  ui tap View
  ui tap Day
  sleep 2
  shot hours"${suffix}"
  ui tap View
  ui tap Month
  today=$(date +'%A, %B %-d')
  ui tap "${today}*"
  shot day"${suffix}"
  ui tap "Water plants"
  shot task"${suffix}"
  ui tap Edit
  shot editor"${suffix}"
  ui tap Cancel
  ui expect "Next due"
  ui tap Back
  ui tap "Close sheet"
  ui tap Schedule
  shot schedule"${suffix}"
  ui tap Settings
  shot settings"${suffix}"
  ui tap Appearance
  shot appearance"${suffix}"
  ui back
  ui tap Calendar
done
adb shell cmd uimode night no >/dev/null

# The widget, rendered by its test with the same kind of data.
adb install -r android/build/outputs/apk/androidTest/sync/debug/android-sync-debug-androidTest.apk >/dev/null
adb shell am instrument -w -e class app.taskcalendar.WidgetTest -e screenshots true \
  app.taskcalendar.test/androidx.test.runner.AndroidJUnitRunner
adb exec-out run-as "${pkg}" cat files/screens/widget.png >"${out}/widget.png"

# A notification with its buttons, without the notifications of the emulator itself.
demo notifications -e visible true
fresh_install allowed
seed "Laundry" TASK 15 >/dev/null
sleep 25
for key in $(adb shell cmd notification list | tr -d '\r' | grep -F '|android|'); do
  adb shell cmd notification snooze --for 3600000 "'${key}'" >/dev/null || true
done
adb shell cmd statusbar expand-notifications
shot notification
