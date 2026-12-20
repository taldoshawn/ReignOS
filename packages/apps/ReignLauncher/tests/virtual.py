"""Functional smoke test for the dedicated disposable AVD created in virtual.sh."""

import json
import os
from pathlib import Path
import re
import subprocess
import sys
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


REIGN = "org.reignos.launcher/.HomeActivity"
MONITOR = "org.reignos.monitor/.MonitorActivity"
CONTROL = "org.reignos.launcher/.ControlActivity"
ROOT = "org.reignos.monitor/.RootActivity"
CLI = "/data/local/tmp/reignctl"
OUTPUT = Path("out/virtual")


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


def focused(expected):
    expected = component(expected)
    for line in shell("dumpsys", "window", "displays").splitlines():
        if "mCurrentFocus=" in line:
            for name in re.findall(r"[A-Za-z][\w.]+/[.\w]+", line):
                if observed_component(name) == expected:
                    return True
    return False


def wait_activity(expected):
    for _ in range(25):
        if focused(expected):
            return
        time.sleep(0.4)
    raise RuntimeError("Atividade sem foco: " + expected)


def wait_home(expected, focus=False):
    expected = component(expected)
    for _ in range(25):
        if resolve_home() == expected and (not focus or focused(expected)):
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


def find(resource=None, value=None, activity=REIGN):
    package = activity.split("/")[0]
    for document in ui_trees():
        for node in document.iter("node"):
            if node.get("package") != package or node.get("enabled") == "false":
                continue
            if resource and node.get("resource-id") != f"{package}:id/{resource}":
                continue
            if value is None or value in (node.get("text"), node.get("content-desc")):
                return node
    raise RuntimeError(f"Elemento ausente em {activity}: {resource} {value or ''}")


