#!/usr/bin/env python3
"""Fails when the tests of a fix pass on the code that the fix changes.

The changed tests of the branch run on the program of the main branch. At least one of them has to
fail there. A build that fails runs no test, and does not count. A fault holds the results of such a
run in the folder "results".
"""

import argparse
import os
import re
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TESTS = re.compile(r"^(core|server|android)/src/(test\w*|sharedTest\w*)/|^web/test/")
#: The command that runs the tests of a part, and where it leaves their results.
PARTS = {
    "core/": (
        ["./gradlew", "-PskipAndroid", ":core:test", "--continue"],
        "core/build/test-results",
    ),
    "server/": (
        ["./gradlew", "-PskipAndroid", ":server:test", "--continue"],
        "server/build/test-results",
    ),
    "android/": (
        ["./gradlew", ":android:testSyncDebugUnitTest", "--continue"],
        "android/build/test-results",
    ),
    "web/": (
        ["npm", "--prefix", "web", "test", "--", "--reporter=junit", "--outputFile=web.xml"],
        "web",
    ),
}


def git(*arguments: str) -> str:
    """Return the output of git."""
    done = subprocess.run(
        ["git", "-C", str(ROOT), *arguments], capture_output=True, text=True, check=True
    )
    return done.stdout


def failures(results: Path, names: set[str] | None = None) -> int:
    """Return how many tests failed, by the reports in a folder.

    With names, only the tests of the classes of those files count.
    """
    count = 0
    for report in results.rglob("*.xml"):
        if "node_modules" in report.parts:
            continue
        for case in ET.parse(report).getroot().iter("testcase"):
            of_change = names is None or names.intersection(
                re.split(r"[./$]", case.get("classname", ""))
            )
            if of_change and case.find("failure") is not None:
                count += 1
    return count


def run_on_base() -> int:
    """Run the changed tests on the code of the main branch and return how many failed."""
    base = os.environ.get("BASE_SHA") or git("merge-base", "origin/main", "HEAD").strip()
    changed = [
        path
        for path in git("diff", "--name-only", "--diff-filter=d", f"{base}...HEAD").splitlines()
        if TESTS.search(path)
    ]
    with tempfile.TemporaryDirectory() as folder:
        tree = Path(folder) / "base"
        git("worktree", "add", "--detach", str(tree), base)
        for path in changed:
            (tree / path).parent.mkdir(parents=True, exist_ok=True)
            (tree / path).write_text(git("show", f"HEAD:{path}"))
        names = {Path(path).name.split(".")[0] for path in changed}
        count = 0
        for part, (command, results) in PARTS.items():
            if any(path.startswith(part) for path in changed):
                if part == "web/":
                    subprocess.run(["npm", "--prefix", "web", "ci"], cwd=tree, check=True)
                subprocess.run(command, cwd=tree, check=False)
                count += failures(tree / results, names)
        git("worktree", "remove", "--force", str(tree))
    return count


def main() -> None:
    """Report whether a test of the change fails without the change."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=ROOT)
    root = parser.parse_args().root
    given = root / "results"
    count = failures(given) if given.is_dir() else run_on_base()
    if not count:
        print("no changed test fails without the fix")
    print(f"{count} tests fail without the fix")
    sys.exit(0 if count else 1)


if __name__ == "__main__":
    main()
