#!/usr/bin/env python3
"""Barreiras de segurança específicas da árvore de fontes do ReignOS."""

import argparse
import hashlib
import json
import struct
from pathlib import Path
import re
import subprocess
import sys
from xml.etree import ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
LIMIT = 4 * 1024 * 1024
ANDROID = "{http://schemas.android.com/apk/res/android}"
FORBIDDEN = {
    ".aab", ".apk", ".apex", ".bin", ".dex", ".elf", ".img", ".jks", ".key",
    ".keystore", ".ko", ".o", ".p12", ".pfx", ".pk8", ".so", ".zip",
}
SECRETS = re.compile(
    rb"-----BEGIN [A-Z0-9 ]*PRIVATE KEY-----"
    rb"|\bgh[pousr]_[a-zA-Z0-9_]{30,}\b"
    rb"|\bgithub_pat_[a-zA-Z0-9_]{40,}\b"
    rb"|\b(?:AKIA|ASIA)[A-Z0-9]{16}\b"
    rb"|https?://[^/\s:@]+:[^/\s@]+@"
)
USES = re.compile(r"""(?:^|[{,])\s*(?:-\s*)?['"]?uses['"]?\s*:\s*['"]?([^\s'"}#,]*)""")
PIN = re.compile(r"[\w./-]+@[0-9a-fA-F]{40}")


def manifest(data):
    if b"<!DOCTYPE" in data:
        return ["DOCTYPE proibido no manifesto"]
    try:
        root = ET.fromstring(data)
    except (ET.ParseError, LookupError, ValueError):
        return ["manifesto Android inválido"]
    if root.tag != "manifest" or len(root.findall("application")) != 1:
        return ["esperado um único application"]
    issues = []
    if ANDROID + "sharedUserId" in root.attrib:
        issues.append("sharedUserId exige revisão")
    app = root.find("application")
    for key in ("debuggable", "testOnly", "usesCleartextTraffic"):
        if app.get(ANDROID + key, "false") != "false":
            issues.append(f"application com {key} habilitado ou indireto")
    for component in app:
        if component.tag not in {"activity", "activity-alias", "receiver", "service", "provider"}:
            continue
        exported = component.get(ANDROID + "exported")
        if component.find("intent-filter") is not None and exported not in ("true", "false"):
            issues.append(f"{component.tag} com filtro sem exported explícito")
        if exported == "true" and component.tag in {"receiver", "service", "provider"}:
            if not component.get(ANDROID + "permission"):
                issues.append(f"{component.tag} exportado sem permissão explícita")
    return issues


def workflow(data):
    # Lint de formas textuais comuns, não um interpretador de YAML.
    issues = []
    for number, line in enumerate(data.decode("utf-8", "replace").splitlines(), 1):
        if line.lstrip().startswith("#"):
            continue
        if re.search(r"\bpull_request_target\b|\bwrite-all\b", line):
            issues.append(f"linha {number} usa evento ou privilégio proibido")
        for ref in USES.findall(line):
            if not PIN.fullmatch(ref) and not (ref.startswith("./") and ".." not in ref.split("/")):
                issues.append(f"linha {number} sem SHA completo de action")
    return issues


def inspect(path, data):
    issues = []
    name = path.name.lower()
    if (path.suffix.lower() in FORBIDDEN or name in {".env", "id_rsa", "id_ed25519"}
            or data.startswith((b"\x7fELF", b"PK\x03\x04", b"dex\n", b"ANDROID!"))):
        issues.append("artefato binário ou arquivo sensível")
    if SECRETS.search(data):
        issues.append("possível credencial ou chave privada")
    if path.name == "AndroidManifest.xml":
        issues.extend(manifest(data))
    if path.parts[:2] == (".github", "workflows") and path.suffix in {".yaml", ".yml"}:
        issues.extend(workflow(data))
    return issues


def git(root, *args):
    return subprocess.check_output(["git", *args], cwd=root)


def audit(root, index=False):
    """Lê os blobs do índice quando solicitado, mesmo com alterações não adicionadas."""
    args = ("--stage",) if index else ("--cached", "--others", "--exclude-standard")
    entries = git(root, "ls-files", "-z", *args).split(b"\0")
    issues = []
    count = 0
    for entry in filter(None, entries):
        count += 1
        if index:
            meta, entry = entry.split(b"\t", 1)
            mode, oid, stage = meta.decode("ascii").split()
        path = Path(entry.decode("utf-8", "surrogateescape"))
        if index:
            if mode not in {"100644", "100755"} or stage != "0":
                issues.append((path, "link, submódulo ou conflito no índice"))
                continue
            size = int(git(root, "cat-file", "-s", oid))
        else:
            target = root / path
            if target.resolve() != target or not target.is_file():
                issues.append((path, "link, ausente ou não regular"))
                continue
            size = target.stat().st_size
        if size > LIMIT:
            issues.append((path, "arquivo acima de 4 MiB"))
            continue
        data = git(root, "cat-file", "blob", oid) if index else target.read_bytes()
        issues.extend((path, reason) for reason in inspect(path, data))
    return count, issues


