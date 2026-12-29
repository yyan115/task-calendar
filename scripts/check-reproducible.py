#!/usr/bin/env python3
"""Fails when two builds of the same source give different files.

Takes two lists of checksums, as sha256sum writes them, of the artifacts of two clean builds.
A fault holds the two lists in the files "first" and "second".
"""

import argparse
import sys
from collections.abc import Iterator
from pathlib import Path


def checksums(listed: Path) -> dict[str, str]:
    """Return the checksum of each file of a list."""
    lines = [line.split(maxsplit=1) for line in listed.read_text().splitlines() if line.strip()]
    return {name: digest for digest, name in lines}


def differences(first: Path, second: Path) -> Iterator[str]:
    """Every artifact that is missing from a build or differs between the builds."""
    before, after = checksums(first), checksums(second)
    if not before:
        yield "no artifact was built"
    for name in sorted(before.keys() | after.keys()):
        if before.get(name) != after.get(name):
            yield f"{name} differs between two builds of the same source"


def main() -> None:
    """Compare the two lists of a folder."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, required=True)
    root = parser.parse_args().root
    problems = list(differences(root / "first", root / "second"))
    for problem in problems:
        print(problem)
    print(f"{len(problems)} differences between the builds")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
