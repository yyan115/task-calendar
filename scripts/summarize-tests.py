#!/usr/bin/env python3
"""Prints each test result found under the given directories.

Fails when no test ran, or when any test failed or was skipped.
Usage: summarize-tests.py <directory>...
"""

import sys
import xml.etree.ElementTree as ET
from pathlib import Path


def main() -> None:
    """Print each result, and fail on none, a failure or a skip."""
    total = failed = skipped = 0
    for directory in sys.argv[1:]:
        for report in sorted(Path(directory).rglob("TEST-*.xml")):
            for case in ET.parse(report).getroot().iter("testcase"):
                total += 1
                state = "passed"
                if case.find("failure") is not None or case.find("error") is not None:
                    state = "FAILED"
                    failed += 1
                elif case.find("skipped") is not None:
                    state = "SKIPPED"
                    skipped += 1
                suite = case.get("classname", "").rsplit(".", 1)[-1]
                print(f"{state:7}  {suite}: {case.get('name')}")
    print(f"{total} tests, {failed} failed, {skipped} skipped")
    sys.exit(1 if total == 0 or failed or skipped else 0)


if __name__ == "__main__":
    main()
