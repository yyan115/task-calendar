#!/usr/bin/env bash
# Boots the CI emulator and waits until it is ready. Data is kept between boots.
set -euo pipefail
export PATH="$ANDROID_HOME/platform-tools:$PATH"

nohup "$ANDROID_HOME/emulator/emulator" -avd test -no-window -no-audio -no-boot-anim -no-snapshot -no-metrics \
  -gpu swiftshader_indirect -memory 3072 >>emulator.log 2>&1 &

timeout 300 adb wait-for-device
for _ in $(seq 300); do
  [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break
  sleep 2
done
[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]

for scale in window_animation_scale transition_animation_scale animator_duration_scale; do
  adb shell settings put global "$scale" 0
done
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
