"""Functional smoke test for the dedicated disposable AVD created in virtual.sh."""

import os
import re
import subprocess
import time
import sys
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


REIGN = "org.reignos.launcher/.HomeActivity"


def component(value):
    if not re.fullmatch(r"[A-Za-z][\w.]+/[.\w]+", value):
        raise ValueError("Componente HOME inválido ou ambíguo")
    package, activity = value.split("/")
    if package == "android" or "ResolverActivity" in activity or not activity.strip("."):
        raise ValueError("HOME sem definição permanente")
    return package + "/" + (package if activity.startswith(".") else "") + activity


def observed_component(value):
    # A changing HOME role may briefly have no handler or show Android's chooser.
    # Only observed state is retryable. Never relax the requested HOME or ADB errors.
    try:
        return component(value)
    except ValueError:
        return ""


def resolve_home():
    answer = shell("cmd", "package", "resolve-activity", "--brief", "--user", "current",
                   "-a", "android.intent.action.MAIN", "-c", "android.intent.category.HOME")
    return observed_component(answer.rpartition("\n")[2])


def wait_home(expected, focus=False):
    expected = component(expected)
    for _ in range(25):
        if resolve_home() == expected:
            if not focus:
                return
            for line in shell("dumpsys", "window", "displays").splitlines():
                if "mCurrentFocus=" in line:
                    for name in re.findall(r"[A-Za-z][\w.]+/[.\w]+", line):
                        if observed_component(name) == expected:
                            return
        time.sleep(0.4)
    raise RuntimeError("HOME incorreta ou sem foco: " + expected)


def check_home(mode, original=None):
    verify_device()
    if mode == "original":
        # sys.boot_completed may fire while the setup activity still handles HOME.
        for _ in range(40):
            if shell("settings", "get", "secure", "user_setup_complete") == "1":
                initial = resolve_home()
                if initial.startswith("com.android.launcher3/"):
                    print(initial)
                    return
            time.sleep(1)
        raise RuntimeError("AVD ainda em configuração ou sem Launcher3")
    if mode == "restore":
        expected = component(original)
        if expected.split("/")[0] == REIGN.split("/")[0]:
            raise ValueError("HOME original inválida")
        wait_home(REIGN)
        shell("cmd", "package", "set-home-activity", "--user", "current", expected)
    elif mode == "active":
        expected = REIGN
    else:
        raise ValueError(mode)
    wait_home(expected)
    shell("input", "keyevent", "KEYCODE_HOME")
    wait_home(expected, focus=True)
    if mode == "restore":
        wait_visible_home(expected)
    print("HOME resolvida e em foco", expected)


def ui_trees():
    path = "/data/local/tmp/reign-launcher.xml"
    for _ in range(4):
        shell("rm", "-f", path)
        if "dumped" not in shell("uiautomator", "dump", path).lower():
            continue
        yield ET.fromstring(adb("exec-out", "cat", path))


def wait_visible_home(expected):
    # Input focus can change before the old activity's last frame disappears.
    package = component(expected).split("/")[0]
    for tree in ui_trees():
        root = tree.find("node")
        if root is not None and root.get("package") == package:
            time.sleep(1)
            wait_home(expected, focus=True)
            return
    raise RuntimeError("Interface da HOME ainda ausente: " + package)


def find(resource, value=None):
    for document in ui_trees():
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
    find("games", "Jogos")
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
    if len(sys.argv) > 1:
        check_home(*sys.argv[1:])
    else:
        main()
