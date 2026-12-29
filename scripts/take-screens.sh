#!/usr/bin/env bash
# Takes pictures of the screens of the main branch and of this tree, into before/ and after/.
# Usage: take-screens.sh <tree-of-the-main-branch>
set -euo pipefail
shopt -s inherit_errexit

base=$(realpath "$1")
head=$(pwd)
# Both versions are pictured at the same hour of the same day, far from midnight.
hour=$(date -u +%-H)
offset=$(((hour - 10 + 36) % 24 - 12))
TZ=$(printf 'Etc/GMT%+d' "${offset}")
export TZ

# A main branch without this script has no pictures to take, so it uses the ones of this tree.
if [[ ! -f "${base}/scripts/take-screens.sh" ]]; then
  cp web/e2e/screens.spec.ts "${base}/web/e2e/"
  cp android/src/test/java/app/taskcalendar/ScreenPicturesTest.kt \
    "${base}/android/src/test/java/app/taskcalendar/"
fi

take() {
  local tree=$1 pictures=$2 data server
  mkdir -p "${pictures}"
  cd "${tree}"
  # The pictures are no declared output of the test, so it runs even when its result is cached.
  ./gradlew :server:installDist :android:testStandaloneDebugUnitTest --tests '*ScreenPicturesTest' --rerun
  cp android/build/screens/*.png "${pictures}/"
  cd web
  npm ci
  npm run build
  npx playwright install chromium webkit
  data=$(mktemp -d)
  APP_PASSWORD=test-password DATA_DIR="${data}" WEB_DIR="${PWD}/dist" \
    ../server/build/install/server/bin/server >"${data}/server.log" 2>&1 &
  server=$!
  curl -fsS --retry 30 --retry-delay 1 --retry-connrefused http://localhost:8080/api/health >/dev/null
  npx playwright test screens.spec.ts --grep 'complete and accessible|empty calendar' \
    --project=chromium --project=android-phone --project=iphone --project=tablet
  kill "${server}"
  wait "${server}" || true
  cp screens/*.png "${pictures}/"
  cd "${head}"
}

take "${base}" "${head}/before"
take "${head}" "${head}/after"
