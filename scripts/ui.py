#!/usr/bin/env python3
"""Drives a screen through the accessibility tree, for checks that cannot use instrumentation.

Usage: ui.py tap <text or description> | expect <text> | type <text> | back
"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET


def adb(*args):
    return subprocess.run(["adb", *args], check=True, capture_output=True, text=True).stdout


def screen():
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    return ET.fromstring(adb("exec-out", "cat", "/sdcard/ui.xml"))


def matches(node, wanted):
    values = (node.get("text", ""), node.get("content-desc", ""))
    # A trailing * matches the start of the text.
    if wanted.endswith("*"):
        return any(value.startswith(wanted[:-1]) for value in values)
    return wanted in values


def find(wanted, attempts=30):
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
        seen = [n.get("text") or n.get("content-desc") for n in root.iter("node")]
        time.sleep(1)
    sys.exit(f"Not on screen: {wanted}. Screen shows: {[s for s in seen if s]}")


def main():
    command = sys.argv[1]
    if command == "tap":
        left, top, right, bottom = map(int, re.findall(r"\d+", find(sys.argv[2]).get("bounds")))
        adb("shell", "input", "tap", str((left + right) // 2), str((top + bottom) // 2))
        time.sleep(1.5)
    elif command == "expect":
        find(sys.argv[2])
    elif command == "type":
        adb("shell", "input", "text", sys.argv[2])
        time.sleep(1)
    elif command == "back":
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        time.sleep(1)
    else:
        sys.exit(__doc__)


if __name__ == "__main__":
    main()
