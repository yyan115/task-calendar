#!/usr/bin/env bash
# Boots the CI emulator and waits until it is ready. Data is kept between boots.
set -euo pipefail
source "$(dirname "$0")/emulator-env.sh"

nohup "$ANDROID_HOME/emulator/emulator" -avd test -no-window -no-audio -no-boot-anim -no-snapshot -no-metrics \
  -gpu swiftshader_indirect -memory 3072 >>emulator.log 2>&1 &
emulator_pid=$!

booted() { [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; }

for _ in $(seq 300); do
  booted && break
  if ! kill -0 "$emulator_pid" 2>/dev/null; then
    tail -40 emulator.log >&2
    echo "The emulator exited" >&2
    exit 1
  fi
  sleep 2
done
booted || { tail -40 emulator.log >&2; echo "The emulator did not boot" >&2; exit 1; }

# Shortly after the first boot the system can restart its services once or twice, and every command
# that runs meanwhile fails. Wait until the system server and the compositor keep their process ids.
services() { adb shell 'pidof system_server surfaceflinger' 2>/dev/null | tr -d '\r'; }
for _ in $(seq 30); do
  first=$(services)
  sleep 10
  [ -n "$first" ] && [ "$first" = "$(services)" ] && adb shell pm path android >/dev/null 2>&1 && break
done

for scale in window_animation_scale transition_animation_scale animator_duration_scale; do
  retry adb shell settings put global "$scale" 0
done
# A busy emulator can report that a part of the system stopped responding. The report is a window
# that takes the focus from the app under test.
retry adb shell settings put global hide_error_dialogs 1
retry adb shell input keyevent KEYCODE_WAKEUP
retry adb shell wm dismiss-keyguard
