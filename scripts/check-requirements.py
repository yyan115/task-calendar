#!/usr/bin/env python3
"""Fails on requirements that no test proves.

requirements/requirements.toml holds the stories with their scenarios, the partitions of the inputs,
the limits, the decision tables, the state machines, the screens and the threats. Each of them names
the test that proves it, as <file>#<name of the test>.
"""

import argparse
import itertools
import sys
import tomllib
from collections.abc import Iterator
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LIST = "requirements/requirements.toml"
STORY = ("id", "as", "want", "so")
SCENARIO = ("given", "when", "then", "test")
SCREENS = ("android/src/main/java", "android/src/sync/java")


class Tests:
    """The tests that requirements may name."""

    def __init__(self, root: Path) -> None:
        """Remember the tree."""
        self.root = root

    def missing(self, reference: str) -> str | None:
        """Return what is wrong with a reference to a test, or None."""
        path, _, name = reference.partition("#")
        file = self.root / path
        if not path or not name:
            return f"{reference}: not <file>#<test>"
        if not file.is_file() or name not in file.read_text():
            return f"{reference}: no such test"
        return None


def story_faults(story: dict, tests: Tests) -> Iterator[str]:
    """Faults of one story and its scenarios."""
    name = story.get("id", "?")
    for field in STORY:
        if not story.get(field):
            yield f"story {name}: no {field}"
    scenarios = story.get("scenario", [])
    if not scenarios:
        yield f"story {name}: no scenario"
    if scenarios and not any(each.get("negative") for each in scenarios):
        yield f"story {name}: no scenario of something that is refused or goes wrong"
    for scenario in scenarios:
        for field in SCENARIO:
            if not scenario.get(field):
                yield f"story {name}: a scenario has no {field}"
        if scenario.get("test") and (problem := tests.missing(scenario["test"])):
            yield problem


def input_faults(each: dict, tests: Tests) -> Iterator[str]:
    """Faults of the partitions of one input."""
    name = each.get("name", "?")
    partitions = each.get("partition", [])
    if {part.get("valid") for part in partitions} != {True, False}:
        yield f"input {name}: needs a valid and an invalid partition"
    for part in partitions:
        if problem := tests.missing(part.get("test", "")):
            yield f"input {name}, {part.get('name', '?')}: {problem}"


def limit_faults(limit: dict, tests: Tests) -> Iterator[str]:
    """Faults of the tests below, at and above one limit."""
    name = limit.get("name", "?")
    for side in ("below", "at", "above"):
        if problem := tests.missing(limit.get(side, "")):
            yield f"limit {name}, {side}: {problem}"


def table_faults(table: dict, tests: Tests) -> Iterator[str]:
    """Faults of one decision table: every feasible column has a test."""
    name = table.get("name", "?")
    listed = [tuple(column["values"]) for column in table.get("column", [])]
    infeasible = [tuple(values) for values in table.get("infeasible", [])]
    for values in itertools.product((True, False), repeat=len(table.get("conditions", []))):
        if values not in listed and values not in infeasible:
            yield f"table {name}: no column for {list(values)}"
    for column in table.get("column", []):
        if problem := tests.missing(column.get("test", "")):
            yield f"table {name}: {problem}"


def machine_faults(machine: dict, tests: Tests) -> Iterator[str]:
    """Faults of one state machine: every pair of a state and an event is tried."""
    name = machine.get("name", "?")
    moves = [*machine.get("transition", []), *machine.get("refused", [])]
    tried = {(move["from"], move["event"]) for move in moves}
    for pair in itertools.product(machine.get("states", []), machine.get("events", [])):
        if pair not in tried:
            yield f"machine {name}: {pair[1]} in {pair[0]} is not tried"
    for move in moves:
        if problem := tests.missing(move.get("test", "")):
            yield f"machine {name}: {problem}"


def screen_faults(root: Path, screens: list[dict], tests: Tests) -> Iterator[str]:
    """Faults of the checklist of screens."""
    listed = {each.get("name") for each in screens}
    for folder in SCREENS:
        for path in sorted((root / folder).rglob("*.kt")):
            if path.stem.endswith(("Screen", "Page")) and path.stem not in listed:
                yield f"screen {path.stem}: not on the list of screens that the rules check"
    for each in screens:
        if problem := tests.missing(each.get("test", "")):
            yield f"screen {each.get('name', '?')}: {problem}"


def threat_faults(threat: dict, tests: Tests) -> Iterator[str]:
    """Faults of one threat: it has a mitigation and a test of it."""
    name = threat.get("name", "?")
    if not threat.get("mitigation"):
        yield f"threat {name}: no mitigation"
    if problem := tests.missing(threat.get("test", "")):
        yield f"threat {name}: {problem}"


KINDS = {
    "story": story_faults,
    "input": input_faults,
    "limit": limit_faults,
    "table": table_faults,
    "machine": machine_faults,
    "threat": threat_faults,
}


def faults(root: Path) -> Iterator[str]:
    """Every fault of the requirements of a tree."""
    data = tomllib.loads((root / LIST).read_text())
    tests = Tests(root)
    for kind, found in KINDS.items():
        entries = data.get(kind, [])
        if not entries:
            yield f"no {kind} is listed"
        for entry in entries:
            yield from found(entry, tests)
    yield from screen_faults(root, data.get("screen", []), tests)


def main() -> None:
    """Check the requirements."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=ROOT)
    problems = list(faults(parser.parse_args().root))
    for problem in problems:
        print(problem)
    print(f"{len(problems)} requirement problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
