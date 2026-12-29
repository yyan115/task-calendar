#!/usr/bin/env bash
# Measures the app of this commit, and of a base commit, on the running emulator.
# Usage: benchmark.sh <base commit>
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit
cd "$(dirname "$0")/.."
base=$1
results=${PWD}/bench

# Usage: measure <checkout> <folder for the results>
measure() {
  local arguments=-Pandroid.testInstrumentationRunnerArguments
  "$1/gradlew" -p "$1" :benchmark:connectedStandaloneBenchmarkReleaseAndroidTest \
    "${arguments}.androidx.benchmark.suppressErrors=EMULATOR,LOW-BATTERY" \
    "${arguments}.class=app.taskcalendar.benchmark.AppBenchmark"
  mkdir -p "$2"
  find "$1/benchmark/build/outputs" -name '*benchmarkData.json' -exec cp {} "$2/" \;
}

measure "${PWD}" "${results}/head"
if git cat-file -e "${base}:benchmark/build.gradle.kts" 2>/dev/null; then
  checkout=$(mktemp -d)/base
  git worktree add --detach "${checkout}" "${base}"
  measure "${checkout}" "${results}/base"
else
  echo "The base commit has no benchmark yet"
fi
