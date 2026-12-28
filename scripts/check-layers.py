#!/usr/bin/env python3
"""Fails when code depends on a layer outside its own, so that dependencies point inwards.

From the inside: the rules (core), the data of the phone and the server port, the adapters
(screens, notifications, widget and server support), and the entry points, which Android starts
and which put the app together. On the web page, logic does not depend on components.
"""

import argparse
import re
import sys
from collections.abc import Iterator
from pathlib import Path

APP = "app.taskcalendar"
LAYERS = {"core": 0, "data": 1, "server": 1, "notify": 2, "sync": 2, "ui": 2, "widget": 2}
OUTERMOST = 3
# Android starts these, or they assemble the parts, so they reach the objects of the app.
ENTRY_POINTS = {
    "DebugReceiver.kt",
    "DueWidget.kt",
    "MainActivity.kt",
    "Receivers.kt",
    "ServerFeatureFactory.kt",
    "SyncWorker.kt",
}
# Written by the build, and part of no layer.
GENERATED = (f"{APP}.R", f"{APP}.BuildConfig")
# What a part may not use of the frameworks, whatever it imports of the app.
FORBIDDEN = {
    "data": ("androidx.activity.", "androidx.compose."),
    "ui": ("androidx.room.", "java.net.", "java.sql."),
}
CORE_USES = (f"{APP}.core.", "java.", "kotlin.", "kotlinx.serialization.")
SERVER_AVOIDS = ("android.", "androidx.")
QUALIFIED = re.compile(rf"(?<![\w.]){re.escape(APP)}\.[a-z][\w.]*")
WEB_IMPORT = re.compile(r"""\bfrom\s+['"](\.[^'"]*)['"]""")


def references(source: str) -> Iterator[tuple[int, str]]:
    """Each import and each fully qualified name of the app, with its line number."""
    for number, line in enumerate(source.splitlines(), 1):
        text = line.strip()
        if text.startswith(("package ", "*", "/*", "//")):
            continue
        if text.startswith("import "):
            yield number, text.removeprefix("import ").split(" as ")[0]
        else:
            yield from ((number, name) for name in QUALIFIED.findall(text))


def part(name: str) -> str:
    """Return the first part of a name below the package of the app, such as data or ui."""
    return name.removeprefix(APP).lstrip(".").split(".")[0]


def core_fault(name: str) -> bool:
    """Tell whether the rules use more than the language, dates and serialization."""
    return not name.startswith(CORE_USES)


def server_fault(name: str) -> bool:
    """Tell whether the server uses more of the app than the rules, or anything of Android."""
    outside = name.startswith(f"{APP}.") and part(name) not in {"core", "server"}
    return outside or name.startswith(SERVER_AVOIDS)


def android_fault(path: Path, own: str, name: str) -> bool:
    """Tell whether a part of the app uses a layer outside its own."""
    if name.startswith(FORBIDDEN.get(own, ())):
        return True
    if not name.startswith(f"{APP}.") or name.startswith(GENERATED):
        return False
    if path.name in ENTRY_POINTS:
        return False
    return LAYERS.get(part(name), OUTERMOST) > LAYERS.get(own, OUTERMOST)


def kotlin_faults(root: Path) -> Iterator[str]:
    """Dependencies of the Kotlin code that point outwards."""
    sources = [root / "core/src/main", root / "server/src/main"]
    sources += sorted(p for p in (root / "android/src").glob("*") if "Test" not in p.name)
    for source in sources:
        for path in sorted(source.rglob("*.kt")):
            text = path.read_text()
            package = re.search(r"^package (\S+)", text, re.MULTILINE)
            own = part(package.group(1)) if package else ""
            for number, name in references(text):
                module = path.relative_to(root).parts[0]
                if module == "core":
                    bad = core_fault(name)
                elif module == "server":
                    bad = server_fault(name)
                else:
                    bad = android_fault(path, own, name)
                if bad:
                    yield f"{path.relative_to(root)}:{number}: depends outwards on {name}"


def web_faults(root: Path) -> Iterator[str]:
    """Logic modules of the web page that import a component."""
    for path in sorted((root / "web/src").rglob("*.ts")):
        for number, line in enumerate(path.read_text().splitlines(), 1):
            for target in WEB_IMPORT.findall(line):
                if (path.parent / f"{target}.tsx").is_file():
                    where = f"{path.relative_to(root)}:{number}"
                    yield f"{where}: logic depends on the component {target}"


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    root = parser.parse_args().root
    problems = [*kotlin_faults(root), *web_faults(root)]
    for problem in problems:
        print(problem)
    print(f"{len(problems)} layer problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
