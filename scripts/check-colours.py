#!/usr/bin/env python3
"""Fails when a colour is written anywhere but in the palettes.

Every colour of the app comes from ui/theme, so that each theme applies to every screen.
The XML colours that the system reads before the app starts are the only other place.
The web page has the same palettes in web/src/themes.ts, and nothing else there names a colour.
"""

import re
import sys
from collections.abc import Iterator
from pathlib import Path

# Palettes of the phone or web app: {palette: {mode: {role: colour}}}.
type Specs = dict[str, dict[str, dict[str, str]]]

ROOT = Path(__file__).resolve().parent.parent
THEME = "android/src/main/java/app/taskcalendar/ui/theme/"
ALLOWED = {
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


def problems() -> Iterator[str]:
    """Colours written outside the palettes in the Android app."""
    for path in sorted((ROOT / "android/src").rglob("*")):
        relative = str(path.relative_to(ROOT))
        if relative.startswith(
            ("android/src/androidTest", "android/src/sharedTest", "android/src/test")
        ):
            continue
        if relative in ALLOWED or relative.startswith(THEME) or path.suffix not in {".kt", ".xml"}:
            continue
        for number, line in enumerate(path.read_text().splitlines(), 1):
            if path.suffix == ".kt" and KOTLIN.search(line):
                yield f"{relative}:{number}: a colour outside the palettes: {line.strip()}"
            if path.suffix == ".xml" and "AndroidManifest" not in relative:
                for found in XML.findall(line):
                    if found.upper() not in NEUTRAL:
                        yield f"{relative}:{number}: a colour outside the palettes: {found}"


PALETTES = ROOT / THEME / "palettes"
WEB_PALETTES = ROOT / "web/src/theme/palettes"
# The other places that may name a colour: black, the error colours and the two shades of the frame.
THEMES = ROOT / "web/src/theme/variables.ts"
WEB_COLOUR = re.compile(r"#[0-9A-Fa-f]{3,8}\b|\b(rgb|rgba|hsl|hsla|oklch|color-mix)\(")


def kotlin_specs() -> Specs:
    """Read the palette files of the phone app."""
    found = {}
    for path in sorted(PALETTES.glob("*.kt")):
        for name, mode, body in re.findall(
            r"internal val (\w+?)(Light|Dark) =\s*Spec\((.*?)\n    \)\n",
            path.read_text(),
            re.DOTALL,
        ):
            found.setdefault(name, {})[mode.lower()] = dict(
                re.findall(r"(\w+) = c\(0x([0-9A-Fa-f]{6})\)", body)
            )
    return found


def web_specs() -> Specs:
    """Read the same table from the palette files of the web page."""
    found = {}
    for path in sorted(WEB_PALETTES.glob("*.ts")):
        for mode, fields in re.findall(
            r"^  (light|dark): \{\n(.*?)\n  \},?$", path.read_text(), re.DOTALL | re.MULTILINE
        ):
            found.setdefault(path.stem, {})[mode] = dict(
                re.findall(r"(\w+): '#([0-9A-Fa-f]{6})'", fields)
            )
    return found


def web_problems() -> Iterator[str]:
    """Colours written outside the palettes of the web page, and palettes that differ."""
    for path in sorted([*(ROOT / "web/src").rglob("*"), ROOT / "web/index.html"]):
        web_file = path.suffix in {".ts", ".tsx", ".css", ".html"}
        if not web_file or path == THEMES or path.parent == WEB_PALETTES:
            continue
        for number, line in enumerate(path.read_text().splitlines(), 1):
            if WEB_COLOUR.search(line):
                where = f"{path.relative_to(ROOT)}:{number}"
                yield f"{where}: a colour outside the palettes: {line.strip()}"
    phone, web = kotlin_specs(), web_specs()
    if set(phone) != set(web):
        yield f"web/src/themes.ts: palettes {sorted(web)} differ from the phone app {sorted(phone)}"
    for name in sorted(set(phone) & set(web)):
        for mode in ("light", "dark"):
            first = {key: value.upper() for key, value in phone[name][mode].items()}
            second = {key: value.upper() for key, value in web[name][mode].items()}
            for key in sorted(set(first) | set(second)):
                if first.get(key) != second.get(key):
                    where = f"web/src/themes.ts: {name} {mode} {key}"
                    yield f"{where} is {second.get(key)}, the phone app has {first.get(key)}"


def main() -> int:
    """Report every problem."""
    found = [*problems(), *web_problems()]
    for line in found:
        print(line)
    print(f"{len(found)} colour problems")
    return 1 if found else 0


if __name__ == "__main__":
    sys.exit(main())
