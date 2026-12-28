#!/usr/bin/env python3
"""Fails when the Dockerfile misses a practice of Docker's guide that hadolint does not check."""

import argparse
import re
import sys
from collections.abc import Iterator
from dataclasses import dataclass
from pathlib import Path

LABELS = ("org.opencontainers.image.source", "org.opencontainers.image.licenses")
DEPENDENCY_FILES = re.compile(
    r"package(-lock)?\.json|\.gradle\.kts|\.properties|gradlew|/?gradle/? |^build-logic "
)
INSTALL = re.compile(r"\b(apt-get|apk|yum|dnf|microdnf)\b[^\n&]*\b(install|add)\b")
SUPERVISOR = re.compile(r"supervisord|s6-overlay|[^&]&\s*(\"|'|$)|\s&\s")
DIGEST = re.compile(r"@sha256:[0-9a-f]{64}$")
MAX_RUN_LINE = 90
IGNORED = ("**", "!gradlew")


@dataclass
class Instruction:
    """One instruction, with the lines it is written on."""

    name: str
    text: str
    lines: list[str]


def instructions(source: str) -> Iterator[Instruction]:
    """Each instruction of a Dockerfile, with its continuation lines joined."""
    pending: list[str] = []
    for line in source.splitlines():
        if not line.strip() or line.lstrip().startswith("#"):
            continue
        pending.append(line)
        if line.rstrip().endswith("\\"):
            continue
        joined = " ".join(part.rstrip().rstrip("\\").strip() for part in pending)
        name, _, text = joined.partition(" ")
        yield Instruction(name.upper(), text.strip(), pending)
        pending = []


def stages(found: list[Instruction]) -> list[list[Instruction]]:
    """Split the instructions into the stages that each FROM starts."""
    result: list[list[Instruction]] = []
    for instruction in found:
        if instruction.name == "FROM":
            result.append([])
        if result:
            result[-1].append(instruction)
    return result


def base_faults(found: list[list[Instruction]]) -> Iterator[str]:
    """Check the images that the stages start from."""
    if len(found) < 2:  # noqa: PLR2004 - one stage to build and one to run
        yield "use multi-stage builds"
    for stage in found:
        image = stage[0].text.split()[0]
        if not DIGEST.search(image):
            yield f"pin the base image to a digest: {image}"
        if "/" in image.partition("@")[0]:
            yield f"use an official image: {image}"
    last = found[-1][0].text.split()[0] if found else ""
    if re.search(r":[\w.]*-?jdk\b|^node:|^gradle:|^maven:", last):
        yield f"the runtime image holds build tools: {last}"


def runtime_faults(stage: list[Instruction]) -> Iterator[str]:
    """Check the stage that runs."""
    names = {instruction.name for instruction in stage}
    for name in ("ENTRYPOINT", "EXPOSE", "VOLUME", "USER"):
        if name not in names:
            yield f"the runtime stage has no {name}"
    labels = " ".join(i.text for i in stage if i.name == "LABEL")
    for label in LABELS:
        if label not in labels:
            yield f"the image has no label {label}"
    for instruction in stage:
        if instruction.name == "RUN" and INSTALL.search(instruction.text):
            yield "the runtime stage installs packages"
        if instruction.name in {"CMD", "ENTRYPOINT"} and SUPERVISOR.search(instruction.text):
            yield "a container runs one process"


def run_faults(found: list[Instruction]) -> Iterator[str]:
    """Check the RUN instructions."""
    for instruction in found:
        if instruction.name != "RUN":
            continue
        for line in instruction.lines:
            if len(line) > MAX_RUN_LINE or line.count("&&") > 1:
                yield f"split the long RUN statement: {line.strip()}"
        words = [line.strip().rstrip("\\").strip() for line in instruction.lines[1:]]
        packages = [word for word in words if re.fullmatch(r"[a-z0-9.+-]+", word)]
        if packages != sorted(packages):
            yield "sort multi line arguments alphabetically"


def cache_faults(found: list[list[Instruction]]) -> Iterator[str]:
    """Check that each build stage fetches its dependencies before it copies the sources."""
    for stage in found[:-1]:
        copies = [i for i in stage if i.name == "COPY" and "--from=" not in i.text]
        first_run = next((n for n, i in enumerate(stage) if i.name == "RUN"), len(stage))
        for copy in copies:
            sources = copy.text.split()[:-1]
            early = stage.index(copy) < first_run
            if early and not all(DEPENDENCY_FILES.search(f"{source} ") for source in sources):
                yield f"copy the dependency files and fetch before the sources: {copy.text}"


def faults(root: Path) -> Iterator[str]:
    """Every fault of the Dockerfile and its ignore file."""
    found = list(instructions((root / "Dockerfile").read_text()))
    parts = stages(found)
    yield from base_faults(parts)
    if parts:
        yield from runtime_faults(parts[-1])
    yield from run_faults(found)
    yield from cache_faults(parts)
    ignore = root / ".dockerignore"
    if not ignore.is_file() or not set(IGNORED) <= set(ignore.read_text().splitlines()):
        yield "no .dockerignore that leaves out all but the build files"


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    problems = list(faults(parser.parse_args().root))
    for problem in problems:
        print(f"Dockerfile: {problem}")
    print(f"{len(problems)} Dockerfile problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
