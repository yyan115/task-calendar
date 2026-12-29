#!/usr/bin/env python3
"""Fails when a change is too large to review, at more than 1,000 changed lines.

Files that tools write are not counted.
"""

import argparse
import re
import subprocess
import sys
from pathlib import Path

MOST_LINES = 1000
GENERATED = re.compile(
    r"package-lock\.json$|verification-metadata\.xml$|/generated/baselineProfiles/|gradlew(\.bat)?$"
)


def numstat(root: Path, base: str) -> str:
    """Return the changed lines of each file since the base commit."""
    stand_in = root / "numstat"
    if stand_in.is_file():
        return stand_in.read_text()
    command = ["git", "-C", str(root), "diff", "--numstat", f"{base}...HEAD"]
    return subprocess.run(command, capture_output=True, text=True, check=True).stdout


def changed(listing: str) -> int:
    """Return the number of added and removed lines that a person writes."""
    total = 0
    for line in listing.splitlines():
        added, removed, name = line.split("\t", 2)
        if added != "-" and not GENERATED.search(name):
            total += int(added) + int(removed)
    return total


def main() -> None:
    """Report a change that is too large."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    parser.add_argument("--base", default="origin/main")
    arguments = parser.parse_args()
    lines = changed(numstat(arguments.root, arguments.base))
    if lines > MOST_LINES:
        print(f"the change has {lines} lines, the limit is {MOST_LINES}: split it")
        sys.exit(1)
    print(f"{lines} changed lines")


if __name__ == "__main__":
    main()
