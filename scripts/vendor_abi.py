"""Compare the authenticated fogos vendor filesystem with a laboratory kernel."""
import argparse
import hashlib
import json
from pathlib import Path
import sys

if __package__:
    from .module_abi import canonical, check, report, verify_banner
    from .ota import LOCK, require, sha
else:
    from module_abi import canonical, check, report, verify_banner
    from ota import LOCK, require, sha


def verify_dep(text, inventory, graph):
    paths = {"/vendor/lib/modules/" + n: canonical(n[:-3]) for n in inventory}
    seen = set()
    for line in text.splitlines():
        key, sep, values = line.partition(":")
        require(sep and key in paths and key not in seen, "Invalid modules.dep record")
        seen.add(key)
        deps = values.split()
        require(len(deps) == len(set(deps)) and set(deps) <= paths.keys(), "Invalid dep path")
        # depmod records transitive dependencies, modinfo lists direct ones.
        closure = set()
        stack = list(graph.get(paths[key], []))
        while stack:
            item = stack.pop()
            if item not in closure:
                closure.add(item)
                stack.extend(graph.get(item, []))
        require(closure == {paths[d] for d in deps}, f"Dependency mismatch for {key}")
    require(seen == paths.keys(), "Missing modules.dep entries")


def main():
    from dissect.extfs import ExtFS
    from recovery_abi import module
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("artifact", type=Path)
    parser.add_argument("device", type=Path)
    parser.add_argument("vendor", type=Path)
    args = parser.parse_args()
    spec = LOCK["payload_images"]["vendor.img"]
    require(args.vendor.stat().st_size == spec["size"] and sha(args.vendor) == spec["sha256"],
            "Unexpected vendor.img")
    a, d = args.artifact, args.device
    summary = report(a, d)
    release = "5.4.302-moto-gd38029118fc8"
    verify_banner((a / "arch/arm64/boot/Image").read_bytes(), release)
    load = (d / "modules.load").read_text().splitlines()
    recovery = set((d / "modules.load.recovery").read_text().splitlines())
    lock = Path(__file__).resolve().parents[1] / "kernel/inputs.sha256.json"
    pins = json.loads(lock.read_text())
    block = (d / "modules.blocklist").read_bytes()
    require(hashlib.sha256(block).hexdigest() ==
            pins["device/motorola/fogos"]["modules.blocklist"],
            "Unpinned blocklist")
    with args.vendor.open("rb") as stream:
        fs = ExtFS(stream)

        def read(name):
            return fs.get("/lib/modules/" + name).open().read()

        names = sorted(n for n in fs.get("/lib/modules").listdir() if n.endswith(".ko"))
        require(set(names) == set(load), "Vendor module inventory mismatch")
        require(read("modules.load").decode().splitlines() == [n[:-3] for n in load],
                "Unexpected load order")
        require(read("modules.blocklist").split() == block.split(), "Different blocklist")
        blocked = {canonical(line.split()[1]) for line in block.decode().splitlines()
                   if line.startswith("blocklist ")}
        init = {
            "/etc/init/hw/init.mmi.overlay.rc": ("fogos", "init/init.mmi.overlay.rc"),
            "/bin/init.oem.fingerprint2.sh": ("fogos", "init/init.oem.fingerprint2.sh"),
            "/bin/init.oem.hw.sh": ("sm6375-common", "rootdir/bin/init.oem.hw.sh"),
        }
        references = {}
        for target, (tree, path) in init.items():
            content = fs.get(target).open().read()
            require(hashlib.sha256(content).hexdigest() == pins["device/motorola/" + tree][path],
                    f"Changed init script {target}")
            references[target] = sorted(n for n in names if canonical(n[:-3]) in blocked
                                        and b"/" + n.encode() in content)
        overlap = sorted(n for n in names if canonical(n[:-3]) in blocked)
        require(set(overlap) == set().union(*references.values()), "Unexplained blocklist entry")
        modules = [module(name, read(name)) for name in names]
        result = check(dict(release=release, modules=modules), (a / "Module.symvers").read_text(),
                       set(load), recovery)
        verify_dep(read("modules.dep").decode(), names, result["dependencies"])
        soft = [s for s in read("modules.softdep").decode().splitlines() if s.startswith("softdep ")]
    print(json.dumps(dict(kernel=summary, vendor_sha256=spec["sha256"], modules=len(names),
                          listed_and_blocked=overlap, init_references=references,
                          soft_dependencies=soft, **result), indent=2))
    return int(bool(result["issues"]))


if __name__ == "__main__":
    sys.exit(main())
