#!/usr/bin/env python3
"""Drives a screen through the accessibility tree, for checks that cannot use instrumentation.

Usage: ui.py tap <text or description> | expect <text> | type <text> | back
"""

import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET


def adb(*args: str) -> str:
    """Run one adb command and return its output."""
    command = ["adb", *args]
    return subprocess.run(command, check=True, capture_output=True, text=True, timeout=120).stdout


def screen() -> ET.Element:
    """Read what is on screen."""
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    return ET.fromstring(adb("exec-out", "cat", "/sdcard/ui.xml"))


def matches(node: ET.Element, wanted: str) -> bool:
    """Whether a node shows the wanted text."""
    values = (node.get("text", ""), node.get("content-desc", ""))
    # A trailing * matches the start of the text.
    if wanted.endswith("*"):
        return any(value.startswith(wanted[:-1]) for value in values)
    return wanted in values


def tap(node: ET.Element) -> None:
    """Tap the middle of a node."""
    left, top, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
    adb("shell", "input", "tap", str((left + right) // 2), str((top + bottom) // 2))


def wait_out_stalled_system(root: ET.Element) -> None:
    """Close the question of a slow emulator about a part of the system that stopped responding."""
    if any("isn't responding" in node.get("text", "") for node in root.iter("node")):
        for node in root.iter("node"):
            if node.get("text") == "Wait":
                tap(node)
                return


def wait_for_keyboard(attempts: int = 30) -> None:
    """Text typed before the keyboard is up loses its first characters."""
    for _ in range(attempts):
        if "mInputShown=true" in adb("shell", "dumpsys", "input_method"):
            return
        time.sleep(1)
    sys.exit("The keyboard did not open")


def find(wanted: str, attempts: int = 30) -> ET.Element:
    """Wait for the node that shows the wanted text."""
    seen = []
    for _ in range(attempts):
        try:
            root = screen()
        except (subprocess.CalledProcessError, ET.ParseError):
            time.sleep(1)
            continue
        found = [n for n in root.iter("node") if matches(n, wanted)]
        if found:
            return found[-1]
        wait_out_stalled_system(root)
        seen = [n.get("text") or n.get("content-desc") for n in root.iter("node")]
        time.sleep(1)
    sys.exit(f"Not on screen: {wanted}. Screen shows: {[s for s in seen if s]}")


def focused_field() -> ET.Element | None:
    """Return the text field that has the focus."""
    for node in screen().iter("node"):
        if node.get("focused") == "true" and node.get("class", "").endswith("EditText"):
            return node
    return None


def holds(field: ET.Element, text: str) -> bool:
    """Whether a field shows the text. A password field shows one dot for each character."""
    shown = field.get("text", "")
    return len(shown) == len(text) if field.get("password") == "true" else shown == text


def type_text(text: str, attempts: int = 3) -> None:
    """Type into the empty field that has the focus, and make sure that the text arrived.

    A busy emulator can repeat a key, so the field is emptied and typed again when it differs.
    """
    wait_for_keyboard()
    for _ in range(attempts):
        adb("shell", "input", "text", text)
        time.sleep(1)
        field = focused_field()
        if field is None or holds(field, text):
            return
        print(f"the field holds {len(field.get('text', ''))} characters, typing again")
        deletions = ["KEYCODE_DEL"] * len(field.get("text", ""))
        adb("shell", "input", "keyevent", "KEYCODE_MOVE_END", *deletions)
    sys.exit("The field does not hold the typed text")


def main() -> None:
    """Run one command."""
    command = sys.argv[1]
    if command == "tap":
        tap(find(sys.argv[2]))
        time.sleep(1.5)
    elif command == "expect":
        find(sys.argv[2])
    elif command == "type":
        type_text(sys.argv[2])
    elif command == "back":
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        time.sleep(1)
    else:
        sys.exit(__doc__)


if __name__ == "__main__":
    main()
