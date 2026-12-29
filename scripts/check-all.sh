#!/usr/bin/env bash
# Runs every check that needs no device, as the CI does. The device, layout, theme and performance
# checks need an emulator; scripts/run-app-tests.sh runs them on a connected one.
#
# Not run here: branches, nightly, reports and repository-settings read GitHub; benchmarks reads the
# results of a device; flaky reads repeated runs; fix runs on the branch of a fix; reproducible
# compares two release builds (scripts/check-reproducible.sh); scorecard reads GitHub; screens
# compares pictures with the main branch (scripts/take-screens.sh); vulnerabilities needs the network.
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit
cd "$(dirname "$0")/.."

for check in android-build assertions build build-files colours compose-api constructs crypto layers manifest \
  readme repository requirements resources security-docs size standards tests version viewmodels \
  wording workflows commits change-size change-tests; do
  python3 "scripts/check-${check}.py"
done
python3 scripts/check-faults.py trees kotlin lint web
scripts/check-scripts.sh
./gradlew ktlintCheck detekt lint :core:koverXmlReport :server:koverXmlReport :android:koverXmlReportApp
python3 scripts/check-coverage.py core server android
./gradlew :core:mutationTest
python3 scripts/check-mutations.py
python3 scripts/check-dockerfile.py
(cd web && npm ci && npm run lint && npm test)
