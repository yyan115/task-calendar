#!/usr/bin/env python3
"""Fails when the repository on GitHub does not protect its main branch or its reports.

It reads only what the token of a workflow may see.
"""

import argparse
import sys
from collections.abc import Iterator
from pathlib import Path

from github import read

ROOT = Path(__file__).resolve().parent.parent
NEEDED_RULES = {
    "deletion": "main can be deleted",
    "non_fast_forward": "main can be force pushed",
    "pull_request": "main accepts changes without a pull request",
    "required_status_checks": "main accepts changes without checks",
}


def required(root: Path) -> set[str]:
    """Return the checks that every change must pass."""
    listed = root / ".github" / "required-checks.txt"
    return set(listed.read_text().split("\n")) - {""}


def branch_faults(root: Path) -> Iterator[str]:
    """Check the rules of the main branch."""
    rules = {rule["type"]: rule for rule in read(root, "rules", "/rules/branches/main")}
    for kind, fault in NEEDED_RULES.items():
        if kind not in rules:
            yield fault
    checks = rules.get("required_status_checks", {}).get("parameters", {})
    if checks:
        if not checks.get("strict_required_status_checks_policy"):
            yield "a branch need not be up to date before it is merged"
        named = {check["context"] for check in checks["required_status_checks"]}
        for name in sorted(required(root) - named):
            yield f"the check is not required: {name}"
    for listed in read(root, "rulesets", "/rulesets"):
        ruleset = read(root, "ruleset", f"/rulesets/{listed['id']}")
        bypass = ruleset.get("current_user_can_bypass", "never") != "never"
        if bypass or ruleset.get("bypass_actors"):
            yield f"the ruleset {ruleset['name']} can be bypassed"


def repository_faults(root: Path) -> Iterator[str]:
    """Check the settings of the repository."""
    repository = read(root, "repository", "")
    if repository.get("private"):
        yield "the repository is not public"
    if not repository.get("has_issues"):
        yield "the issue tracker is off"
    reporting = read(root, "private-reporting", "/private-vulnerability-reporting")
    if not reporting.get("enabled"):
        yield "private vulnerability reporting is off"
    releases = read(root, "releases", "/releases")
    commits = read(root, "commits", "/commits?per_page=100")
    if releases and len(commits) <= len(releases):
        yield "the history holds nothing between releases"


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=ROOT)
    root = parser.parse_args().root
    problems = [*branch_faults(root), *repository_faults(root)]
    for problem in problems:
        print(problem)
    print(f"{len(problems)} repository setting problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
