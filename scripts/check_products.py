"""Exercise both integration modes on disposable, pinned LineageOS trees."""
import re
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

from integrate import ROOT, PATCHES
from sources import check

PRODUCTS = {
    "vendor/lineage/build/target/product/lineage_cf_phone_x86_64.mk",
    "device/motorola/fogos/lineage_fogos.mk",
}
MODULES = {
    "ReignLauncher": "packages/apps/ReignLauncher",
    "ReignMonitor": "packages/apps/ReignMonitor",
    "reignctl": "reign/core",
}


def run(*args):
    subprocess.run(args, check=True)


def verify_root_entry(tree):
    android = "{http://schemas.android.com/apk/res/android}"
    settings = "{http://schemas.android.com/apk/res-auto}"
    app = tree / "packages/apps/Settings"
    screen = ET.parse(app / "res/xml/development_settings.xml")
    category = screen.find(f"./PreferenceCategory[@{android}key='debug_debugging_category']")
    rows = [] if category is None else category.findall(
        f"./Preference[@{android}key='reign_root_manager']")
    if (len(rows) != 1 or rows[0].get(settings + "searchable") != "false"
            or rows[0].find("intent") is not None or android + "fragment" in rows[0].attrib):
        raise ValueError("Unexpected Reign Root preference or unguarded launch")
    src = app / "src/com/android/settings/development"
    dashboard = (src / "DevelopmentSettingsDashboardFragment.java").read_text()
    controller = (src / "ReignRootPreferenceController.java").read_text()
    if (dashboard.count("new ReignRootPreferenceController(context)") != 1
            or '"org.reignos.monitor.RootActivity"' not in controller):
        raise ValueError("Missing Reign Root controller or target")
    monitor = ET.parse(ROOT / MODULES["ReignMonitor"] / "AndroidManifest.xml")
    target = monitor.find(f"./application/activity[@{android}name='.RootActivity']")
    if (monitor.getroot().get("package") != "org.reignos.monitor" or target is None
            or target.get(android + "exported") != "true"
            or target.get(android + "permission") != "android.permission.DUMP"
            or target.find("intent-filter") is not None):
        raise ValueError("Unexpected Reign Root activity or access policy")


def verify(tree, virtual):
    verify_root_entry(tree)
    for product in PRODUCTS:
        active = not virtual or product.startswith("vendor/")
        if (tree / product).read_text().count("$(call inherit-product, vendor/reign/build/reign.mk)") != int(active):
            raise ValueError(product)
    common = (tree / "vendor/lineage/config/common.mk").read_text()
    if re.search(r"\bUpdater\b|init\.lineage-updater\.rc", common):
        raise ValueError("Unexpected LineageOS update service")
    board = (tree / "device/motorola/fogos/BoardConfig.mk").read_text()
    if ("TARGET_UNOFFICIAL_BUILD_ID := ReignOS-0.3-dev" in
            (tree / "device/motorola/fogos/lineage_fogos.mk").read_text()) != (not virtual):
        raise ValueError("Unverified ReignOS build identity")
    for marker in ("-include vendor/reign-local/avb.mk", "WITH_AVB := true", "TARGET_KERNEL_CONFIG_EXT += vendor/reign/kernel/reign-fogos.config"):
        if (marker in board) != (not virtual):
            raise ValueError(marker)


def main():
    pins = check()
    for name, directory in MODULES.items():
        if f'name: "{name}"' not in (ROOT / directory / "Android.bp").read_text():
            raise ValueError(name)
    recipe = (ROOT / "build/reign.mk").read_text()
    if set(re.findall(r"^PRODUCT_PACKAGES \+= (.*)$", recipe, re.M)[0].split()) != MODULES.keys():
        raise ValueError("Unexpected packaging")
    with tempfile.TemporaryDirectory() as tmp:
        tree = Path(tmp)
        for path in PATCHES:
            pin = pins[path]
            git = ["git", "-C", tree / path]
            run("git", "init", "-q", tree / path)
            run(*git, "fetch", "--quiet", "--depth=1",
                "https://github.com/" + pin["name"] + ".git", pin["revision"])
            run(*git, "checkout", "--quiet", "--detach", pin["revision"])
        for virtual in (True, False):
            command = [sys.executable, ROOT / "scripts/integrate.py", tree, "--apply"]
            if virtual:
                command.append("--virtual-only")
            run(*command)
            verify(tree, virtual)
            run(*command, "--undo")
            for path in PATCHES:
                if subprocess.check_output(["git", "-C", tree / path, "status", "--porcelain"]):
                    raise ValueError(f"Rollback left changes in {path}")
        print("Product patches and rollback verified for both modes")


if __name__ == "__main__":
    main()
