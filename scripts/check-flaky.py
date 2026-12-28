#!/usr/bin/env python3
"""Fails when a test passed in one run and failed in another, of the same code.

Reads the JUnit reports of each run from a folder of its own.
"""

import argparse
import sys
import xml.etree.ElementTree as ET
from collections.abc import Iterator
from pathlib import Path


def results(run: Path) -> Iterator[tuple[str, bool]]:
    """Return each test of a run and whether it passed."""
    for report in sorted(run.rglob("*.xml")):
        for case in ET.parse(report).getroot().iter("testcase"):
            failed = any(child.tag in {"failure", "error"} for child in case)
            if not any(child.tag == "skipped" for child in case):
                yield f"{case.get('classname')}.{case.get('name')}", not failed


def faults(root: Path) -> Iterator[str]:
    """Every test whose result changed between runs, or that always failed."""
    runs = sorted(path for path in root.iterdir() if path.is_dir())
    seen: dict[str, set[bool]] = {}
    for run in runs:
        for name, passed in results(run):
            seen.setdefault(name, set()).add(passed)
    if len(runs) < 2 or not seen:  # noqa: PLR2004 - one run cannot show a change
        yield "the tests were not run more than once"
    for name, outcomes in sorted(seen.items()):
        if len(outcomes) > 1:
            yield f"flaky test: {name}"
        elif False in outcomes:
            yield f"failing test: {name}"


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, required=True)
    problems = list(faults(parser.parse_args().root))
    for problem in problems:
        print(problem)
    print(f"{len(problems)} test stability problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
