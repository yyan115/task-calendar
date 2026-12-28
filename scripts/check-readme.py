#!/usr/bin/env python3
"""Fails when README.md leaves out what a user, a reporter or a contributor needs."""

import argparse
import re
import sys
from collections.abc import Iterator
from pathlib import Path

#: Text that README.md must hold, and what is missing without it.
NEEDED = (
    (r"^## Install$", "say how to install"),
    (r"^## Usage$", "say how to use the software"),
    (r"^## Contributing$", "explain how to contribute"),
    (r"(?i)pull request", "explain that changes come as pull requests"),
    (r"(?i)comes with (a )?tests?\b", "state that changes come with tests"),
    (r"^## Feedback$", "say where bugs and ideas go"),
    (r"https://github\.com/[\w-]+/[\w-]+/issues", "link the issue tracker"),
    (r"^### Reporting a vulnerability$", "say how to report a vulnerability"),
    (r"/security/advisories/new", "link the private report form"),
    (r"(?i)^## License$", "name the license"),
    (r"(?s)\./gradlew [^\n]*test.*npm [^\n]*(e2e|test)", "give the commands that run the tests"),
    (r"(?i)Semantic Versioning", "state the versioning of the public interface"),
    (r"\"version\": 1", "describe the export file"),
)
#: A sentence of its own above the first section, or a line of text under the title.
DESCRIPTION = re.compile(r"<p align=\"center\">[^<\n]{20,}</p>|^[A-Z][^\n#|<]{40,}$", re.MULTILINE)
PLACEHOLDER = re.compile(r"http://(<|localhost)")
ROUTE = re.compile(r"^/api(.*?)\(method:(\w+)\)$")
ENVIRONMENT = re.compile(r"""getenv\(\s*"(\w+)"|^(\w+)=""", re.MULTILINE)


def routes(root: Path) -> Iterator[tuple[str, str]]:
    """Each route of the server, as its method and path."""
    listed = root / "server" / "src" / "test" / "resources" / "routes.txt"
    for line in listed.read_text().splitlines() if listed.is_file() else []:
        found = ROUTE.match(re.sub(r"\(authenticate [^)]*\)/", "", line.strip()))
        if found:
            yield found.group(2), "/api" + found.group(1).rstrip("/")


def parts(root: Path) -> Iterator[str]:
    """Each module of the build, and the web page."""
    settings = root / "settings.gradle.kts"
    if settings.is_file():
        yield from re.findall(r"""include(?:Check)?\("\s*:?([\w-]+)""", settings.read_text())
    if (root / "web").is_dir():
        yield "web"


def settings_of_the_server(root: Path) -> set[str]:
    """Each environment variable that the server or its deployment reads."""
    sources = [*root.glob("server/src/main/**/*.kt"), root / ".env.example"]
    found = set()
    for path in sources:
        if path.is_file():
            found |= {a or b for a, b in ENVIRONMENT.findall(path.read_text())}
    return found


def faults(root: Path) -> Iterator[str]:
    """Every gap of README.md."""
    text = (root / "README.md").read_text()
    if not DESCRIPTION.search(text.split("\n## ")[0]):
        yield "describe what the software does"
    for pattern, rule in NEEDED:
        if not re.search(pattern, text, re.MULTILINE):
            yield rule
    for link in re.findall(r"http://[^\s)\"`]+", text):
        if not PLACEHOLDER.match(link):
            yield f"use HTTPS links: {link}"
    yield from undocumented(root, text)


def undocumented(root: Path, text: str) -> Iterator[str]:
    """Every request, module and setting that README.md does not name."""
    for method, path in routes(root):
        if f"`{method} {path}" not in text:
            yield f"document the request {method} {path}"
    for part in parts(root):
        if f"`{part}`" not in text and part not in {"fault-runner", "recursion"}:
            yield f"name the module {part}"
    for name in sorted(settings_of_the_server(root)):
        if f"`{name}`" not in text:
            yield f"document the setting {name}"


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    problems = list(faults(parser.parse_args().root))
    for problem in problems:
        print(f"README.md: {problem}")
    print(f"{len(problems)} documentation problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
