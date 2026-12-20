#!/usr/bin/env python3
"""Confere manifestos locais, a composição do repo e referências upstream."""

import argparse
from concurrent.futures import ThreadPoolExecutor
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import xml.etree.ElementTree as ET

MANIFESTS = Path(__file__).resolve().parents[1] / "manifests"
BRANCH = "refs/heads/lineage-24.0"
SHA = re.compile(r"[0-9a-f]{40}")
DEVICE = {
    "device/motorola/fogos": "android_device_motorola_fogos",
    "device/motorola/sm6375-common": "android_device_motorola_sm6375-common",
    "hardware/motorola": "android_hardware_motorola",
    "hardware/samsung_slsi/nfc": "android_hardware_samsung_slsi_nfc",
    "kernel/motorola/sm6375": "android_kernel_motorola_sm6375",
}
WATCH = set(DEVICE) | {
    "android", "build/make", "tools/extract-utils", "vendor/lineage", "packages/apps/Settings",
    "hardware/qcom-caf/common", "hardware/qcom-caf/sm8350/audio",
    "hardware/qcom-caf/sm8350/display", "device/qcom/sepolicy_vndr/legacy-um",
}
AOSP_TOOLS = "kernel/prebuilts/build-tools"


def check(directory=MANIFESTS):
    """O verificador aceita só o subconjunto XML necessário para esta base."""
    projects = {}
    for filename, tag in (("fogos.xml", "project"), ("platform.xml", "extend-project")):
        root = ET.parse(directory / filename).getroot()
        if root.tag != "manifest" or root.attrib:
            raise ValueError(f"{filename}: raiz inesperada")
        fields = {"name", "path", "upstream", "revision"}
        fields.add("remote" if tag == "project" else "base-rev")
        for node in root:
            if node.tag != tag or set(node.attrib) != fields or len(node):
                raise ValueError(f"{filename}: estrutura inválida")
            path, name = node.get("path"), node.get("name")
            if not re.fullmatch(r"[A-Za-z0-9_.+/-]+", path) or any(
                part in ("", ".", "..", ".git", ".repo") for part in path.split("/")
            ):
                raise ValueError(f"caminho inválido: {path}")
            if path in projects or not SHA.fullmatch(node.get("revision")):
                raise ValueError(f"{path}: duplicado ou sem SHA completo")
            if name != AOSP_TOOLS and not re.fullmatch(r"LineageOS/[a-zA-Z0-9._-]+", name):
                raise ValueError(f"{path}: origem inesperada")
            if tag == "project":
                if node.get("remote") != "github" or name != "LineageOS/" + DEVICE.get(path, ""):
                    raise ValueError(f"{path}: dependência de fogos inesperada")
                expected = BRANCH
            else:
                if path in DEVICE:
                    raise ValueError(f"{path}: projeto ausente do manifesto local")
                expected = node.get("base-rev").removeprefix("refs/heads/")
                expected = "refs/heads/" + expected
            if node.get("upstream") != expected or not re.fullmatch(
                r"refs/heads/[a-zA-Z0-9_.-]+", expected
            ):
                raise ValueError(f"{path}: branch inconsistente")
            projects[path] = node.attrib
    missing = WATCH - projects.keys()
    if missing or len(projects) != 317 or projects["android"]["name"] != "LineageOS/android":
        raise ValueError(f"base incompleta ou divergente: {len(projects)} projetos, faltam {sorted(missing)}")
    return projects


def verify(projects, filename):
    """Compare com 'repo manifest', antes de baixar a plataforma."""
    root = ET.parse(filename).getroot()
    remotes = {n.get("name"): n for n in root.findall("remote")}
    if remotes["github"].get("fetch") != ".." or remotes["aosp"].get("fetch") != "https://android.googlesource.com":
        raise ValueError("remotos inesperados")
    default = root.find("default")
    if default is None or default.get("remote") != "github":
        raise ValueError("remoto padrão inesperado")
    seen = set()
    for node in root.findall("project"):
        name = node.get("name")
        path = node.get("path", name)
        remote = node.get("remote", default.get("remote"))
        revision = node.get("revision") or remotes[remote].get("revision", "")
        if path in seen:
            raise ValueError(f"duplicado: {path}")
        seen.add(path)
        if path in projects:
            expected = projects[path]
            source = "aosp" if expected["name"] == AOSP_TOOLS else "github"
            if (remote, name, revision) != (source, expected["name"], expected["revision"]):
                raise ValueError(f"projeto divergente: {path}")
        elif remote != "aosp" or not (SHA.fullmatch(revision) or revision in {
            "refs/tags/android-17.0.0_r1", "refs/tags/android-11.0.0_r46"
        }):
            raise ValueError(f"projeto extra ou sem revisão fixa: {path}")
    if projects.keys() - seen or len(seen) != 1246:
        raise ValueError(f"composição divergente: {len(seen)} projetos no Linux")
    return len(seen)


