#!/usr/bin/env bash
# Creates the emulator used on CI. Usage: create-avd.sh <api-level>
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit
source "$(dirname "$0")/emulator-env.sh"

image="system-images;android-$1;google_apis;x86_64"
tools="${ANDROID_HOME}/cmdline-tools/latest/bin"
yes | "${tools}/sdkmanager" --licenses >/dev/null || true

# A download from the SDK server sometimes arrives damaged. It is fetched again, at most twice.
install_sdk() {
  local attempt
  for attempt in 1 2 3; do
    "${tools}/sdkmanager" platform-tools emulator "${image}" >/dev/null && return 0
    rm -rf "${ANDROID_HOME:?}/.temp" "${ANDROID_HOME:?}/.downloadIntermediates"
    sleep "$((attempt * 10))"
  done
  return 1
}
install_sdk
mkdir -p "${ANDROID_AVD_HOME}"
echo no | "${tools}/avdmanager" create avd --force --name test --package "${image}" --device pixel_6

# The data partition of some system images is under 1 GB, which the app and its tests fill. The emulator
# needs 20% more free space than the size, and some runners have only 3.6 GB.
config="${ANDROID_AVD_HOME}/test.avd/config.ini"
sed -i '/^disk.dataPartition.size/d' "${config}"
echo "disk.dataPartition.size=2G" >>"${config}"
