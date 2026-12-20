#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Verify a fogos build with AOSP avbtool and independent public-key fingerprints."""
import argparse
import json
from pathlib import Path
import re
import struct
import subprocess
import sys

if __package__:
    from .audit import vbmeta, LIMIT
    from .ota import BOOT, CHAIN, LOCK, require, sha
else:
    from audit import vbmeta, LIMIT
    from ota import BOOT, CHAIN, LOCK, require, sha

REFERENCE_KEY = "7728e30f50bfa5cea165f473175a08803f6a8346642b5aa10913e9d9e6defef6"
REFERENCE_SYSTEM = "22de3994532196f61c039e90260d78a93a4c57362c7e789be928036e80b77c8c"
ROOT = {"Hash": {"boot", "dtbo", "vendor_boot"}, "Hashtree": {"vendor"},
        "Chain Partition": {"vbmeta_system"}}
SYSTEM = {"Hashtree": {"product", "system", "system_ext"}}


def layout(directory):
    def read(name):
        with (directory / (name + ".img")).open("rb") as f:
            return f.read(4096)

    def align(n):
        return (n + 4095) & ~4095

    def fdt(stream, offset, size):
        stream.seek(offset)
        magic, total = struct.unpack(">II", stream.read(8))
        require(magic == 0xd00dfeed and 40 <= total <= size, "FDT inválido")

    boot, vendor, dtbo = (read(n) for n in ("boot", "vendor_boot", "dtbo"))
    magic, kernel, initrd, _, header = struct.unpack_from("<8s4I", boot)
    require(magic == b"ANDROID!" and header == 1580 and struct.unpack_from("<I", boot, 40)[0] == 3
            and kernel and initrd and 4096 + align(kernel) + align(initrd) <= 100663296, "boot v3 inválido")
    magic, version, page, _, _, ramdisk = struct.unpack_from("<8s5I", vendor)
    header, dtb = struct.unpack_from("<II", vendor, 2096)
    pos = 4096 + align(ramdisk)
    require((magic, version, page, header) == (b"VNDRBOOT", 3, 4096, 2112)
            and ramdisk and dtb and pos + dtb <= 100663296, "vendor_boot v3 inválido")
    with (directory / "vendor_boot.img").open("rb") as f:
        fdt(f, pos, dtb)
    magic, total, header, stride, count, base, page, version = struct.unpack_from(">8I", dtbo)
    require((magic, header, stride, base, page, version) == (0xd7b7ab1e, 32, 32, 32, 4096, 0)
            and 0 < count <= 1024 and base + count * stride <= total <= 25165824, "DTBO inválido")
    with (directory / "dtbo.img").open("rb") as f:
        for i in range(count):
            f.seek(base + i * stride)
            size, offset = struct.unpack(">II", f.read(8))
            require(offset >= base + count * stride and offset + size <= total, "DTBO truncado")
            fdt(f, offset, size)
    return dict(boot_version=3, kernel_bytes=kernel, ramdisk_bytes=initrd,
                vendor_ramdisk_bytes=ramdisk, dtb_bytes=dtb, dtbo_entries=count)


def descriptors(text, expected):
    names = {}
    chunks = re.split(r"(?m)^    (Hash|Hashtree|Chain Partition) descriptor:\s*$", text)
    for kind, block in zip(chunks[1::2], chunks[2::2]):
        parts = re.findall(r"(?m)^      Partition Name:\s+(\S+)$", block)
        require(len(parts) == 1, "Descritor AVB sem nome único")
        name = parts[0]
        group = names.setdefault(kind, set())
        require(name not in group, "Descritor AVB duplicado")
        group.add(name)
        require(re.findall(r"(?m)^      Flags:\s+(\d+)$", block) == ["0"], "Flags de descritor AVB")
        if kind == "Chain Partition":
            require(re.findall(r"(?m)^      Rollback Index Location:\s+(\d+)$", block) == ["2"],
                    "Local de rollback inesperado")
        else:
            require(re.findall(r"(?m)^      Hash Algorithm:\s+(\w+)$", block) == ["sha256"],
                    "Esperado SHA-256")
    require(names == expected, "Mapa AVB divergente")


def verify(directory, tool, root_key, system_key, reference=False):
    require(all(re.fullmatch("[0-9a-f]{64}", key) for key in (root_key, system_key)),
            "Exige SHA-256 das chaves públicas no formato AVB")
    if not reference:
        require(not {root_key, system_key} & {REFERENCE_KEY, REFERENCE_SYSTEM},
                "Use chaves próprias para o produto")
    for name in CHAIN:
        path = directory / (name + ".img")
        require(path.is_file() and not path.is_symlink() and path.stat().st_size, f"Imagem ausente: {name}")
        if name in ("boot", "vendor_boot", "dtbo"):
            require(path.stat().st_size == LOCK["files"][path.name]["size"], f"Tamanho inválido: {name}")
        if reference:
            spec = LOCK["files" if name in BOOT else "payload_images"][path.name]
            require(path.stat().st_size == spec["size"] and sha(path) == spec["sha256"],
                    "Imagem diferente da referência: " + name)
    result = {"profile": "lineage-reference" if reference else "reign-development",
              "layout": layout(directory), "policy_issues": []}
    for name, key, expected in (("vbmeta", root_key, ROOT), ("vbmeta_system", system_key, SYSTEM)):
        image = directory / (name + ".img")
        with image.open("rb") as f:
            meta, issues = vbmeta(f.read(LIMIT + 1), expected_key=key)
        if meta["algorithm"] != "SHA256_RSA4096":
            issues.append("algoritmo fora do perfil SHA256_RSA4096")
        result["policy_issues"].extend(name + ": " + issue for issue in issues)
        info = subprocess.check_output([sys.executable, tool, "info_image", "--image", image], text=True)
        descriptors(info, expected)
        result[name] = meta
    subprocess.run([sys.executable, tool, "verify_image", "--image", directory / "vbmeta.img",
                    "--follow_chain_partitions"], check=True, stdout=sys.stderr)
    for name in ("vbmeta", "vbmeta_system"):
        result[name]["signature_verified"] = True
    result["verified_images"] = list(CHAIN)
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    parser.add_argument("--avbtool", required=True, type=Path, help="external/avb/avbtool.py")
    parser.add_argument("--reference", action="store_true")
    parser.add_argument("--root-key-sha256")
    parser.add_argument("--system-key-sha256")
    args = parser.parse_args()
    if args.reference:
        if args.root_key_sha256 or args.system_key_sha256:
            parser.error("Não misture referência e chaves do produto")
        keys = REFERENCE_KEY, REFERENCE_SYSTEM
    elif args.root_key_sha256 and args.system_key_sha256:
        keys = args.root_key_sha256, args.system_key_sha256
    else:
        parser.error("Informe as duas impressões digitais externas")
    result = verify(args.directory, args.avbtool, *keys, reference=args.reference)
    print(json.dumps(result, indent=2, ensure_ascii=False))
    return int(bool(result["policy_issues"]))


if __name__ == "__main__":
    try:
        sys.exit(main())
    except (OSError, ValueError, struct.error, subprocess.SubprocessError) as exc:
        print("Verificação interrompida —", exc, file=sys.stderr)
        sys.exit(2)
