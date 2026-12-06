# Shared by the emulator scripts. avdmanager and the emulator must agree on where the AVD is.
export ANDROID_AVD_HOME="${ANDROID_AVD_HOME:-$HOME/.android/avd}"
export PATH="$ANDROID_HOME/platform-tools:$PATH"

# Ten in the morning of the current day, so that a run does not pass midnight and change "today".
set_morning() {
  adb shell settings put global auto_time 0
  adb shell settings put global auto_time_zone 0
  adb shell cmd alarm set-timezone UTC >/dev/null
  adb shell cmd alarm set-time "$(date -u -d "$(date -u +%F) 10:00:00" +%s)000" >/dev/null
}

# The real time again. A restart returns to it, so checks that restart must start from it.
restore_clock() {
  adb shell cmd alarm set-time "$(date -u +%s)000" >/dev/null
}
