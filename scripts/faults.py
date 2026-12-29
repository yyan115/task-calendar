"""What the planted faults of every check have in common."""

import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
FAULTS = ROOT / "checks" / "faults"

#: What one check reported, as the names of the findings in each file.
Found = dict[str, set[str]]


def run(command: list[str], cwd: Path = ROOT) -> str:
    """Run a check and return everything it printed. Finding a fault makes a check fail."""
    done = subprocess.run(command, cwd=cwd, capture_output=True, text=True, check=False)
    return done.stdout + done.stderr


def add(found: Found, file: str, finding: str) -> None:
    """Record a finding under the name of its file."""
    found.setdefault(Path(file).name, set()).add(finding)
