# shellcheck shell=bash
# Shared by the device checks. Source after emulator-env.sh.
apk=android/build/outputs/apk/sync/debug/android-sync-debug.apk
pkg=app.taskcalendar

fail() {
  echo "FAILED: $1" >&2
  adb shell cmd notification list >&2 || true
  adb logcat -d -t 400 | grep -iE 'taskcalendar|AndroidRuntime' >&2 || true
  exit 1
}

# The time shows which part of a slow or hung check took it.
step() {
  local now
  now=$(date -u +%T)
  echo "== $1 (${now})"
}

api_level() {
  local level
  level=$(adb shell getprop ro.build.version.sdk)
  echo "${level//$'\r'/}"
}

# Notifications are a permission from Android 13 and a system setting before it.
allow_notifications() {
  local level
  level=$(api_level)
  if [[ "${level}" -ge 33 ]]; then
    adb shell pm grant "${pkg}" android.permission.POST_NOTIFICATIONS
  else
    python3 scripts/switch-notifications.py on
  fi
}

# Call with the app open for the first time.
refuse_notifications() {
  local level
  level=$(api_level)
  if [[ "${level}" -ge 33 ]]; then
    # Dismisses the permission question.
    adb shell input keyevent KEYCODE_BACK
  else
    python3 scripts/switch-notifications.py off
  fi
}

# Starts the app. Right after an installation the system can answer that the activity does not exist.
start_app() {
  local started
  started=$(retry adb shell am start -W -n "${pkg}/.ui.MainActivity") || fail "the app did not start: ${started}"
}

# A new installation, opened once so that it is no longer in the stopped state.
# The page that asks for permissions comes first, and Continue leaves it without answering.
# Usage: fresh_install [allowed|refused]
fresh_install() {
  local notifications=${1:-allowed}
  adb uninstall "${pkg}" >/dev/null 2>&1 || true
  adb install "${apk}" >/dev/null
  local level
  level=$(api_level)
  if [[ "${notifications}" == allowed ]] && [[ "${level}" -ge 33 ]]; then allow_notifications; fi
  start_app
  sleep 4
  python3 "$(dirname "${BASH_SOURCE[0]}")/ui.py" tap Continue
  if [[ "${notifications}" == refused ]]; then refuse_notifications; fi
  retry adb shell input keyevent KEYCODE_HOME
  sleep 1
}

# Creates an entry through the debug receiver and prints its id. Usage: seed <title> <TASK|EVENT> <seconds>
seed() {
  local title=$1 type=$2 delay=$3 id
  adb logcat -c
  adb shell am broadcast -n "${pkg}/.DebugReceiver" -a "${pkg}.SEED" \
    --es title "${title}" --es type "${type}" --ei delay "${delay}" >/dev/null
  for _ in $(seq 30); do
    log=$(adb logcat -d -s TaskCalendarDebug)
    ids=$(sed -n "s/.*seeded ${title} \([0-9a-f-]*\).*/\1/p" <<<"${log}")
    id=$(tail -1 <<<"${ids}")
    [[ -n "${id}" ]] && { echo "${id}"; return; }
    sleep 1
  done
  fail "could not create ${title}"
}

# Reads the system's list of active notifications, which does not start the app.
active() {
  local list ours
  list=$(adb shell cmd notification list)
  ours=$(grep -F "|${pkg}|" <<<"${list}" || true)
  grep -qF "$1|" <<<"${ours}"
}

count_active() {
  local list ours
  list=$(adb shell cmd notification list)
  ours=$(grep -F "|${pkg}|" <<<"${list}" || true)
  grep -cF "$1|" <<<"${ours}" || true
}

wait_active() {
  local id=$1 seconds=$2 name=$3
  for _ in $(seq "${seconds}"); do
    active "${id}" && return
    sleep 1
  done
  fail "${name} did not appear within ${seconds}s"
}
