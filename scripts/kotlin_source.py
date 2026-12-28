"""Blanks out the comments and literals of Kotlin source, keeping every position."""

from dataclasses import dataclass


@dataclass
class Scan:
    """A walk over one source: the text without comments, and the code alone."""

    source: str
    text: list[str]
    code: list[str]
    position: int = 0

    def starts(self, token: str) -> bool:
        """Tell whether the walk is at a token."""
        return self.source.startswith(token, self.position)

    def skip(self, end: int, *, keep_text: bool) -> None:
        """Blank what is not code up to `end`, and move there."""
        for index in range(self.position, min(end, len(self.source))):
            if self.source[index] != "\n":
                self.code[index] = " "
                if not keep_text:
                    self.text[index] = " "
        self.position = max(end, self.position + 1)

    def end_of(self, token: str, start: int) -> int:
        """Return the position after the next token, or the end of the source."""
        found = self.source.find(token, start)
        return len(self.source) if found < 0 else found + len(token)


def _string_end(scan: Scan, quote: str) -> int:
    """Return the position after a string or character literal that starts here."""
    position = scan.position + len(quote)
    # Every step passes at least one character, which bounds the walk.
    for _ in range(len(scan.source)):
        if position >= len(scan.source) or scan.source.startswith(quote, position):
            break
        position += 2 if scan.source[position] == "\\" and quote != '"""' else 1
    return position + len(quote)


def _step(scan: Scan) -> None:
    """Pass the comment, literal or character at the walk."""
    if scan.starts("//"):
        end = scan.source.find("\n", scan.position)
        scan.skip(len(scan.source) if end < 0 else end, keep_text=False)
    elif scan.starts("/*"):
        scan.skip(scan.end_of("*/", scan.position + 2), keep_text=False)
    elif scan.starts('"""'):
        scan.skip(_string_end(scan, '"""'), keep_text=True)
    elif scan.starts('"') or scan.starts("'"):
        scan.skip(_string_end(scan, scan.source[scan.position]), keep_text=True)
    else:
        scan.position += 1


def blank(source: str) -> tuple[str, str]:
    """Return the source without comments, and without comments and literals."""
    scan = Scan(source, list(source), list(source))
    # Every step passes at least one character, which bounds the walk.
    for _ in range(len(source)):
        if scan.position >= len(source):
            break
        _step(scan)
    return "".join(scan.text), "".join(scan.code)
