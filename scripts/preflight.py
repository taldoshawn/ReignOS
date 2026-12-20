#!/usr/bin/env python3
"""Inventário local de recursos. Não envia dados nem altera a máquina."""
import argparse
import json
import os
from pathlib import Path
import platform
import shutil
import sys


def limits(path):
    try:
        return Path(path).read_text().strip().split()
    except OSError:
        return []


def probe():
    free = shutil.disk_usage(".").free
    ram = os.sysconf("SC_PHYS_PAGES") * os.sysconf("SC_PAGE_SIZE")
    cpu = len(os.sched_getaffinity(0))
    # Limites cgroup v2 visíveis na raiz do contêiner.
    mem_limit = limits("/sys/fs/cgroup/memory.max")
    if mem_limit and mem_limit[0].isdigit():
        ram = min(ram, int(mem_limit[0]))
    quota = limits("/sys/fs/cgroup/cpu.max")
    if len(quota) == 2 and quota[0].isdigit() and int(quota[1]) > 0:
        cpu = min(cpu, int(quota[0]) / int(quota[1]))
    x64 = platform.machine() == "x86_64"
    return {
        "arch": platform.machine(),
        "cpus": cpu,
        "disk_free_GiB": round(free / 2**30, 2),
        "ram_limit_GiB": round(ram / 2**30, 2),
        "kvm_rw": os.access("/dev/kvm", os.R_OK | os.W_OK),
        "tools": {cmd: bool(shutil.which(cmd)) for cmd in
                  ("git", "repo", "python3", "javac", "cargo", "rustc", "adb", "emulator")},
        "aosp_capacity": x64 and free >= 400 * 10**9 and ram >= 64 * 10**9,
    }


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--require-aosp", action="store_true",
                        help="falhar se faltar x86_64, 400 GB de disco ou 64 GB de RAM")
    args = parser.parse_args()
    if not sys.platform.startswith("linux"):
        sys.exit("Este diagnóstico requer Linux")
    state = probe()
    print(json.dumps(state, indent=2))
    if args.require_aosp and not state["aosp_capacity"]:
        sys.exit("Sem capacidade para build integral segundo a referência AOSP.")