def vbmeta(data, minimum=36, expected_key=None):
    """Inspeção estática do cabeçalho AVB principal do fogos. Não autentica a imagem."""
    if len(data) < 256 or len(data) > LIMIT:
        raise ValueError("tamanho de vbmeta inválido")
    (magic, major, minor, auth, aux, alg, hash_pos, hash_size, sig_pos, sig_size,
     key_pos, key_size, meta_pos, meta_size, desc_pos, desc_size, rollback, flags,
     location) = struct.unpack_from(">4s2I2QI11Q2I", data)
    if magic != b"AVB0" or major != 1 or minor > 4 or data[175] or any(data[176:256]):
        raise ValueError("cabeçalho AVB inválido ou versão não suportada")
    if auth % 64 or aux % 64 or 256 + auth + aux > len(data):
        raise ValueError("blocos AVB inválidos ou truncados")
    if alg not in range(1, 7):
        raise ValueError("algoritmo ausente ou fora do perfil RSA suportado")
    digest = "sha256" if alg <= 3 else "sha512"
    rsa_bytes = (256, 512, 1024)[(alg - 1) % 3]
    if (hash_size, sig_size, key_size) != (hashlib.new(digest).digest_size, rsa_bytes, 8 + 2 * rsa_bytes):
        raise ValueError("tamanhos incompatíveis com o algoritmo AVB")
    for size, fields in [(auth, [(hash_pos, hash_size), (sig_pos, sig_size)]),
                         (aux, [(key_pos, key_size), (meta_pos, meta_size), (desc_pos, desc_size)])]:
        end = 0
        for pos, length in sorted(fields):
            if pos + length > size or (length and pos < end):
                raise ValueError("campo AVB sobreposto ou fora dos limites")
            if length:
                end = pos + length
    auxiliary = data[256 + auth:256 + auth + aux]
    key = auxiliary[key_pos:key_pos + key_size]
    if int.from_bytes(key[:4], "big") != rsa_bytes * 8:
        raise ValueError("comprimento da chave AVB inconsistente")
    key_hash = hashlib.sha256(key).hexdigest()
    issues = []
    if hashlib.new(digest, data[:256] + auxiliary).digest() != data[256 + hash_pos:256 + hash_pos + hash_size]:
        issues.append("digest interno divergente")
    if flags:
        issues.append("flags AVB não nulas")
    if rollback < minimum or location != 0:
        issues.append("índice de rollback inferior ao mínimo ou localização inesperada")
    if expected_key is not None and expected_key.lower() != key_hash:
        issues.append("chave AVB diferente da referência")
    info = {"flags": flags, "rollback_index": rollback, "rollback_location": location,
            "algorithm": f"{digest.upper()}_RSA{rsa_bytes * 8}", "key_sha256": key_hash,
            "image_sha256": hashlib.sha256(data).hexdigest(), "signature_verified": False}
    return info, issues


def audit_image(args):
    if args.min_rollback is not None and args.min_rollback < 36:
        raise ValueError("índice abaixo do piso de referência para fogos")
    if not args.vbmeta.is_file():
        raise ValueError("esperado arquivo regular de vbmeta")
    with args.vbmeta.open("rb") as image:
        info, issues = vbmeta(image.read(LIMIT + 1), args.min_rollback or 36, args.avb_key_sha256)
    print(json.dumps({**info, "issues": issues}, sort_keys=True, ensure_ascii=False))
    return int(bool(issues))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--vbmeta", type=Path, help="inspecionar só vbmeta.img de fogos")
    parser.add_argument("--min-rollback", type=int, help="piso de rollback, no mínimo 36")
    parser.add_argument("--avb-key-sha256", help="SHA-256 da chave pública em formato AVB")
    mode.add_argument("--index", action="store_true", help="examinar o conteúdo preparado pelo git add")
    args = parser.parse_args()
    if args.vbmeta:
        try:
            return audit_image(args)
        except (ValueError, OSError) as exc:
            print(f"Erro em vbmeta — {exc}", file=sys.stderr)
            return 2
    if args.min_rollback is not None or args.avb_key_sha256 is not None:
        parser.error("opções AVB requerem --vbmeta")
    try:
        count, issues = audit(ROOT, args.index)
    except (OSError, RuntimeError, subprocess.CalledProcessError):
        print("Falha ao ler a árvore Git. Auditoria incompleta.", file=sys.stderr)
        return 2
    for path, reason in issues:
        print(f"{str(path)!r} — {reason}", file=sys.stderr)
    print(f"Auditoria ReignOS — {count} arquivos, {len(issues)} alertas.")
    return int(bool(issues) or count == 0)


if __name__ == "__main__":
    sys.exit(main())
