#!/usr/bin/env python3
"""Fails when a screen differs from the main branch and the description does not say so.

The folders "before" and "after" hold the pictures of the main branch and of the change. A line
"Screens changed: <what and why>" in the description accepts the differences. The description is
taken from PR_BODY, and a fault holds it in the file "message".
"""

import argparse
import os
import re
import sys
from collections.abc import Iterator
from pathlib import Path

EXPECTED = re.compile(r"^Screens changed: \S+", re.MULTILINE)


def differences(before: Path, after: Path) -> Iterator[str]:
    """Each picture that is new, gone or not the same."""
    old = {picture.name: picture for picture in before.glob("*.png")}
    new = {picture.name: picture for picture in after.glob("*.png")}
    if not old or not new:
        yield "no pictures were taken"
    for name in sorted(old.keys() | new.keys()):
        if name not in old:
            yield f"new screen: {name}"
        elif name not in new:
            yield f"screen is gone: {name}"
        elif old[name].read_bytes() != new[name].read_bytes():
            yield f"screen differs: {name}"


def main() -> None:
    """Compare the two folders."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path())
    root = parser.parse_args().root
    stand_in = root / "message"
    message = stand_in.read_text() if stand_in.is_file() else os.environ.get("PR_BODY", "")
    found = list(differences(root / "before", root / "after"))
    for difference in found:
        print(difference)
    if found and EXPECTED.search(message.replace("\r", "")):
        print("the description says why the screens changed")
        found = []
    print(f"{len(found)} screen problems")
    sys.exit(1 if found else 0)


if __name__ == "__main__":
    main()
