#!/usr/bin/env python3
"""Fails when README.md leaves out a part of the security documentation that OWASP ASVS asks for."""

import argparse
import re
import sys
from collections.abc import Iterator
from pathlib import Path

#: Each section, the words it must hold, and the requirements that ask for it.
SECTIONS = (
    ("Sign-in", ("one way to sign in", "default password"), "6.1.3, 6.3.4"),
    ("Sign-in", ("Context words", "do not count"), "6.1.2"),
    ("Sign-in", ("wrong passwords", "refused for"), "6.1.1"),
    ("Sign-in", ("To change it",), "6.2.2"),
    ("Sessions", ("without use", "365 days"), "7.1.1"),
    ("Sessions", ("number of sessions",), "7.1.2"),
    ("Access rules", ("Signed in", "Anyone", "field", "address"), "8.1.1 to 8.1.4"),
    ("Input validation", ("characters", "Combined rules"), "2.1.1, 2.1.2"),
    ("Limits", ("Request body", "per address", "Time for one request"), "2.1.3"),
    ("Browsers", ("Content Security Policy", "show a notice"), "3.1.1, 3.7.5"),
    (
        "Connections and resources",
        ("connects to nothing", "one connection", "60 seconds"),
        "13.1.1 to 13.1.3, 13.2.6",
    ),
    ("Data protection", ("Secret", "Personal", "Public", "Kept"), "14.1.1, 14.1.2, 14.2.4"),
    (
        "Cryptography and keys",
        ("SHA-256", "HMAC", "SP 800-57", "post-quantum"),
        "11.1.1, 11.1.2, 11.1.4",
    ),
    ("Secrets and rotation", ("APP_PASSWORD", "Replaced"), "13.1.4, 13.3.4"),
    ("Logging", ("Events", "Kept", "administrator"), "16.1.1, 16.2.3"),
    ("Dependencies", ("critical", "high", "medium"), "15.1.1"),
    ("Dependencies", ("most resources", "from outside", "evaluates no input"), "15.1.3 to 15.1.5"),
)
#: Sections that another part of README.md holds.
OUTSIDE = (
    ("Privacy", ("no ads", "receives no data"), "MASVS-PRIVACY-3"),
    ("Testing", ("Risk", "Tests"), "a test strategy"),
)


def sections(text: str) -> dict[str, str]:
    """Return the text under each heading of the second and third level."""
    parts = re.split(r"^##+ (.+)$", text, flags=re.MULTILINE)
    return dict(zip(parts[1::2], parts[2::2], strict=True))


def faults(root: Path) -> Iterator[str]:
    """Every part of the documentation that is missing."""
    found = sections((root / "README.md").read_text())
    for name, words, rule in (*SECTIONS, *OUTSIDE):
        body = found.get(name)
        if body is None:
            yield f"no section {name}, for {rule}"
            continue
        missing = [word for word in words if word not in body]
        if missing:
            yield f"the section {name} does not cover {rule}: {', '.join(missing)}"


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    problems = list(dict.fromkeys(faults(parser.parse_args().root)))
    for problem in problems:
        print(f"README.md: {problem}")
    print(f"{len(problems)} security documentation problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
