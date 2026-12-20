"""Extract module evidence in the builder, without executing or loading modules."""
import hashlib
import json
from pathlib import Path
import subprocess
import sys


def run(*args):
    return subprocess.check_output(args, text=True).strip()


def collect(path):
    fields = {key: run("modinfo", "-F", key, path)
              for key in ("name", "vermagic", "depends", "license")}
    versions = run("modprobe", "--show-modversions", path).splitlines()
    imports = run("nm", "-u", path).splitlines()
    return dict(fields, file=path.name, sha256=hashlib.sha256(path.read_bytes()).hexdigest(),
                header=path.read_bytes()[:20].hex(), versions=versions, imports=imports)


if __name__ == "__main__":
    root = Path(sys.argv[1])
    result = dict(release=(root / "include/config/kernel.release").read_text().strip(),
                  modules=[collect(p) for p in sorted(root.rglob("*.ko"))])
    if not result["modules"]:
        sys.exit("No modules built")
    (root / "module-evidence.json").write_text(json.dumps(result, indent=2))
    print(result["release"], len(result["modules"]))
