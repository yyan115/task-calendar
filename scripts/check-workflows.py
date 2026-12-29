#!/usr/bin/env python3
"""Fails when a workflow misses a practice of the build and release standards.

These are the practices that zizmor does not check: what SLSA, DORA, the GitHub and Gradle guides
and the badge criteria ask of CI and releases.
"""

import argparse
import re
import sys
from collections.abc import Iterator
from pathlib import Path

WORKFLOWS = ".github/workflows"
RELEASE = "release.yml"
CI = "ci.yml"
JOB = re.compile(r"^  ([\w-]+):\s*$", re.MULTILINE)
TEST_COMMANDS = re.compile(
    r":test\b|npm run e2e|run-app-tests|layout-matrix|theme-matrix|check-compose|upgrade\.sh"
)
KEEPS_REPORTS = re.compile(r"if: (failure|always)\(\)\s*\n\s*uses: actions/upload-artifact@")
#: A permission with which a workflow could approve or change a pull request.
CHANGES_PULL_REQUESTS = re.compile(r"^\s+pull-requests:\s*write\b", re.MULTILINE)
#: A variable that takes a value decoded from a secret.
DECODED = re.compile(
    r"\b(\w+)=\$\([^)]*(SECRET|TOKEN|PASSWORD|KEY|BASE64)[^)]*(base64 (-d|--decode)|jq )[^)]*\)"
)

#: What the release workflow must hold, and the problem when it does not.
RELEASE_NEEDS = (
    (r"attest-build-provenance@", "the release attests no artifacts"),
    (r"gh attestation verify", "the release does not verify its attestation"),
    (r"\.intoto\.jsonl", "the release publishes no provenance"),
    (r"\.spdx\.json", "the release publishes no software bill of materials"),
    (r"SHA256SUMS", "the release publishes no checksums"),
    (
        r"notes:\s*\n\s+description:[^\n]*\n\s+required: true",
        "the release requires no written notes",
    ),
    (r"\^Security:", "the release notes are not asked about security fixes"),
    (r"check-runs", "the release does not require that every check passed"),
)
#: What the release workflow must not hold.
RELEASE_REFUSES = (
    (r"^\s+cache:", "the release uses a cache"),
    (r"--generate-notes", "the release requires no written notes"),
    (r"runs-on:(?!\s*ubuntu-)", "the release runs on a runner that GitHub does not host"),
)


def jobs(source: str) -> Iterator[tuple[str, str]]:
    """Each job of a workflow with its text."""
    body = source.partition("\njobs:\n")[2]
    found = list(JOB.finditer(body))
    for index, job in enumerate(found):
        end = found[index + 1].start() if index + 1 < len(found) else len(body)
        yield job.group(1), body[job.start() : end]


def any_faults(name: str, source: str) -> Iterator[str]:
    """Practices of every workflow."""
    if CHANGES_PULL_REQUESTS.search(source):
        yield f"{name}: a workflow may approve or change pull requests"
    for job, text in jobs(source):
        if "timeout-minutes:" not in text:
            yield f"{name}: the job {job} has no time limit"
    if "fromJSON(secrets." in source:
        yield f"{name}: structured data is used as a secret"
    for found in DECODED.finditer(source):
        if f"::add-mask::${{{found.group(1)}}}" not in source:
            yield f"{name}: the value {found.group(1)} decoded from a secret is not masked"


def release_faults(source: str) -> Iterator[str]:
    """Practices of the release."""
    for pattern, problem in RELEASE_NEEDS:
        if not re.search(pattern, source):
            yield f"{RELEASE}: {problem}"
    for pattern, problem in RELEASE_REFUSES:
        if re.search(pattern, source, re.MULTILINE):
            yield f"{RELEASE}: {problem}"


def ci_faults(source: str) -> Iterator[str]:
    """Practices of the checks on every change."""
    if "gradle/actions/wrapper-validation@" not in source:
        yield f"{CI}: the Gradle wrapper is not validated"
    for job, text in jobs(source):
        if TEST_COMMANDS.search(text) and not KEEPS_REPORTS.search(text):
            yield f"{CI}: the job {job} keeps no reports when it fails"


def faults(root: Path) -> Iterator[str]:
    """Every fault of the workflows."""
    for path in sorted((root / WORKFLOWS).glob("*.yml")):
        source = path.read_text()
        yield from any_faults(path.name, source)
        if path.name == RELEASE:
            yield from release_faults(source)
        if path.name == CI:
            yield from ci_faults(source)


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    problems = list(faults(parser.parse_args().root))
    for problem in problems:
        print(problem)
    print(f"{len(problems)} workflow problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
