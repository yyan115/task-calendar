#!/usr/bin/env python3
"""Fails when the files of the build leave the practices of Gradle's guide.

These are the properties, the wrapper, the version catalog and the repositories.
"""

import argparse
import re
import sys
import tomllib
from collections.abc import Iterator
from itertools import pairwise
from pathlib import Path

from kotlin_source import blank

SKIPPED = {"build", ".gradle", "faults", "node_modules"}
PROPERTIES = (
    ("org.gradle.caching", "true", "use the build cache"),
    ("org.gradle.configuration-cache", "true", "use the configuration cache"),
    ("org.gradle.jvmargs", "-Dfile.encoding=UTF-8", "set the encoding of the build to UTF-8"),
)
REPOSITORY = re.compile(
    r"^\s*(google|mavenCentral|gradlePluginPortal|mavenLocal|maven)\b", re.MULTILINE
)
ALIAS = re.compile(r"[a-z][a-zA-Z0-9]*(-[a-zA-Z0-9]+)*")
#: Words that say nothing as the whole name of an entry.
GENERIC = {"core", "java", "gradle", "module", "sdk", "common", "library"}


def properties(path: Path) -> dict[str, str]:
    """Read a properties file."""
    lines = (line.partition("=") for line in path.read_text().splitlines() if "=" in line)
    return {key.strip(): value.strip() for key, _, value in lines if not key.startswith("#")}


def property_faults(root: Path) -> Iterator[str]:
    """Check gradle.properties."""
    path = root / "gradle.properties"
    if not path.is_file():
        return
    found = properties(path)
    for key, wanted, rule in PROPERTIES:
        if wanted not in found.get(key, ""):
            yield f"gradle.properties: {rule}: {key}"
    if found.get("org.gradle.configuration-cache.problems") == "warn":
        yield "gradle.properties: let problems of the configuration cache fail the build"


def wrapper_faults(root: Path) -> Iterator[str]:
    """Check the properties of the Gradle wrapper."""
    path = root / "gradle" / "wrapper" / "gradle-wrapper.properties"
    if not path.is_file():
        return
    found = properties(path)
    if not found.get("distributionUrl", "").endswith("-bin.zip"):
        yield f"{path.name}: use the bin distribution"
    if not found.get("distributionSha256Sum"):
        yield f"{path.name}: verify the distribution by its SHA-256"


def alias_faults(alias: str, module: str) -> Iterator[str]:
    """Check the name of one library or plugin."""
    segments = alias.split("-")
    repeats = any(first == second for first, second in pairwise(segments))
    if not ALIAS.fullmatch(alias) or repeats or alias in GENERIC:
        yield f"name the catalog entry as the guide shows: {alias}"
    if module.endswith("-gradle-plugin") and not alias.endswith("-plugin"):
        yield f"end the name of a plugin library with -plugin: {alias}"


def catalog_faults(root: Path) -> Iterator[str]:
    """Check the version catalog."""
    path = root / "gradle" / "libs.versions.toml"
    if not path.is_file():
        return
    catalog = tomllib.loads(path.read_text())
    for section in ("libraries", "plugins"):
        for alias, entry in catalog.get(section, {}).items():
            details = entry if isinstance(entry, dict) else {"module": entry}
            if isinstance(details.get("version"), str) or isinstance(entry, str):
                yield f"{path.name}: refer to a version of the catalog: {alias}"
            for fault in alias_faults(alias, details.get("module", "")):
                yield f"{path.name}: {fault}"


def block(code: str, start: int) -> str:
    """Return the block that opens at or after start."""
    depth, first = 0, code.find("{", start)
    for position in range(first, len(code)):
        depth += {"{": 1, "}": -1}.get(code[position], 0)
        if depth == 0:
            return code[first + 1 : position]
    return ""


def unfiltered(body: str) -> Iterator[str]:
    """Return the repositories of one block that take every group."""
    found = list(REPOSITORY.finditer(body))
    if len(found) < 2:  # noqa: PLR2004 - one repository has nothing to share the groups with
        return
    for index, repository in enumerate(found):
        end = found[index + 1].start() if index + 1 < len(found) else len(body)
        if "content" not in body[repository.start() : end].lower():
            yield repository.group(1)


def repository_faults(root: Path) -> Iterator[str]:
    """Check the repositories of each settings file."""
    for path in sorted(root.rglob("settings.gradle.kts")):
        if SKIPPED & set(path.relative_to(root).parts):
            continue
        text, _ = blank(path.read_text())
        for found in re.finditer(r"\brepositories\s*\{", text):
            for name in unfiltered(block(text, found.start())):
                yield f"{path.relative_to(root)}: filter the content of the repository {name}"


def faults(root: Path) -> Iterator[str]:
    """Every fault of the files of the build."""
    yield from property_faults(root)
    yield from wrapper_faults(root)
    yield from catalog_faults(root)
    yield from repository_faults(root)


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    problems = list(faults(parser.parse_args().root))
    for problem in problems:
        print(problem)
    print(f"{len(problems)} build file problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
