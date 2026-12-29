#!/usr/bin/env python3
"""Fails when the release build of the app falls short of Android's practices.

It must be shrunk, keep up with the platform and hold no tools that only debugging needs.
"""

import argparse
import re
import sys
from collections.abc import Iterator
from pathlib import Path

from kotlin_source import blank

#: The newest platform of Android. Android lint reports a newer one once it is out.
NEWEST_SDK = 37
#: Android 12, the oldest version that the app supports.
OLDEST_SDK = 31
DEBUG_ONLY = re.compile(
    r"^\s*(implementation|api)\((?:platform\()?libs\.[\w.]*(tooling|test|leakcanary)[\w.]*",
    re.IGNORECASE | re.MULTILINE,
)
SETTINGS = (
    (r"\bisMinifyEnabled\s*=\s*true\b", "shrink the release build with R8"),
    (r"\bisShrinkResources\s*=\s*true\b", "remove unused resources from the release build"),
)


def number(text: str, pattern: str) -> int | None:
    """Return the number that a pattern finds."""
    found = re.search(pattern, text)
    return int(found.group(1)) if found else None


def sdk_faults(text: str) -> Iterator[str]:
    """Check the platform versions."""
    minimum = number(text, r"\bminSdk\s*=\s*(\d+)")
    if minimum is not None and minimum < OLDEST_SDK:
        yield f"the oldest supported Android version is API {OLDEST_SDK}, not {minimum}"
    target = number(text, r"\btargetSdk\s*=\s*(\d+)")
    if target is not None and target < NEWEST_SDK:
        yield f"target the newest Android platform, API {NEWEST_SDK}"
    compiled = number(text, r"\bcompileSdk\b[^\n]*?(?:=\s*|release\()(\d+)") or number(
        text, r"\bcompileSdk\s*\{\s*version\s*=\s*release\((\d+)"
    )
    if compiled is not None and compiled < NEWEST_SDK:
        yield f"build with the newest Android platform, API {NEWEST_SDK}"


def release_faults(module: Path, text: str) -> Iterator[str]:
    """Check what the release build holds."""
    for pattern, rule in SETTINGS:
        if not re.search(pattern, text):
            yield rule
    if DEBUG_ONLY.search(text):
        yield "keep debugging libraries out of the release build"
    profile = module / "src" / "main" / "generated" / "baselineProfiles" / "baseline-prof.txt"
    if "profileinstaller" not in text or not profile.is_file():
        yield "ship a baseline profile with the release build"


def faults(root: Path) -> Iterator[str]:
    """Every fault of the build of the app."""
    properties = root / "gradle.properties"
    if properties.is_file() and "enableR8.fullMode=false" in properties.read_text():
        yield "gradle.properties: keep R8 in full mode"
    for path in sorted(root.glob("*/build.gradle.kts")):
        text, _ = blank(path.read_text())
        if "android.application" not in text:
            continue
        where = path.relative_to(root)
        for fault in (*sdk_faults(text), *release_faults(path.parent, text)):
            yield f"{where}: {fault}"


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    problems = list(faults(parser.parse_args().root))
    for problem in problems:
        print(problem)
    print(f"{len(problems)} app build problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
