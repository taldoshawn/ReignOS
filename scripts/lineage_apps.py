#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Import only the reviewed LineageOS Calculator and Clock into a dedicated lab tree."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import zipfile

if __package__:
    from .ota import ROOT, LOCK, require, sha
else:
    from ota import ROOT, LOCK, require, sha

APPS = {
    "ExactCalculator": ("com.android.calculator2", "ReignLineageCalculator",
                        "7372ea9338aab515d8bad8777ee7b35fc1f9f356aee8392d79ede664bce2046c"),
    "DeskClock": ("com.android.deskclock", "ReignLineageClock",
                  "b01b222a00a3717ce0503b8255b89c12a7ce1bde9fbcbed4219f1edaa8b58f40"),
}
CERT = "518325ef7f96c0d1194c2e856b040d636166ffb846717d72fa87f4fae5be7bbb"
MAKE = "PRODUCT_PACKAGES += " + " ".join(v[1] for v in APPS.values()) + "\n"
BP = ROOT / "build/import/apps.bp.in"


def check_apk(apk, name, tools):
    package, module, expected = APPS[name]
    require(not apk.is_symlink() and apk.is_file() and sha(apk) == expected,
            "APK ausente ou modificado: " + name)
    certs = subprocess.check_output([tools / "apksigner", "verify", "--print-certs", apk], text=True)
    require("Signer #1 certificate SHA-256 digest: " + CERT in certs.splitlines(),
            "Assinante inesperado")
    badging = subprocess.check_output([tools / "aapt", "dump", "badging", apk], text=True)
    require(badging.startswith("package: name='" + package + "' "), "Pacote divergente")
    subprocess.run([tools / "zipalign", "-c", "-p", "4", apk], check=True)
    with zipfile.ZipFile(apk) as archive:
        require("classes.dex" in archive.namelist() and
                not any(n.startswith("lib/") for n in archive.namelist()), "APK incompatível")
    return dict(package=package, module=module, sha256=expected, signer_sha256=CERT)


def check(directory, tools, product=False):
    if not product:
        require((directory / "Android.bp").read_bytes() == BP.read_bytes() and
                (directory / "lineage-apps.mk").read_text() == MAKE, "Regras de importação divergentes")
    result = {}
    for name, (_, module, _) in APPS.items():
        apk = directory / "product/app" / module / (module + ".apk") if product else directory / (name + ".apk")
        result[name] = check_apk(apk, name, tools)
        if product:
            require(not (directory / "product/app" / name / (name + ".apk")).exists(),
                    "APK original duplicado: " + name)
    return result


def stage(image, dest, tools):
    from dissect.extfs import ExtFS
    spec = LOCK["payload_images"]["product.img"]
    require(image.stat().st_size == spec["size"] and sha(image) == spec["sha256"],
            "Use product.img verificada da OTA de referência")
    require(not dest.exists() and not dest.is_symlink(), "Pasta de destino ocupada")
    dest.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=dest.parent) as scratch, image.open("rb") as stream:
        output = Path(scratch) / "apps"
        output.mkdir()
        fs = ExtFS(stream)
        for name in APPS:
            raw = fs.get(f"app/{name}/{name}.apk").open().read()
            require(hashlib.sha256(raw).hexdigest() == APPS[name][2], "Conteúdo divergente")
            (output / (name + ".apk")).write_bytes(raw)
        (output / "Android.bp").write_bytes(BP.read_bytes())
        (output / "lineage-apps.mk").write_text(MAKE)
        result = check(output, tools)
        output.rename(dest)
        return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--from-image", type=Path)
    mode.add_argument("--product", action="store_true")
    args = parser.parse_args()
    tools = Path(os.environ["ANDROID_HOME"]) / "build-tools/35.0.0"
    if args.from_image:
        report = stage(args.from_image, args.directory, tools)
    else:
        report = check(args.directory, tools, args.product)
    print(json.dumps(report, indent=2))


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, KeyError, subprocess.SubprocessError) as error:
        sys.exit(f"Importação interrompida — {error}")
