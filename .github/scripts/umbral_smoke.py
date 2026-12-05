"""Exercise the installed app's real offline shell; no gateway or user credentials required."""
import json
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

PACKAGE = "dev.herald.android.rebuild"
ACTIVITY = PACKAGE + "/dev.hermeskotlin.android.HeraldActivity"
APK = "umbral-artifact/Umbral-rebuild-preview.apk"
checks = []


def adb(*args):
    return subprocess.run(["adb", *args], text=True, check=True, capture_output=True, timeout=45).stdout


def nodes():
    try:
        adb("shell", "uiautomator", "dump", "/sdcard/umbral-window.xml")
        raw = adb("shell", "cat", "/sdcard/umbral-window.xml")
        return list(ET.fromstring(raw).iter("node"))
    except (subprocess.CalledProcessError, ET.ParseError):
        return []


def find(label=None, editable=False):
    for node in nodes():
        if editable and node.get("class") == "android.widget.EditText":
            return node
        if label and label in (node.get("text"), node.get("content-desc")):
            return node


def wait(label):
    deadline = time.monotonic() + 45
    while time.monotonic() < deadline:
        if find(label) is not None:
            checks.append(label)
            print("PASS:", label, flush=True)
            return
        time.sleep(1)
    raise AssertionError("Missing visible UI: " + label)


def click(label=None, editable=False):
    node = find(label, editable)
    if node is None:
        raise AssertionError("Cannot tap " + str(label))
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))


try:
    adb("install", "-r", APK)
    adb("shell", "pm", "grant", PACKAGE, "android.permission.POST_NOTIFICATIONS")
    adb("shell", "am", "start", "-n", ACTIVITY)
    wait("Your House, in motion.")
    click("House")
    wait("The House")
    click("Krismaxxing")
    wait("Capture for KMX")
    click("Capture for KMX")
    wait("Quick Capture")
    click(editable=True)
    adb("shell", "input", "text", "Recovered%scapture")
    adb("shell", "input", "keyevent", "4")
    click("Save capture")
    wait("Recovered capture")
    click("Notes")
    wait("Notes & tasks")
    wait("Recovered capture")
    adb("shell", "am", "force-stop", PACKAGE)
    adb("shell", "am", "start", "-n", ACTIVITY)
    wait("Your House, in motion.")
    click("Notes")
    wait("Recovered capture")
    click("Calendar")
    wait("Your notes and tasks, by day.")
    click("Chats")
    wait("Chats · Starsteel House")
    click("House")
    wait("The House")
    crash = adb("logcat", "-d", "-b", "crash")
    if "FATAL EXCEPTION" in crash:
        raise AssertionError(crash)
    print("Installed APK passed navigation, capture, process restart, and persistence checks.")
finally:
    Path("umbral-artifact/device-checks.json").write_text(json.dumps({"passed_visible_checks": checks}, indent=2))
    Path("umbral-artifact/device-logcat.txt").write_text(adb("logcat", "-d", "-t", "500"))
