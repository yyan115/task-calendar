"""Reads GitHub for the checks of the repository, or a file that stands in for it in a fault."""

import json
import os
import subprocess
from pathlib import Path

REPOSITORY = os.environ.get("GITHUB_REPOSITORY", "yyan115/task-calendar")


def read(root: Path, name: str, path: str) -> list | dict:
    """Return the answer of the API for a path of the repository.

    A fault holds the answer in <name>.json instead.
    """
    stand_in = root / f"{name}.json"
    if stand_in.is_file():
        return json.loads(stand_in.read_text())
    command = ["gh", "api", f"repos/{REPOSITORY}{path}"]
    done = subprocess.run(command, capture_output=True, text=True, check=True)
    return json.loads(done.stdout)
