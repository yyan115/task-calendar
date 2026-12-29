#!/usr/bin/env python3
"""Fails when a build script leaves the practices of Gradle's guide."""

import argparse
import re
import sys
from collections.abc import Iterator
from pathlib import Path

from kotlin_source import blank

SKIPPED = {"build", ".gradle", "faults", "node_modules"}
#: Blocks that run while a task runs, not while the build is configured.
ACTIONS = re.compile(
    r"\b(doFirst|doLast|onlyIf|argumentProviders\.add|CommandLineArgumentProvider)\b"
)
TASK = re.compile(r"""\btasks\.register(?:<[^>]*>)?\(\s*(?:"(\w+)"|(\w+))\s*\)\s*\{""")
CONFIGURATION = re.compile(
    r"\bconfigurations\.(?:create|register|consumable|resolvable|creating|registering)\b"
)
SHARED_SETTING = re.compile(
    r"\b(allWarningsAsErrors|extraWarnings|jvmTarget|sourceCompatibility|targetCompatibility"
    r"|config\.setFrom|buildUponDefaultConfig|freeCompilerArgs"
    r"|checkAllWarnings|warningsAsErrors|abortOnError)\b"
)
DEPENDENCY = re.compile(
    r"^\s*(\w*?)([Ii]mplementation|[Aa]pi|[Rr]untimeOnly|[Cc]ompileOnly)\(([^\n]+?)\)\s*$",
    re.MULTILINE,
)
OUTPUT = re.compile(r"""buildDirectory\.(?:file|dir)\("([^"]+)"\)""")
INCLUDE = re.compile(r"\binclude\(([^)]*)\)")

#: A rule that a line of a build script breaks by holding a pattern.
FORBIDDEN = (
    (
        r"\bapply\s*\(\s*(plugin|from)\s*=|\bpluginManager\.apply\b|^\s*apply plugin:",
        "apply plugins with the plugins block",
    ),
    (
        r"\bplugins\.(getPlugin|hasPlugin|findPlugin)\b|\bextensions\.getBy(Type|Name)\b",
        "do not assume that a plugin is applied",
    ),
    (
        (
            r"\b(org\.gradle|com\.android\.build\.gradle|org\.jetbrains\.kotlin\.gradle)"
            r"[\w.]*\.internal\."
        ),
        "do not use internal APIs",
    ),
    (r"\bSystem\.setProperty\b|\bstartParameter\b", "set build flags in gradle.properties"),
    (r"\bafterEvaluate\b", "avoid afterEvaluate"),
    (
        r"""\benableAssertions\s*=\s*false\b|["'](-da|-disableassertions)["']""",
        "run the tests with assertions on",
    ),
    (
        r"""["'][\w.-]+:[\w.-]+:[\w.-]+["']|\bversion\s*\(?\s*["']""",
        "take versions from the version catalog",
    ),
    (r"""\bkotlin-stdlib|\bkotlin\(\s*["']stdlib""", "do not declare the Kotlin standard library"),
    (
        r"""\b(group|name)\s*=\s*["'][^"']*["']\s*,\s*(name|version)\s*=""",
        "declare a dependency as one group:artifact:version string",
    ),
    (
        (
            r"""\bexclude\(\s*(group\s*=\s*)?["'][^"',]*["']\s*\)"""
            r"""|\bexclude\(\s*module\s*=\s*["'][^"',]*["']\s*\)"""
        ),
        "exclude a module of a group, not more",
    ),
    (r"\bdependsOn\b", "wire the outputs of tasks in place of dependsOn"),
    (r"\b(cacheIf|doNotCacheIf)\b", "declare task caching by annotation"),
)
#: A rule that only holds while the build is configured, so that actions are left out.
CONFIGURING = (
    (r"\.get\(\)", "do not call get() on a provider outside a task action"),
    (r"\.(files|asPath)\b(?!\s*\()", "do not use eager file collection APIs"),
    (
        r"\.resolve\(\)|\bresolvedConfiguration\b|\bresolutionResult\b",
        "do not resolve a configuration before a task runs",
    ),
)
USES_PROJECT = re.compile(r"\b(project|rootProject|tasks|configurations|sourceSets)\.")


def files(root: Path, pattern: str) -> Iterator[Path]:
    """Return the files of the project that match a pattern."""
    for path in sorted(root.rglob(pattern)):
        if not SKIPPED & set(path.relative_to(root).parts):
            yield path


def block_end(code: str, start: int) -> int:
    """Return the position of the brace that closes the first block from start."""
    depth = 0
    for position in range(code.find("{", start), len(code)):
        depth += {"{": 1, "}": -1}.get(code[position], 0)
        if depth == 0:
            return position
    return len(code)


def action_spans(code: str) -> list[tuple[int, int]]:
    """Return where the blocks that run with a task start and end."""
    return [(found.start(), block_end(code, found.end())) for found in ACTIONS.finditer(code)]


def outside(code: str, spans: list[tuple[int, int]]) -> str:
    """Return the code with the spans blanked, keeping the line breaks."""
    text = list(code)
    for start, end in spans:
        for position in range(start, min(end + 1, len(text))):
            if text[position] != "\n":
                text[position] = " "
    return "".join(text)


