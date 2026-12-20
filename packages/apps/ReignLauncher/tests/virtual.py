"""Functional smoke test for the dedicated disposable AVD created in virtual.sh."""

import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET



def adb(*args):
    return subprocess.check_output(["adb", "-s", "emulator-5554", *args], timeout=25)


def shell(*args):
    return adb("shell", *args).decode().strip()


def verify_device():
    if os.getenv("GITHUB_ACTIONS") != "true" or os.getenv("RUNNER_ENVIRONMENT") != "github-hosted":
        raise SystemExit("Exige runner GitHub hospedado")
    avd = "reign_" + os.environ["GITHUB_RUN_ID"] + "_" + os.environ["GITHUB_RUN_ATTEMPT"]
    if (shell("getprop", "ro.kernel.qemu") != "1"
            or adb("emu", "avd", "name").decode().splitlines()[0] != avd):
        raise SystemExit("AVD de CI não identificado")


def find(resource, value=None):
    path = "/data/local/tmp/reign-launcher.xml"
    for _ in range(4):
        shell("rm", "-f", path)
        if "dumped" not in shell("uiautomator", "dump", path).lower():
            continue
        document = ET.fromstring(adb("exec-out", "cat", path))
        for node in document.iter("node"):
            if node.get("resource-id") != "org.reignos.launcher:id/" + resource:
                continue
            if value is None or node.get("text") == value:
                return node
    raise RuntimeError(f"Elemento ausente: {resource} {value or ''}")


def tap(node):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
    if x2 <= x1 or y2 <= y1:
        raise RuntimeError("Alvo sem área visível")
    shell("input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
    time.sleep(0.6)


def accessibility_flow():
    tap(find("mode"))
    find("more")
    tap(find("search"))
    shell("input", "text", "org.reignos.monitor")
    find("count", "1")
    result = find("name", "Reign Monitor")
    subprocess.run(["bash", ".github/scripts/screenshot.sh", "ReignLauncherSearch"], check=True)
    tap(result)

def pixel6_flow():
    # Fixed AOSP Pixel 6, API 37.2 r8. No dependency on uiautomator dump output.
    if "1080x2400" not in shell("wm", "size"):
        raise RuntimeError("Unexpected AVD dimensions")
    if "org.reignos.launcher/" not in shell("dumpsys", "window", "displays"):
        raise RuntimeError("Launcher absent")
    shell("input", "tap", "1000", "735")
    time.sleep(3)
    subprocess.run(["bash", ".github/scripts/screenshot.sh", "List"], check=True)
    shell("input", "tap", "380", "570")
    time.sleep(3)
    shell("input", "text", "org.reignos.monitor")
    time.sleep(4)
    subprocess.run(["bash", ".github/scripts/screenshot.sh", "ReignLauncherSearch"], check=True)
    shell("input", "tap", "350", "655")


def main():
    verify_device()
    if os.environ.get("REIGN_API") == "37":
        pixel6_flow()
    else:
        accessibility_flow()
    for _ in range(15):
        if re.search(r"mCurrentFocus=.*org\.reignos\.monitor/", shell("dumpsys", "window", "displays")):
            print("ReignLauncher: list, package search and opening Reign Monitor passed")
            return
        time.sleep(0.4)
    subprocess.run(["bash", ".github/scripts/screenshot.sh", "AfterTap"], check=True)
    print([line for line in shell("dumpsys", "window", "displays").splitlines() if "mCurrentFocus" in line])
    print(shell("logcat", "-d", "-t", "35", "ActivityTaskManager:I", "AndroidRuntime:E", "*:S"))
    raise RuntimeError("O Monitor não recebeu foco")


if __name__ == "__main__":
    main()
