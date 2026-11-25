"""正式版真机 QA：按控件文字点击 Demo 按钮并抓取 SDK 回包日志。仅用于验证，不进交付包。"""
import io
import re
import subprocess
import sys
import time

ADB = r"C:\Users\xxg\AppData\Local\Android\Sdk\platform-tools\adb.exe"
UI = r"D:\works\v19\Android-SDK-Demo\.workbuddy\qa_ui.xml"


def adb(*args):
    p = subprocess.run([ADB] + list(args), capture_output=True, text=True,
                       encoding="utf-8", errors="replace")
    return p.stdout or ""


def nodes():
    adb("shell", "uiautomator", "dump", "/sdcard/w.xml")
    adb("pull", "/sdcard/w.xml", UI)
    s = io.open(UI, encoding="utf-8", errors="replace").read()
    out = []
    for m in re.finditer(r'<node[^>]*text="([^"]+)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s):
        text = m.group(1)
        if text.strip():
            out.append((text, (int(m.group(2)) + int(m.group(4))) // 2,
                        (int(m.group(3)) + int(m.group(5))) // 2))
    return out


def find(text, exact=False):
    for t, x, y in nodes():
        if (t == text) if exact else (text in t):
            return x, y
    return None


def tap_xy(x, y):
    adb("shell", "input", "tap", str(x), str(y))


def dismiss(wait=1.0, timeout=2.0):
    """轮询等待结果弹窗出现并关闭；不同弹窗的关闭文案不同。"""
    deadline = time.time() + timeout
    while time.time() < deadline:
        for label in ("知道了", "关闭并中止测量", "×", "确定", "关闭", "取消"):
            p = find(label, exact=True)
            if p:
                tap_xy(*p)
                time.sleep(wait)
                return True
        time.sleep(0.4)
    return False


def run_case(label, wait=2.0, match=None, dialog_wait=2.0):
    p = None
    for attempt in range(5):
        p = find(match or label)
        if p:
            break
        # 上一轮弹窗可能未关闭：先尝试关闭再重找
        dismiss(timeout=1.5)
        time.sleep(0.6)
    if not p:
        print(f"[SKIP] {label}: button not found")
        return False
    adb("logcat", "-c")
    tap_xy(*p)
    time.sleep(wait)
    log = adb("logcat", "-d", "-v", "brief")
    lines = [ln.strip() for ln in log.splitlines() if "V19DIAG" in ln]
    key = [ln for ln in lines if ("←" in ln or "失败" in ln or "超时" in ln or "异常" in ln or "错误" in ln)]
    print(f"[CASE] {label}")
    for ln in key[-5:]:
        print("   " + ln)
    if not key:
        print("   (no result line; tail: " + " | ".join(lines[-2:]) + ")")
    dismiss(timeout=dialog_wait)
    return True


def enter_module(keyword):
    p = find(keyword)
    if not p:
        print(f"[SKIP] module {keyword} not found")
        return False
    tap_xy(*p)
    time.sleep(0.9)
    return True


def back():
    adb("shell", "input", "keyevent", "4")
    time.sleep(0.8)


def ensure_app():
    adb("shell", "am", "force-stop", "com.longvon.android_sdk_demo")
    adb("shell", "am", "start", "-n", "com.longvon.android_sdk_demo/.MainActivity",
        "--ez", "auto_sdk_scan", "true")
    time.sleep(5)
    print("[APP] restarted; state:", [t for t, _, _ in nodes() if "状态：" in t][:1])


if __name__ == "__main__":
    mode = sys.argv[1] if len(sys.argv) > 1 else "basic"
    ensure_app()
    if mode == "basic":
        enter_module("设备信息与版本")
        for label, wait in [
            ("电量 getBattery", 1.5), ("版本 getVersion", 12.0),
            ("设备信息 getDeviceInfo", 1.5), ("DIS版本直读", 2.0),
            ("设备时间 getDeviceTime", 1.5), ("读取时间 getTime", 1.5),
            ("设置时间 setTime", 1.5), ("历史条数 getHistoryCounts", 1.5),
        ]:
            run_case(label, wait)
        back()
    elif mode == "measure":
        enter_module("实时测量")
        for label in ["心率 getHeartRate", "血氧 getSpO2", "呼吸率 getRespiration",
                      "HRV getHrv", "加速度 getAcceleration", "触摸 getTouch",
                      "体温 getTemperature", "快检 quickCheck"]:
            run_case(label, 6.0, dialog_wait=12.0)
        back()
    elif mode == "history":
        enter_module("活动与历史")
        for label in ["活动数据 getActivity", "心率历史", "血氧历史", "温度历史",
                      "模式/OSA历史", "清空模式历史"]:
            run_case(label, 3.0)
        back()
    elif mode == "mode":
        enter_module("测量模式与场景")
        for label in ["读取测量模式", "设置模式(全开)", "进入运动", "退出运动",
                      "进入OSA", "退出OSA", "当前模式"]:
            run_case(label, 2.5)
        back()
    elif mode == "sleep":
        enter_module("睡眠监测")
        for label in ["睡眠历史条数", "睡眠原始历史", "读取睡眠检测开关",
                      "开启睡眠检测", "关闭睡眠检测", "睡眠数据与报告说明"]:
            run_case(label, 4.0)
        back()
    elif mode == "stream":
        enter_module("数据流")
        for label in ["开启实时流", "读取实时快照", "停止实时流",
                      "开启绿光流", "停止绿光流", "开启OSA持续监测",
                      "停止OSA持续监测", "读取OSA监测状态", "演示实时波形"]:
            run_case(label, 4.0)
        back()
    print("=== done:", mode, "===")
