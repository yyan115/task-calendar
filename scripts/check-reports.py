#!/usr/bin/env python3
"""Fails when a bug report or a request has had no reply within 14 days."""

import argparse
import sys
from collections.abc import Iterator
from datetime import UTC, datetime, timedelta
from pathlib import Path

from github import read

ROOT = Path(__file__).resolve().parent.parent
LATEST_REPLY = timedelta(days=14)
MAINTAINERS = {"OWNER", "MEMBER", "COLLABORATOR"}


def faults(root: Path, now: datetime) -> Iterator[str]:
    """Every report that waits too long for a reply."""
    for issue in read(root, "issues", "/issues?state=open&per_page=100"):
        if "pull_request" in issue or issue["author_association"] in MAINTAINERS:
            continue
        opened = datetime.fromisoformat(issue["created_at"])
        if now - opened <= LATEST_REPLY:
            continue
        replies = read(root, f"comments-{issue['number']}", f"/issues/{issue['number']}/comments")
        if not any(reply["author_association"] in MAINTAINERS for reply in replies):
            yield f"issue {issue['number']} has had no reply in {LATEST_REPLY.days} days"


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=ROOT)
    problems = list(faults(parser.parse_args().root, datetime.now(UTC)))
    for problem in problems:
        print(problem)
    print(f"{len(problems)} report problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
