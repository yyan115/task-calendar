#!/usr/bin/env python3
"""Fails on tests that do not hold the testing rules of the project's standards.

A test asserts, is named as a sentence, holds no logic, and calls public interfaces. Unit tests do
not sleep or touch files or the network, no test reaches another machine, and device tests wait in
one place. View models and repositories have tests, fakes are preferred to mocks and are named so,
and the sizes of the tests stay in their shares.
"""

import argparse
import json
import re
import sys
from collections.abc import Iterator
from pathlib import Path

from test_source import KOTLIN_TESTS, WEB_TESTS, Function, files, kotlin_tests, web_tests

SIZES = "checks/test-sizes.json"
ASSERTION = re.compile(
    r"(?<![\w])(?:assert\w*|expect\w*|await\w*|verify\w*|waitFor\w*|fail)\s*[(<{.]"
)
CALL = re.compile(r"(?<![\w])(\w+)\s*(?:<[^<>()]*>)?\s*[({]")
LOGIC = re.compile(
    r"(?<![\w.])(?:if|for|while|when|switch)\s*[({]|\.forEach(?:Indexed)?\b|(?<![\w.])repeat\s*\("
)
SENTENCE_WORDS = 3
WORD = re.compile(r"[A-Z]?[a-z0-9]+|[A-Z]+(?![a-z])")
REFLECTION = re.compile(r"\bgetDeclared\w+|\bisAccessible\b|\bkotlin\.reflect\b|\bsetAccessible\b")
MOCKING = re.compile(
    r"mockito|mockk|easymock|powermock|sinon|jest-mock|\bvi\.(?:mock|spyOn)\b", re.IGNORECASE
)
#: JUnit's boolean assertions say only that something was false. Those of kotlin.test are explained.
BARE = re.compile(
    r"^import org\.junit\.\S*(?:assertTrue|assertFalse|\*)"
    r"|\bAssert(?:ions)?\.assert(?:True|False)\b"
)
SLEEP = re.compile(
    r"\bThread\.sleep\b|\bSystemClock\.sleep\b|\bwaitForTimeout\b|setTimeout\(\s*(?:resolve|r)\b"
)
OUTSIDE = re.compile(
    r"\bFile\(|\bFiles\.|createTempDirectory|createTempFile|ServerSocket|\bSocket\("
    r"|HttpServer|openConnection"
)
URL = re.compile(r"\bhttps?://(\[[0-9a-fA-F:]+\]|[\w.\-]+)")
#: An address that an assertion expects is compared, and no test goes there.
EXPECTED_ADDRESS = re.compile(r'\bassert\w*\(\s*"https?://[^"]*"')
#: This machine, and the names and addresses that are reserved for examples and never answer.
OWN_HOSTS = re.compile(
    r"^(localhost|127\.0\.0\.1|10\.0\.2\.2|\[::1\]|.*\.(invalid|test|example)"
    r"|(192\.0\.2|198\.51\.100|203\.0\.113)\.\d+)$"
)
WAITS = "Waits.kt"
TESTED = re.compile(r"\bclass\s+(\w+(?:ViewModel|Repository))\b")


def helpers_that_assert(functions: list[Function]) -> set[str]:
    """Return the names of the test functions that assert, directly or through each other."""
    asserting = {each.name for each in functions if ASSERTION.search(each.body)}
    for _ in range(len(functions)):
        more = {
            each.name
            for each in functions
            if each.name not in asserting and asserting.intersection(CALL.findall(each.body))
        }
        if not more:
            break
        asserting |= more
    return asserting


def sentence(name: str) -> bool:
    """Tell whether a name reads as a sentence."""
    words = name.split() if " " in name else WORD.findall(name)
    return len(words) >= SENTENCE_WORDS


def test_faults(root: Path) -> Iterator[str]:
    """Faults of single tests."""
    kotlin = list(kotlin_tests(root))
    web = list(web_tests(root))
    asserting = helpers_that_assert(kotlin)
    for each in [*kotlin, *web]:
        if not each.is_test:
            continue
        where = f"{each.path}:{each.line}: {each.name}"
        if not ASSERTION.search(each.body) and not asserting.intersection(CALL.findall(each.body)):
            yield f"{where}: asserts nothing"
        if not sentence(each.name):
            yield f"{where}: the name is not a sentence"
        if LOGIC.search(each.body):
            yield f"{where}: holds logic"


def sizes(root: Path) -> dict:
    """Return the folders and files of each size, and the shares that they must hold."""
    return json.loads((root / SIZES).read_text())


def size_of(path: str, named: dict) -> str:
    """Return the size of a test file: a file named on its own counts before its folder."""
    matches = [
        (len(prefix), size)
        for size, prefixes in named.items()
        for prefix in prefixes
        if path == prefix or path.startswith(f"{prefix}/")
    ]
    return max(matches)[1] if matches else ""


