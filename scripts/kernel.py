#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Verify reviewed fogos kernel inputs or the resolved Kconfig output."""
import argparse
import hashlib
import json
import re
import subprocess
import sys
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
KERNEL = "kernel/motorola/sm6375"
PREFIX = "arch/arm64/configs/"
TARGETS = ("vendor/holi-qgki_defconfig", "vendor/ext_config/lineage_moto-holi.config",
           "vendor/ext_config/moto-holi-fogos.config")
BUILTIN = """
FOGOS_DTB SECURITY_SELINUX CGROUPS MEMCG CGROUP_FREEZER PSI THERMAL THERMAL_TSENS
CPU_FREQ CPU_IDLE CPU_FREQ_GOV_SCHEDUTIL SCHED_WALT ZSMALLOC ZRAM_WRITEBACK
ANDROID_BINDER_IPC MODULES FS_ENCRYPTION F2FS_FS F2FS_FS_SECURITY EXT4_FS DM_VERITY
DM_DEFAULT_KEY HARDENED_USERCOPY RANDOMIZE_BASE SECCOMP LTO_CLANG CFI_CLANG
SHADOW_CALL_STACK
""".split()
MODULES = "ZRAM SND_SOC_FS1815 MMI_SMBCHARGER_IIO QPNP_ADAPTIVE_CHARGE".split()


def parse_config(text):
    config = {}
    for line in text.splitlines():
        match = re.fullmatch(r"CONFIG_(\w+)=(.+)", line)
        off = re.fullmatch(r"# CONFIG_(\w+) is not set", line)
        if not (match or off):
            if line and not line.startswith("#"):
                raise ValueError(f"Linha inválida em Kconfig: {line[:80]}")
            continue
        key = (match or off)[1]
        if key in config:
            raise ValueError(f"CONFIG_{key} duplicado")
        config[key] = match[2] if match else "n"
    return config


def require(config, expected):
    errors = [f"CONFIG_{k}: esperado {v}, recebido {config.get(k, 'ausente')}"
              for k, v in expected.items() if config.get(k) != v]
    if config.get("KSU", "n") != "n":
        errors.append("CONFIG_KSU ativo no perfil sem root")
    if errors:
        raise ValueError("\n".join(errors))


def check_config(text, baseline=None):
    if "# Linux/arm64 5.4.302 Kernel Configuration" not in text.splitlines():
        raise ValueError("Esperado .config gerado para Linux/arm64 5.4.302")
    config = parse_config(text)
    fragment = parse_config((ROOT / "kernel/reign-fogos.config").read_text())
    fragment.pop("KSU")  # Upstream without KSU drops this symbol in olddefconfig.
    require(config, {**dict.fromkeys(BUILTIN, "y"), **dict.fromkeys(MODULES, "m"),
                     **fragment, "ARM64": "y", "ARM64_4K_PAGES": "y", "SWAP": "y"})
    if baseline is not None:
        before = parse_config(baseline)
        changed = sorted(k for k in before.keys() | config.keys() if before.get(k) != config.get(k))
        if changed != ["SECURITY_DMESG_RESTRICT"] or before.get(changed[0]) != "n":
            raise ValueError(f"Diferenças inesperadas da configuração LineageOS: {changed}")
    return {"result": "config-checked", "symbols": len(config),
            "config_sha256": hashlib.sha256(text.encode()).hexdigest()}


def projects():
    items = ET.parse(ROOT / "manifests/fogos.xml").findall("project")
    return {p.attrib["path"]: (p.attrib["name"], p.attrib["revision"]) for p in items}


def verified(data, expected, path):
    if hashlib.sha256(data).hexdigest() != expected:
        raise ValueError(f"SHA-256 divergente: {path}")
    return data.decode("utf-8")


def check_sources(kernel_src=None):
    pins = projects()
    files = json.loads((ROOT / "kernel/inputs.sha256.json").read_text())
    if kernel_src is not None:
        files = {KERNEL: files[KERNEL]}
        if (kernel_src / ".git").exists():
            head = subprocess.check_output(["git", "-C", kernel_src, "rev-parse", "HEAD"], text=True)
            if head.strip() != pins[KERNEL][1]:
                raise ValueError("HEAD do kernel não corresponde ao manifesto")
    inputs = {}
    for project, hashes in files.items():
        repo, sha = pins[project]
        if not re.fullmatch(r"LineageOS/android_[\w-]+", repo) or not re.fullmatch("[a-f0-9]{40}", sha):
            raise ValueError(f"Revisão inválida: {project}")
        for name, digest in hashes.items():
            if kernel_src is None:
                url = f"https://raw.githubusercontent.com/{repo}/{sha}/{name}"
                with urllib.request.urlopen(url, timeout=30) as response:
                    data = response.read(1024 * 1024)
            else:
                data = (kernel_src / name).read_bytes()
            inputs[project + "/" + name] = verified(data, digest, name)
    cfg = {}
    for target in TARGETS:
        cfg.update(parse_config(inputs[KERNEL + "/" + PREFIX + target]))
    require(cfg, {**dict.fromkeys(BUILTIN, "y"), **dict.fromkeys(MODULES, "m")})
    return {"result": "inputs-checked", "kernel": pins[KERNEL][1], "files": len(inputs)}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--fetch", action="store_true", help="conferir arquivos fixados no upstream")
    mode.add_argument("--kernel-src", type=Path, help="conferir entradas locais do kernel")
    mode.add_argument("--config", type=Path, help="validar .config resolvido pelo Kconfig")
    parser.add_argument("--baseline", type=Path, help="comparar .config original e ReignOS")
    args = parser.parse_args()
    if args.baseline and not args.config:
        parser.error("--baseline exige --config")
    if args.config:
        report = check_config(args.config.read_text(), args.baseline.read_text() if args.baseline else None)
    else:
        report = check_sources(args.kernel_src)
    print(json.dumps(report, sort_keys=True))


if __name__ == "__main__":
    try:
        main()
    except (ValueError, KeyError, OSError, ET.ParseError, subprocess.CalledProcessError) as error:
        sys.exit(f"kernel: {error}")
