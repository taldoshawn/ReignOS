#!/usr/bin/env python3
"""Check the pinned, full LineageOS OTA and reconstruct selected images offline."""
import argparse
import base64
import bz2
import hashlib
import json
import lzma
from pathlib import Path
import struct
import subprocess
import sys
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parents[1]
LOCK = json.loads((ROOT / "reign/updater/fogos.json").read_text())
NAME, = [key for key in LOCK["files"] if key.endswith(".zip")]
V = "LineageOS/update_verifier/9ffcf56a0fe152467da2971f0e6b2b79a42f7890/"
P = "LineageOS/android_system_update_engine/b12fb307bb2f96c06370d143e38c3630f14044e0/"
TOOLS = {
    V+"update_verifier.py": "7ba7b0e7ca160e8d5ebc676173c18b3ddd2470aa28a008c58ee31ee5a73fc123",
    V+"lineageos_pubkey": "07ba6d6614f6c118bb448a662d0777d7cf894a4096490b5bd062566055125290",
    P+"update_metadata.proto": "5b1ed6abb452996971be3dc4c4db949bb1d82a87221cc63b6867fb95451cef3a",
}
CHUNK = 1024 * 1024
BOOT = ("boot", "dtbo", "vbmeta", "vendor_boot")
CHAIN = BOOT + ("vbmeta_system", "product", "system", "system_ext", "vendor")


def require(ok, why):
    if not ok:
        raise ValueError(why)


