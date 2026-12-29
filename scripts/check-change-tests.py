#!/usr/bin/env python3
"""Fails when a change does not bring its tests.

A change of the program brings a change of the tests, unless its description says why with a line
"Tests: none, <reason>". A change whose title starts with Fix always brings tests. A change does not
remove more assertions than it adds, unless it says why with "Assertions removed: <reason>".
The change is what the branch adds to the main branch. A fault holds it in the files "diff" and
"message".
"""

import argparse
import os
import re
import subprocess
import sys
from collections.abc import Iterator
from pathlib import Path

PROGRAM = re.compile(r"^(core|server|android)/src/(main|sync|standalone)/|^web/src/")
TESTS = re.compile(
    r"^(core|server|android)/src/(test\w*|sharedTest\w*|androidTest\w*)/|^web/(test|e2e)/"
)
ASSERTION = re.compile(r"(?<![\w])(?:assert\w*|expect\w*|verify\w*)\s*[(<{.]")
EXEMPT = re.compile(r"^Tests: none, \S+", re.MULTILINE)
REMOVED = re.compile(r"^Assertions removed: \S+", re.MULTILINE)


def git(root: Path, *arguments: str) -> str:
    """Return the output of git."""
    done = subprocess.run(
        ["git", "-C", str(root), *arguments], capture_output=True, text=True, check=True
    )
    return done.stdout


def change(root: Path) -> tuple[str, str]:
    """Return the diff of the change and its description."""
    if (root / "diff").is_file():
        return (root / "diff").read_text(), (root / "message").read_text()
    base = os.environ.get("BASE_SHA") or git(root, "merge-base", "origin/main", "HEAD").strip()
    if base == git(root, "rev-parse", "HEAD").strip():
        # On the main branch itself, the change is what its last merge added.
        base = git(root, "rev-parse", "HEAD^1").strip()
    diff = git(root, "diff", "--unified=0", "--find-renames", f"{base}...HEAD")
    title = os.environ.get("PR_TITLE")
    if title:
        return diff, f"{title}\n\n{os.environ.get('PR_BODY', '')}".replace("\r", "")
    return diff, git(root, "log", "-1", "--format=%B")


def changed_lines(diff: str) -> Iterator[tuple[str, str]]:
    """Each added or removed line, with the file that it belongs to."""
    path = ""
    for line in diff.splitlines():
        if line.startswith("diff --git "):
            path = line.rsplit(" b/", 1)[-1]
        elif line.startswith(("+", "-")) and not line.startswith(("+++", "---")):
            yield path, line


def change_faults(diff: str, message: str) -> Iterator[str]:
    """Every way in which the change lacks its tests."""
    lines = list(changed_lines(diff))
    program = any(PROGRAM.search(path) for path, _ in lines)
    tests = any(TESTS.search(path) for path, _ in lines)
    fix = message.startswith("Fix")
    if fix and not tests:
        yield "a fix brings a test"
    if program and not tests and not fix and not EXEMPT.search(message):
        yield "the program changes without its tests: add them, or a line 'Tests: none, <reason>'"
    counts = {"+": 0, "-": 0}
    for path, line in lines:
        if TESTS.search(path):
            counts[line[0]] += len(ASSERTION.findall(line))
    if counts["-"] > counts["+"] and not REMOVED.search(message):
        fewer = counts["-"] - counts["+"]
        yield f"{fewer} assertions fewer: add them, or a line 'Assertions removed: <reason>'"


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    diff, message = change(parser.parse_args().root)
    problems = list(change_faults(diff, message))
    for problem in problems:
        print(problem)
    print(f"{len(problems)} problems with the tests of the change")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
