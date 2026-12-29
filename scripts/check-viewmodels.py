#!/usr/bin/env python3
"""Fails on app code that departs from the recommendations for the architecture of Android apps.

A single activity shows Compose screens and moves between them with Navigation 3. View models are
used at screen level, hold no Context, Resources or lifecycle types, expose a StateFlow named
uiState and send no events. State is collected with the lifecycle, and functions that return a flow
are named get…Stream. The widget is drawn by the system outside any screen, and has no view model.
"""

import argparse
import re
import sys
from collections.abc import Iterator
from pathlib import Path

from kotlin_source import blank

SOURCES = ("android/src/main/java", "android/src/sync/java", "android/src/standalone/java")
VIEW_MODEL = re.compile(r"\bclass\s+(\w+ViewModel)\b")
HOLDS_PLATFORM = re.compile(
    r"^import (android\.content\.Context|android\.content\.res\.Resources|"
    r"android\.app\.\w*Activity|androidx\.lifecycle\.Lifecycle\w*)$",
    re.MULTILINE,
)
EVENTS = re.compile(r"\b(Mutable)?SharedFlow\b|\bChannel<|\bfun\s+\w+\([^)]*->\s*Unit")
UI_STATE = re.compile(r"\bval\s+uiState\s*:\s*StateFlow<")
SUBSCRIBED = re.compile(r"\.stateIn\([^)]*SharingStarted\.WhileSubscribed\(\s*(\w+)")
#: How long the recommendations keep a state watched after the last screen stops, in milliseconds.
KEPT_MILLIS = 5_000
CONSTANT = re.compile(r"\bconst\s+val\s+(\w+)\s*=\s*([\d_]+)L?\b")
FLOW_FUNCTION = re.compile(r"\bfun\s+(?:[\w<>]+\.)?(\w+)\s*\([^)]*\)\s*:\s*Flow<")
CALLBACKS = re.compile(r"\boverride\s+fun\s+on(Resume|Pause|Start|Stop|PostResume)\b")
PAST_VIEW_MODEL = re.compile(r"\b(Repository|AppDatabase|\w+Dao)\b")
TAKES_VIEW_MODEL = re.compile(r"\bby\s+viewModels\b|\bviewModel\s*(<[^>]*>)?\(")
SCREEN_LEVEL = re.compile(r"(Activity|Screen|Page)\.kt$")


def sources(root: Path) -> Iterator[tuple[str, str]]:
    """Each Kotlin source of the app, with its code without comments and literals."""
    for folder in SOURCES:
        for path in sorted((root / folder).rglob("*.kt")):
            yield path.relative_to(root).as_posix(), blank(path.read_text())[1]


def view_model_faults(where: str, code: str, constants: dict[str, int]) -> Iterator[str]:
    """Faults of a file that declares a view model."""
    for name in VIEW_MODEL.findall(code):
        if HOLDS_PLATFORM.search(code):
            yield f"{where}: {name} holds a Context, Resources or lifecycle type"
        if re.search(r"\bAndroidViewModel\b", code):
            yield f"{where}: {name} is an AndroidViewModel"
        if EVENTS.search(code):
            yield f"{where}: {name} sends events: hold them in its state"
        if not UI_STATE.search(code):
            yield f"{where}: {name} exposes no StateFlow named uiState"
        kept = SUBSCRIBED.search(code)
        if not kept or constants.get(kept.group(1)) != KEPT_MILLIS:
            yield f"{where}: {name} does not create uiState with stateIn and WhileSubscribed(5000)"


def file_faults(where: str, code: str) -> Iterator[str]:
    """Faults of any source of the app."""
    screen_code = "/ui/" in where and "ViewModel" not in where
    if re.search(r"\bcollectAsState\s*\(", code) and "/widget/" not in where:
        yield f"{where}: collects without the lifecycle: use collectAsStateWithLifecycle"
    if re.search(r"\bGlobalScope\b", code):
        yield f"{where}: starts work in GlobalScope"
    for name in FLOW_FUNCTION.findall(code):
        if not re.fullmatch(r"get\w+Stream", name):
            yield f"{where}: {name} returns a flow and is not named get…Stream"
    if "Activity" in code and CALLBACKS.search(code):
        yield f"{where}: overrides a lifecycle callback: use a lifecycle effect"
    if TAKES_VIEW_MODEL.search(code) and not SCREEN_LEVEL.search(where):
        yield f"{where}: takes a view model below screen level"
    if screen_code and PAST_VIEW_MODEL.search(code):
        yield f"{where}: a screen reaches past its view model"


def project_faults(root: Path) -> Iterator[str]:
    """Faults of the app as a whole."""
    manifests = list((root / "android/src").glob("*/AndroidManifest.xml"))
    shipped = [path for path in manifests if path.parent.name in ("main", "sync", "standalone")]
    activities = sum(len(re.findall(r"<activity[\s>]", path.read_text())) for path in shipped)
    if activities > 1:
        yield f"{activities} activities: the app has one"
    for layout in (root / "android/src").glob("*/res/layout*/*.xml"):
        if "widget" not in layout.name:
            yield f"{layout.relative_to(root)}: the interface is built with Compose"
    main = [code for _, code in sources(root)]
    single = any("MainActivity" in code for code in main)
    if single and not any("NavDisplay" in code for code in main):
        yield "screens are not moved between with Navigation 3"


def main() -> None:
    """Check the app."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    root = parser.parse_args().root
    faults = [*project_faults(root)]
    constants = {
        name: int(value) for _, code in sources(root) for name, value in CONSTANT.findall(code)
    }
    for where, code in sources(root):
        faults += [*view_model_faults(where, code, constants), *file_faults(where, code)]
    for fault in faults:
        print(fault)
    print(f"{len(faults)} architecture problems")
    sys.exit(1 if faults else 0)


if __name__ == "__main__":
    main()
