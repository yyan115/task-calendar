"""Finds the tests of the project, and the functions that they call."""

import re
from collections.abc import Iterator
from dataclasses import dataclass
from pathlib import Path

from kotlin_source import blank

KOTLIN_TESTS = (
    "core/src/test",
    "core/src/testFixtures",
    "server/src/test",
    "android/src/test",
    "android/src/testSync",
    "android/src/sharedTest",
    "android/src/sharedTestSync",
    "android/src/sharedTestStandalone",
    "android/src/androidTest",
    "android/src/androidTestStandalone",
    "android/src/androidTestSync",
)
WEB_TESTS = ("web/test", "web/e2e")
KOTLIN_FUNCTION = re.compile(r"\bfun\s+(?:<[^>]*>\s*)?(?:[\w<>?.]+\.)?(`[^`]+`|\w+)\s*\(")
TEST_ANNOTATION = re.compile(
    r"@(?:Test|ParameterizedTest|RepeatedTest)\b[^\n]*\n"
    r"(?:\s*@\w+(?:\((?:[^()]|\([^()]*\))*\))?[ \t]*\n)*"
)
WEB_TEST = re.compile(r"(?<![\w.])(?:test|it)\s*\(\s*(['\"`])((?:\\.|(?!\1).)*)\1")
TS_COMMENT = re.compile(r"//[^\n]*|/\*.*?\*/", re.DOTALL)


@dataclass
class Function:
    """A function of a test source: its name, its code, where it is, and whether it is a test."""

    path: Path
    line: int
    name: str
    body: str
    is_test: bool


def closing(code: str, opening: int) -> int:
    """Return the position after the bracket that closes the one at a position."""
    pairs = {"{": "}", "(": ")"}
    open_one, close_one = code[opening], pairs[code[opening]]
    depth = 0
    for position in range(opening, len(code)):
        depth += {open_one: 1, close_one: -1}.get(code[position], 0)
        if depth == 0:
            return position + 1
    return len(code)


def kotlin_body(code: str, after_name: int) -> str:
    """Return the body of the function whose parameters open at a position."""
    end = closing(code, code.index("(", after_name))
    brace = code.find("{", end)
    equals = code.find("=", end)
    if equals >= 0 and (brace < 0 or equals < brace):
        following = KOTLIN_FUNCTION.search(code, equals)
        return code[equals : following.start() if following else len(code)]
    return "" if brace < 0 else code[brace : closing(code, brace)]


def kotlin_functions(root: Path, path: Path) -> Iterator[Function]:
    """Each function of one Kotlin file."""
    code = blank(path.read_text())[1]
    tests = {found.end() for found in TEST_ANNOTATION.finditer(code)}
    for found in KOTLIN_FUNCTION.finditer(code):
        line_start = code.rfind("\n", 0, found.start()) + 1
        annotated = any(start <= line_start <= start + len("    ") for start in tests)
        inline = "@Test" in code[line_start : found.start()]
        yield Function(
            path.relative_to(root),
            code.count("\n", 0, found.start()) + 1,
            found.group(1).strip("`"),
            kotlin_body(code, found.end() - 1),
            annotated or inline,
        )


def web_functions(root: Path, path: Path) -> Iterator[Function]:
    """Each test of one TypeScript file."""
    code = TS_COMMENT.sub(lambda found: re.sub(r"[^\n]", " ", found.group()), path.read_text())
    for found in WEB_TEST.finditer(code):
        brace = code.find("{", code.find("=>", found.end()))
        if brace < 0:
            continue
        yield Function(
            path.relative_to(root),
            code.count("\n", 0, found.start()) + 1,
            found.group(2),
            code[brace : closing(code, brace)],
            is_test=True,
        )


def files(root: Path, folders: tuple[str, ...], suffixes: tuple[str, ...]) -> Iterator[Path]:
    """Every source file of the folders."""
    for folder in folders:
        for path in sorted((root / folder).rglob("*")):
            if path.suffix in suffixes and path.is_file():
                yield path


def kotlin_tests(root: Path) -> Iterator[Function]:
    """Every function of the Kotlin test sources."""
    for path in files(root, KOTLIN_TESTS, (".kt",)):
        yield from kotlin_functions(root, path)


def web_tests(root: Path) -> Iterator[Function]:
    """Every test of the web page."""
    for path in files(root, WEB_TESTS, (".ts", ".tsx")):
        yield from web_functions(root, path)
