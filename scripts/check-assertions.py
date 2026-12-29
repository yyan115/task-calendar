#!/usr/bin/env python3
"""Fails when the rules and the server assert less than before, or assert what cannot fail.

The floor in checks/assertion-floor.json is the number of assertions for each 100 functions. It only
rises.
"""

import argparse
import json
import re
import sys
from collections.abc import Iterator
from pathlib import Path

from kotlin_source import blank

MODULES = ("core/src/main", "server/src/main")
FUNCTION = re.compile(r"\bfun\b")
ASSERTION = re.compile(r"\b(require|requireNotNull|check|checkNotNull)\s*[({]|\berror\s*\(")
EMPTY = re.compile(r"\b(require|check)\s*\(\s*true\s*\)")
HUNDRED = 100


def sources(root: Path) -> Iterator[tuple[Path, str]]:
    """Each source file of the modules, without its comments and texts."""
    for module in MODULES:
        for path in sorted((root / module).rglob("*.kt")):
            yield path.relative_to(root), blank(path.read_text())[1]


def faults(root: Path) -> Iterator[str]:
    """Every fault of the assertions."""
    settings = json.loads((root / "checks/assertion-floor.json").read_text())
    floor = settings["least for 100 functions"]
    functions = assertions = 0
    for path, code in sources(root):
        functions += len(FUNCTION.findall(code))
        assertions += len(ASSERTION.findall(code))
        for _ in EMPTY.finditer(code):
            yield f"{path}: an assertion that cannot fail"
    density = assertions * HUNDRED // max(functions, 1)
    if density < floor:
        yield f"{density} assertions for 100 functions, at least {floor} are needed"


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    problems = list(faults(parser.parse_args().root))
    for problem in problems:
        print(problem)
    print(f"{len(problems)} assertion problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
