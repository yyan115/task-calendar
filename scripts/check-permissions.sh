#!/usr/bin/env bash
# Checks whether an APK can use the network. Usage: check-permissions.sh <apk> <none|internet>
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit

apk=$1
expected=$2
build_tools=$(find "${ANDROID_HOME:?}/build-tools" -mindepth 1 -maxdepth 1 | sort -V | tail -1)
permissions=$("${build_tools}/aapt2" dump permissions "${apk}")
grep -q "package: app.taskcalendar" <<<"${permissions}" || { echo "Could not read ${apk}" >&2; exit 1; }
if grep -q "android.permission.INTERNET" <<<"${permissions}"; then actual=internet; else actual=none; fi
if [[ "${actual}" != "${expected}" ]]; then
  echo "${apk}: network permission is '${actual}', expected '${expected}'" >&2
  exit 1
fi
echo "${apk}: network permission is '${actual}'"
