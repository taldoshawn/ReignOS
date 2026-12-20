#!/usr/bin/env python3
"""Inspect an extracted fogos kernel-lab artifact, never load it."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import struct


def names(data):
    items = data.splitlines()
    if not items or len(items) != len(set(items)) or not all(
            re.fullmatch(r"[A-Za-z0-9_.-]+\.ko", item) for item in items):
        raise ValueError("Lista de módulos vazia, inválida ou duplicada")
    return set(items)


def report(folder, device):
    lock = Path(__file__).resolve().parents[1] / "kernel/inputs.sha256.json"
    hashes = json.loads(lock.read_text())["device/motorola/fogos"]

    def pinned(name):
        data = (device / name).read_bytes()
        if hashlib.sha256(data).hexdigest() != hashes[name]:
            raise ValueError(f"{name} diverge da revisão fixada")
        return names(data.decode())

    modules = names((folder / "compiled-modules.txt").read_text())
    expected = pinned("modules.load")
    recovery = pinned("modules.load.recovery")
    if modules != expected or not recovery <= modules:
        raise ValueError(f"Lista divergente: {sorted((modules ^ expected) | (recovery - modules))}")
    image = folder / "arch/arm64/boot/Image"
    with image.open("rb") as f:
        header = f.read(64)
        if header[56:60] != b"ARMd":
            raise ValueError("Cabeçalho ARM64 ausente")
        size, flags = struct.unpack_from("<QQ", header, 16)
        if not size or flags & 7 != 2:
            raise ValueError("Esperada Image little-endian de páginas de 4 KiB")
        f.seek(0)
        digest = hashlib.file_digest(f, "sha256").hexdigest()
    symbols = {}
    with (folder / "Module.symvers").open() as table:
        for row in table:
            fields = row.split()
            if (len(fields) < 4 or not re.fullmatch("0x[0-9a-fA-F]{8}", fields[0])
                    or fields[1] in symbols):
                raise ValueError("Registro inválido ou duplicado em Module.symvers")
            symbols[fields[1]] = fields[0]
    return dict(sha256=digest, image_bytes=image.stat().st_size, modules=len(modules),
                recovery=len(recovery), exports=len(symbols), module_layout=symbols["module_layout"])


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("artifact", type=Path)
    parser.add_argument("device_tree", type=Path)
    args = parser.parse_args()
    try:
        print(json.dumps(report(args.artifact, args.device_tree), indent=2))
    except (OSError, KeyError, ValueError) as error:
        parser.error(str(error))
