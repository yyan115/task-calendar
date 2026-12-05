#!/usr/bin/env bash
# End to end on an emulator, with the app closed and the network off:
# a notification arrives, Done works from it, and reminders survive the phone being switched off.
set -euo pipefail
export PATH="$ANDROID_HOME/platform-tools:$PATH"

apk=android/build/outputs/apk/debug/android-debug.apk
pkg=app.taskcalendar

fail() {
  echo "FAILED: $1" >&2
  adb shell cmd notification list >&2 || true
  adb logcat -d -t 400 | grep -iE 'taskcalendar|AndroidRuntime' >&2 || true
  exit 1
}

step() { echo "== $1"; }

# Creates an entry through the debug receiver and prints its id.
seed() {
  local title=$1 type=$2 delay=$3 id
  adb logcat -c
  adb shell am broadcast -n "$pkg/.DebugReceiver" -a "$pkg.SEED" \
    --es title "$title" --es type "$type" --ei delay "$delay" >/dev/null
  for _ in $(seq 30); do
    id=$(adb logcat -d -s TaskCalendarDebug | sed -n "s/.*seeded $title \([0-9a-f-]*\).*/\1/p" | tail -1)
    [ -n "$id" ] && { echo "$id"; return; }
    sleep 1
  done
  fail "could not create $title"
}

# Reads the system's list of active notifications, which does not start the app.
active() { adb shell cmd notification list | grep -F "|$pkg|" | grep -qF "$1|"; }

wait_active() {
  local id=$1 seconds=$2 name=$3
  for _ in $(seq "$seconds"); do
    active "$id" && return
    sleep 1
  done
  fail "$name did not appear within ${seconds}s"
}

step "Install and set up"
adb install -r "$apk" >/dev/null
adb shell pm grant "$pkg" android.permission.POST_NOTIFICATIONS
adb shell am start -W -n "$pkg/.ui.MainActivity" >/dev/null
sleep 5
adb shell input keyevent KEYCODE_HOME
adb shell cmd connectivity airplane-mode enable

step "Notification arrives with the app closed and no network"
task=$(seed AlarmTask TASK 45)
sleep 5
adb shell am kill "$pkg"
sleep 2
[ -z "$(adb shell pidof "$pkg" || true)" ] || fail "the app is still running"
active "$task" && fail "notification shown too early"
wait_active "$task" 120 AlarmTask

step "Done from the notification, without opening the app"
python3 scripts/tap-notification-action.py AlarmTask Done
for _ in $(seq 30); do active "$task" || break; sleep 1; done
active "$task" && fail "notification stayed after Done"
if adb shell dumpsys activity activities | grep -E 'ResumedActivity' | grep -q "$pkg"; then
  fail "the app was opened"
fi
adb shell cmd statusbar collapse
adb logcat -c
adb shell am broadcast -n "$pkg/.DebugReceiver" -a "$pkg.DUMP" >/dev/null
sleep 5
adb logcat -d -s TaskCalendarDebug | grep -q 'record AlarmTask DONE' || fail "Done was not recorded"

step "Switch off, let a notification come due, switch on"
later=$(seed LaterReminder REMINDER 420)
missed=$(seed MissedTask TASK 40)
seeded_at=$(date +%s)
sleep 3
adb shell sync
adb shell reboot -p || true
for _ in $(seq 90); do
  pgrep -f 'qemu-system.*-avd test' >/dev/null || break
  sleep 2
done
if pgrep -f 'qemu-system.*-avd test' >/dev/null; then
  adb emu kill || true
  sleep 10
fi
# Stay off until the missed notification's time has passed.
while [ $(($(date +%s) - seeded_at)) -lt 75 ]; do sleep 5; done
scripts/start-emulator.sh

wait_active "$missed" 300 MissedTask
active "$later" && fail "future reminder shown too early"
step "The future reminder still fires after the restart"
wait_active "$later" 480 LaterReminder

adb shell cmd connectivity airplane-mode disable
echo "Device check passed"
