#!/usr/bin/env bash
# Runs the screen rules on a phone in every palette, in light, dark and dark on black. The app and
# test APKs must be installed. Usage: theme-matrix.sh <screenshot-folder>
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit
source "$(dirname "$0")/emulator-env.sh"

out=$1
mkdir -p "${out}"
runner=app.taskcalendar.test/androidx.test.runner.AndroidJUnitRunner
failed=0
total=0

set_morning
adb shell wm size 1080x2400
adb shell wm density 420
switch_navigation gestural
adb shell settings put system font_scale 1.0

for palette in navy indigo forest rose graphite dynamic; do
  for variant in light dark black; do
    night=yes black=false
    [[ "${variant}" == light ]] && night=no
    [[ "${variant}" == black ]] && black=true
    adb shell cmd uimode night "${night}" >/dev/null
    config="themes-${palette}-${variant}"
    # The change of the night mode reaches the apps as a broadcast.
    adb shell am wait-for-broadcast-idle >/dev/null
    total=$((total + 1))
    result=$(adb shell am instrument -w -e class app.taskcalendar.ScreenRulesTest \
      -e config "${config}" -e screenshots true -e fontScale 1.0 -e night "${night}" -e nav gestural \
      -e rotation 0 -e width 1080 -e height 2400 -e palette "${palette}" -e black "${black}" "${runner}" | tr -d '\r')
    if grep -qE '^OK \([0-9]+ tests?\)' <<<"${result}"; then
      echo "passed  ${config}"
    else
      echo "FAILED  ${config}"
      echo "${result}" | grep -vE '^\s+at (androidx|android|java|kotlin|kotlinx|org|com|libcore|dalvik)[.]' | head -60
      failed=$((failed + 1))
    fi
  done
done

if adb shell run-as app.taskcalendar ls files/screens >/dev/null 2>&1; then
  adb exec-out run-as app.taskcalendar tar -C files/screens -cf - . | tar -C "${out}" -xf -
fi
echo "${failed} of ${total} configurations failed"
[[ "${failed}" -eq 0 ]]
