#!/usr/bin/env python3
"""Fails on composable code that departs from the API guidelines of Jetpack Compose for apps.

A composable that remembers a changing object and returns it is named remember..., an element
returns nothing, no composable both emits and returns, content comes last, state is passed as values
and not as MutableState, data of a parent is declared in its scope, and a type marked stable
compares only values that do not change.
"""

import argparse
import re
import sys
from collections.abc import Iterator
from dataclasses import dataclass
from pathlib import Path

from kotlin_source import blank
from test_source import KOTLIN_FUNCTION, closing

SOURCES = ("android/src/main/java", "android/src/sync/java", "android/src/standalone/java")
#: Types whose values cannot change after they are returned.
VALUES = {"Boolean", "Int", "Long", "Float", "String", "Dp", "Color", "Unit", "Modifier"}
ELEMENTS = re.compile(
    r"(?<![\w.])(?:Text|Row|Column|Box|Surface|Icon|Button|Card|Spacer|LazyColumn|LazyRow)\s*[({]"
)
CONTENT = re.compile(r"^\s*content\s*:\s*(?:@\w+\s+)*@Composable")
STABLE_CLASS = re.compile(r"@(?:Stable|Immutable)\b[^{]*?\bclass\s+(\w+)")


@dataclass
class Composable:
    """A composable function: its name, parameters, return type and body."""

    name: str
    parameters: list[str]
    returns: str
    body: str


def split_parameters(text: str) -> list[str]:
    """Return the parameters of a list, keeping the commas inside types together."""
    parts, depth, start = [], 0, 0
    for index, char in enumerate(text):
        depth += {"(": 1, "<": 1, "{": 1, ")": -1, ">": -1, "}": -1}.get(char, 0)
        # The arrow of a function type closes no bracket.
        if char == ">" and text[index - 1] == "-":
            depth += 1
        if char == "," and depth == 0:
            parts.append(text[start:index])
            start = index + 1
    parts.append(text[start:])
    return [part for part in parts if part.strip()]


def composables(code: str) -> Iterator[Composable]:
    """Each composable function of one file."""
    for found in KOTLIN_FUNCTION.finditer(code):
        head = code[max(code.rfind("\n\n", 0, found.start()), 0) : found.start()]
        if "@Composable" not in head:
            continue
        opening = code.index("(", found.end() - 1)
        end = closing(code, opening)
        brace = code.find("{", end)
        equals = code.find("=", end)
        stop = min(position for position in (brace, equals, len(code)) if position >= 0)
        returns = code[end:stop].strip().removeprefix(":").strip()
        if 0 <= brace == stop:
            body = code[brace : closing(code, brace)]
        else:
            following = KOTLIN_FUNCTION.search(code, stop)
            body = code[stop : following.start() if following else len(code)]
        parameters = split_parameters(code[opening + 1 : end - 1])
        yield Composable(found.group(1), parameters, returns, body)


def composable_faults(each: Composable) -> Iterator[str]:
    """Faults of one composable."""
    returned = each.returns.split("<")[0].rstrip("?")
    remembers = re.search(r"(?<![\w.])remember\w*\s*[({<]", each.body)
    changing = returned and returned not in VALUES
    if changing and remembers and not each.name.startswith("remember"):
        yield f"{each.name} returns what it remembers and is not named remember..."
    takes_modifier = any(re.search(r":\s*Modifier\b", part) for part in each.parameters)
    if each.returns and each.returns != "Unit":
        if takes_modifier:
            yield f"{each.name} is an element and returns a value"
        if ELEMENTS.search(each.body):
            yield f"{each.name} both emits and returns a value"
    content = [index for index, part in enumerate(each.parameters) if CONTENT.search(part)]
    if content and content[0] != len(each.parameters) - 1:
        yield f"{each.name} takes its content before other parameters"
    for part in each.parameters:
        if re.search(r":\s*MutableState\s*<", part):
            yield f"{each.name} takes a MutableState: pass the value and an event"


def file_faults(code: str) -> Iterator[str]:
    """Faults of the declarations of one file."""
    for each in composables(code):
        yield from composable_faults(each)
    if "ParentDataModifier" in code and not re.search(r"\binterface\s+\w*Scope\b", code):
        yield "data for a parent layout is declared outside its scope"
    for found in STABLE_CLASS.finditer(code):
        brace = code.find("{", found.end())
        body = code[brace : closing(code, brace)] if brace >= 0 else ""
        changing = set(re.findall(r"\bvar\s+(\w+)", code[found.start() : found.end() + len(body)]))
        equals = re.search(r"\bfun\s+equals\b[^\n]*\n?[^}]*", body)
        if equals and changing.intersection(re.findall(r"\w+", equals.group())):
            yield f"{found.group(1)} is stable and compares a value that changes"


def project_faults(root: Path) -> Iterator[str]:
    """Faults of every source of the app."""
    for folder in SOURCES:
        for path in sorted((root / folder).rglob("*.kt")):
            code = blank(path.read_text())[1]
            where = path.relative_to(root).as_posix()
            yield from (f"{where}: {fault}" for fault in file_faults(code))


def main() -> None:
    """Check the composables of a tree."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    faults = list(project_faults(parser.parse_args().root))
    for fault in faults:
        print(fault)
    print(f"{len(faults)} Compose API problems")
    sys.exit(1 if faults else 0)


if __name__ == "__main__":
    main()
