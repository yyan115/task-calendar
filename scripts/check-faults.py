#!/usr/bin/env python3
"""Fails when a check misses the fault planted for it.

Under checks/faults, an analyzer fault is a file that breaks one rule, and names the finding that
must be reported in its first lines, as "expect: <name>". A fault for one of the project's own
checks is a small tree of its own, with the text that the check must print in a file named expect.
Run with the groups to check: kotlin, lint, scripts, trees, web. The scripts group needs Ruff,
hadolint and zizmor on the PATH.
"""

import argparse
import json
import re
import shutil
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
from collections.abc import Iterator
from contextlib import contextmanager
from pathlib import Path

from faults import FAULTS, ROOT, Found, add, run
from web_faults import eslint_found, vitest_found

HEADER_LINES = 3
EXPECT = re.compile(r"expect: ([\w./:@-]+)")


def gradle(*tasks: str) -> str:
    """Run Gradle tasks with the planted faults included."""
    return run(["./gradlew", "-Pfaults", *tasks, "--continue", "--rerun-tasks"])


def ktlint_found() -> Found:
    """Report what ktlint finds in its faults."""
    report = ROOT / "build" / "faults" / "ktlint.json"
    report.unlink(missing_ok=True)
    print(gradle("ktlintFaults"))
    found: Found = {}
    for file in json.loads(report.read_text()):
        for error in file["errors"]:
            add(found, file["file"], error["rule"])
    return found


def detekt_found() -> Found:
    """Report what detekt, with type information, finds in its faults."""
    reports = ROOT / "checks" / "fault-runner" / "build" / "reports" / "detekt"
    shutil.rmtree(reports, ignore_errors=True)
    print(gradle(":fault-runner:detektMain"))
    found: Found = {}
    for report in reports.rglob("*.xml"):
        for file in ET.parse(report).getroot().iter("file"):
            for error in file.iter("error"):
                add(found, file.attrib["name"], error.attrib["source"].rsplit(".", 1)[-1])
    return found


def recursion_found() -> Found:
    """Report the recursion found in the compiled fault."""
    print(gradle(":fault-runner:compileRecursionKotlin"))
    classes = "checks/fault-runner/build/classes/kotlin/recursion"
    output = gradle(":recursion:run", f"--args={classes}")
    print(output)
    reported = "recursion: " in output
    return {"Recursion.kt": {"recursion:"}} if reported else {}


def compiler_found() -> Found:
    """Report what the compiler, with warnings as errors, finds in its faults."""
    output = gradle(":fault-runner:compileCompilerKotlin")
    print(output)
    found: Found = {}
    for file, finding in re.findall(r"^[we]: (\S+?\.kt):\d+:\d+ \[(\w+)\]", output, re.MULTILINE):
        add(found, file, finding)
    return found


def ruff_found() -> Found:
    """Report what Ruff and its formatter find in their faults."""
    folder = str(FAULTS / "python")
    config = ["--config", str(ROOT / "ruff.toml"), "--no-cache", "--force-exclude"]
    listed = subprocess.run(
        ["ruff", "check", *config, "--output-format=json", folder],
        capture_output=True,
        text=True,
        check=False,
    )
    found: Found = {}
    for finding in json.loads(listed.stdout):
        add(found, finding["filename"], finding["code"])
    for line in run(["ruff", "format", *config, "--diff", folder]).splitlines():
        if line.startswith("--- "):
            add(found, line.removeprefix("--- ").split("\t")[0], "format")
    return found


def lint_found() -> Found:
    """Report what Android lint, with the settings of the app, finds in its faults."""
    planted_in = ROOT / "android" / "src" / "debug" / "java" / "app" / "taskcalendar" / "faults"
    report = ROOT / "android" / "build" / "reports" / "lint-results-standaloneDebug.xml"
    report.unlink(missing_ok=True)
    shutil.copytree(FAULTS / "lint", planted_in)
    try:
        print(run(["./gradlew", ":android:lintStandaloneDebug", "--rerun-tasks"]))
    finally:
        shutil.rmtree(planted_in)
    found: Found = {}
    for issue in ET.parse(report).getroot().iter("issue"):
        for location in issue.iter("location"):
            add(found, location.attrib["file"], issue.attrib["id"])
    return found


#: The faults of each group, by folder, and the check that must find them.
GROUPS = {
    "kotlin": {
        ("ktlint",): ktlint_found,
        ("detekt",): detekt_found,
        ("compiler", "kotlin"): compiler_found,
        ("recursion",): recursion_found,
    },
    "scripts": {("python",): ruff_found},
    "web": {("eslint",): eslint_found, ("vitest",): vitest_found},
    "lint": {("lint",): lint_found},
}

