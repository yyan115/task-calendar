#!/usr/bin/env python3
"""Writes the software bill of materials of a release, as SPDX 2.3 JSON.

It lists every library that goes into the APKs, the server and the web page, as Gradle resolves
them and as the lock file of the web page records them.
"""

import argparse
import json
import re
import subprocess
from collections.abc import Iterator
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CONFIGURATIONS = (
    (":android", "standaloneReleaseRuntimeClasspath"),
    (":android", "syncReleaseRuntimeClasspath"),
    (":server", "runtimeClasspath"),
)
#: A library in Gradle's dependency report, with the version that was chosen after an arrow.
LIBRARY = re.compile(
    r"[+\\]--- ([\w.-]+):([\w.-]+)(?::(?:\{strictly )?([\w.+-]+)\}?)?(?: -> ([\w.+-]+))?(.*)$",
    re.MULTILINE,
)
REPOSITORY = "https://github.com/yyan115/task-calendar"


def maven(report: str) -> Iterator[str]:
    """Yield the package URL of each library of a dependency report."""
    for group, name, asked, chosen, rest in LIBRARY.findall(report):
        # A constraint only sets the version of a library that something else brings in.
        if not rest.strip().endswith("(c)"):
            yield f"pkg:maven/{group}/{name}@{chosen or asked}"


def npm(lock: dict) -> Iterator[str]:
    """Yield the package URL of each library that the web page ships."""
    for path, package in lock["packages"].items():
        if path and not package.get("dev"):
            name = path.rpartition("node_modules/")[2].replace("@", "%40")
            yield f"pkg:npm/{name}@{package['version']}"


def gradle_report(project: str, configuration: str) -> str:
    """Return Gradle's dependency report of one configuration."""
    command = ["./gradlew", "-q", f"{project}:dependencies", "--configuration", configuration]
    return subprocess.run(command, cwd=ROOT, capture_output=True, text=True, check=True).stdout


def document(version: str, created: str, urls: list[str]) -> dict:
    """Put the libraries into an SPDX document that describes this release."""
    packages = [
        {
            "SPDXID": "SPDXRef-release",
            "name": "task-calendar",
            "versionInfo": version,
            "downloadLocation": f"{REPOSITORY}/releases/tag/v{version}",
            "filesAnalyzed": False,
        }
    ]
    relationships = [("SPDXRef-DOCUMENT", "DESCRIBES", "SPDXRef-release")]
    for number, url in enumerate(urls, 1):
        name, _, release = url.partition("/")[2].rpartition("@")
        packages.append(
            {
                "SPDXID": f"SPDXRef-library-{number}",
                "name": name,
                "versionInfo": release,
                "downloadLocation": "NOASSERTION",
                "filesAnalyzed": False,
                "externalRefs": [
                    {
                        "referenceCategory": "PACKAGE-MANAGER",
                        "referenceType": "purl",
                        "referenceLocator": url,
                    }
                ],
            }
        )
        relationships.append(("SPDXRef-release", "DEPENDS_ON", f"SPDXRef-library-{number}"))
    return {
        "spdxVersion": "SPDX-2.3",
        "dataLicense": "CC0-1.0",
        "SPDXID": "SPDXRef-DOCUMENT",
        "name": f"task-calendar-{version}",
        "documentNamespace": f"{REPOSITORY}/releases/tag/v{version}#sbom",
        "creationInfo": {"created": created, "creators": ["Tool: sbom.py"]},
        "packages": packages,
        "relationships": [
            {"spdxElementId": one, "relationshipType": kind, "relatedSpdxElement": other}
            for one, kind, other in relationships
        ],
    }


def main() -> None:
    """Write the bill of materials to the file given."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path)
    output = parser.parse_args().output
    urls = {url for project, name in CONFIGURATIONS for url in maven(gradle_report(project, name))}
    urls.update(npm(json.loads((ROOT / "web/package-lock.json").read_text())))
    if not urls:
        message = "No libraries found"
        raise SystemExit(message)
    version = (ROOT / "VERSION").read_text().strip()
    # The time of the commit, so that the same source gives the same file.
    created = subprocess.run(
        ["git", "log", "-1", "--format=%cd", "--date=format-local:%Y-%m-%dT%H:%M:%SZ"],
        cwd=ROOT,
        env={"TZ": "UTC"},
        capture_output=True,
        text=True,
        check=True,
    ).stdout.strip()
    output.write_text(json.dumps(document(version, created, sorted(urls)), indent=2) + "\n")
    print(f"{len(urls)} libraries in {output}")


if __name__ == "__main__":
    main()
