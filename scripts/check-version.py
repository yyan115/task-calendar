#!/usr/bin/env python3
"""Fails when the version does not follow Semantic Versioning."""

import argparse
import re
import subprocess
import sys
from collections.abc import Iterator
from pathlib import Path

VERSION = re.compile(r"(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)")


def parse(text: str) -> tuple[int, int, int] | None:
    """Return the numbers of a version, or None when it is not one."""
    found = VERSION.fullmatch(text.strip())
    return (int(found[1]), int(found[2]), int(found[3])) if found else None


def released(root: Path) -> list[str]:
    """Return the tags of the releases, or the version a fault gives as released."""
    stand_in = root / "PREVIOUS"
    if stand_in.is_file():
        return [f"v{stand_in.read_text().strip()}"]
    command = ["git", "-C", str(root), "tag", "--list", "v*"]
    done = subprocess.run(command, capture_output=True, text=True, check=False)
    return done.stdout.split() if (root / ".git").exists() else []


def step_faults(now: tuple[int, int, int], before: tuple[int, int, int]) -> Iterator[str]:
    """Check how the version moved from the last release."""
    if now < before:
        yield "the version is lower than the last release"
    elif now[0] > before[0] and now[1:] != (0, 0):
        yield "a new major version starts at .0.0"
    elif now[0] == before[0] and now[1] > before[1] and now[2] != 0:
        yield "a new minor version starts at patch 0"


def faults(root: Path) -> Iterator[str]:
    """Every fault of the version."""
    version = root / "VERSION"
    if version.is_file():
        now = parse(version.read_text())
        if now is None:
            yield f"VERSION is not MAJOR.MINOR.PATCH: {version.read_text().strip()}"
        tags = released(root)
        for tag in tags:
            if not tag.startswith("v") or parse(tag[1:]) is None:
                yield f"the tag {tag} does not name a version"
        older = [found for tag in tags if (found := parse(tag[1:]))]
        if now and older:
            yield from step_faults(now, max(older))
    readme = root / "README.md"
    if readme.is_file():
        text = readme.read_text()
        for part in ("## API", '"version": 1', "public interface"):
            if part not in text:
                yield f"README.md does not declare the public interface: {part}"


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    problems = list(faults(parser.parse_args().root))
    for problem in problems:
        print(problem)
    print(f"{len(problems)} version problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