def verify_tree(projects, tree):
    """Valida o checkout mínimo, sem baixar o kernel ou executar código dele."""
    needed = {"device/motorola/fogos"}
    partial = (set(DEVICE) - {"kernel/motorola/sm6375"}) | {
        "hardware/qcom-caf/common", "tools/extract-utils", "vendor/lineage", "packages/apps/Settings"
    }
    for path in sorted(partial | {"android"}):
        root = tree / (".repo/manifests" if path == "android" else path)
        actual = subprocess.check_output(
            ["git", "-C", str(root), "rev-parse", "HEAD"], text=True
        ).strip()
        if actual != projects[path]["revision"]:
            raise ValueError(f"{path}: HEAD divergente")
        if path in DEVICE and (root / "lineage.dependencies").is_file():
            dependencies = json.loads((root / "lineage.dependencies").read_text())
            for dep in dependencies:
                target = dep["target_path"]
                expected = DEVICE.get(target)
                if set(dep) != {"repository", "target_path"} or dep["repository"] != expected:
                    raise ValueError(f"{path}: dependência inesperada em {target}")
                needed.add(target)
    if needed != DEVICE.keys():
        raise ValueError("grafo de dependências divergente")


def checkout_revision(tree, path, revision):
    """Reject missing projects, accidental parent repos and divergent HEADs."""
    root = (tree / path).resolve()
    if not root.is_relative_to(tree.resolve()) or not (root / ".git").exists():
        raise ValueError(f"{path}: checkout ausente ou fora da árvore")
    top, head, expected = subprocess.check_output(
        ["git", "-C", str(root), "rev-parse", "--show-toplevel", "HEAD", revision + "^{commit}"],
        text=True, timeout=30).splitlines()
    if Path(top).resolve() != root or head != expected or not SHA.fullmatch(head):
        raise ValueError(f"{path}: HEAD divergente de {revision}")
    return head


def full_heads(tree, filename):
    """Call after verify(). Record only paths and resolved Git commit IDs."""
    root = ET.parse(filename).getroot()
    remotes = {n.get("name"): n.get("revision") for n in root.findall("remote")}
    default = root.find("default").get("remote")
    result = {}
    for node in root.findall("project"):
        path = node.get("path", node.get("name"))
        revision = node.get("revision") or remotes[node.get("remote", default)]
        result[path] = checkout_revision(tree, path, revision)
    return result


def query(item):
    name, refs = item
    base = "https://android.googlesource.com/" if name == AOSP_TOOLS else "https://github.com/"
    result = subprocess.run(
        ["git", "ls-remote", "--exit-code", base + name, *sorted(refs)],
        text=True, capture_output=True, timeout=90,
        env={**os.environ, "GIT_TERMINAL_PROMPT": "0"},
    )
    if result.returncode:
        raise ValueError(f"git ls-remote falhou em {name}, código {result.returncode}")
    found = {ref: sha for sha, ref in (line.split() for line in result.stdout.splitlines())}
    if found.keys() != refs:
        raise ValueError(f"faltam referências em {name}: {sorted(refs - found.keys())}")
    return name, found


def upstream(projects, paths):
    requested = {}
    for path in sorted(paths):
        node = projects[path]
        requested.setdefault(node["name"], set()).add(node["upstream"])
    with ThreadPoolExecutor(max_workers=3) as executor:
        heads = dict(executor.map(query, requested.items()))
    changes = []
    for path in sorted(paths):
        node = projects[path]
        actual = heads[node["name"]][node["upstream"]]
        if actual != node["revision"]:
            changes.append(f"{path}: {node['revision']} -> {actual}")
    return changes


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("check")
    verify_cmd = commands.add_parser("verify")
    verify_cmd.add_argument("xml", type=Path)
    verify_cmd.add_argument("--tree", type=Path)
    verify_cmd.add_argument("--full-heads", type=Path, help="conferir todos os HEADs e criar JSON novo")
    commands.add_parser("upstream").add_argument("--all", action="store_true")
    args = parser.parse_args()
    projects = check()
    print(f"{len(projects)} caminhos fixados. Manifesto LineageOS {projects['android']['revision']}")
    if args.command == "verify":
        print(f"{verify(projects, args.xml)} projetos na composição Linux")
        if args.full_heads and not args.tree:
            parser.error("--full-heads exige --tree")
        if args.tree:
            verify_tree(projects, args.tree)
            print("HEADs do checkout mínimo e dependências conferidos")
            if args.full_heads:
                heads = full_heads(args.tree, args.xml)
                with args.full_heads.open("x") as out:
                    json.dump(heads, out, indent=2, sort_keys=True)
                    out.write("\n")
                print(f"{len(heads)} HEADs conferidos em {args.full_heads}")
    elif args.command == "upstream":
        paths = projects.keys() if args.all else WATCH
        changes = upstream(projects, paths)
        print(f"{len(paths)} referências consultadas, {len(changes)} divergências")
        if changes:
            print("\n".join(changes))
            return 2
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except (ValueError, KeyError, OSError, ET.ParseError, subprocess.SubprocessError) as error:
        sys.exit(f"Falha na verificação: {error}")
