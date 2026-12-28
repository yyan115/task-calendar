#!/usr/bin/env python3
"""Fails when work waits in branches: more than three, older than a day or oddly named."""

import argparse
import json
import re
import subprocess
import sys
from collections.abc import Iterator
from datetime import UTC, datetime, timedelta
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MOST_BRANCHES = 3
LONGEST_LIFE = timedelta(days=1)
NAME = re.compile(r"[a-z0-9]+(-[a-z0-9]+)*|dependabot/.+")


def git(root: Path, *arguments: str) -> str:
    """Return the output of a git command."""
    command = ["git", "-C", str(root), *arguments]
    return subprocess.run(command, capture_output=True, text=True, check=True).stdout.strip()


def branches(root: Path) -> list[dict]:
    """Return each branch but main, with the time of its first commit of its own."""
    stand_in = root / "branches.json"
    if stand_in.is_file():
        return json.loads(stand_in.read_text())
    found = []
    listing = git(root, "for-each-ref", "--format=%(refname:short)", "refs/remotes/origin")
    for ref in listing.splitlines():
        name = ref.removeprefix("origin/")
        if name in {"origin", "HEAD", "main"}:
            continue
        times = git(root, "log", "--format=%cI", f"origin/main..{ref}").splitlines()
        if times:
            found.append({"name": name, "since": times[-1]})
    return found


def faults(found: list[dict], now: datetime) -> Iterator[str]:
    """Every fault of the branches."""
    if len(found) > MOST_BRANCHES:
        yield f"{len(found)} branches besides main, at most {MOST_BRANCHES} may be active"
    for branch in found:
        if not NAME.fullmatch(branch["name"]):
            yield f"name the branch in lower case words joined by hyphens: {branch['name']}"
        if now - datetime.fromisoformat(branch["since"]) > LONGEST_LIFE:
            yield f"merge the branch {branch['name']}: its work is older than a day"


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=ROOT)
    problems = list(faults(branches(parser.parse_args().root), datetime.now(UTC)))
    for problem in problems:
        print(problem)
    print(f"{len(problems)} branch problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
