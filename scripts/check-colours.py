#!/usr/bin/env python3
"""Fails when a colour is written anywhere but in the palettes.

Every colour of the app comes from ui/theme/Palettes.kt, so that each theme applies to every screen.
The XML colours that the system reads before the app starts are the only other place.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ALLOWED = {
    "android/src/main/java/app/taskcalendar/ui/theme/Palettes.kt",
    "android/src/main/res/values/colors.xml",
    "android/src/main/res/values-night/colors.xml",
}
KOTLIN = re.compile(
    r"Color\(\s*0x|Color\.(White|Black|Red|Green|Blue|Gray|DarkGray|LightGray|Yellow|Cyan|Magenta)\b"
    r"|android\.graphics\.Color|parseColor|\bcolor\s*=\s*\"#"
)
XML = re.compile(r"#[0-9A-Fa-f]{6,8}\b")
# Vector icons are filled with black or white and tinted where they are drawn.
NEUTRAL = {"#FF000000", "#FFFFFFFF", "#000000", "#FFFFFF"}


def problems():
    for path in sorted((ROOT / "android/src/main").rglob("*")):
        relative = str(path.relative_to(ROOT))
        if relative in ALLOWED or path.suffix not in {".kt", ".xml"}:
            continue
        for number, line in enumerate(path.read_text().splitlines(), 1):
            if path.suffix == ".kt" and KOTLIN.search(line):
                yield f"{relative}:{number}: a colour outside the palettes: {line.strip()}"
            if path.suffix == ".xml" and "AndroidManifest" not in relative:
                for found in XML.findall(line):
                    if found.upper() not in NEUTRAL:
                        yield f"{relative}:{number}: a colour outside the palettes: {found}"


def main():
    found = list(problems())
    for line in found:
        print(line)
    print(f"{len(found)} colour problems")
    return 1 if found else 0


if __name__ == "__main__":
    sys.exit(main())