def line_of(text: str, position: int) -> int:
    """Return the number of the line that holds a position."""
    return text.count("\n", 0, position) + 1


def script_faults(text: str, code: str) -> Iterator[tuple[int, str]]:
    """Every fault of one build script, with its line."""
    for pattern, rule in FORBIDDEN:
        for found in re.finditer(pattern, text, re.MULTILINE):
            yield line_of(text, found.start()), rule
    spans = action_spans(code)
    configuring = outside(text, spans)
    for pattern, rule in CONFIGURING:
        for found in re.finditer(pattern, configuring):
            yield line_of(text, found.start()), rule
    for start, end in spans:
        for found in USES_PROJECT.finditer(code, start, end):
            yield line_of(text, found.start()), "do not use the project while a task runs"
    yield from task_faults(text, code)
    yield from configuration_faults(text, code)
    yield from dependency_faults(text)


def task_faults(text: str, code: str) -> Iterator[tuple[int, str]]:
    """Tasks without a group and a description."""
    for found in TASK.finditer(text):
        body = text[found.start() : block_end(code, found.end() - 1)]
        if not re.search(r"\bgroup\s*=", body) or not re.search(r"\bdescription\s*=", body):
            name = found.group(1) or found.group(2)
            yield line_of(text, found.start()), f"give the task {name} a group and a description"


def configuration_faults(text: str, code: str) -> Iterator[tuple[int, str]]:
    """Report configurations that declare no attribute."""
    for found in CONFIGURATION.finditer(code):
        brace = code.find("{", found.end())
        same = brace >= 0 and "\n" not in code[found.end() : brace]
        body = text[brace : block_end(code, brace)] if same else ""
        if "attributes" not in body:
            yield line_of(text, found.start()), "declare attributes on the configuration"


def dependency_faults(text: str) -> Iterator[tuple[int, str]]:
    """Dependencies that another declaration already brings."""
    seen: dict[tuple[str, str], str] = {}
    for found in DEPENDENCY.finditer(text):
        source, kind, dependency = found.group(1), found.group(2).lower(), found.group(3)
        own = seen.get((source, dependency))
        inherited = seen.get(("", dependency)) if source == "test" else None
        if own or inherited in {"implementation", "api"}:
            yield line_of(text, found.start()), f"declare {dependency} once"
        seen[source, dependency] = kind


def repeated(scripts: dict[Path, str]) -> Iterator[str]:
    """Report settings that two build scripts repeat, which belong in a convention plugin."""
    seen: dict[str, Path] = {}
    for path, text in scripts.items():
        for line in {line.strip() for line in text.splitlines() if SHARED_SETTING.search(line)}:
            if line in seen:
                yield f"{path}: put the shared setting in a convention plugin: {line}"
            seen[line] = path


def shared_outputs(scripts: dict[Path, str]) -> Iterator[str]:
    """Output paths that more than one task writes."""
    seen: set[str] = set()
    for path, text in scripts.items():
        for block in re.split(r"(?=\btasks\.register)", text):
            for output in set(OUTPUT.findall(block)):
                if output in seen:
                    yield f"{path}: give each task its own output: {output}"
                seen.add(output)


def layout_faults(root: Path) -> Iterator[str]:
    """Check the directories and the settings of each build."""
    for path in files(root, "*.gradle"):
        yield f"{path.relative_to(root)}: use the Kotlin DSL"
    builds = {path.parent for path in files(root, "settings.gradle.kts")}
    for path in files(root, "gradle.properties"):
        if builds and path.parent not in builds:
            yield f"{path.relative_to(root)}: do not use gradle.properties in a subproject"
    if (root / "buildSrc").is_dir():
        yield "buildSrc: put shared build logic in an included build"
    for build in sorted(builds):
        yield from settings_faults(build, root)


def settings_faults(build: Path, root: Path) -> Iterator[str]:
    """Check one build and its settings file."""
    where = (build / "settings.gradle.kts").relative_to(root)
    text, _ = blank((build / "settings.gradle.kts").read_text())
    if "rootProject.name" not in text:
        yield f"{where}: name the root project"
    if (build / "src").is_dir():
        yield f"{where}: keep sources out of the root project"
    for found in INCLUDE.finditer(text):
        for name in re.findall(r'":?([\w-]+(?::[\w-]+)+)"', found.group(1)):
            yield f"{where}: include creates an empty project for the parents of :{name}"


def faults(root: Path) -> Iterator[str]:
    """Every fault of the build scripts."""
    yield from layout_faults(root)
    scripts: dict[Path, str] = {}
    for path in files(root, "*.gradle.kts"):
        name = path.relative_to(root)
        text, code = blank(path.read_text())
        if path.name == "settings.gradle.kts":
            continue
        for line, rule in script_faults(text, code):
            yield f"{name}:{line}: {rule}"
        if re.search(r"\brepositories\s*\{", code):
            yield f"{name}: declare repositories in the settings file"
        scripts[name] = text
    yield from repeated(scripts)
    yield from shared_outputs(scripts)


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    problems = list(faults(parser.parse_args().root))
    for problem in problems:
        print(problem)
    print(f"{len(problems)} build script problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
