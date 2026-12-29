#!/usr/bin/env bash
# Builds the artifacts of a release twice from nothing and compares them.
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit

work=$(mktemp -d)

# Usage: build <list of checksums>
build() {
  ./gradlew --no-build-cache clean :server:distZip :android:assembleStandaloneRelease :android:assembleSyncRelease
  (cd web && npm ci && npm run build)
  find server/build/distributions android/build/outputs/apk web/dist -type f \
    \( -name '*.zip' -o -name '*.apk' -o -path 'web/dist/*' \) -print0 | sort -z | xargs -0 sha256sum >"$1"
}

build "${work}/first"
build "${work}/second"
python3 scripts/check-reproducible.py --root "${work}"
