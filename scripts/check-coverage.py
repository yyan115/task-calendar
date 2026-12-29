#!/usr/bin/env python3
"""Fails when a statement or a branch is run by no unit test.

Reads the XML reports of Kover, in the JaCoCo format, of the modules that are named, or of every
module with a report. The compiler writes code that no input can reach: a lone closing brace of an
exhaustive when, and the branches that Compose adds to composable functions, whose statements still
have to run. Other branches that no input reaches are allowed by name in
checks/coverage-allowances.json, each with its reason.
"""

import argparse
import json
import sys
import xml.etree.ElementTree as ET
from collections import Counter
from collections.abc import Iterator
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
REPORTS = "build/reports/kover/report*.xml"
#: A parameter that only composable functions take.
COMPOSER = "androidx/compose/runtime/Composer;"


def missed(element: ET.Element, kind: str) -> int:
    """Return how many of one kind an element leaves unrun."""
    found = element.find(f"counter[@type='{kind}']")
    return int(found.get("missed", "0")) if found is not None else 0


def composable_branches(package: ET.Element) -> Counter:
    """Return the unrun branches of composable functions, for each source file."""
    found = Counter()
    for owner in package.findall("class"):
        for method in owner.findall("method"):
            if COMPOSER in method.get("desc", ""):
                found[owner.get("sourcefilename")] += missed(method, "BRANCH")
    return found


def closing_braces(root: Path, name: str, source: ET.Element) -> int:
    """Return how many of the unrun lines hold nothing but a closing brace."""
    paths = sorted(root.glob(f"*/src/*/*/{name}"))
    if not paths:
        return 0
    text = paths[0].read_text().splitlines()
    return sum(
        1
        for line in source.findall("line")
        if line.get("ci") == "0" and text[int(line.get("nr", "0")) - 1].strip() == "}"
    )


def report_faults(root: Path, report: Path, allowances: dict) -> Iterator[str]:
    """Every source file of one report with code that no test runs."""
    for package in ET.parse(report).getroot().iter("package"):
        composable = composable_branches(package)
        for source in package.findall("sourcefile"):
            name = f"{package.get('name')}/{source.get('name')}"
            allowed = allowances.get(name, {}).get("branches", 0)
            lines = missed(source, "LINE") - closing_braces(root, name, source)
            branches = missed(source, "BRANCH") - composable[source.get("name")] - allowed
            if lines > 0:
                yield f"{name}: {lines} lines are run by no test"
            if branches > 0:
                yield f"{name}: {branches} branches are run by no test"


def faults(root: Path, modules: list[str], allowances: dict) -> Iterator[str]:
    """Every fault of the reports of the modules."""
    reports = []
    for module in modules or ["*"]:
        found = sorted(root.glob(f"{module}/{REPORTS}"))
        if not found:
            yield f"there is no coverage report of {module}"
        reports += found
    for report in reports:
        yield from report_faults(root, report, allowances)


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("modules", nargs="*")
    parser.add_argument("--root", type=Path, default=ROOT)
    arguments = parser.parse_args()
    allowances = json.loads((ROOT / "checks" / "coverage-allowances.json").read_text())
    problems = list(faults(arguments.root, arguments.modules, allowances))
    for problem in problems:
        print(problem)
    print(f"{len(problems)} coverage problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
