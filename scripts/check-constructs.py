#!/usr/bin/env python3
"""Fails on constructs that no linter of these languages rejects.

A loop needs a bound that can be read from the code, so while and do loops are refused. The one
exception is a loop that is meant to run for ever: while (true) without a way out. A function of
a shell script is at most sixty lines, as elsewhere.
"""

import argparse
import re
import sys
from collections.abc import Iterator
from pathlib import Path

KOTLIN = ("core/src", "server/src", "android/src")
MAX_SHELL_LINES = 60
LOOP = re.compile(r"(?<![\w.])(while\s*\(|do\s*\{)")
FOREVER = re.compile(r"(?<![\w.])while\s*\(true\)\s*\{")
WAY_OUT = re.compile(r"(?<![\w.])(return|break|throw)\b")
COMMENT = re.compile(r"//[^\n]*|/\*.*?\*/", re.DOTALL)
SHELL_FUNCTION = re.compile(r"^\s*(\w+)\(\)\s*\{\s*$")


def block(source: str, opening: int) -> str:
    """Return the text of the braces that open at a position."""
    depth = 0
    for position in range(opening, len(source)):
        depth += {"{": 1, "}": -1}.get(source[position], 0)
        if depth == 0:
            return source[opening : position + 1]
    return source[opening:]


def loop_faults(root: Path) -> Iterator[str]:
    """Loops whose bound cannot be read from the code."""
    for source_root in KOTLIN:
        for path in sorted((root / source_root).rglob("*.kt")):
            source = path.read_text()
            code = COMMENT.sub(lambda m: " " * len(m.group()), source)
            for found in LOOP.finditer(code):
                forever = FOREVER.match(code, found.start())
                if forever and not WAY_OUT.search(block(code, forever.end() - 1)):
                    continue
                line = code.count("\n", 0, found.start()) + 1
                yield f"{path.relative_to(root)}:{line}: a loop without a bound"


def shell_faults(root: Path) -> Iterator[str]:
    """Shell functions over the length limit."""
    for path in sorted((root / "scripts").rglob("*.sh")):
        name, start = "", 0
        for number, line in enumerate(path.read_text().splitlines(), 1):
            if found := SHELL_FUNCTION.match(line):
                name, start = found.group(1), number
            elif name and line.rstrip() == "}":
                if number - start + 1 > MAX_SHELL_LINES:
                    where = f"{path.relative_to(root)}:{start}"
                    yield f"{where}: the function {name} is over {MAX_SHELL_LINES} lines"
                name = ""


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    root = parser.parse_args().root
    problems = [*loop_faults(root), *shell_faults(root)]
    for problem in problems:
        print(problem)
    print(f"{len(problems)} construct problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
