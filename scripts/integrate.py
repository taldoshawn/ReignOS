#!/usr/bin/env python3
"""Apply or remove reviewed patches in a dedicated Android checkout."""
import argparse
from pathlib import Path
import subprocess
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
PATCHES = {
    "vendor/lineage": ("updates", "virtual"),
    "packages/apps/Settings": ("settings-root",),
    "device/motorola/fogos": ("fogos-product", "fogos-board"),
}


def plan(tree, virtual_only, undo):
    pins = {n.get("path"): n.get("revision") for f in ("platform.xml", "fogos.xml")
            for n in ET.parse(ROOT / "manifests" / f).getroot()}
    steps = []
    for path, names in PATCHES.items():
        if virtual_only and path == "device/motorola/fogos":
            continue
        repo = tree / path
        git = ["git", "-C", str(repo)]
        head = subprocess.check_output(git + ["rev-parse", "HEAD"], text=True).strip()
        if head != pins[path]:
            raise ValueError(f"{path}: HEAD não corresponde ao manifesto")
        patches = [str(ROOT / "patches" / (name + ".patch")) for name in names]
        command = git + ["apply", "--whitespace=error"] + (["--reverse"] if undo else [])
        subprocess.run(command + ["--check"] + patches, check=True)
        steps.append(command + patches)
    return steps


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("tree", type=Path)
    p.add_argument("--virtual-only", action="store_true")
    p.add_argument("--undo", action="store_true")
    p.add_argument("--apply", action="store_true", help="sem esta opção apenas verifica")
    args = p.parse_args()
    steps = plan(args.tree.resolve(), args.virtual_only, args.undo)
    if args.apply:
        for command in steps:
            subprocess.run(command, check=True)
    print(f"{len(steps)} repositórios verificados. Escrita: {args.apply}. Reversão: {args.undo}.")


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, subprocess.CalledProcessError) as error:
        sys.exit(f"Integração interrompida: {error}")
