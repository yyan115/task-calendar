#!/usr/bin/env python3
"""Turns the app's notifications on or off in the system settings.

Used before Android 13, which has no notification permission.
Usage: switch-notifications.py <on|off>
"""

import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PACKAGE = "app.taskcalendar"


def adb(*args: str) -> str:
    """Run one adb command and return its output."""
    command = ["adb", *args]
    return subprocess.run(command, check=True, capture_output=True, text=True, timeout=120).stdout


def main_switch() -> ET.Element:
    """Wait for the switch of the notification settings."""
    for _ in range(15):
        time.sleep(1)
        try:
            adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
            root = ET.fromstring(adb("exec-out", "cat", "/sdcard/ui.xml"))
        except (subprocess.CalledProcessError, ET.ParseError):
            continue
        switch = next((n for n in root.iter("node") if n.get("class", "").endswith("Switch")), None)
        if switch is not None:
            return switch
    sys.exit("The notification settings show no switch")


def main() -> None:
    """Set the switch and go back."""
    wanted = {"on": "true", "off": "false"}[sys.argv[1]]
    adb(
        "shell",
        "am",
        "start",
        "-W",
        "-a",
        "android.settings.APP_NOTIFICATION_SETTINGS",
        "--es",
        "android.provider.extra.APP_PACKAGE",
        PACKAGE,
    )
    switch = main_switch()
    if switch.get("checked") != wanted:
        left, top, right, bottom = map(int, re.findall(r"\d+", switch.get("bounds")))
        adb("shell", "input", "tap", str((left + right) // 2), str((top + bottom) // 2))
        if main_switch().get("checked") != wanted:
            sys.exit(f"Notifications could not be switched {sys.argv[1]}")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")


if __name__ == "__main__":
    main()