def source_faults(root: Path) -> Iterator[str]:
    """Faults of the test sources as text."""
    named = sizes(root)["paths"]
    paths = files(root, (*KOTLIN_TESTS, *WEB_TESTS), (".kt", ".ts", ".tsx"))
    for path in paths:
        relative = path.relative_to(root).as_posix()
        size = size_of(relative, named)
        if not size:
            yield f"{relative}: in no size of {SIZES}"
        for number, line in enumerate(path.read_text().splitlines(), 1):
            yield from (
                f"{relative}:{number}: {fault}" for fault in line_faults(line, size, path.name)
            )


def line_faults(line: str, size: str, name: str) -> Iterator[str]:
    """Faults of one line of a test source."""
    if REFLECTION.search(line):
        yield "reaches past the public interface by reflection"
    if BARE.search(line):
        yield "a JUnit boolean assertion says nothing when it fails: use kotlin.test"
    if SLEEP.search(line) and name != WAITS:
        yield "sleeps: wait for an event, or poll with a limit"
    if size == "small" and OUTSIDE.search(line):
        yield "a unit test touches files or the network"
    for host in URL.findall(EXPECTED_ADDRESS.sub("", line)):
        if not OWN_HOSTS.match(host):
            yield f"reaches another machine, {host}"


def project_faults(root: Path) -> Iterator[str]:
    """Faults of the project as a whole: untested classes, names of fakes, mocks."""
    tests = [
        path.read_text()
        for path in files(root, (*KOTLIN_TESTS, *WEB_TESTS), (".kt", ".ts", ".tsx"))
    ]
    mains = [
        path.read_text()
        for path in files(
            root,
            ("core/src/main", "server/src/main", "android/src/main", "android/src/sync"),
            (".kt",),
        )
    ]
    words = set(re.findall(r"\w+", "\n".join(tests)))
    for main in mains:
        for name in TESTED.findall(main):
            if name not in words:
                yield f"{name}: has no test"
    interfaces = {name for main in mains for name in re.findall(r"\binterface\s+(\w+)", main)}
    for test in tests:
        for name, supertypes in re.findall(
            r"\b(?:class|object)\s+(\w+)(?:\s*\([^)]*\))?\s*:\s*([^{=\n]+)", test
        ):
            implemented = interfaces.intersection(re.findall(r"\w+", supertypes))
            if implemented and not name.startswith("Fake"):
                stands_for = ", ".join(sorted(implemented))
                yield f"{name}: stands in for {stands_for} and is not named Fake"
    yield from mock_faults(root, tests)


def order_faults(root: Path) -> Iterator[str]:
    """Faults of the order in which the server tests run."""
    settings = root / "server/src/test/resources/junit-platform.properties"
    if (root / "server/src/test").is_dir() and (
        not settings.is_file() or "MethodOrderer$Random" not in settings.read_text()
    ):
        yield "the server tests run in a fixed order"


def mock_faults(root: Path, tests: list[str]) -> Iterator[str]:
    """Faults of mocking: a mocking library in a build, or a mock in a test."""
    for build in ("gradle/libs.versions.toml", "web/package.json"):
        if (root / build).is_file() and MOCKING.search((root / build).read_text()):
            yield f"{build}: brings in a mocking library"
    for test in tests:
        for found in MOCKING.findall(test):
            yield f"a test mocks with {found}"


def share_faults(root: Path) -> Iterator[str]:
    """Sizes of tests that are out of their shares."""
    wanted = sizes(root)
    counts = dict.fromkeys(wanted["paths"], 0)
    for each in [*kotlin_tests(root), *web_tests(root)]:
        size = size_of(each.path.as_posix(), wanted["paths"])
        if each.is_test and size:
            counts[size] += 1
    total = sum(counts.values()) or 1
    shares = {size: 100 * count // total for size, count in counts.items()}
    print(f"tests by size: {counts}, shares in percent: {shares}")
    if shares.get("small", 0) < wanted["least small"]:
        least = wanted["least small"]
        yield f"unit tests are {shares.get('small', 0)} percent, at least {least} are needed"
    if shares.get("large", 0) > wanted["most large"]:
        most = wanted["most large"]
        yield f"end to end tests are {shares.get('large', 0)} percent, at most {most} are allowed"


def main() -> None:
    """Check the tests of a tree."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    root = parser.parse_args().root
    faults = [
        *test_faults(root),
        *source_faults(root),
        *project_faults(root),
        *order_faults(root),
        *share_faults(root),
    ]
    for fault in faults:
        print(fault)
    print(f"{len(faults)} test problems")
    sys.exit(1 if faults else 0)


if __name__ == "__main__":
    main()
