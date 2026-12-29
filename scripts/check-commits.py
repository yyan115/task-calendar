#!/usr/bin/env python3
"""Fails when a change is not described by a short imperative line and a body that says why.

The title and body of a pull request become the commit on the main branch, so they are checked from
the environment as PR_TITLE and PR_BODY. Without them the last commit is checked.
"""

import argparse
import os
import re
import subprocess
import sys
from collections.abc import Iterator
from pathlib import Path

LONGEST_TITLE = 72
EMPTY = {"fix bug", "fix build", "update", "updates", "changes", "wip", "fix", "misc"}
#: Words that end like a past tense, a gerund or a third person but are imperatives.
ALLOWED = re.compile(r"^(Embed|Bring|Ring|Shed|Feed|Speed|Need|Seed|\w*ss|Focus|Canvas|Alias)$")
NOT_IMPERATIVE = re.compile(r"^[A-Z][a-z]*(ed|ing|[^s]s)$")


def message_faults(message: str) -> Iterator[str]:
    """Every fault of one description."""
    lines = message.strip("\n").split("\n")
    title = lines[0].strip()
    words = title.split(" ")
    if len(title) > LONGEST_TITLE:
        yield f"the first line is longer than {LONGEST_TITLE} characters"
    if title.lower().rstrip(".") in EMPTY or len(words) < 2:  # noqa: PLR2004 - one word says little
        yield f"the first line does not say what changes: {title}"
    if title.endswith(".") or not title[:1].isupper():
        yield "the first line starts with a capital letter and has no full stop"
    if NOT_IMPERATIVE.match(words[0]) and not ALLOWED.match(words[0]):
        yield f"the first line is in the imperative: {words[0]}"
    if len(lines) > 1 and lines[1].strip():
        yield "an empty line follows the first line"
    if not "".join(lines[1:]).strip():
        yield "the body says what changes and why"


def message(root: Path) -> str:
    """Return the description to check."""
    stand_in = root / "message"
    if stand_in.is_file():
        return stand_in.read_text()
    title = os.environ.get("PR_TITLE")
    if title:
        return f"{title}\n\n{os.environ.get('PR_BODY', '')}".replace("\r", "")
    command = ["git", "-C", str(root), "log", "-1", "--format=%B"]
    return subprocess.run(command, capture_output=True, text=True, check=True).stdout


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    problems = list(message_faults(message(parser.parse_args().root)))
    for problem in problems:
        print(problem)
    print(f"{len(problems)} description problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
