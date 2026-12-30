#!/usr/bin/env python3
"""Fails when the list of standards misses a rule or claims one that nothing enforces.

checks/standards.json holds one entry for each rule of each standard the project follows.
"""

import argparse
import json
import re
import sys
from collections import Counter
from collections.abc import Iterator
from pathlib import Path

LIST = "checks/standards.json"
REQUIRED_CHECKS = ".github/required-checks.txt"
#: The name of a check script, as an entry gives it.
SCRIPT = re.compile(r"\bcheck-[a-z-]+")
STATES = ("enforced", "waiting", "not applicable", "not checkable")
NEEDS_REASON = ("not applicable", "not checkable")


def fault_exists(root: Path, fault: str) -> bool:
    """Tell whether a planted fault is there: a file, or a test named as test:<file>#<name>."""
    if not fault.startswith("test:"):
        return (root / fault).exists()
    path, _, name = fault.removeprefix("test:").partition("#")
    return (root / path).is_file() and name in (root / path).read_text()


def enforced_problems(root: Path, rule: dict[str, str], jobs: set[str]) -> Iterator[str]:
    """Report what an enforced rule lacks."""
    name = f"{rule['standard']} {rule['rule']}"
    check = rule.get("check", "")
    fault = rule.get("fault", "")
    if not check:
        yield f"{name}: enforced without a check"
    elif check.partition(":")[0] not in jobs:
        yield f"{name}: its check is not required for a merge: {check}"
    if not fault or not fault_exists(root, fault):
        yield f"{name}: enforced without a planted fault: {fault or 'none'}"


def commands(root: Path) -> str:
    """Return everything that a workflow runs: the workflows and the scripts that they call."""
    workflows = sorted((root / ".github/workflows").glob("*.yml"))
    # check-all runs on a developer's machine, so it does not count.
    scripts = [path for path in sorted((root / "scripts").glob("*.sh")) if path.stem != "check-all"]
    return "".join(path.read_text() for path in [*workflows, *scripts])


def unrun_problems(rules: list[dict[str, str]], run: str) -> Iterator[str]:
    """Report entries that name a check script which no workflow runs."""
    for rule in rules:
        for name in SCRIPT.findall(rule.get("check", "")):
            if f"scripts/{name}." not in run:
                yield f"{rule['standard']} {rule['rule']}: no workflow runs {name}"


def rule_problems(root: Path, rule: dict[str, str], jobs: set[str]) -> Iterator[str]:
    """Report the problems of one entry."""
    name = f"{rule.get('standard', '?')} {rule.get('rule', '?')}"
    state = rule.get("state")
    if not rule.get("text"):
        yield f"{name}: no text"
    if state not in STATES:
        yield f"{name}: unknown state: {state}"
    if state == "enforced":
        yield from enforced_problems(root, rule, jobs)
    if state in NEEDS_REASON and not rule.get("reason"):
        yield f"{name}: {state} without a reason"
    if state == "waiting":
        subject = rule.get("subject", "")
        if not subject:
            yield f"{name}: waiting without a subject"
        elif any(root.glob(subject)):
            yield f"{name}: its subject now exists: {subject}"


def standard_problems(data: dict) -> Iterator[str]:
    """Report standards that are described badly, or whose rules are not all listed."""
    counts = Counter(rule.get("standard") for rule in data["rules"])
    for key, standard in data["standards"].items():
        missing = [field for field in ("name", "version", "link", "rules") if field not in standard]
        if missing:
            yield f"{key}: no {', '.join(missing)}"
        elif counts[key] != standard["rules"]:
            yield f"{key}: {counts[key]} rules listed, {standard['rules']} in the standard"
    for key in set(counts) - set(data["standards"]):
        yield f"{key}: rules of an unknown standard"
    keys = Counter((rule.get("standard"), rule.get("rule")) for rule in data["rules"])
    for (standard, number), count in keys.items():
        if count > 1:
            yield f"{standard} {number}: listed {count} times"


def problems(root: Path) -> Iterator[str]:
    """Report every problem of the list."""
    data = json.loads((root / LIST).read_text())
    jobs = set((root / REQUIRED_CHECKS).read_text().splitlines())
    yield from standard_problems(data)
    for rule in data["rules"]:
        yield from rule_problems(root, rule, jobs)
    run = commands(root)
    if run:
        yield from unrun_problems(data["rules"], run)


def main() -> None:
    """Report every problem, and the number of rules in each state."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    root = parser.parse_args().root
    found = list(problems(root))
    for problem in found:
        print(problem)
    states = Counter(rule.get("state") for rule in json.loads((root / LIST).read_text())["rules"])
    print(", ".join(f"{state}: {states[state]}" for state in STATES))
    print(f"{len(found)} standards problems")
    sys.exit(1 if found else 0)


if __name__ == "__main__":
    main()