def sha(path):
    with path.open("rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest()


def fetch(url, path, digest, size=None):
    if not path.exists():
        tmp = path.with_suffix(path.suffix + ".part")
        if size is None or not tmp.exists() or tmp.stat().st_size < size:
            subprocess.run(["curl", "--proto", "=https", "-fsSL", "--retry", "3",
                            "-C", "-", "-o", str(tmp), url], check=True)
        require(sha(tmp) == digest, f"SHA-256 inválido, descarte {tmp}")
        tmp.rename(path)
    else:
        require(sha(path) == digest, f"SHA-256 inválido em {path}")
    require(size is None or size == path.stat().st_size, "Tamanho divergente")


def properties(data):
    result = {}
    for line in data.decode("utf8").splitlines():
        key, sep, value = line.partition("=")
        require(key and sep and key not in result, "Propriedade inválida ou repetida")
        result[key] = value
    return result


def read_payload(archive):
    names = archive.namelist()
    require(len(names) == len(set(names)), "ZIP com entradas duplicadas")
    def small(name):
        require(archive.getinfo(name).file_size <= 65536, "Metadados excessivos")
        return properties(archive.read(name))
    meta = small("META-INF/com/android/metadata")
    require(meta["pre-device"] == "fogos" and meta["ota-type"] == "AB"
            and meta["post-sdk-level"] == "37" and "pre-build" not in meta,
            "Esperada OTA integral A/B API 37 de fogos")
    props = small("payload_properties.txt")
    info = archive.getinfo("payload.bin")
    require(info.compress_type == zipfile.ZIP_STORED and int(props["FILE_SIZE"]) == info.file_size,
            "Payload não armazenado diretamente ou tamanho inválido")
    with archive.open(info) as f:
        header = f.read(24)
        magic, version, length, sig_len = struct.unpack(">4sQQI", header)
        require(magic == b"CrAU" and version == 2 and 0 < length <= 16*CHUNK
                and 0 < sig_len <= CHUNK and length+24 == int(props["METADATA_SIZE"]),
                "Cabeçalho de payload incompatível")
        data = f.read(length)
        digest = hashlib.sha256(header + data)
        require(digest.digest() == base64.b64decode(props["METADATA_HASH"], validate=True),
                "METADATA_HASH divergente")
        for block in iter(lambda: f.read(CHUNK), b""):
            digest.update(block)
        require(digest.digest() == base64.b64decode(props["FILE_HASH"], validate=True),
                "FILE_HASH divergente")
    return data, 24 + length + sig_len, meta


def extract(f, start, block, part, destination):
    """Only contiguous full-image ops for the pinned build. Never write to devices."""
    require(part.partition_name in CHAIN, "Partição fora da lista de análise")
    expected = LOCK["files" if part.partition_name in BOOT else "payload_images"][part.partition_name + ".img"]
    require(part.new_partition_info.size == expected["size"], "Tamanho da partição divergente")
    with tempfile.NamedTemporaryFile(dir=destination, delete=False) as out:
        tmp = Path(out.name)
    try:
        with tmp.open("wb") as out:
            for op in part.operations:
                require(len(op.dst_extents) == 1 and op.dst_extents[0].start_block * block == out.tell(),
                        "Extensão fora de ordem")
                count = op.dst_extents[0].num_blocks * block
                require(0 < count <= 8*CHUNK and 0 < op.data_length <= 8*CHUNK,
                        "Operação excessiva")
                f.seek(start + op.data_offset)
                data = f.read(op.data_length)
                require(hashlib.sha256(data).digest() == op.data_sha256_hash, "Hash de operação")
                if op.type == 8:
                    data = lzma.decompress(data, memlimit=128*CHUNK)
                elif op.type == 1:
                    data = bz2.decompress(data)
                else:
                    require(op.type == 0, "Operação não suportada")
                require(len(data) == count, "Extensão truncada")
                out.write(data)
        require(tmp.stat().st_size == expected["size"] and sha(tmp) == expected["sha256"]
                == part.new_partition_info.hash.hex(), "Imagem final divergente")
        target = destination / (part.partition_name + ".img")
        if target.exists():
            require(sha(target) == expected["sha256"], "Destino ocupado por imagem diferente")
        else:
            tmp.rename(target)
    finally:
        tmp.unlink(missing_ok=True)


def inspect(path, destination=None, vendor=False, chain=False):
    with tempfile.TemporaryDirectory(dir=path.parent) as temp:
        tools = Path(temp)
        for url, digest in TOOLS.items():
            fetch("https://raw.githubusercontent.com/" + url, tools / Path(url).name, digest)
        subprocess.run([sys.executable, "-E", str(tools/"update_verifier.py"),
                        str(tools/"lineageos_pubkey"), str(path)], check=True)
        subprocess.run([sys.executable, "-m", "grpc_tools.protoc", "-I.", "--python_out=.",
                        "update_metadata.proto"], cwd=tools, check=True)
        sys.path.insert(0, temp)
        from update_metadata_pb2 import DeltaArchiveManifest
        with zipfile.ZipFile(path) as archive:
            data, start, meta = read_payload(archive)
            m = DeltaArchiveManifest.FromString(data)
            parts = {p.partition_name: p for p in m.partitions}
            dynamic = m.dynamic_partition_metadata
            require(m.IsInitialized() and len(parts) == len(m.partitions) and dynamic.snapshot_enabled
                    and {"boot", "dtbo", "vendor_boot", "system", "vbmeta"} <= parts.keys(),
                    "Mapa de partições inesperado")
            report = {"file": NAME, "sha256": LOCK["files"][NAME]["sha256"],
                      "lineage_signature_verified": True, "post_sdk": meta["post-sdk-level"],
                      "patch": meta["post-security-patch-level"], "snapshots": dynamic.snapshot_enabled,
                      "dynamic": {g.name: list(g.partition_names) for g in dynamic.groups},
                      "partitions": {k: p.new_partition_info.size for k, p in parts.items()},
                      "images_verified": []}
            if destination:
                destination.mkdir(parents=True, exist_ok=True)
                with archive.open("payload.bin") as f:
                    selected = CHAIN if chain else (("vendor",) if vendor else BOOT)
                    for name in selected:
                        extract(f, start, m.block_size, parts[name], destination)
                        report["images_verified"].append(name)
            return report


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--zip", type=Path, help="OTA local já baixada")
    mode = p.add_mutually_exclusive_group()
    mode.add_argument("--chain", action="store_true", help="reconstruir as nove imagens da cadeia AVB")
    mode.add_argument("--vendor", action="store_true", help="reconstruir somente vendor para inspeção local")
    mode.add_argument("--extract", action="store_true", help="reconstruir quatro imagens em out/ota")
    args = p.parse_args()
    out = ROOT / "out/ota"
    out.mkdir(parents=True, exist_ok=True)
    path = args.zip.resolve(strict=True) if args.zip else out / NAME
    spec = LOCK["files"][NAME]
    fetch(spec["url"], path, spec["sha256"], spec["size"])
    print(json.dumps(inspect(path, out if args.extract or args.vendor or args.chain else None,
                             vendor=args.vendor, chain=args.chain), indent=2))


if __name__ == "__main__":
    try:
        main()
    except (ValueError, OSError, KeyError, subprocess.CalledProcessError, zipfile.BadZipFile) as error:
        sys.exit(f"OTA rejeitada: {error}")
