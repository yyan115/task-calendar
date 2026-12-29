#!/usr/bin/env python3
"""Fails when OpenSSF Scorecard finds a weakness in how the workflows use their dependencies.

Takes the results of a Scorecard run as JSON. A fault holds them in results.json.
"""

import argparse
import json
import sys
from collections.abc import Iterator
from pathlib import Path

#: The checks on workflows and their dependencies, which must have the full score.
NEEDED = ("Dangerous-Workflow", "Pinned-Dependencies", "Token-Permissions")
FULL = 10


def weaknesses(results: dict) -> Iterator[str]:
    """Every needed check that is missing or below the full score."""
    scores = {check["name"]: check for check in results.get("checks", [])}
    for name in NEEDED:
        found = scores.get(name)
        if not found:
            yield f"{name} was not checked"
        elif found["score"] != FULL:
            yield f"{name} scores {found['score']} of {FULL}: {found.get('reason', '')}"


def main() -> None:
    """Check the results of a run."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path())
    root = parser.parse_args().root
    problems = list(weaknesses(json.loads((root / "results.json").read_text())))
    for problem in problems:
        print(problem)
    print(f"{len(problems)} Scorecard problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
