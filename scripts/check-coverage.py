#!/usr/bin/env python3
"""Fails when a statement or a branch is run by no unit test.

Reads the XML reports of Kover, in the JaCoCo format. The branches that the compiler writes and no
input can reach are allowed by name in checks/coverage-allowances.json, each with its reason.
"""

import argparse
import json
import sys
import xml.etree.ElementTree as ET
from collections.abc import Iterator
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
REPORTS = "*/build/reports/kover/report.xml"


def missed(element: ET.Element, kind: str) -> int:
    """Return how many of one kind a source file leaves unrun."""
    found = element.find(f"counter[@type='{kind}']")
    return int(found.get("missed", "0")) if found is not None else 0


def faults(root: Path, allowances: dict) -> Iterator[str]:
    """Every source file with code that no test runs."""
    reports = sorted(root.glob(REPORTS))
    if not reports:
        yield "there is no coverage report"
    for report in reports:
        for package in ET.parse(report).getroot().iter("package"):
            for source in package.findall("sourcefile"):
                name = f"{package.get('name')}/{source.get('name')}"
                allowed = allowances.get(name, {}).get("branches", 0)
                lines, branches = missed(source, "LINE"), missed(source, "BRANCH")
                if lines:
                    yield f"{name}: {lines} lines are run by no test"
                if branches > allowed:
                    yield f"{name}: {branches - allowed} branches are run by no test"


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=ROOT)
    allowances = json.loads((ROOT / "checks" / "coverage-allowances.json").read_text())
    problems = list(faults(parser.parse_args().root, allowances))
    for problem in problems:
        print(problem)
    print(f"{len(problems)} coverage problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
