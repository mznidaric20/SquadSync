"""Wait for a usable launcher before starting instrumented tests."""

import os
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET


def adb(*args):
    return subprocess.check_output(
        [os.environ.get("ADB", "adb"), "-s",
         os.environ.get("ANDROID_SERIAL", "emulator-5554"), *args],
        encoding="utf-8", errors="replace", timeout=30,
    ).strip()


def current_focus():
    return next(
        (line.strip() for line in adb("shell", "dumpsys", "window").splitlines()
         if "mCurrentFocus=" in line), "",
    )


def wait_for_system_ui():
    # A cold boot can leave a System UI ANR over an otherwise responsive launcher.
    # Recover only that startup dialog; application failures must still fail tests.
    adb("shell", "uiautomator", "dump", "/sdcard/ci-startup.xml")
    root = ET.fromstring(adb("shell", "cat", "/sdcard/ci-startup.xml"))
    button = root.find(".//node[@resource-id='android:id/aerr_wait']")
    if button is None:
        raise RuntimeError("System UI ANR has no Wait button")
    bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", button.get("bounds", ""))
    if bounds is None:
        raise RuntimeError("System UI Wait button has invalid bounds")
    if "Application Not Responding: com.android.systemui}" not in current_focus():
        return
    left, top, right, bottom = map(int, bounds.groups())
    print("Waiting for System UI to recover from its startup ANR", flush=True)
    adb("shell", "input", "tap", str((left + right) // 2), str((top + bottom) // 2))


def prepare_emulator():
    adb("shell", "input", "keyevent", "KEYCODE_WAKEUP")
    adb("shell", "wm", "dismiss-keyguard")
    adb("shell", "settings", "put", "system", "screen_off_timeout", "2147483647")
    adb("shell", "input", "keyevent", "KEYCODE_HOME")
    launcher = adb("shell", "cmd", "package", "resolve-activity", "--brief",
                   "-a", "android.intent.action.MAIN", "-c", "android.intent.category.HOME")
    launcher_package = launcher.splitlines()[-1].split("/")[0]
    if "/" not in launcher.splitlines()[-1]:
        raise RuntimeError(f"Cannot resolve launcher: {launcher}")

    deadline = time.monotonic() + 120
    recovered = False
    ready_since = None
    previous_focus = None
    while time.monotonic() < deadline:
        focus = current_focus()
        if focus != previous_focus:
            print(focus, flush=True)
            previous_focus = focus
        if "Application Not Responding:" in focus:
            if recovered or "Application Not Responding: com.android.systemui}" not in focus:
                raise RuntimeError(f"Emulator is not healthy: {focus}")
            wait_for_system_ui()
            recovered = True
        if f" {launcher_package}/" in focus:
            if ready_since is None:
                ready_since = time.monotonic()
            if time.monotonic() - ready_since >= 5:
                print("Launcher is focused; starting the unchanged UI test suite", flush=True)
                return
        else:
            ready_since = None
        time.sleep(2)
    raise RuntimeError("Emulator launcher did not gain stable focus within 120 seconds")


if __name__ == "__main__":
    try:
        prepare_emulator()
    finally:
        reports = Path("app/build/reports/emulator-startup")
        reports.mkdir(parents=True, exist_ok=True)
        for name, args in {
            "window.txt": ("shell", "dumpsys", "window"),
            "logcat.txt": ("logcat", "-d", "-v", "threadtime"),
        }.items():
            try:
                (reports / name).write_text(adb(*args), encoding="utf-8")
            except (subprocess.SubprocessError, OSError) as error:
                print(f"Could not save {name}: {error}", flush=True)
