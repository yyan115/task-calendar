#!/usr/bin/env python3
"""Fails when a planted fault went unnoticed by the tests and is not explained.

core/mutation-accepted.txt lists the faults that cannot change behaviour, one per line:
    class | method | mutator | description | source line | reason
The source line is the text of the changed line, so that an entry covers that line only.
"""

import argparse
import sys
import xml.etree.ElementTree as ET
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
REPORT = "core/build/reports/pitest/mutations.xml"
ACCEPTED = "core/mutation-accepted.txt"
SOURCES = "core/src/main/kotlin/app/taskcalendar/core"


def source_line(root: Path, mutation: ET.Element) -> str:
    """Return the text of the line that the mutation changed."""
    lines = (root / SOURCES / mutation.findtext("sourceFile", "")).read_text().splitlines()
    number = int(mutation.findtext("lineNumber", "0"))
    # Code copied in from the standard library has line numbers past the end of the file.
    return lines[number - 1].strip() if 0 < number <= len(lines) else f"(inlined line {number})"


def key(root: Path, mutation: ET.Element) -> str:
    """Return the line that names a mutation in the list of accepted ones."""

    def text(name: str) -> str:
        return mutation.findtext(name, "").strip()

    return " | ".join(
        (
            text("mutatedClass").removeprefix("app.taskcalendar.core."),
            text("mutatedMethod"),
            text("mutator").rsplit(".", 1)[-1],
            text("description"),
            source_line(root, mutation),
        )
    )


def accepted(root: Path) -> dict[str, str]:
    """Read the explained mutations and their reasons."""
    entries = {}
    for line in (root / ACCEPTED).read_text().splitlines():
        if line.strip() and not line.startswith("#"):
            name, _, reason = line.rpartition(" | ")
            if not reason.strip():
                sys.exit(f"No reason given: {line}")
            entries[name] = reason
    return entries


def main() -> None:
    """Fail on a mutation that survived unexplained, or an explanation no longer needed."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=ROOT)
    root = parser.parse_args().root
    mutations = list(ET.parse(root / REPORT).getroot())
    statuses = Counter(m.get("status") for m in mutations)
    print(", ".join(f"{status.lower()}: {count}" for status, count in sorted(statuses.items())))
    explained = accepted(root)
    unnoticed = [m for m in mutations if m.get("status") in ("SURVIVED", "NO_COVERAGE")]
    unexplained = [m for m in unnoticed if key(root, m) not in explained]
    for mutation in unexplained:
        print(f"UNNOTICED  {key(root, mutation)}  (line {mutation.findtext('lineNumber')})")
    # A fault that ran out of time counts as noticed, but how often depends on how busy the
    # machine is.
    # Its entry is kept until a run kills it for sure.
    undecided = {key(root, m) for m in mutations if m.get("status") == "TIMED_OUT"}
    stale = set(explained) - {key(root, m) for m in unnoticed} - undecided
    for name in sorted(stale):
        print(f"NO LONGER NEEDED  {name}")
    explained_count = len(unnoticed) - len(unexplained)
    print(
        f"{len(mutations)} faults planted, {explained_count} explained, "
        f"{len(unexplained)} unexplained"
    )
    sys.exit(1 if unexplained or stale or not mutations else 0)


if __name__ == "__main__":
    main()
