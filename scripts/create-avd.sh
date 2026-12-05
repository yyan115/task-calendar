#!/usr/bin/env bash
# Creates the emulator used on CI. Usage: create-avd.sh <api-level>
set -euo pipefail

image="system-images;android-$1;google_apis;x86_64"
tools="$ANDROID_HOME/cmdline-tools/latest/bin"
yes | "$tools/sdkmanager" --licenses >/dev/null || true
"$tools/sdkmanager" platform-tools emulator "$image" >/dev/null
echo no | "$tools/avdmanager" create avd --force --name test --package "$image" --device pixel_6