#: The checks that run on a tree holding one fault, by folder of the faults, and by group.
TREES = {
    "scripts": {
        "docker": ("check-dockerfile", "hadolint"),
        "secrets": ("gitleaks",),
        "workflows": ("check-workflows", "zizmor"),
    },
    "vulnerabilities": {"vulnerabilities": ("check-vulnerabilities",)},
    "trees": {
        "constructs": ("check-constructs",),
        "assertions": ("check-assertions",),
        "compose": ("check-compose-api",),
        "requirements": ("check-requirements",),
        "scorecard": ("check-scorecard",),
        "standards": ("check-standards",),
        "mutation": ("check-mutations",),
        "tests": ("check-tests",),
        "changes": ("check-change-tests",),
        "fix": ("check-fix",),
        "reproducible": ("check-reproducible",),
        "android": ("check-manifest", "check-resources"),
        "benchmark": ("check-benchmarks",),
        "change": ("check-change-size",),
        "branches": ("check-branches",),
        "commits": ("check-commits",),
        "coverage": ("check-coverage",),
        "flaky": ("check-flaky",),
        "nightly": ("check-nightly",),
        "reports": ("check-reports",),
        "settings": ("check-repository-settings",),
        "repo": ("check-repository",),
        "security": ("check-crypto",),
        "version": ("check-version",),
        "gradle": ("check-build", "check-build-files", "check-android-build"),
        "readme": ("check-readme",),
        "security-docs": ("check-security-docs",),
        "layers": ("check-layers",),
        "viewmodels": ("check-viewmodels",),
        "size": ("check-size",),
        "screens": ("check-screens",),
    },
}


def expected(fault: Path) -> str | None:
    """Return the finding that a fault must raise."""
    header = "\n".join(fault.read_text().splitlines()[:HEADER_LINES])
    match = EXPECT.search(header)
    return match.group(1) if match else None


def missed(folders: tuple[str, ...], found: Found) -> Iterator[str]:
    """Report the faults that the check did not find."""
    for folder in folders:
        for fault in sorted((FAULTS / folder).iterdir()):
            name = expected(fault)
            where = fault.relative_to(ROOT)
            if name is None:
                yield f"{where}: names no expected finding"
            elif name not in found.get(fault.name, set()):
                reported = ", ".join(sorted(found.get(fault.name, set()))) or "nothing"
                yield f"{where}: {name} was not reported, only {reported}"


def command_of(check: str, tree: Path) -> list[str]:
    """Return how a check is run on a tree."""
    if check == "gitleaks":
        return ["gitleaks", "dir", "--no-banner", "--redact", str(tree)]
    if check == "hadolint":
        return ["hadolint", str(tree / "Dockerfile")]
    if check == "zizmor":
        return ["zizmor", "--pedantic", "--offline", str(tree / ".github" / "workflows")]
    return [sys.executable, str(ROOT / "scripts" / f"{check}.py"), "--root", str(tree)]


@contextmanager
def planted(tree: Path) -> Iterator[Path]:
    """Give a tree as the check is to see it.

    README.md is the only Markdown file of the repository, so a fault keeps its Markdown under a
    name that ends in .md.txt. Such a tree is copied, and the files get their names there.
    """
    if not any(tree.rglob("*.md.txt")):
        yield tree
        return
    with tempfile.TemporaryDirectory() as folder:
        copy = Path(shutil.copytree(tree, Path(folder) / tree.name))
        for path in list(copy.rglob("*.md.txt")):
            path.rename(path.with_suffix(""))
        yield copy


def missed_trees(folder: str, checks: tuple[str, ...]) -> Iterator[str]:
    """Report the trees whose fault none of the checks of their folder found."""
    for tree in sorted((FAULTS / folder).iterdir()):
        wanted = (tree / "expect").read_text().strip()
        output, failed = "", False
        with planted(tree) as seen:
            for check in checks:
                done = subprocess.run(
                    command_of(check, seen), capture_output=True, text=True, check=False
                )
                output += done.stdout + done.stderr
                failed = failed or done.returncode != 0
        if not failed or wanted not in output:
            yield f"{tree.relative_to(ROOT)}: not reported: {wanted}"


def main() -> None:
    """Run the checks of the chosen groups against their faults."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("groups", nargs="+", choices=sorted({*GROUPS, *TREES}))
    problems: list[str] = []
    count = 0
    for group in parser.parse_args().groups:
        for folder, checks in TREES.get(group, {}).items():
            problems += missed_trees(folder, checks)
            count += len(list((FAULTS / folder).iterdir()))
        for folders, check in GROUPS.get(group, {}).items():
            problems += missed(folders, check())
            count += sum(len(list((FAULTS / folder).iterdir())) for folder in folders)
    for problem in problems:
        print(problem)
    print(f"{count} planted faults, {len(problems)} missed")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
