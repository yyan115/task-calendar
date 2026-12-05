# Shared by the device checks. Source after emulator-env.sh.
apk=android/build/outputs/apk/debug/android-debug.apk
pkg=app.taskcalendar

fail() {
  echo "FAILED: $1" >&2
  adb shell cmd notification list >&2 || true
  adb logcat -d -t 400 | grep -iE 'taskcalendar|AndroidRuntime' >&2 || true
  exit 1
}

step() { echo "== $1"; }

api_level() { adb shell getprop ro.build.version.sdk | tr -d '\r'; }

allow_notifications() {
  if [ "$(api_level)" -ge 33 ]; then
    adb shell pm grant "$pkg" android.permission.POST_NOTIFICATIONS
  else
    adb shell appops set "$pkg" POST_NOTIFICATION allow
  fi
}

# A new installation, opened once so that it is no longer in the stopped state.
fresh_install() {
  adb uninstall "$pkg" >/dev/null 2>&1 || true
  adb install "$apk" >/dev/null
  [ "${1:-allowed}" = allowed ] && allow_notifications
  [ "${1:-allowed}" = refused ] && [ "$(api_level)" -lt 33 ] && adb shell appops set "$pkg" POST_NOTIFICATION ignore
  adb shell am start -W -n "$pkg/.ui.MainActivity" >/dev/null
  sleep 4
  adb shell input keyevent KEYCODE_HOME
  sleep 1
}

# Creates an entry through the debug receiver and prints its id. Usage: seed <title> <TASK|EVENT> <seconds>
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

count_active() { adb shell cmd notification list | grep -F "|$pkg|" | grep -cF "$1|" || true; }

wait_active() {
  local id=$1 seconds=$2 name=$3
  for _ in $(seq "$seconds"); do
    active "$id" && return
    sleep 1
  done
  fail "$name did not appear within ${seconds}s"
}
