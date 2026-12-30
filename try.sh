#!/usr/bin/env bash
set -euo pipefail
source scripts/emulator-env.sh
reaches_server && echo "reached at start"
adb shell cmd connectivity airplane-mode enable
sleep 5
reaches_server || echo "not reached in flight mode"
adb shell cmd connectivity airplane-mode disable
wait_for_server && echo "reached after flight mode"
adb shell svc wifi disable
adb shell svc data disable
sleep 5
wait_for_server && echo "reached after wifi was off"
scripts/run-app-tests.sh gestural app.taskcalendar.StateTest
echo "app tests ran"
