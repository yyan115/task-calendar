#!/usr/bin/env bash
# Takes the app and widget pictures for the README on a running emulator, with the test
# server running and the debug app and its tests built. Usage: capture-screenshots.sh <folder>
set -euo pipefail
source "$(dirname "$0")/emulator-env.sh"
source "$(dirname "$0")/device-lib.sh"
out=$1
mkdir -p "$out"
ui() { python3 "$(dirname "$0")/ui.py" "$@"; }
shot() { sleep 2; adb exec-out screencap -p >"$out/$1.png"; }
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
demo network -e wifi show -e level 4 -e mobile hide
demo notifications -e visible false

scripts/seed-demo.sh
fresh_install
start_app
sleep 5
ui tap Settings
ui tap Address
ui type "http://10.0.2.2:8080"
ui tap Password
ui type "test-password"
ui back
ui tap "Sign in"
ui expect "Last sync*"
ui tap Calendar
shot calendar
for scheme in no yes; do
  adb shell cmd uimode night $scheme >/dev/null
  sleep 3
  ui tap Calendar
  suffix=$([ $scheme = yes ] && echo -dark || echo "")
  [ $scheme = yes ] && shot calendar$suffix
  ui tap "$(date +'%A %-d %B')*"
  shot day$suffix
  ui tap "Water plants"
  shot task$suffix
  ui tap Edit
  shot editor$suffix
  ui tap Cancel
  ui tap Back
  ui back
  ui tap Agenda
  shot agenda$suffix
  ui tap Calendar
done
adb shell cmd uimode night no >/dev/null

# The widget, rendered by its test with the same kind of data.
adb install -r android/build/outputs/apk/androidTest/debug/android-debug-androidTest.apk >/dev/null
adb shell am instrument -w -e class app.taskcalendar.WidgetTest -e screenshots true \
  app.taskcalendar.test/androidx.test.runner.AndroidJUnitRunner
adb exec-out run-as "$pkg" cat files/screens/widget.png >"$out/widget.png"

# A notification with its buttons.
demo exit
fresh_install
seed "Water_plants" TASK 15 >/dev/null
sleep 25
adb shell cmd statusbar expand-notifications
shot notification
