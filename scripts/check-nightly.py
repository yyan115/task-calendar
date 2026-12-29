#!/usr/bin/env python3
"""Fails while the last nightly run on main failed, except for the change that repairs it.

A repair is a pull request with the label nightly-repair.
"""

import argparse
import os
import subprocess
import sys
from pathlib import Path

from github import read

ROOT = Path(__file__).resolve().parent.parent
RUNS = "/actions/workflows/nightly.yml/runs?branch=main&status=completed&per_page=1"


def main() -> None:
    """Report a failed nightly run."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=ROOT)
    try:
        runs = read(parser.parse_args().root, "runs", RUNS)["workflow_runs"]
    except subprocess.CalledProcessError as failed:
        # GitHub knows no such workflow until the change that adds it is on main.
        if "HTTP 404" not in failed.stderr:
            raise
        runs = []
    repairs = "nightly-repair" in os.environ.get("PR_LABELS", "").split(",")
    if runs and runs[0]["conclusion"] != "success" and not repairs:
        print(f"the nightly run failed, repair it first: {runs[0]['html_url']}")
        sys.exit(1)
    print("the last nightly run passed, or there is none yet")


if __name__ == "__main__":
    main()
