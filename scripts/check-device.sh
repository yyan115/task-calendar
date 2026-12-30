#!/usr/bin/env bash
# End to end on an emulator, with the app closed and the network off:
# a notification arrives, Done works from it, and reminders survive the phone being switched off.
# First, typed text survives the system closing the app.
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit
source "$(dirname "$0")/emulator-env.sh"

source "$(dirname "$0")/device-lib.sh"

step "Typed text is still there after the system closes the app in the background"
fresh_install allowed
adb shell am start -W -n "${pkg}/.ui.MainActivity" >/dev/null
python3 scripts/ui.py tap Add
python3 scripts/ui.py tap Title
python3 scripts/ui.py type KeptTitle
adb shell input keyevent KEYCODE_HOME
sleep 3
before=$(adb shell pidof "${pkg}" | tr -d '\r')
adb shell am kill "${pkg}"
sleep 2
[[ -z "$(adb shell pidof "${pkg}" || true)" ]] || fail "the app was not closed"
# Opened from the launcher, as a person would.
adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n "${pkg}/.ui.MainActivity" >/dev/null
after=$(adb shell pidof "${pkg}" | tr -d '\r')
[[ "${after}" != "${before}" ]] || fail "the app was not started again"
python3 scripts/ui.py expect "New task"
python3 scripts/ui.py expect KeptTitle

step "Install and set up"
fresh_install allowed
adb shell cmd connectivity airplane-mode enable

step "Notification arrives with the app closed and no network"
task=$(seed AlarmTask TASK 45)
sleep 5
adb shell am kill "${pkg}"
sleep 2
[[ -z "$(adb shell pidof "${pkg}" || true)" ]] || fail "the app is still running"
active "${task}" && fail "notification shown too early"
wait_active "${task}" 120 AlarmTask

step "Done from the notification, without opening the app"
python3 scripts/tap-notification-action.py AlarmTask Done
for _ in $(seq 30); do active "${task}" || break; sleep 1; done
active "${task}" && fail "notification stayed after Done"
found=$(adb shell dumpsys activity activities | grep -E 'ResumedActivity' || true)
if grep -q "${pkg}" <<<"${found}"; then
  fail "the app was opened"
fi
adb shell cmd statusbar collapse
adb logcat -c
adb shell am broadcast -n "${pkg}/.DebugReceiver" -a "${pkg}.DUMP" >/dev/null
sleep 5
found=$(adb logcat -d -s TaskCalendarDebug)
grep -q 'record AlarmTask DONE' <<<"${found}" || fail "Done was not recorded"

step "Switch off, let a notification come due, switch on"
later=$(seed LaterEvent EVENT 420)
missed=$(seed MissedTask TASK 40)
seeded_at=$(date +%s)
sleep 3
adb shell sync
# A device that switches off can leave adb waiting without end, so each call has a limit.
timeout 30 "${ADB}" shell reboot -p || true
for _ in $(seq 90); do
  pgrep -f 'qemu-system.*-avd test' >/dev/null || break
  sleep 2
done
if pgrep -f 'qemu-system.*-avd test' >/dev/null; then
  timeout 30 "${ADB}" emu kill || true
  sleep 10
fi
pkill -KILL -f 'qemu-system.*-avd test' || true
timeout 30 "${ADB}" kill-server || true
step "Switch on again"
# Stay off until the missed notification's time has passed.
now=$(date +%s)
while [[ $((now - seeded_at)) -lt 75 ]]; do
  sleep 5
  now=$(date +%s)
done
scripts/start-emulator.sh

wait_active "${missed}" 300 MissedTask
active "${later}" && fail "future event shown too early"
step "The future event still notifies after the restart"
wait_active "${later}" 480 LaterEvent

adb shell cmd connectivity airplane-mode disable
echo "Device check passed"
