import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

ADB = r"C:\Users\xxg\AppData\Local\Android\Sdk\platform-tools\adb.exe"
PKG = "com.longvon.android_sdk_demo"
ACTIVITY = PKG + "/.MainActivity"
BUILD = r"D:\works\v19\Android-SDK-Demo\.build"
UI_REMOTE = "/sdcard/window_fulltest.xml"
UI_LOCAL = os.path.join(BUILD, "window-fulltest.xml")
BOUNDS_RE = re.compile(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]")


def adb(*args, binary=False):
    return subprocess.run([ADB, *args], stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=not binary)


def check(result):
    if result.returncode != 0:
        raise RuntimeError((result.stderr or result.stdout or "adb failed").strip())
    return result


def dump():
    check(adb("shell", "uiautomator", "dump", UI_REMOTE))
    check(adb("pull", UI_REMOTE, UI_LOCAL))
    return ET.parse(UI_LOCAL).getroot()


def norm(value):
    return re.sub(r"\s+", "", value or "")


def bounds(node):
    match = BOUNDS_RE.match(node.get("bounds", ""))
    return tuple(int(x) for x in match.groups()) if match else None


def center(node):
    x1, y1, x2, y2 = bounds(node)
    return (x1 + x2) // 2, (y1 + y2) // 2


def displayed_nodes(root, clickable_only=False):
    result = []
    for node in root.iter("node"):
        if clickable_only and node.get("clickable") != "true":
            continue
        text = (node.get("text") or "").strip()
        desc = (node.get("content-desc") or "").strip()
        box = bounds(node)
        if not text and not desc:
            continue
        if box and (box[2] <= 0 or box[3] <= 0):
            continue
        result.append((text or desc, box, node))
    return result


def find_nodes(root, target, exact=False, clickable=True):
    wanted = norm(target)
    hits = []
    for text, box, node in displayed_nodes(root, clickable_only=clickable):
        current = norm(text)
        ok = current == wanted if exact else wanted in current
        if ok:
            hits.append((text, box, node))
    return hits


def tap_text(target, exact=False, delay=0.8):
    root = dump()
    hits = find_nodes(root, target, exact=exact)
    if not hits:
        visible = [t for t, _, _ in displayed_nodes(root, clickable_only=True)]
        raise RuntimeError("not found: %s; visible=%s" % (target, visible))
    if len(hits) > 1:
        raise RuntimeError("ambiguous: %s -> %s" % (target, [t for t, _, _ in hits]))
    x, y = center(hits[0][2])
    check(adb("shell", "input", "tap", str(x), str(y)))
    time.sleep(delay)
    print("TAP %s @ %s" % (target, (x, y)))


def tap_xy(x, y, delay=0.8):
    check(adb("shell", "input", "tap", str(x), str(y)))
    time.sleep(delay)
    print("TAPXY %s,%s" % (x, y))


def shot(label):
    result = check(adb("exec-out", "screencap", "-p", binary=True))
    path = os.path.join(BUILD, label + ".png")
    with open(path, "wb") as handle:
        handle.write(result.stdout)
    print("SHOT %s" % path)


def list_nodes(clickable_only):
    root = dump()
    for text, box, node in displayed_nodes(root, clickable_only=clickable_only):
        print("%-70s %s clickable=%s" % (repr(text), box, node.get("clickable")))


def go_home():
    check(adb("shell", "am", "start", "-n", ACTIVITY))
    time.sleep(0.8)


def back():
    check(adb("shell", "input", "keyevent", "4"))
    time.sleep(0.5)


def wait_text(target, timeout=40, exact=False):
    deadline = time.time() + timeout
    while time.time() < deadline:
        root = dump()
        if find_nodes(root, target, exact=exact, clickable=False):
            print("WAIT_OK %s" % target)
            return
        time.sleep(1)
    raise RuntimeError("wait timeout: %s" % target)


def close_dialog():
    root = dump()
    for label in ("关闭", "×", "取消", "知道了"):
        hits = find_nodes(root, label, exact=True)
        if hits:
            x, y = center(hits[0][2])
            check(adb("shell", "input", "tap", str(x), str(y)))
            time.sleep(0.35)
            print("CLOSE %s" % label)
            return
    print("NO_DIALOG")
    return


def wait_log(target, timeout=40):
    deadline = time.time() + timeout
    while time.time() < deadline:
        result = adb("logcat", "-d", "-s", "V19DIAG")
        if target in result.stdout:
            line = next((x for x in result.stdout.splitlines() if target in x), target)
            print("WAIT_LOG_OK %s -> %s" % (target, line.strip()))
            return
        time.sleep(1)
    raise RuntimeError("wait log timeout: %s" % target)


def click_help_all():
    root = dump()
    targets = []
    for text, box, node in find_nodes(root, "?", exact=True):
        targets.append(center(node))
    if not targets:
        print("HELP_DONE count=0")
        return
    for index, (x, y) in enumerate(targets):
        check(adb("shell", "input", "tap", str(x), str(y)))
        time.sleep(0.6)
        dialog = dump()
        dialog_texts = [t for t, _, _ in displayed_nodes(dialog)[:8]]
        print("HELP %d/%d @ %s -> %s" % (index + 1, len(targets), (x, y), dialog_texts))
        close_hits = find_nodes(dialog, "×", exact=True)
        if close_hits:
            cx, cy = center(close_hits[0][2])
            check(adb("shell", "input", "tap", str(cx), str(cy)))
            time.sleep(0.4)
        else:
            back()
    print("HELP_DONE count=%d" % len(targets))


def main():
    command = sys.argv[1]
    if command == "dump":
        list_nodes(len(sys.argv) > 2 and sys.argv[2] == "clickable")
    elif command == "tap":
        tap_text(sys.argv[2], exact=len(sys.argv) > 3 and sys.argv[3] == "exact")
    elif command == "tapxy":
        tap_xy(int(sys.argv[2]), int(sys.argv[3]))
    elif command == "shot":
        shot(sys.argv[2])
    elif command == "home":
        go_home()
    elif command == "waittext":
        wait_text(sys.argv[2], timeout=int(sys.argv[3]) if len(sys.argv) > 3 else 40)
    elif command == "waitlog":
        wait_log(sys.argv[2], timeout=int(sys.argv[3]) if len(sys.argv) > 3 else 40)
    elif command == "back":
        back()
    elif command == "close":
        close_dialog()
    elif command == "helpall":
        click_help_all()
    else:
        raise RuntimeError("unknown command: " + command)


if __name__ == "__main__":
    main()
