#!/usr/bin/env python3
"""Fails when a library in a bill of materials has a known vulnerability, by the OSV database."""

import argparse
import json
import sys
import urllib.request
from pathlib import Path

OSV = "https://api.osv.dev/v1/querybatch"
BATCH = 500
TIMEOUT_SECONDS = 60


def libraries(document: dict) -> list[str]:
    """Return the package URL of each library."""
    return [
        reference["referenceLocator"]
        for package in document["packages"]
        for reference in package.get("externalRefs", [])
        if reference["referenceType"] == "purl"
    ]


def locked(lock: Path) -> list[str]:
    """Return the package URL of every library of the web page, tools included."""
    packages = json.loads(lock.read_text())["packages"] if lock.is_file() else {}
    return [
        f"pkg:npm/{path.rpartition('node_modules/')[2].replace('@', '%40')}@{package['version']}"
        for path, package in packages.items()
        if path
    ]


def vulnerable(urls: list[str]) -> list[str]:
    """Return each library with the vulnerabilities that are known of it."""
    found = []
    for start in range(0, len(urls), BATCH):
        part = urls[start : start + BATCH]
        body = json.dumps({"queries": [{"package": {"purl": url}} for url in part]}).encode()
        request = urllib.request.Request(OSV, data=body, method="POST")
        # The address is a constant of this file and uses HTTPS.
        with urllib.request.urlopen(request, timeout=TIMEOUT_SECONDS) as answer:  # noqa: S310
            results = json.load(answer)["results"]
        for url, result in zip(part, results, strict=True):
            names = ", ".join(entry["id"] for entry in result.get("vulns", []))
            if names:
                found.append(f"{url}: {names}")
    return found


def main() -> None:
    """Report every vulnerable library."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    root = parser.parse_args().root
    document = json.loads((root / "sbom.spdx.json").read_text())
    urls = sorted({*libraries(document), *locked(root / "web" / "package-lock.json")})
    problems = vulnerable(urls)
    for problem in problems:
        print(problem)
    print(f"{len(urls)} libraries, {len(problems)} with known vulnerabilities")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
