# shellcheck shell=bash
# Shared by the emulator scripts. avdmanager and the emulator must agree on where the AVD is.
export ANDROID_AVD_HOME="${ANDROID_AVD_HOME:-${HOME}/.android/avd}"
export PATH="${ANDROID_HOME:?}/platform-tools:${PATH}"

# Ten in the morning of the current day, so that a run does not pass midnight and change "today".
set_morning() {
  adb shell settings put global auto_time 0
  adb shell settings put global auto_time_zone 0
  adb shell cmd alarm set-timezone UTC >/dev/null
  local today morning
  today=$(date -u +%F)
  morning=$(date -u -d "${today} 10:00:00" +%s)
  adb shell cmd alarm set-time "${morning}000" >/dev/null
}

# The real time again. A restart returns to it, so checks that restart must start from it.
restore_clock() {
  local now
  now=$(date -u +%s)
  adb shell cmd alarm set-time "${now}000" >/dev/null
}

# Runs a command until it succeeds, for the first moments after boot when the system services
# restart and answer "Broken pipe". Usage: retry <command...>
retry() {
  for _ in $(seq 30); do
    "$@" && return 0
    sleep 2
  done
  return 1
}
