#!/usr/bin/env bash
# Checks the shell and Python scripts, the workflows and the Dockerfile. Runs on Linux x86_64.
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit
cd "$(dirname "$0")/.."

readonly ACTIONLINT_VERSION=1.7.12
readonly ACTIONLINT_SHA256=8aca8db96f1b94770f1b0d72b6dddcb1ebb8123cb3712530b08cc387b349a3d8
readonly SHELLCHECK_VERSION=0.12.0
readonly SHELLCHECK_SHA256=28827970d4166f58329182a0593f506ea54b40e34f18414ff43392baff9dc754
readonly GITLEAKS_VERSION=8.30.1
readonly GITLEAKS_SHA256=551f6fc83ea457d62a0d98237cbad105af8d557003051f41f3e7ca7b3f2470eb
readonly HADOLINT_VERSION=2.18.0
readonly HADOLINT_SHA256=5b4c1223c8490760ac79cc6993233a265c6f939ebd76c6abe86b4780b4753c68

tools=$(mktemp -d)
trap 'rm -rf "$tools"' EXIT

# Usage: fetch <url> <sha256> <file>
fetch() {
  curl -fsSL --retry 3 -o "$3" "$1"
  echo "$2  $3" | sha256sum --check --quiet
}

releases=https://github.com
fetch "${releases}/rhysd/actionlint/releases/download/v${ACTIONLINT_VERSION}/actionlint_${ACTIONLINT_VERSION}_linux_amd64.tar.gz" \
  "${ACTIONLINT_SHA256}" "${tools}/actionlint.tar.gz"
tar -xzf "${tools}/actionlint.tar.gz" -C "${tools}" actionlint
fetch "${releases}/koalaman/shellcheck/releases/download/v${SHELLCHECK_VERSION}/shellcheck-v${SHELLCHECK_VERSION}.linux.x86_64.tar.xz" \
  "${SHELLCHECK_SHA256}" "${tools}/shellcheck.tar.xz"
tar -xJf "${tools}/shellcheck.tar.xz" -C "${tools}" --strip-components=1 "shellcheck-v${SHELLCHECK_VERSION}/shellcheck"
fetch "${releases}/gitleaks/gitleaks/releases/download/v${GITLEAKS_VERSION}/gitleaks_${GITLEAKS_VERSION}_linux_x64.tar.gz" \
  "${GITLEAKS_SHA256}" "${tools}/gitleaks.tar.gz"
tar -xzf "${tools}/gitleaks.tar.gz" -C "${tools}" gitleaks
fetch "${releases}/hadolint/hadolint/releases/download/v${HADOLINT_VERSION}/hadolint-linux-x86_64" \
  "${HADOLINT_SHA256}" "${tools}/hadolint"
chmod +x "${tools}/hadolint"
python3 -m venv "${tools}/python"
"${tools}/python/bin/pip" install --quiet --require-hashes -r scripts/requirements.txt

status=0
run() {
  echo "== $1"
  shift
  "$@" || status=1
}
run shellcheck "${tools}/shellcheck" scripts/*.sh
run ruff "${tools}/python/bin/ruff" check scripts
run "ruff format" "${tools}/python/bin/ruff" format --check scripts
run actionlint "${tools}/actionlint"
run zizmor "${tools}/python/bin/zizmor" --pedantic --offline .github/workflows
run hadolint "${tools}/hadolint" Dockerfile
run gitleaks "${tools}/gitleaks" git --no-banner --redact
run dockerfile python3 scripts/check-dockerfile.py
run workflow-practices python3 scripts/check-workflows.py
run "planted faults" env "PATH=${tools}:${tools}/python/bin:${PATH}" \
  python3 scripts/check-faults.py scripts trees
exit "${status}"
