#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Check the five pinned extraction lists against an authorized local tree or reference."""
import argparse
from collections import Counter
from contextlib import ExitStack
import hashlib
import json
from pathlib import Path
import sys

if __package__:
    from .vendor_inventory import LISTS
    from .ota import LOCK, require, sha
else:
    from vendor_inventory import LISTS
    from ota import LOCK, require, sha

LIST_HASHES = {
    **LISTS,
    "fogos/proprietary-files-carriersettings.txt":
        "908c7521c677d230d9c8fa289457ecae122c648a354996ac64ff8cbbfe31da5f",
    "sm6375-common/proprietary-files-fm.txt":
        "30727975860ae11253ece644bebb2524ec73c7ec58b716a67fc3b86b54e7c202",
}


def records(root):
    for name, digest in LIST_HASHES.items():
        data = (root / name).read_bytes()
        require(hashlib.sha256(data).hexdigest() == digest, "Lista divergente: " + name)
        for line in data.decode().splitlines():
            if not line or line.startswith("#"):
                continue
            paths, *pins = line.split("|")
            src, _, dest = paths.partition(";")[0].partition(":")
            sub = "radio" if name.endswith("firmware.txt") else "proprietary"
            yield name, Path(name).parent / sub / (dest or src), pins[-1] if pins else None


def check_local(root, rows):
    root = root.resolve(strict=True)
    errors = []
    count = pinned = 0
    for _, path, pin in rows:
        count += 1
        target = root / path
        if (target.resolve() != target or not target.is_file() or target.stat().st_size == 0):
            errors.append(str(path))
        elif pin:
            # extract-utils pins SHA-1 of the final file, including post-fixup where specified.
            with target.open("rb") as stream:
                if hashlib.file_digest(stream, "sha1").hexdigest() != pin:
                    errors.append(str(path))
                else:
                    pinned += 1
    return {"expected": count, "matching_final_pins": pinned,
            "missing_empty_link_or_mismatch": errors}


def reference(images, rows):
    from dissect.extfs import ExtFS
    from dissect.extfs.exceptions import FileNotFoundError as Missing
    result = Counter()
    missing, mismatch = [], []
    with ExitStack() as stack:
        readers = {}
        for part in ("vendor", "system", "system_ext", "product"):
            path = images / (part + ".img")
            spec = LOCK["payload_images"][path.name]
            require(path.stat().st_size == spec["size"] and sha(path) == spec["sha256"],
                    "Imagem divergente: " + part)
            readers[part] = ExtFS(stack.enter_context(path.open("rb")))
        directories = {}
        for _, target, pin in rows:
            _, sub, part, *tail = target.parts
            if sub == "radio" or part == "recovery":
                result["outside_ext4"] += 1
                continue
            path = "/".join([part, *tail])
            # The system image contains the system-as-root directory.
            try:
                local = Path(path) if part == "system" else Path(*tail)
                key = part, local.parent
                if key not in directories:
                    directories[key] = readers[part].get(str(local.parent)).listdir()
                node = directories[key][local.name]
            except (Missing, KeyError):
                missing.append(path)
                continue
            if node.size <= 0:
                missing.append(path)
                continue
            result[part] += 1
            if pin:
                with node.open() as stream:
                    if hashlib.sha1(stream.read()).hexdigest() == pin:
                        result["matching_final_pins"] += 1
                    else:
                        mismatch.append(path)
    return {"counts": dict(result), "missing_or_empty": missing, "different_final_pin": mismatch}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("motorola", type=Path, help="device/motorola")
    options = parser.add_mutually_exclusive_group()
    options.add_argument("--vendor", type=Path, help="vendor/motorola após extract-utils")
    options.add_argument("--reference", type=Path, help="out/ota após ota.py --chain")
    args = parser.parse_args()
    rows = list(records(args.motorola))
    require(len({p for _, p, _ in rows}) == len(rows), "Destino duplicado")
    report = {"lists": dict(Counter(name for name, _, _ in rows)), "total": len(rows),
              "pinned": sum(bool(pin) for _, _, pin in rows)}
    failed = False
    if args.vendor:
        report["extracted"] = check_local(args.vendor, rows)
        failed = bool(report["extracted"]["missing_empty_link_or_mismatch"])
    if args.reference:
        ref = report["reference"] = reference(args.reference, rows)
        failed = bool(ref["missing_or_empty"] or ref["different_final_pin"])
    print(json.dumps(report, indent=2, sort_keys=True))
    return int(failed)


if __name__ == "__main__":
    try:
        sys.exit(main())
    except (OSError, ValueError, KeyError) as e:
        sys.exit(str(e))
