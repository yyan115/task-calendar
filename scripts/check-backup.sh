#!/usr/bin/env bash
# The calendar and the sign-in come back from an encrypted backup after the app is installed anew.
# Needs the test server.
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit
source "$(dirname "$0")/emulator-env.sh"
source "$(dirname "$0")/device-lib.sh"

readonly TRANSPORT=com.android.localtransport/.LocalTransport
ui() { python3 "$(dirname "$0")/ui.py" "$@"; }

# On a fresh emulator the system can stop its own restore agent while it clears the app, and still
# report success. The restored settings show whether the restore ran.
restore() {
  # The local transport keeps one set of backups, with the token 1.
  adb shell bmgr restore 1 "${pkg}"
  adb shell run-as "${pkg}" test -f shared_prefs/settings.xml
}

# Only the restore below brings data back. Android would also restore on its own at every install,
# at a moment of its choosing.
adb shell bmgr autorestore false >/dev/null

step "Add an entry and sign in to the server"
# The checks before this one switch flight mode and the battery saver on and off.
wait_for_server || fail "the device does not reach the server"
fresh_install allowed
level=$(api_level)
# Android 17 asks before an app reaches the local network.
if [[ "${level}" -ge 37 ]]; then adb shell pm grant "${pkg}" android.permission.ACCESS_LOCAL_NETWORK; fi
seed BackedUp TASK 3600 >/dev/null
adb shell am start -W -n "${pkg}/.ui.MainActivity" >/dev/null
ui tap Settings
ui tap Server
ui tap Address
ui type http://10.0.2.2:8080
ui tap Password
ui type test-password
ui tap "Sign in"
# A password manager may ask to keep the password. Back closes the question.
sleep 3
found=$(adb shell dumpsys activity activities | grep -E 'ResumedActivity')
if ! grep -q "${pkg}" <<<"${found}"; then adb shell input keyevent KEYCODE_BACK; fi
ui expect "Sign out"

step "Back up, as the encrypted backup of a phone with a screen lock"
adb shell bmgr enable true >/dev/null
adb shell bmgr transport "${TRANSPORT}" >/dev/null
# A backup of an earlier run would be restored by the installations before this one.
adb shell bmgr wipe "${TRANSPORT}" "${pkg}" >/dev/null
adb shell settings put secure backup_local_transport_parameters 'is_encrypted=true'
result=$(adb shell bmgr backupnow "${pkg}")
grep -q "Package ${pkg} with result: Success" <<<"${result}" || fail "no backup: ${result}"

step "Install anew and restore"
adb uninstall "${pkg}" >/dev/null
adb install "${apk}" >/dev/null
retry restore || fail "the backup was not restored"
adb shell am start -W -n "${pkg}/.ui.MainActivity" >/dev/null

step "The entry and the sign-in are back"
ui tap Schedule
ui expect BackedUp
ui tap Settings
ui tap Server
ui expect "Sign out"

adb shell settings delete secure backup_local_transport_parameters >/dev/null
echo "Backup check passed"
