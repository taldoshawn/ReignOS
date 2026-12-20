"""Compare pinned extraction lists to the authenticated vendor filesystem and OTA report."""
import argparse
import hashlib
import json
from pathlib import Path
import re

if __package__:
    from .recovery_abi import boot_ramdisk, entries
    from .ota import ROOT, LOCK, NAME, require, sha
else:
    from recovery_abi import boot_ramdisk, entries
    from ota import ROOT, LOCK, NAME, require, sha

LISTS = {
    "fogos/proprietary-files.txt": "31d22611e720f439d33837ac685e44e3b36715ef85c5d51be893308d0fbb95cc",
    "sm6375-common/proprietary-files.txt": "e2dc1c8277cda94b3b642480c98aeb57d27c2269082c4ec25cd6291d22960996",
    "fogos/proprietary-firmware.txt": "b759dfbf8e8109575e1c113ada16a185b5e76591507d6d0ad43a3e802e6e9908",
}


def inspect(root, vendor):
    from dissect.extfs import ExtFS
    spec = LOCK["payload_images"]["vendor.img"]
    require(vendor.stat().st_size == spec["size"] and sha(vendor) == spec["sha256"],
            "Unexpected vendor image")
    ota = json.loads((ROOT / "docs/ota-20261219.json").read_text())
    require(ota["lineage_signature_verified"] and ota["sha256"] == LOCK["files"][NAME]["sha256"],
            "Reference report mismatch")
    sources, firmware, recovery = set(), {}, []
    counts = {}
    for path, digest in LISTS.items():
        data = (root / path).read_bytes()
        require(hashlib.sha256(data).hexdigest() == digest, f"Changed extraction list {path}")
        names = set()
        for line in data.decode().splitlines():
            if not line or line.startswith("#"):
                continue
            if path.endswith("firmware.txt"):
                match = re.fullmatch(r"[^:]+:([a-z0-9_]+)\.img;AB", line)
                require(match and match[1] not in firmware, "Unexpected firmware record")
                firmware[match[1]] = ota["partitions"][match[1]]
            elif line.startswith("vendor/"):
                src, _, dst = line.partition(";")[0].partition(":")
                names.add(src)
                if dst.startswith("recovery/"):
                    recovery.append(dst)
        if names:
            counts[path] = len(names)
            sources.update(names)
    boot = vendor.with_name("boot.img")
    expected = LOCK["files"]["boot.img"]
    require(boot.stat().st_size == expected["size"] and sha(boot) == expected["sha256"],
            "Unexpected boot image")
    wanted = {n.removeprefix("recovery/root/") for n in recovery}
    copies = {}
    list(entries(boot_ramdisk(boot.read_bytes()), copies, wanted))
    require(copies.keys() == wanted and len(wanted) == 2, "Missing recovery firmware")
    with vendor.open("rb") as stream:
        fs = ExtFS(stream)
        for name in sorted(sources):
            node = fs.get(name.removeprefix("vendor/"))
            require(node.size > 0, f"Empty vendor entry {name}")
        for name, content in copies.items():
            require(content and content == fs.get(name.removeprefix("vendor/")).open().read(),
                    f"Recovery firmware mismatch for {name}")
    return dict(boot_sha256=expected["sha256"], vendor_sha256=spec["sha256"], lists=counts, distinct_vendor_paths=len(sources),
                matching_recovery_bytes={k: len(v) for k, v in copies.items()}, firmware_partition_sizes=firmware)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("motorola", type=Path)
    parser.add_argument("vendor", type=Path)
    args = parser.parse_args()
    print(json.dumps(inspect(args.motorola, args.vendor), indent=2))
