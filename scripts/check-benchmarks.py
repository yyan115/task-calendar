#!/usr/bin/env python3
"""Fails when the app starts too slowly, or starts or draws more slowly than on the main branch.

Reads the results of Macrobenchmark from the folders head and base. The base folder is missing when
the main branch has no benchmark yet.
"""

import argparse
import json
import sys
from collections.abc import Iterator
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

#: The value of each metric of each benchmark.
Results = dict[tuple[str, str, str], float]


def results(folder: Path) -> Results:
    """Read every result file of a folder."""
    found: Results = {}
    for path in sorted(folder.glob("*.json")):
        for benchmark in json.loads(path.read_text())["benchmarks"]:
            metrics = {**benchmark.get("metrics", {}), **benchmark.get("sampledMetrics", {})}
            for metric, values in metrics.items():
                for statistic, value in values.items():
                    if isinstance(value, int | float):
                        found[benchmark["name"], metric, statistic] = value
    return found


def faults(folder: Path, limits: dict) -> Iterator[str]:
    """Every limit that the measured app breaks."""
    head, base = results(folder / "head"), results(folder / "base")
    start = limits["coldStart"]
    value = head.get(("coldStart", start["metric"], start["statistic"]))
    if value is None:
        yield "the cold start was not measured"
    elif value > start["most"]:
        yield f"the cold start takes {value:.0f} ms, the limit is {start['most']} ms"
    for wanted in limits["compared"]:
        key = wanted["benchmark"], wanted["metric"], wanted["statistic"]
        before, now = base.get(key), head.get(key)
        if base and now is None:
            yield f"{key[0]} was not measured"
        elif before and now and now > before * limits["slowerThanMain"]:
            yield f"{key[0]} is slower than on the main branch: {before:.0f} ms, now {now:.0f} ms"


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=ROOT / "bench")
    folder = parser.parse_args().root
    limits = json.loads((ROOT / "checks" / "benchmark-limits.json").read_text())
    problems = list(faults(folder, limits))
    for problem in problems:
        print(problem)
    print(f"{len(problems)} performance problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