def tap(node):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
    if x2 <= x1 or y2 <= y1:
        raise RuntimeError("Alvo sem área visível")
    shell("input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
    time.sleep(0.6)


def memory_samples(text):
    rows = [json.loads(line) for line in text.splitlines()]
    if len(rows) != 3:
        raise RuntimeError("Amostra incompleta de reignctl memory")
    for row in rows:
        total, avail = row.get("mem_total_kib"), row.get("mem_available_kib")
        if (row.get("source") != "memory" or row.get("schema") != 1
                or type(total) is not int or total <= 0 or type(avail) is not int
                or type(row.get("target_both")) is not bool or total != rows[0]["mem_total_kib"]
                or not 0 <= avail <= total or row.get("estimated_unavailable_kib") != total - avail):
            raise RuntimeError("Amostra incoerente de reignctl memory")
    return rows


def process_totals(data):
    # Parse the App Summary, preserving the raw report (including graphics/heap fields).
    result = {}
    for field in ("PSS", "RSS"):
        match = re.search(r"\bTOTAL " + field + r":[ \t]*(\d+)(?=\s|$)", data)
        if not match:
            raise RuntimeError("dumpsys meminfo sem TOTAL " + field)
        result[field.lower() + "_kib"] = int(match.group(1))
    return result


def capture(name, activity):
    """Steady foreground window, 3 s delay, three CLI samples at 1 s, then PNG."""
    wait_activity(activity)
    time.sleep(3)
    if not focused(activity):
        raise RuntimeError("Foco perdido antes da leitura: " + activity)
    package = activity.split("/")[0]
    marks = OUTPUT / "memory"
    marks.mkdir(parents=True, exist_ok=True)
    pid = shell("pidof", package)
    if not pid.isdigit():
        raise RuntimeError("Processo único esperado: " + package)
    (marks / (name + ".proc.txt")).write_bytes(adb("shell", "cat", "/proc/meminfo"))
    raw = shell(CLI, "memory", "3", "1000")
    (marks / (name + ".jsonl")).write_text(raw + "\n")
    rows = memory_samples(raw)
    info = shell("dumpsys", "meminfo", pid)
    (marks / (name + ".dumpsys.txt")).write_text(info + "\n")
    totals = process_totals(info)
    ui = shell("dumpsys", "meminfo", "com.android.systemui")
    (marks / (name + ".systemui.txt")).write_text(ui + "\n")
    if name in ("ReignLauncher", "ReignMonitor"):
        (OUTPUT / (name + ".frames")).write_bytes(adb("shell", "dumpsys", "gfxinfo", package, "framestats"))
    if shell("pidof", package) != pid or not focused(activity):
        raise RuntimeError("Janela ou PID mudou durante a leitura: " + name)
    subprocess.run(["bash", ".github/scripts/screenshot.sh", name], check=True)
    if not (OUTPUT / (name + ".png")).is_file():
        raise RuntimeError("Captura PNG ausente: " + name)
    entry = {"screen": name, "activity": component(activity), "pid": int(pid), **totals,
             "mem_total_kib": rows[0]["mem_total_kib"],
             "mem_available_kib": [r["mem_available_kib"] for r in rows],
             "estimated_unavailable_kib": [r["estimated_unavailable_kib"] for r in rows],
             "target_both": [r["target_both"] for r in rows]}
    with (marks / "summary.jsonl").open("a") as output:
        output.write(json.dumps(entry) + "\n")
    print("Foreground sample", json.dumps(entry), flush=True)


def launch_panel(activity, heading, name):
    result = shell("am", "start", "-W", "-n", activity)
    if "Status: ok" not in result:
        raise RuntimeError("Falha de abertura: " + activity + "\n" + result)
    wait_activity(activity)
    find(value=heading, activity=activity)
    if activity == ROOT:
        find(value="Acesso desativado", activity=activity)
    if activity == CONTROL:
        # The heading alone does not catch a tile that fills the whole screen.
        for label in ("Internet", "Bluetooth", "Abrir painel de som", "VPN"):
            node = find(value=label, activity=activity)
            x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
            if x1 >= x2 or y1 >= y2:
                raise RuntimeError("Controle fora da área visível: " + label)
    capture(name, activity)


def accessibility_flow():
    # Resolve elements again after transitions and sampling, never reuse old bounds.
    find("games", "Jogos")
    capture("ReignLauncher", REIGN)
    tap(find("games", "Jogos"))
    find("games", "Todos")
    capture("ReignGames", REIGN)
    tap(find("games", "Todos"))
    find("games", "Jogos")
    tap(find("mode"))
    find("more")
    tap(find("search"))
    shell("input", "text", "org.reignos.monitor")
    find("count", "1")
    find("name", "Reign Monitor")
    capture("ReignLauncherSearch", REIGN)
    tap(find("name", "Reign Monitor"))
    wait_activity(MONITOR)
    find(value="Monitor", activity=MONITOR)
    capture("ReignMonitor", MONITOR)
    if os.environ.get("REIGN_API") == "35":
        launch_panel(ROOT, "Reign Root", "ReignRoot")
        launch_panel(CONTROL, "Central de controle", "ReignControl")


def main():
    verify_device()
    try:
        accessibility_flow()
    except Exception:
        subprocess.run(["bash", ".github/scripts/screenshot.sh", "AfterFailure"], check=False)
        print([line for line in shell("dumpsys", "window", "displays").splitlines()
               if "mCurrentFocus" in line])
        raise
    print("ReignLauncher: jogos, lista, busca, abertura e capturas verificadas")


if __name__ == "__main__":
    if len(sys.argv) == 1:
        main()
    elif sys.argv[1] == "baseline":
        verify_device()
        initial = component(sys.argv[2])
        if not initial.startswith("com.android.launcher3/"):
            raise ValueError("HOME inicial inválida")
        shell("input", "keyevent", "KEYCODE_HOME")
        wait_visible_home(initial)
        capture("OriginalHome", initial)
    else:
        check_home(*sys.argv[1:])
        if sys.argv[1] == "restore":
            capture("RestoredHome", sys.argv[2])
