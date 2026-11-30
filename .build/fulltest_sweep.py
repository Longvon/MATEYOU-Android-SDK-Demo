import os
import sys
import time

BUILD = r"D:\works\v19\Android-SDK-Demo\.build"
sys.path.insert(0, BUILD)

from fulltest_driver import (  # noqa: E402
    adb,
    check,
    center,
    dump,
    displayed_nodes,
    find_nodes,
    go_home,
    shot,
)

MODULES = [
    "02 诊断工具",
    "03 版本管理",
    "04 设备信息与版本",
    "05 实时测量",
    "06 数据流",
    "07 OSA监测",
    "08 活动与历史",
    "09 睡眠监测",
    "10 测量模式",
    "11 高级命令",
    "12 设备动作",
    "13 云端设备管理",
    "14 渠道数据获取",
]


def scroll_down_list():
    check(adb("shell", "input", "swipe", "630", "2300", "630", "800"))
    time.sleep(0.5)


def scroll_to_top():
    for _ in range(10):
        root = dump()
        if find_nodes(root, "01 会话控制", exact=False, clickable=False):
            return
        check(adb("shell", "input", "swipe", "630", "800", "630", "2300"))
        time.sleep(0.5)
    raise RuntimeError("cannot scroll home to top")


def return_home():
    root = dump()
    hits = find_nodes(root, "‹", exact=True)
    if hits:
        x, y = center(hits[0][2])
        check(adb("shell", "input", "tap", str(x), str(y)))
        time.sleep(0.5)
    else:
        go_home()


def open_module(name):
    scroll_to_top()
    for _ in range(10):
        root = dump()
        hits = find_nodes(root, name, exact=False, clickable=True)
        if hits:
            x, y = center(hits[0][2])
            check(adb("shell", "input", "tap", str(x), str(y)))
            time.sleep(0.6)
            return
        scroll_down_list()
    raise RuntimeError("module not found: " + name)


def scan_help():
    root = dump()
    targets = [center(node) for _, _, node in find_nodes(root, "?", exact=True)]
    warnings = []
    for index, (x, y) in enumerate(targets):
        check(adb("shell", "input", "tap", str(x), str(y)))
        time.sleep(0.45)
        dialog = dump()
        texts = [t for t, _, _ in displayed_nodes(dialog)]
        title = next((t for t in texts if t and t != "×"), "(no-title)")
        body = "\n".join(texts)
        if "文档同步提示" in body:
            warnings.append(title)
        close = find_nodes(dialog, "×", exact=True)
        if close:
            cx, cy = center(close[0][2])
            check(adb("shell", "input", "tap", str(cx), str(cy)))
            time.sleep(0.25)
        print("  help %d/%d %s%s" % (index + 1, len(targets), title, " [WARN]" if warnings and warnings[-1] == title else ""))
    return len(targets), warnings


def main():
    report = []
    all_warnings = []
    if len(sys.argv) > 1:
        parts = sys.argv[1].split(":")
        start = int(parts[0])
        end = int(parts[1]) if len(parts) > 1 else len(MODULES)
        modules = MODULES[start:end]
    else:
        modules = MODULES
    for name in modules:
        open_module(name)
        root = dump()
        buttons = [t for t, _, node in displayed_nodes(root, clickable_only=True) if t not in ("‹", "?", "▾")]
        print("\nMODULE %s buttons=%d" % (name, len(buttons)))
        for button in buttons:
            print("  button: " + button.replace("\n", " / "))
        help_count, warnings = scan_help()
        print("  help_count=%d warnings=%d" % (help_count, len(warnings)))
        report.append("MODULE %s buttons=%d help=%d warnings=%s" % (name, len(buttons), help_count, ",".join(warnings)))
        report.extend("  - " + b.replace("\n", " / ") for b in buttons)
        all_warnings.extend((name, w) for w in warnings)
        shot("fulltest-1137-" + name[:2])
        return_home()
    with open(os.path.join(BUILD, "fulltest-ui-inventory.txt"), "w", encoding="utf-8") as handle:
        handle.write("\n".join(report))
    print("\nSWEEP_DONE warnings=%d" % len(all_warnings))
    for module, warning in all_warnings:
        print("WARN %s -> %s" % (module, warning))


if __name__ == "__main__":
    main()
