#!/usr/bin/env python3
"""Fails when the repository misses a file or a setting that it needs, or holds one it must not."""

import argparse
import re
import subprocess
import sys
from collections.abc import Iterator
from pathlib import Path

#: The only build output kept in the repository. The workflow verifies it against Gradle's sums.
BINARIES_KEPT = {"gradle/wrapper/gradle-wrapper.jar"}
BINARY = re.compile(r"\.(jar|class|apk|aab|exe|so|dll|dylib|dex|war|keystore|jks)$")
BASELINE = re.compile(r"(^|/)(lint-baseline|detekt-baseline|baseline)\.xml$")
OPEN_LICENSES = re.compile(
    r"Apache License|MIT License|BSD|Mozilla Public License|GNU (LESSER )?GENERAL"
)
SUPPRESSION = re.compile(
    r"@Suppress(Lint|Warnings)?\(|# noqa|eslint-disable|shellcheck disable=|hadolint ignore"
    r"|tools:ignore"
)
#: A comment that starts, goes on or ends on the line.
REASON = re.compile(r"(#|//|/\*|<!--).*[a-z]{3,}|^\s*\*|[a-z]{3,}.*-->")
#: The lines above a suppression that may hold its reason.
REASON_LINES = 3
ECOSYSTEMS = ("gradle", "npm", "github-actions", "docker", "pip")
SKIPPED = {".git", "build", "node_modules", "faults", "dist"}


def tracked(root: Path) -> list[str]:
    """Return the files of the repository."""
    if (root / ".git").exists():
        command = ["git", "-C", str(root), "ls-files"]
        done = subprocess.run(command, capture_output=True, text=True, check=True)
        # The planted faults hold what this check refuses.
        return [name for name in done.stdout.split("\n") if not name.startswith("checks/faults/")]
    found = (path.relative_to(root) for path in root.rglob("*") if path.is_file())
    return [path.as_posix() for path in found if not SKIPPED & set(path.parts)]


def read(path: Path) -> str:
    """Return a file's text, or nothing when it is missing."""
    return path.read_text() if path.is_file() else ""


def required_files(root: Path, files: list[str]) -> Iterator[str]:
    """Check the files that a public repository needs."""
    license_text = read(root / "LICENSE")
    if "README.md" not in files:
        yield "no README.md"
    if not license_text:
        yield "no LICENSE at the top level"
    elif not OPEN_LICENSES.search(license_text):
        yield "the license is not an open source license"
    if not re.search(r"^\*\s+@\S+", read(root / ".github" / "CODEOWNERS"), re.MULTILINE):
        yield "no owner of every file in .github/CODEOWNERS"
    updates = read(root / ".github" / "dependabot.yml")
    if not updates:
        yield "no dependency update tool"
    for ecosystem in ECOSYSTEMS if updates else ():
        if f"package-ecosystem: {ecosystem}" not in updates:
            yield f"Dependabot does not update {ecosystem}"
    if (root / "web" / "package.json").is_file() and "web/package-lock.json" not in files:
        yield "no lock file for the web page"
    if (root / "gradlew").is_file() and "gradle/verification-metadata.xml" not in files:
        yield "no verification of the dependencies of Gradle"


def forbidden_files(root: Path, files: list[str]) -> Iterator[str]:
    """Check for files that must not be kept."""
    for name in files:
        if BINARY.search(name) and name not in BINARIES_KEPT:
            yield f"{name}: keep no generated executables"
        if name.endswith(".md") and name != "README.md":
            yield f"{name}: README.md is the only Markdown file"
        if BASELINE.search(name):
            yield f"{name}: keep no baseline of accepted findings"
    for module in sorted({name.split("/")[0] for name in files if name.endswith(".kt")}):
        if module in {"checks", "build-logic"}:
            continue
        if not (root / module / "build.gradle.kts").is_file():
            yield f"{module}: build with Gradle, the common tool"


def suppressions(root: Path, files: list[str]) -> Iterator[str]:
    """Each suppressed finding that gives no reason."""
    for name in files:
        path = root / name
        if "faults/" in name or name.endswith((".md", ".json")) or not path.is_file():
            continue
        lines = path.read_text(errors="ignore").splitlines()
        for number, line in enumerate(lines):
            if not SUPPRESSION.search(line) or name == "scripts/check-repository.py":
                continue
            found = SUPPRESSION.search(line)
            after = line[found.end() :]
            above = lines[max(0, number - REASON_LINES) : number]
            if " - " not in after and not any(REASON.search(text) for text in above):
                yield f"{name}:{number + 1}: give the reason for the suppression"


def unrun_checks(root: Path) -> Iterator[str]:
    """Check that one command runs every check, or says why it cannot."""
    everything = root / "scripts" / "check-all.sh"
    if not everything.is_file():
        return
    run = everything.read_text()
    words = set(re.findall(r"[\w-]+", run))
    for check in sorted((root / "scripts").glob("check-*.py")):
        if not words.intersection((check.stem, check.stem.removeprefix("check-"))):
            yield f"scripts/{check.name} is not run by scripts/check-all.sh"


def history(root: Path) -> Iterator[str]:
    """Check that the changes and their authors are kept."""
    command = ["git", "-C", str(root), "rev-list", "--count", "HEAD"]
    done = subprocess.run(command, capture_output=True, text=True, check=False)
    if not (root / ".git").exists() or done.returncode or int(done.stdout) < 2:  # noqa: PLR2004
        yield "no history of changes"


def faults(root: Path) -> Iterator[str]:
    """Every fault of the repository."""
    files = [name for name in tracked(root) if name]
    yield from required_files(root, files)
    yield from forbidden_files(root, files)
    yield from suppressions(root, files)
    yield from history(root)
    yield from unrun_checks(root)


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    problems = list(faults(parser.parse_args().root))
    for problem in problems:
        print(problem)
    print(f"{len(problems)} repository problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
