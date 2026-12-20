"""Offline ABI consistency checks for a single ReignOS kernel build."""
import argparse
from graphlib import TopologicalSorter
import json
from pathlib import Path
import re
import sys

if __package__:
    from .kernel_report import report
else:
    from kernel_report import report


def verify_banner(image, release):
    if release != "5.4.302-moto-gd38029118fc8":
        raise ValueError("Unexpected fogos kernel revision")
    if b"Linux version " + release.encode() + b" " not in image:
        raise ValueError("Image and module release differ")


def canonical(name):
    return name.replace("-", "_")


def verify_dep(text, inventory, graph, prefix="/vendor/lib/modules/"):
    def validate(ok, message):
        if not ok:
            raise ValueError(message)

    paths = {prefix + n: canonical(n[:-3]) for n in inventory}
    seen = set()
    for line in text.splitlines():
        key, sep, values = line.partition(":")
        validate(sep and key in paths and key not in seen, "Invalid modules.dep record")
        seen.add(key)
        deps = values.split()
        validate(len(deps) == len(set(deps)) and set(deps) <= paths.keys(), "Invalid dep path")
        # depmod records transitive dependencies, modinfo lists direct ones.
        closure = set()
        stack = list(graph.get(paths[key], []))
        while stack:
            item = stack.pop()
            if item not in closure:
                closure.add(item)
                stack.extend(graph.get(item, []))
        validate(closure == {paths[d] for d in deps}, f"Dependency mismatch for {key}")
    validate(seen == paths.keys(), "Missing modules.dep entries")


def check(evidence, exports, inventory, recovery):
    release = evidence["release"]
    modules = evidence["modules"]
    graph = {}
    mapping = {}
    problems = []
    if not release.startswith("5.4.302-moto") or not modules:
        raise ValueError("Unexpected kernel release or empty evidence")
    if {m["file"] for m in modules} != inventory or len(modules) != len(inventory):
        raise ValueError("Inventory mismatch")
    magic = modules[0]["vermagic"]
    if (not magic.startswith(release + " ") or
            not {"modversions", "aarch64", "SMP"} <= set(magic.split())):
        raise ValueError(f"Unexpected vermagic {magic}")
    for m in modules:
        name = canonical(m["name"])
        if not name or name in graph or canonical(m["file"][:-3]) != name:
            raise ValueError(f"Invalid module identity {name}")
        mapping[m["file"]] = name
        header = bytes.fromhex(m["header"])
        if header[:7] != b"\x7fELF\x02\x01\x01" or header[16:] != b"\x01\x00\xb7\x00":
            problems.append(f"{name}: expected ARM64 ELF64 ET_REL")
        if m["vermagic"] != magic or not re.fullmatch("[a-f0-9]{64}", m["sha256"]):
            problems.append(f"{name}: vermagic or digest")
        graph[name] = {canonical(d) for d in m["depends"].split(",") if d}

    providers = {}
    for line in exports.splitlines():
        crc, symbol, owner, *_ = line.split()
        if symbol in providers:
            raise ValueError(f"Duplicate export {symbol}")
        providers[symbol] = (int(crc, 16), canonical(Path(owner).name))
    checks = 0
    weak = set()
    for m in modules:
        name = mapping[m["file"]]
        versions = {}
        for item in m["versions"]:
            crc, symbol = item.split()
            if symbol in versions:
                raise ValueError(f"{name}: duplicate version {symbol}")
            versions[symbol] = int(crc, 16)
        required = {"module_layout"}
        for item in m["imports"]:
            kind, symbol = item.split()
            if kind == "U":
                required.add(symbol)
            elif kind in ("w", "v"):
                weak.add(symbol)
            else:
                raise ValueError(f"Unknown symbol class {kind}")
        for symbol in sorted(required - versions.keys()):
            problems.append(f"{name}: missing version {symbol}")
        for symbol, crc in versions.items():
            checks += 1
            if symbol not in providers:
                problems.append(f"{name}: unresolved {symbol}")
                continue
            expected, owner = providers[symbol]
            if crc != expected:
                problems.append(f"{name}: CRC {symbol}")
            if owner not in ("vmlinux", name) and owner not in graph[name]:
                problems.append(f"{name}: undeclared dependency {owner} via {symbol}")
        for missing in sorted(graph[name] - graph.keys()):
            problems.append(f"{name}: unknown dependency {missing}")
    edges = {k: sorted(graph[k]) for k in sorted(graph)}
    order = list(TopologicalSorter(edges).static_order())
    rescue = {mapping[n] for n in recovery}
    for name in sorted(rescue):
        for dependency in sorted(graph[name] - rescue):
            problems.append(f"recovery: {name} needs {dependency}")
    return dict(release=release, vermagic=magic, checked_versions=checks,
                declared_edges=sum(map(len, graph.values())), weak_imports=sorted(weak),
                dependencies={k: v for k, v in edges.items() if v},
                dependency_order=order, issues=problems)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("artifact", type=Path)
    parser.add_argument("device_tree", type=Path)
    args = parser.parse_args()
    try:
        a, d = args.artifact, args.device_tree
        summary = report(a, d)
        evidence = json.loads((a / "module-evidence.json").read_text())
        verify_banner((a / "arch/arm64/boot/Image").read_bytes(), evidence["release"])
        result = check(evidence,
                       (a / "Module.symvers").read_text(),
                       set((d / "modules.load").read_text().splitlines()),
                       set((d / "modules.load.recovery").read_text().splitlines()))
        print(json.dumps({**summary, **result}, indent=2))
        sys.exit(int(bool(result["issues"])))
    except (ValueError, OSError, KeyError, TypeError) as error:
        parser.error(str(error))
