#!/usr/bin/env bash
# Boots the CI emulator and waits until it is ready. Data is kept between boots.
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit
source "$(dirname "$0")/emulator-env.sh"

booted() {
  local completed
  completed=$(timeout 30 "${ADB}" shell getprop sys.boot_completed 2>/dev/null || true)
  [[ "${completed//$'\r'/}" == 1 ]]
}

# Starts the emulator and waits ten minutes at most for it.
boot() {
  nohup "${ANDROID_HOME}/emulator/emulator" -avd test -no-window -no-audio -no-boot-anim -no-snapshot -no-metrics \
    -gpu swiftshader_indirect -memory 3072 >>emulator.log 2>&1 &
  local emulator_pid=$! end=$((SECONDS + 600))
  while [[ "${SECONDS}" -lt "${end}" ]]; do
    booted && return 0
    if ! kill -0 "${emulator_pid}" 2>/dev/null; then
      echo "The emulator exited" >&2
      return 1
    fi
    sleep 2
  done
  echo "The emulator did not boot in ten minutes" >&2
  return 1
}

# The emulator of a runner sometimes never finishes starting. It is started once more.
if ! boot; then
  tail -40 emulator.log >&2
  pkill -KILL -f 'qemu-system.*-avd test' || true
  timeout 30 "${ADB}" kill-server || true
  boot || { tail -40 emulator.log >&2; exit 1; }
fi

# Shortly after the first boot the system can restart its services once or twice.
wait_until_stable

for scale in window_animation_scale transition_animation_scale animator_duration_scale; do
  retry adb shell settings put global "${scale}" 0
done
retry adb shell input keyevent KEYCODE_WAKEUP
retry adb shell wm dismiss-keyguard
wait_for_keyboard
