#!/usr/bin/env bash
# Runs the screen rules on one screen size across both navigation types, three font sizes,
# light and dark, portrait and landscape: 24 configurations. The app and test APKs must be installed.
# Usage: layout-matrix.sh <small|phone|large|fold-closed|fold-open|tablet> <screenshot-folder>
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit
source "$(dirname "$0")/emulator-env.sh"

case "$1" in
  small) size=720x1280 density=320 ;;
  phone) size=1080x2400 density=420 ;;
  large) size=1344x2992 density=480 ;;
  fold-closed) size=1080x2092 density=420 ;;
  fold-open) size=2208x1840 density=420 ;;
  tablet) size=1600x2560 density=320 ;;
  *) echo "Unknown size $1" >&2; exit 2 ;;
esac
out=$2
mkdir -p "${out}"
runner=app.taskcalendar.test/androidx.test.runner.AndroidJUnitRunner
failed=0
broken=$(mktemp)

set_morning
adb shell wm size "${size}"
adb shell wm density "${density}"

for nav in gestural threebutton; do
  switch_navigation "${nav}"
  for font in 1.0 1.3 2.0; do
    adb shell settings put system font_scale "${font}"
    for night in no yes; do
      adb shell cmd uimode night "${night}" >/dev/null
      for rotation in 0 1; do
        # The window size that the test must see.
        if [[ "${rotation}" == 0 ]]; then width=${size%x*} height=${size#*x}; else width=${size#*x} height=${size%x*}; fi
        config="$1-${nav}-font${font}-night_${night}-rot${rotation}"
        # Pictures of a representative set. The rules run on every configuration.
        pictures=false
        [[ "${nav}" == gestural ]] && [[ "${font}" != 1.3 ]] && [[ "${rotation}" == 0 ]] && pictures=true
        [[ "${nav}" == threebutton ]] && [[ "${font}" == 1.0 ]] && [[ "${night}" == no ]] && pictures=true
        # The changes of the settings reach the apps as broadcasts.
        adb shell am wait-for-broadcast-idle >/dev/null
        result=$(adb shell am instrument -w -e class app.taskcalendar.ScreenRulesTest \
          -e config "${config}" -e screenshots "${pictures}" -e fontScale "${font}" -e night "${night}" -e nav "${nav}" \
          -e rotation "${rotation}" -e width "${width}" -e height "${height}" "${runner}" | tr -d '\r')
        if grep -qE '^OK \([0-9]+ tests?\)' <<<"${result}"; then
          echo "passed  ${config}"
        else
          echo "FAILED  ${config}"
          echo "${result}" | grep -vE '^\s+at (androidx|android|java|kotlin|kotlinx|org|com|libcore|dalvik)[.]' | head -60
          # A broken rule is reported as "<configuration> / <screen>: <rule>". Any other failure is an exception.
          echo "${result}" | sed -n "s|^.*${config} / ||p" >> "${broken}"
          echo "${result}" | grep -E '^[a-z][A-Za-z.]*(Error|Exception)' | grep -v " / " | cut -c1-300 >> "${broken}" || true
          failed=$((failed + 1))
        fi
      done
    done
  done
done

if adb shell run-as app.taskcalendar ls files/screens >/dev/null 2>&1; then
  adb exec-out run-as app.taskcalendar tar -C files/screens -cf - . | tar -C "${out}" -xf -
fi
# GitHub shows ten annotations for each step, so the rules broken in the most configurations come first.
sort "${broken}" | uniq -c | sort -rn | head -10 | while read -r count rule; do
  echo "::error title=Screen rules on $1::${rule//%/%25} (${count} of 24 configurations)"
done
echo "${failed} of 24 configurations failed"
[[ "${failed}" -eq 0 ]]
