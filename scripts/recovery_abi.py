"""Check the pinned vendor_boot recovery modules without mounting or loading them."""
import argparse
import hashlib
import io
import json
from pathlib import Path
import struct
import sys

if __package__:
    from .module_abi import check, report, verify_banner, verify_dep
else:
    from module_abi import check, report, verify_banner, verify_dep


def ramdisk(image):
    magic, version, page, _, _, size = struct.unpack_from("<8s5I", image)
    if (magic, version, page) != (b"VNDRBOOT", 3, 4096):
        raise ValueError("Unexpected vendor_boot header")
    return decompress(image[page:page + size])


def boot_ramdisk(image):
    magic, kernel, size, _, header = struct.unpack_from("<8s4I", image)
    version, = struct.unpack_from("<I", image, 40)
    offset = 4096 + ((kernel + 4095) & ~4095)
    if ((magic, version, header) != (b"ANDROID!", 3, 1580) or
            not kernel or not size or offset + size > len(image)):
        raise ValueError("Unexpected boot header")
    return decompress(image[offset:offset + size])


def decompress(data):
    import lz4.block
    size = len(data)
    if data[:4] != b"\x02\x21L\x18":
        raise ValueError("Expected legacy LZ4")
    pos = 4
    result = bytearray()
    while pos < size:
        length, = struct.unpack_from("<I", data, pos)
        pos += 4
        if not 0 < length <= size - pos or len(result) >= 64 << 20:
            raise ValueError("Invalid LZ4 block")
        result.extend(lz4.block.decompress(data[pos:pos+length], uncompressed_size=8 << 20))
        if len(result) > 64 << 20:
            raise ValueError("Ramdisk too large")
        pos += length
    return bytes(result)


def entries(data, metadata=None, wanted=("lib/modules/modules.dep", "lib/modules/modules.load",
                                        "lib/modules/modules.load.recovery")):
    pos = 0
    while data[pos:pos+6] == b"070701":
        size = int(data[pos+54:pos+62], 16)
        length = int(data[pos+94:pos+102], 16)
        pos += 110
        name = data[pos:pos+length-1].decode()
        pos = (pos + length + 3) & ~3
        if name == "TRAILER!!!":
            return
        if length < 1 or pos + size > len(data):
            raise ValueError("Truncated CPIO")
        if metadata is not None and name in wanted:
            if name in metadata:
                raise ValueError("Duplicate ramdisk entry")
            metadata[name] = data[pos:pos+size]
        if name.endswith(".ko"):
            yield Path(name).name, data[pos:pos+size]
        pos = (pos + size + 3) & ~3
    raise ValueError("Missing newc trailer")


def module(name, raw):
    from elftools.elf.elffile import ELFFile
    elf = ELFFile(io.BytesIO(raw))
    attrs = {}
    for value in elf.get_section_by_name(".modinfo").data().split(b"\0"):
        key, _, text = value.partition(b"=")
        if key in (b"name", b"vermagic", b"depends"):
            attrs[key.decode()] = text.decode()
    versions = [f"{crc:#x} {symbol.split(bytes(1))[0].decode()}"
                for crc, symbol in struct.iter_unpack("<Q56s", elf.get_section_by_name("__versions").data())]
    imports = []
    for sym in elf.get_section_by_name(".symtab").iter_symbols():
        if sym.name and sym["st_shndx"] == "SHN_UNDEF":
            kind = "w" if sym["st_info"]["bind"] == "STB_WEAK" else "U"
            imports.append(kind + " " + sym.name)
    return dict(attrs, file=name, header=raw[:20].hex(), versions=versions,
                imports=imports, sha256=hashlib.sha256(raw).hexdigest())


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("artifact", type=Path)
    parser.add_argument("device_tree", type=Path)
    parser.add_argument("vendor_boot", type=Path)
    args = parser.parse_args()
    folder = args.artifact
    summary = report(folder, args.device_tree)
    lock = Path(__file__).resolve().parents[1] / "reign/updater/fogos.json"
    expected = json.loads(lock.read_text())["files"]["vendor_boot.img"]
    if args.vendor_boot.stat().st_size != expected["size"]:
        parser.error("Tamanho inesperado")
    raw = args.vendor_boot.read_bytes()
    if hashlib.sha256(raw).hexdigest() != expected["sha256"]:
        parser.error("Imagem divergente")
    metadata = {}
    modules = [module(name, body) for name, body in entries(ramdisk(raw), metadata)]
    if (metadata["lib/modules/modules.load"] or
            metadata["lib/modules/modules.load.recovery"] !=
            (args.device_tree / "modules.load.recovery").read_bytes()):
        parser.error("Listas do ramdisk divergentes")
    recovery = set((args.device_tree / "modules.load.recovery").read_text().splitlines())
    release = "5.4.302-moto-gd38029118fc8"
    verify_banner((folder / "arch/arm64/boot/Image").read_bytes(), release)
    result = check(dict(release=release, modules=modules), (folder / "Module.symvers").read_text(),
                   recovery, recovery)
    verify_dep(metadata["lib/modules/modules.dep"].decode(), recovery,
               result["dependencies"], prefix="/lib/modules/")
    print(json.dumps(dict(kernel=summary, reference_modules=len(modules), **result), indent=2))
    return int(bool(result["issues"]))


if __name__ == "__main__":
    sys.exit(main())
