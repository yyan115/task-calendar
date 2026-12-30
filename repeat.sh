#!/usr/bin/env bash
source scripts/emulator-env.sh
for i in 1 2 3 4 5; do
  adb logcat -c
  adb logcat -G 16M
  if timeout 15m scripts/run-app-tests.sh gestural; then
    echo "$i passed"
  else
    echo "$i failed"
    adb logcat -d -s TestRunner > "out/runner-$i.txt"
    adb logcat -d > "out/logcat-$i.txt"
    adb shell dumpsys activity activities > "out/activities-$i.txt"
    adb shell ps -A > "out/ps-$i.txt"
    adb exec-out screencap -p > "out/screen-$i.png"
    adb shell kill -3 "$(adb shell pidof app.taskcalendar)"
    sleep 10
    adb logcat -d > "out/logcat-$i-threads.txt"
    break
  fi
done
