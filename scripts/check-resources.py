#!/usr/bin/env python3
"""Fails when an image of the app is a raster where a vector would do.

The launcher artwork is supplied as an image, so its layers stay raster at the highest density.
"""

import argparse
import struct
import sys
from collections.abc import Iterator
from pathlib import Path

ARTWORK = {"ic_launcher_foreground", "ic_app_monochrome"}
#: An adaptive icon layer of 108 dp at the highest density.
ARTWORK_PIXELS = 432
RASTER = {".png", ".webp", ".jpg", ".jpeg", ".gif"}


def webp_width(data: bytes) -> int:
    """Return the width of a WebP image."""
    kind = data[12:16]
    if kind == b"VP8X":
        return int.from_bytes(data[24:27], "little") + 1
    if kind == b"VP8L":
        return (struct.unpack("<I", data[21:25])[0] & 0x3FFF) + 1
    return struct.unpack("<H", data[26:28])[0] & 0x3FFF


def faults(root: Path) -> Iterator[str]:
    """Every raster image that should be a vector."""
    for path in sorted(root.glob("*/src/*/res/*/*")):
        if path.suffix not in RASTER:
            continue
        name = path.relative_to(root)
        best = path.parent.name == "drawable-xxxhdpi" and path.stem in ARTWORK
        if not best:
            yield f"{name}: use a vector drawable"
        elif path.suffix == ".webp" and webp_width(path.read_bytes()) < ARTWORK_PIXELS:
            yield f"{name}: the artwork is smaller than the highest density needs"


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    problems = list(faults(parser.parse_args().root))
    for problem in problems:
        print(problem)
    print(f"{len(problems)} resource problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
