"""Exercise both integration modes on disposable, pinned LineageOS trees."""
import re
import subprocess
import sys
import tempfile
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


def verify(tree, virtual):
    for product in PRODUCTS:
        active = not virtual or product.startswith("vendor/")
        if (tree / product).read_text().count("$(call inherit-product, vendor/reign/build/reign.mk)") != int(active):
            raise ValueError(product)
    common = (tree / "vendor/lineage/config/common.mk").read_text()
    if re.search(r"\bUpdater\b|init\.lineage-updater\.rc", common):
        raise ValueError("Unexpected LineageOS update service")
    board = (tree / "device/motorola/fogos/BoardConfig.mk").read_text()
    if ("TARGET_UNOFFICIAL_BUILD_ID := ReignOS-0.2-dev" in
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
                run("git", "-C", tree / path, "diff", "--exit-code", "HEAD")
        print("Product patches and rollback verified for both modes")


if __name__ == "__main__":
    main()
