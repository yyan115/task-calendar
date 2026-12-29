"""The planted faults of the web page: what ESLint and the coverage of the unit tests report."""

import json
import re
import shutil
import subprocess

from faults import FAULTS, ROOT, Found, add, run


def eslint_found() -> Found:
    """Report what ESLint, with the types of the project, finds in its faults."""
    web = ROOT / "web"
    copies = web / "src" / "planted-faults"
    shutil.rmtree(copies, ignore_errors=True)
    shutil.copytree(FAULTS / "eslint", copies)
    try:
        command = ["npx", "eslint", "--format", "json", "src/planted-faults"]
        listed = subprocess.run(command, cwd=web, capture_output=True, text=True, check=False)
    finally:
        shutil.rmtree(copies)
    found: Found = {}
    for file in json.loads(listed.stdout):
        for message in file["messages"]:
            add(found, file["filePath"], message["ruleId"] or message["message"])
    return found


#: A test that loads the planted faults, so that their branches are measured.
LOADER = """import { expect, test } from 'vitest'

test('loads the planted faults', () => {
  const faults = import.meta.glob('../../src/planted-faults/*.ts', { eager: true })
  expect(Object.keys(faults)).not.toHaveLength(0)
})
"""


def vitest_found() -> Found:
    """Report what the coverage of the unit tests, at its threshold, finds in its faults."""
    web = ROOT / "web"
    copies = web / "src" / "planted-faults"
    loader = web / "test" / "planted-faults"
    shutil.rmtree(copies, ignore_errors=True)
    shutil.rmtree(loader, ignore_errors=True)
    shutil.copytree(FAULTS / "vitest", copies)
    loader.mkdir()
    (loader / "load.test.ts").write_text(LOADER)
    try:
        output = run(
            [
                "npx",
                "vitest",
                "run",
                "test/planted-faults",
                "--coverage",
                "--coverage.include=src/planted-faults/**",
                "--coverage.thresholds.perFile",
            ],
            cwd=web,
        )
    finally:
        shutil.rmtree(copies)
        shutil.rmtree(loader)
    print(output)
    found: Found = {}
    missing = r"Coverage for (\w+) \([^)]*\) does not meet .*? for (\S+?\.ts)"
    for finding, file in re.findall(missing, output):
        add(found, file, finding)
    return found
