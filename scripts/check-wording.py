#!/usr/bin/env python3
"""Checks the interface text of the Android app and the web page.

All text on screen comes from one place (strings.xml, strings.ts), and that text follows the
wording rules: labels are not questions or exclamations, and a single sentence has no full stop.
"""

import re
import sys
import xml.etree.ElementTree as ET
from collections.abc import Iterator
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
# Every source set of the app: what both versions share and what each adds.
SOURCES = ROOT / "android/src"
STRINGS = "*/res/values/strings.xml"
WEB = ROOT / "web/src"

# Text between tags, or in an attribute that is read or shown, written outside strings.ts.
WEB_LITERAL = re.compile(
    r'(?:(?<![=\-])>\s*|(?:aria-label|title|placeholder|label)=")[A-Z][a-z]{2,}[^<{}"=()]*[<"]'
)

# Calls and arguments that put text on screen.
LITERAL = re.compile(
    r"""(?:\bText|\bshowSnackbar|\bsetContentTitle|\bsetContentText)\(\s*"[^"$]*[A-Za-z]{2}[^"]*"
    |\b(?:contentDescription|label|title|text|placeholder|message)\s*=\s*"[^"$]*[A-Za-z]{2}[^"]*\"""",
    re.VERBOSE,
)


def literals() -> Iterator[str]:
    """Text written in the Kotlin code instead of the string resources."""
    for path in sorted(SOURCES.glob("*/java/**/*.kt")):
        if path.relative_to(SOURCES).parts[0].startswith(("androidTest", "sharedTest", "test")):
            continue
        source = path.read_text()
        for match in LITERAL.finditer(source):
            line = source.count("\n", 0, match.start()) + 1
            where = f"{path.relative_to(ROOT)}:{line}"
            yield f"{where}: text outside string resources: {match.group(0).strip()}"


def web_literals() -> Iterator[str]:
    """Text written in the web components instead of strings.ts."""
    for path in sorted(WEB.rglob("*.tsx")):
        source = path.read_text()
        for match in WEB_LITERAL.finditer(source):
            line = source.count("\n", 0, match.start()) + 1
            where = f"{path.relative_to(ROOT)}:{line}"
            yield f"{where}: text outside strings.ts: {match.group(0).strip()}"


def judge(name: str, text: str) -> Iterator[str]:
    """Wording rules that one text breaks."""
    if "?" in text or "!" in text:
        yield f"{name}: a label is not a question or an exclamation: {text}"
    if text.endswith(".") and not re.search(r"[.!?] ", text):
        yield f"{name}: a single sentence has no full stop: {text}"
    if re.search(r"\b[Tt]ick(ed|s|able)?\b|\b[Pp]lease\b", text):
        yield f"{name}: casual wording: {text}"


def web_wording() -> Iterator[str]:
    """Wording problems of the web page."""
    source = (WEB / "strings.ts").read_text()
    for match in re.finditer(r"(\w+): (?:\([^)]*\) =>[^'`]*)?['`]([^'`\n]*)['`]", source):
        yield from judge(match.group(1), match.group(2).strip())


def wording() -> Iterator[str]:
    """Wording problems of the Android app."""
    for path in sorted(SOURCES.glob(STRINGS)):
        for element in ET.parse(path).getroot():
            name = element.get("name")
            texts = [element.text] if element.tag == "string" else [item.text for item in element]
            for text in texts:
                yield from judge(name, (text or "").strip())


def main() -> None:
    """Report every problem."""
    problems = [*literals(), *wording(), *web_literals(), *web_wording()]
    for problem in problems:
        print(problem)
    print(f"{len(problems)} wording problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
