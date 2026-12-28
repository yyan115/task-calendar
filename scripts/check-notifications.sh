#!/usr/bin/env bash
# Notifications after a refused permission, an app update, a time zone change,
# a daylight saving change and with battery saver and Doze on.
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit
source "$(dirname "$0")/emulator-env.sh"
source "$(dirname "$0")/device-lib.sh"

adb shell settings put global auto_time 0
adb shell settings put global auto_time_zone 0
set_zone() { adb shell cmd alarm set-timezone "$1" >/dev/null; }
set_clock() { adb shell cmd alarm set-time "$1" >/dev/null; }
set_zone UTC

step "Refused permission, then allowed"
fresh_install refused
refused=$(seed Refused TASK 10)
sleep 30
active "${refused}" && fail "shown without permission"
allow_notifications
adb shell am start -W -n "${pkg}/.ui.MainActivity" >/dev/null
wait_active "${refused}" 30 Refused

step "App update keeps the reminder"
fresh_install allowed
updated=$(seed Updated TASK 90)
adb install -r "${apk}" >/dev/null
sleep 10
active "${updated}" && fail "shown too early after the update"
wait_active "${updated}" 150 Updated

step "Time zone change"
fresh_install allowed
moved=$(seed Moved TASK 7200)
sleep 5
active "${moved}" && fail "shown before its time"
# Fourteen hours ahead, so the local time of the reminder has passed.
set_zone Pacific/Kiritimati
wait_active "${moved}" 60 Moved
set_zone UTC

step "Daylight saving time"
fresh_install allowed
set_zone Europe/London
# One minute before the clocks go forward from 01:00 to 02:00 on 28 March 2027.
before_change=$(date -u -d '2027-03-28T00:59:00Z' +%s)
set_clock "${before_change}000"
sleep 3
spring=$(seed Spring TASK 90)
active "${spring}" && fail "shown before the clocks changed"
wait_active "${spring}" 180 Spring
sleep 20
shown=$(count_active "${spring}")
[[ "${shown}" == 1 ]] || fail "shown more than once across the clock change"
set_zone UTC
now=$(date -u +%s)
set_clock "${now}000"

step "Battery saver and Doze"
fresh_install allowed
saver=$(seed Saver TASK 60)
adb shell dumpsys battery unplug
adb shell settings put global low_power 1
adb shell input keyevent KEYCODE_SLEEP
adb shell dumpsys deviceidle force-idle >/dev/null
wait_active "${saver}" 150 Saver
adb shell dumpsys deviceidle unforce >/dev/null
adb shell dumpsys battery reset
adb shell settings put global low_power 0
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard

echo "Notification checks passed"
