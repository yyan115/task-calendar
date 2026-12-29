#!/usr/bin/env python3
"""Fails when a manifest of the app declares what it should not, or misses what it should.

The app has no service of its own, and the sync version declares a network security configuration.
"""

import argparse
import sys
import xml.etree.ElementTree as ET
from collections.abc import Iterator
from pathlib import Path

ANDROID = "{http://schemas.android.com/apk/res/android}"


def faults(root: Path) -> Iterator[str]:
    """Every fault of the manifests."""
    for path in sorted(root.glob("*/src/*/AndroidManifest.xml")):
        name = path.relative_to(root)
        manifest = ET.parse(path).getroot()
        for service in manifest.iter("service"):
            yield f"{name}: declare no service: {service.get(ANDROID + 'name')}"
        uses = [use.get(ANDROID + "name") for use in manifest.iter("uses-permission")]
        configured = any(
            application.get(ANDROID + "networkSecurityConfig")
            for application in manifest.iter("application")
        )
        if "android.permission.INTERNET" in uses and not configured:
            yield f"{name}: declare a network security configuration"


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    problems = list(faults(parser.parse_args().root))
    for problem in problems:
        print(problem)
    print(f"{len(problems)} manifest problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
