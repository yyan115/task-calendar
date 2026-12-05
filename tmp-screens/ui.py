#!/usr/bin/env python3
"""tap <text or description>  |  type <text>"""
import re, subprocess, sys, time
import xml.etree.ElementTree as ET

def adb(*args):
    return subprocess.run(["adb", *args], check=True, capture_output=True, text=True).stdout

def tap(label):
    for _ in range(10):
        adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        root = ET.fromstring(adb("exec-out", "cat", "/sdcard/ui.xml"))
        nodes = [n for n in root.iter("node") if label in (n.get("text"), n.get("content-desc"))]
        if nodes:
            l, t, r, b = map(int, re.findall(r"\d+", nodes[-1].get("bounds")))
            adb("shell", "input", "tap", str((l + r) // 2), str((t + b) // 2))
            time.sleep(1.5)
            return
        time.sleep(1)
    sys.exit(f"not found: {label}: {[n.get('text') for n in root.iter('node') if n.get('text')]}")

if sys.argv[1] == "tap":
    tap(sys.argv[2])
else:
    adb("shell", "input", "text", sys.argv[2])
    time.sleep(1)
