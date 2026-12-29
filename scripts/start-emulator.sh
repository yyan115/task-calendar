#!/usr/bin/env bash
# Boots the CI emulator and waits until it is ready. Data is kept between boots.
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit
source "$(dirname "$0")/emulator-env.sh"

nohup "${ANDROID_HOME}/emulator/emulator" -avd test -no-window -no-audio -no-boot-anim -no-snapshot -no-metrics \
  -gpu swiftshader_indirect -memory 3072 >>emulator.log 2>&1 &
emulator_pid=$!

booted() {
  local completed
  # A device that is half gone can leave adb waiting without end.
  completed=$(timeout 30 adb shell getprop sys.boot_completed 2>/dev/null || true)
  [[ "${completed//$'\r'/}" == 1 ]]
}

for _ in $(seq 300); do
  booted && break
  if ! kill -0 "${emulator_pid}" 2>/dev/null; then
    tail -40 emulator.log >&2
    echo "The emulator exited" >&2
    exit 1
  fi
  sleep 2
done
booted || { tail -40 emulator.log >&2; echo "The emulator did not boot" >&2; exit 1; }

# Shortly after the first boot the system can restart its services once or twice.
wait_until_stable

for scale in window_animation_scale transition_animation_scale animator_duration_scale; do
  retry adb shell settings put global "${scale}" 0
done
retry adb shell input keyevent KEYCODE_WAKEUP
retry adb shell wm dismiss-keyguard
wait_for_keyboard
