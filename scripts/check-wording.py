#!/usr/bin/env python3
"""Checks the interface text of the Android app.

All text on screen comes from string resources, and the resources follow the wording rules:
labels are not questions or exclamations, and a single sentence has no full stop.
"""
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOURCES = ROOT / "android/src/main/java"
STRINGS = ROOT / "android/src/main/res/values/strings.xml"

# Calls and arguments that put text on screen.
LITERAL = re.compile(
    r"""(?:\bText|\bshowSnackbar|\bsetContentTitle|\bsetContentText)\(\s*"[^"$]*[A-Za-z]{2}[^"]*"
    |\b(?:contentDescription|label|title|text|placeholder|message)\s*=\s*"[^"$]*[A-Za-z]{2}[^"]*\"""",
    re.VERBOSE,
)


def literals():
    for path in sorted(SOURCES.rglob("*.kt")):
        source = path.read_text()
        for match in LITERAL.finditer(source):
            line = source.count("\n", 0, match.start()) + 1
            yield f"{path.relative_to(ROOT)}:{line}: text outside string resources: {match.group(0).strip()}"


def wording():
    for element in ET.parse(STRINGS).getroot():
        name = element.get("name")
        texts = [element.text] if element.tag == "string" else [item.text for item in element]
        for text in texts:
            text = (text or "").strip()
            if "?" in text or "!" in text:
                yield f"{name}: a label is not a question or an exclamation: {text}"
            if text.endswith(".") and not re.search(r"[.!?] ", text):
                yield f"{name}: a single sentence has no full stop: {text}"
            if re.search(r"\b[Tt]ick(ed|s|able)?\b|\b[Pp]lease\b", text):
                yield f"{name}: casual wording: {text}"


def main():
    problems = [*literals(), *wording()]
    for problem in problems:
        print(problem)
    print(f"{len(problems)} wording problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
