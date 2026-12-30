#!/usr/bin/env python3
"""Opens the notification shade and taps a button of one notification.

Usage: tap-notification-action.py <notification title> <button label>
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


def centre(node: ET.Element) -> tuple[int, int]:
    """Return the middle of a node."""
    left, top, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
    return (left + right) // 2, (top + bottom) // 2


def find(root: ET.Element, text: str) -> ET.Element | None:
    """Return the node that shows the text."""
    return next((n for n in root.iter("node") if n.get("text", "").lower() == text.lower()), None)


def main() -> None:
    """Open the shade and tap the button."""
    title, label = sys.argv[1], sys.argv[2]
    adb("shell", "cmd", "statusbar", "expand-notifications")
    for _ in range(8):
        time.sleep(2)
        root = screen()
        button = find(root, label)
        heading = find(root, title)
        if button is not None and heading is not None:
            x, y = centre(button)
            adb("shell", "input", "tap", str(x), str(y))
            return
        if heading is not None:
            # A collapsed notification shows its buttons after being dragged open.
            x, y = centre(heading)
            adb("shell", "input", "swipe", str(x), str(y), str(x), str(y + 500), "300")
        else:
            adb("shell", "cmd", "statusbar", "expand-notifications")
    seen = [n.get("text") for n in screen().iter("node") if n.get("text")]
    sys.exit(f"Could not find '{label}' on '{title}'. Screen shows: {seen}")


if __name__ == "__main__":
    main()
