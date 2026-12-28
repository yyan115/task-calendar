#!/usr/bin/env python3
"""Fails when code uses cryptography outside the approved algorithms of the platform."""

import argparse
import re
import sys
from collections.abc import Iterator
from pathlib import Path

APPROVED = {"SHA-256", "SHA-384", "SHA-512", "HmacSHA256", "HmacSHA512"}
ALGORITHM = re.compile(
    r"""\b(?:MessageDigest|Mac|Cipher|KeyGenerator|Signature)\.getInstance\(\s*"([^"]+)"""
    r"""|\bdigest\(\s*['"]([^'"]+)['"]"""
)
FORBIDDEN = (
    (
        re.compile(r"\bjava\.util\.Random\b|\bkotlin\.random\b|\bMath\.random\("),
        "use a secure random",
    ),
    (
        re.compile(r"\b(TrustManager|HostnameVerifier)\b"),
        "keep the certificate checks of the platform",
    ),
    (
        re.compile(r"\bimplementation\b.*\b(bouncycastle|spongycastle|conscrypt|tink)\b"),
        "use the platform",
    ),
)
SOURCES = ("core/src/main", "server/src/main", "android/src/main", "android/src/sync", "web/src")


def faults(root: Path) -> Iterator[str]:
    """Every use of cryptography that is not approved."""
    for source in SOURCES:
        for path in sorted((root / source).rglob("*")):
            if path.suffix not in {".kt", ".ts", ".tsx"}:
                continue
            name = path.relative_to(root)
            text = path.read_text()
            for found in ALGORITHM.finditer(text):
                algorithm = found.group(1) or found.group(2)
                if algorithm not in APPROVED:
                    yield f"{name}: the algorithm is not approved: {algorithm}"
            for pattern, rule in FORBIDDEN:
                if pattern.search(text):
                    yield f"{name}: {rule}"


def main() -> None:
    """Report every problem."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    problems = list(faults(parser.parse_args().root))
    for problem in problems:
        print(problem)
    print(f"{len(problems)} cryptography problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
