"""Fresh-install and same-signature v1 upgrade checks against real Android UI."""
import json
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

PACKAGE = "dev.herald.android.guide"
ACTIVITY = PACKAGE + "/dev.hermeskotlin.android.HeraldActivity"
APK = "umbral-artifact/Umbral-guide-preview.apk"
checks = []


def adb(*args):
    return subprocess.run(["adb", *args], text=True, check=True, capture_output=True, timeout=45).stdout


def nodes():
    try:
        adb("shell", "uiautomator", "dump", "/sdcard/umbral-window.xml")
        return list(ET.fromstring(adb("shell", "cat", "/sdcard/umbral-window.xml")).iter("node"))
    except (subprocess.CalledProcessError, ET.ParseError):
        return []


def find(label=None, editable=False):
    # Exact text/content-desc first: a bare "House" must hit the tab, not the
    # "Launch · Starsteel House" header subtitle above it.
    ns = nodes()
    if editable:
        return next((n for n in ns if n.get("class") == "android.widget.EditText"), None)
    if label:
        for node in ns:
            if node.get("text") == label or node.get("content-desc") == label:
                return node
        for node in ns:
            if label in (node.get("text") or "") or label in (node.get("content-desc") or ""):
                return node
    return None


def dismiss_system_dialogs():
    # A cold emulator can put a system "isn't responding" dialog over the app; dumps then
    # show only the dialog and every wait times out. Tap Wait (keeps the launcher) and move on.
    for node in nodes():
        if "isn't responding" in (node.get("text") or ""):
            wait_node = find("Wait")
            if wait_node is not None:
                x1, y1, x2, y2 = map(int, re.findall(r"\d+", wait_node.get("bounds")))
                adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
            return True
    return False


def wait(label):
    deadline = time.monotonic() + 60
    while time.monotonic() < deadline:
        dismiss_system_dialogs()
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


def reveal(label):
    for _ in range(6):
        if find(label) is not None:
            return
        adb("shell", "input", "swipe", "540", "1900", "540", "650", "350")
    raise AssertionError("Cannot scroll to " + label)


def nav(label):
    click("Open navigation drawer")
    wait(label)
    click(label)


def launch():
    adb("shell", "am", "start", "-n", ACTIVITY)


def wait_text(needle):
    deadline = time.monotonic() + 60
    while time.monotonic() < deadline:
        dismiss_system_dialogs()
        if any(needle in (n.get("text") or "") for n in nodes()):
            return
        time.sleep(1)
    raise AssertionError("Missing typed text: " + needle)


def shot(name):
    data = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, check=True, timeout=20).stdout
    Path("umbral-artifact/" + name + ".png").write_bytes(data)


try:
    # Both APKs are built in this job with the same debug key and package. Never erase data to make an upgrade pass.
    adb("install", "-r", "/tmp/umbral-baseline.apk")
    adb("shell", "pm", "grant", PACKAGE, "android.permission.POST_NOTIFICATIONS")
    launch()
    wait("Your House, in motion.")
    click("House"); wait("The House"); click("Krismaxxing")
    wait("Capture for KMX"); click("Capture for KMX"); wait("Quick Capture")
    click(editable=True); adb("shell", "input", "text", "Upgrade%ssurvivor")
    adb("shell", "input", "keyevent", "4"); click("Save capture"); wait("Upgrade survivor")
    adb("shell", "am", "force-stop", PACKAGE)
    adb("install", "-r", APK)
    launch(); wait("Today"); wait("Quick Entry"); wait("Xanadu"); wait("House")
    # This is the old record, displayed by the upgraded helper and shell.
    reveal("Upgrade survivor"); wait("Upgrade survivor")
    checks.append("same-signature upgrade preserved v1 capture")
    nav("House"); wait("One House. Four realms. Eighteen subrealms.")
    click("Krismaxxing"); wait("Open KMX"); wait("IDN · Identity & Reflection")
    adb("shell", "input", "keyevent", "4")
    wait("One House. Four realms. Eighteen subrealms.")
    shot("house")
    nav("ON90 Switch Board"); wait("Browse the same House records through a different lens.")
    wait("Core"); wait("Move"); wait("Form"); wait("Go"); wait("Seed")
    nav("Agents"); wait("Agent Oracle"); wait("Add endpoint"); click("Add endpoint")
    wait("Review connection"); reveal("Test & install"); wait("Test & install")
    adb("shell", "input", "keyevent", "4")
    nav("Settings"); wait("About Umbral"); click("About Umbral")
    wait("Zephyr"); wait("Kyllene"); reveal("Herald"); wait("Herald"); shot("about")
    # A separate clean-data pass exercises first run and saved drafts.
    adb("shell", "pm", "clear", PACKAGE)
    adb("shell", "pm", "grant", PACKAGE, "android.permission.POST_NOTIFICATIONS")
    launch(); wait("Quick Entry"); wait("Xanadu"); shot("launch")
    click(editable=True); adb("shell", "input", "text", "Restored%sdraft")
    adb("shell", "input", "keyevent", "4")
    adb("shell", "am", "force-stop", PACKAGE); launch(); wait("Restored draft")
    click("Save to Inbox")
    nav("Inbox"); wait("Capture first. Route it when you are ready."); wait("Restored draft")
    click("Restored draft"); reveal("Save record"); wait("Save record"); reveal("Pin record"); click("Pin record")
    adb("shell", "input", "keyevent", "4")
    nav("Calendar"); wait("Xanadu and House remain independent."); wait("Xanadu"); wait("gold ring = today")
    nav("Launch"); reveal("Pinned"); wait("Pinned"); wait("Restored draft")
    # Large text and narrow width: all destinations and dismissal still work.
    adb("shell", "settings", "put", "system", "font_scale", "1.3")
    adb("shell", "wm", "size", "900x2000")
    nav("House"); wait("One House. Four realms. Eighteen subrealms."); shot("house-large-text")
    nav("Chats"); wait("Chats")
    # Chat creation needs a signed-in gateway, which the runner has none of: exercise the hub
    # create/type flow only when it renders, and say so in the evidence when it cannot.
    if find("Quick Chat") is not None:
        click(editable=True); adb("shell", "input", "text", "Smoke%screate")
        click("Open chat with Hermes")
        wait_text("Smoke create")
        click(editable=True); adb("shell", "input", "text", "%smore")
        wait_text("Smoke create more")
        checks.append("hub chat created and typed in composer")
    else:
        checks.append("chat hub requires a signed-in gateway (verified on device only)")
    nav("Launch"); wait("Quick Entry")
    crash = adb("logcat", "-d", "-b", "crash")
    if "FATAL EXCEPTION" in crash:
        raise AssertionError(crash)
    print("PASS: upgrade, fresh install, drawer, capsules, ON90, draft, Inbox, pins, calendar, About, and narrow large-text navigation.")
finally:
    Path("umbral-artifact/device-checks.json").write_text(json.dumps({"package": PACKAGE, "api":35,"passed_visible_checks":checks,"live_gateway":"not verified; no Tailnet route on runner","talkback":"labels tested; spoken order requires device review"}, indent=2))
    Path("umbral-artifact/device-logcat.txt").write_text(adb("logcat", "-d", "-t", "500"))
    shot("last-screen")
