#!/usr/bin/env bash
set -euo pipefail
source scripts/emulator-env.sh
out=$1
shot() { sleep 1; adb exec-out screencap -p > "$out/app-$1.png"; }
ui() { python3 tmp-screens/ui.py "$@"; }

adb install -r android/build/outputs/apk/debug/android-debug.apk
adb shell pm grant app.taskcalendar android.permission.POST_NOTIFICATIONS
adb shell am start -W -n app.taskcalendar/.ui.MainActivity
sleep 8
shot 01-empty
ui tap Settings
shot 02-settings
ui tap Address
ui type "http://10.0.2.2:8080"
ui tap Password
ui type "test-password"
adb shell input keyevent KEYCODE_BACK
sleep 1
ui tap "Sign in"
sleep 5
shot 03-signed-in
ui tap Calendar
shot 04-calendar
ui tap Due
shot 05-due
ui tap "Water plants"
shot 06-entry
ui tap Edit
shot 07-editor
ui tap Cancel
ui tap Back
ui tap "New entry"
shot 08-new
ui tap Cancel
ui tap Done
shot 09-tick
ui tap Cancel
adb shell cmd uimode night yes
sleep 3
ui tap Calendar
shot 10-calendar-dark
adb shell cmd uimode night no
adb shell input keyevent KEYCODE_HOME
adb shell am broadcast -n app.taskcalendar/.DebugReceiver -a app.taskcalendar.SEED \
  --es title "'Water plants'" --es type TASK --ei delay 20
sleep 35
adb shell cmd statusbar expand-notifications
sleep 3
shot 11-shade
adb shell cmd statusbar collapse
adb shell am start -W -n app.taskcalendar/.ui.MainActivity
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
ui tap Calendar
sleep 2
shot 12-landscape
adb shell settings put system user_rotation 0
