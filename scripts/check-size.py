#!/usr/bin/env python3
"""Fails when a source file is longer than one file with a single purpose needs to be."""

import argparse
import sys
from collections.abc import Iterator
from pathlib import Path

MAX_LINES = 300
SOURCES = (
    "android/src",
    "benchmark/src",
    "build-logic/convention/src",
    "core/src",
    "server/src",
    "scripts",
    "web/capture",
    "web/e2e",
    "web/lint",
    "web/src",
    "web/test",
)
SUFFIXES = {".css", ".js", ".kt", ".py", ".sh", ".ts", ".tsx"}


def long_files(root: Path) -> Iterator[str]:
    """Every source file over the limit."""
    for source in SOURCES:
        for path in sorted((root / source).rglob("*")):
            if path.suffix not in SUFFIXES or not path.is_file():
                continue
            lines = len(path.read_text().splitlines())
            if lines > MAX_LINES:
                yield f"{path.relative_to(root)}: {lines} lines, the limit is {MAX_LINES}"


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    problems = list(long_files(parser.parse_args().root))
    for problem in problems:
        print(problem)
    print(f"{len(problems)} size problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
