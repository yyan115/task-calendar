#!/usr/bin/env python3
"""Checks a version against VERSION and CHANGELOG.md, and prints its changelog section.

Usage: release-notes.py <version>
"""

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def main() -> None:
    """Check the version and print its notes."""
    version = sys.argv[1]
    if not re.fullmatch(r"\d{1,3}\.\d{1,3}\.\d{1,3}", version):
        sys.exit(f"Not a version number: {version}")
    current = (ROOT / "VERSION").read_text().strip()
    if version != current:
        sys.exit(f"VERSION holds {current}, not {version}")
    changelog = (ROOT / "CHANGELOG.md").read_text()
    match = re.search(
        rf"^## \[{re.escape(version)}\] - \d{{4}}-\d{{2}}-\d{{2}}\n(.*?)(?=^## \[|\Z)",
        changelog,
        re.MULTILINE | re.DOTALL,
    )
    if not match or not match.group(1).strip():
        sys.exit(f"CHANGELOG.md has no dated section for {version}")
    print(match.group(1).strip())


if __name__ == "__main__":
    main()
