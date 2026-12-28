# Shared by the emulator scripts. avdmanager and the emulator must agree on where the AVD is.
export ANDROID_AVD_HOME="${ANDROID_AVD_HOME:-$HOME/.android/avd}"
export PATH="$ANDROID_HOME/platform-tools:$PATH"

# Every run sees the same date, so that a test cannot pass one day and fail another. The last day of a
# month that fills six weeks is the hardest day to reach on a small screen. Ten in the morning keeps
# a run clear of midnight.
TEST_DATE=2027-05-31

set_morning() {
  adb shell settings put global auto_time 0
  adb shell settings put global auto_time_zone 0
  adb shell cmd alarm set-timezone UTC >/dev/null
  adb shell cmd alarm set-time "$(date -u -d "$TEST_DATE 10:00:00" +%s)000" >/dev/null
}

# The real time again. A restart returns to it, so checks that restart must start from it.
restore_clock() {
  adb shell cmd alarm set-time "$(date -u +%s)000" >/dev/null
}

# Runs a command until it succeeds, for the first moments after boot when the system services
# restart and answer "Broken pipe". Usage: retry <command...>
retry() {
  local attempt
  for attempt in $(seq 30); do
    "$@" && return 0
    sleep 2
  done
  return 1
}
