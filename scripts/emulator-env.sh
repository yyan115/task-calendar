# shellcheck shell=bash
# Shared by the emulator scripts. avdmanager and the emulator must agree on where the AVD is.
export ANDROID_AVD_HOME="${ANDROID_AVD_HOME:-${HOME}/.android/avd}"
export PATH="${ANDROID_HOME:?}/platform-tools:${PATH}"

# An emulator that stops answering can leave adb waiting without end, so every call has a limit.
# The longest calls run a set of screen tests.
ADB="${ANDROID_HOME}/platform-tools/adb"
adb() { timeout 900 "${ADB}" "$@"; }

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

# The process ids of the system server and the compositor, or nothing while they are away.
services() { adb shell 'pidof system_server surfaceflinger' 2>/dev/null | tr -d '\r' || true; }

# The first boot and a change of the navigation bar restart parts of the system, and every command
# that runs meanwhile fails. Waits until the services keep their process ids.
wait_until_stable() {
  local first second end=$((SECONDS + 600))
  while [[ "${SECONDS}" -lt "${end}" ]]; do
    timeout 120 "${ADB}" wait-for-device || break
    first=$(services)
    sleep 10
    second=$(services)
    [[ -n "${first}" && "${first}" == "${second}" ]] && adb shell pm path android >/dev/null 2>&1 && return 0
  done
  echo "The device did not settle" >&2
  return 1
}

# The keyboard registers its layouts a while after the first boot, and each registration starts the
# open activity again. Waits until none has come for a quarter of a minute, or none comes at all.
wait_for_keyboard() {
  local attempt first second
  for attempt in $(seq 20); do
    first=$(adb logcat -d -b all -s InputReader:I | grep KEYBOARD_LAYOUTS | tail -1 || true)
    sleep 15
    second=$(adb logcat -d -b all -s InputReader:I | grep KEYBOARD_LAYOUTS | tail -1 || true)
    [[ "${first}" == "${second}" ]] && [[ -n "${first}" || "${attempt}" -ge 8 ]] && return 0
  done
  echo "The keyboard did not settle" >&2
  return 1
}

# Usage: switch_navigation <gestural|threebutton>
switch_navigation() {
  adb shell cmd overlay enable-exclusive --category "com.android.internal.systemui.navbar.$1"
  wait_until_stable
}

# What is known about a device that stopped answering.
report_device() {
  adb devices -l >&2 || true
  pgrep -af qemu-system >&2 || echo "The emulator process is gone" >&2
  { sudo -n dmesg 2>/dev/null || true; } | grep -iE 'out of memory|killed process' | tail -5 >&2 || true
}

# Whether the test server on the host answers from the device.
reaches_server() {
  local answer
  answer=$(adb shell "printf 'GET /api/health HTTP/1.0\r\n\r\n' | toybox nc -w 5 10.0.2.2 8080" 2>/dev/null || true)
  [[ "${answer}" == *'"ok"'* ]]
}

# After flight mode or a restart the emulator does not always join its network again. Waits until the
# server answers, and starts Wi-Fi anew while it does not.
wait_for_server() {
  for _ in $(seq 5); do
    for _ in $(seq 10); do
      reaches_server && return 0
      sleep 2
    done
    echo "The device does not reach the test server, starting Wi-Fi anew" >&2
    adb shell svc wifi disable
    sleep 2
    adb shell svc wifi enable
  done
  return 1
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
