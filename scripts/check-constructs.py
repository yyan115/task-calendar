#!/usr/bin/env python3
"""Fails on constructs that no linter of these languages rejects.

A loop needs a bound that can be read from the code, so while and do loops are refused. The one
exception is a loop that is meant to run for ever: while (true) without a way out. A function of
a shell script is at most sixty lines, as elsewhere. The Kotlin coding conventions add that
overloads are kept together, that a lambda returns by label at most once and never in its last
statement, and that a template replaces the concatenation of text with a value.
"""

import argparse
import re
import sys
from collections.abc import Iterator
from pathlib import Path

from kotlin_source import blank

KOTLIN = ("core/src", "server/src", "android/src", "benchmark/src", "build-logic/convention/src")
MAX_SHELL_LINES = 60
LOOP = re.compile(r"(?<![\w.])(while\s*\(|do\s*\{)")
FOREVER = re.compile(r"(?<![\w.])while\s*\(true\)\s*\{")
WAY_OUT = re.compile(r"(?<![\w.])(return|break|throw)\b")
DECLARATION = re.compile(
    r"(?<![\w.])fun\s+(?:<[^>]*>\s*)?((?:[\w<>?,*\s]+\.)?`[^`]+`|[\w<>?,*.]+)\s*\("
)
BRACE = re.compile(r"(?<![\w.])return@(\w+)|[{}]")
#: What stands before the brace of a lambda: a label, or the function that takes the lambda.
CALLEE = re.compile(r"(?:(\w+)@|(\w+)(?:\s*<[^<>]*>)?(?:\s*\([^()]*(?:\([^()]*\))?[^()]*\))?)\s*$")
PLUS = re.compile(r"(?<!\+)\+(?![+=])")
SHELL_FUNCTION = re.compile(r"^\s*(\w+)\(\)\s*\{\s*$")


def block(source: str, opening: int) -> str:
    """Return the text of the braces that open at a position."""
    depth = 0
    for position in range(opening, len(source)):
        depth += {"{": 1, "}": -1}.get(source[position], 0)
        if depth == 0:
            return source[opening : position + 1]
    return source[opening:]


def kotlin_files(root: Path) -> Iterator[tuple[Path, str, str]]:
    """Each Kotlin file with its text without comments, and its code alone."""
    for source_root in KOTLIN:
        for path in sorted((root / source_root).rglob("*.kt")):
            text, code = blank(path.read_text())
            yield path.relative_to(root), text, code


def line_of(source: str, position: int) -> int:
    """Return the line that a position is on."""
    return source.count("\n", 0, position) + 1


def loop_faults(path: Path, code: str) -> Iterator[str]:
    """Loops whose bound cannot be read from the code."""
    for found in LOOP.finditer(code):
        forever = FOREVER.match(code, found.start())
        if forever and not WAY_OUT.search(block(code, forever.end() - 1)):
            continue
        yield f"{path}:{line_of(code, found.start())}: a loop without a bound"


def scope_of(code: str, position: int) -> int:
    """Return where the braces that hold a position open, or -1 outside any."""
    depth = 0
    for index in range(position - 1, -1, -1):
        depth += {"}": 1, "{": -1}.get(code[index], 0)
        if depth < 0:
            return index
    return -1


def overload_faults(path: Path, code: str) -> Iterator[str]:
    """Overloads of one name that other functions of the same scope separate."""
    last: dict[int, str] = {}
    seen: set[tuple[int, str]] = set()
    for found in DECLARATION.finditer(code):
        scope, name = scope_of(code, found.start()), found.group(1)
        if (scope, name) in seen and last[scope] != name:
            where = f"{path}:{line_of(code, found.start())}"
            yield f"{where}: the overload of {name} is not next to the others"
        seen.add((scope, name))
        last[scope] = name


def label_of(code: str, opening: int) -> str:
    """Return the label under which the block that opens at a position returns."""
    found = CALLEE.search(code, max(0, opening - 200), opening)
    return (found.group(1) or found.group(2)) if found else ""


def return_faults(path: Path, code: str) -> Iterator[str]:
    """Lambdas with several returns by label, or with one as their last statement."""
    open_blocks: list[tuple[str, list[int]]] = []
    for found in BRACE.finditer(code):
        if found.group() == "{":
            open_blocks.append((label_of(code, found.start()), []))
        elif found.group() == "}":
            returns = open_blocks.pop()[1] if open_blocks else []
            if len(returns) > 1:
                yield f"{path}:{line_of(code, returns[1])}: a lambda returns by label twice"
            elif returns and not code[returns[0] : found.start()].partition("\n")[2].strip():
                where = f"{path}:{line_of(code, returns[0])}"
                yield f"{where}: the last statement of a lambda returns by label"
        else:
            for label, returns in reversed(open_blocks):
                if label == found.group(1):
                    returns.append(found.start())
                    break


def concatenation_faults(path: Path, text: str, code: str) -> Iterator[str]:
    """Text joined to a value with +, where a template reads better."""
    for found in PLUS.finditer(code):
        left, right = text[: found.start()].rstrip()[-1:], text[found.end() :].lstrip()[:1]
        # Two literals that are joined to fit the line are one literal.
        if (left == '"') != (right == '"'):
            yield f"{path}:{line_of(code, found.start())}: use a template instead of +"


def source_faults(root: Path) -> Iterator[str]:
    """Every fault of the Kotlin sources."""
    for path, text, code in kotlin_files(root):
        yield from loop_faults(path, code)
        yield from overload_faults(path, code)
        yield from return_faults(path, code)
        yield from concatenation_faults(path, text, code)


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
    problems = [*source_faults(root), *shell_faults(root)]
    for problem in problems:
        print(problem)
    print(f"{len(problems)} construct problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
