import unittest
from scripts.module_abi import check


class ABI(unittest.TestCase):
    def setUp(self):
        self.files = {"a.ko", "b.ko"}
        self.exports = "0x01 module_layout vmlinux EXPORT_SYMBOL\n0x02 helper drivers/a EXPORT_SYMBOL"
        self.data = dict(release="5.4.302-moto", modules=[
            dict(name=n, file=n+".ko", vermagic="5.4.302-moto SMP modversions aarch64",
                 header="7f454c46020101"+"00"*9+"0100b700", sha256="a"*64,
                 imports=["U helper"] if n == "b" else [], depends="a" if n == "b" else "",
                 versions=["0x01 module_layout"] + (["0x02 helper"] if n == "b" else []))
            for n in "ab"])

    def validate(self, rescue=None):
        return check(self.data, self.exports, self.files, rescue or self.files)["issues"]

    def test_valid(self):
        self.assertEqual(self.validate(), [])

    def test_image_release(self):
        from scripts.module_abi import verify_banner
        release = "5.4.302-moto-gd38029118fc8"
        banner = b"Linux version " + release.encode()
        verify_banner(banner + b" (builder)", release)
        with self.assertRaises(ValueError):
            verify_banner(banner + b"-dirty (builder)", release)
        with self.assertRaises(ValueError):
            verify_banner(banner + b" (builder)", "5.4.302-moto")

    def test_missing_and_crc(self):
        self.data["modules"][1]["versions"] = ["0x00 helper"]
        self.assertEqual(len(self.validate()), 2)

    def test_graph(self):
        self.assertTrue(self.validate({"b.ko"}))
        self.data["modules"][0]["depends"] = "b"
        with self.assertRaises(ValueError):
            self.validate()

    def test_identity(self):
        for key in ("header", "vermagic", "sha256"):
            self.data["modules"][1][key] = ""
            self.assertTrue(self.validate())


class Recovery(unittest.TestCase):
    def test_boot_truncation(self):
        import struct
        from scripts.recovery_abi import boot_ramdisk
        header = bytearray(4096)
        struct.pack_into("<8s4I", header, 0, b"ANDROID!", 3, 512, 0, 1580)
        struct.pack_into("<I", header, 40, 3)
        with self.assertRaises(ValueError):
            boot_ramdisk(header + bytes(4096 + 511))

    def test_newc(self):
        from scripts.recovery_abi import entries

        def record(name, body):
            fields = [0] * 13
            fields[6], fields[11] = len(body), len(name) + 1
            header = b"070701" + "".join(f"{i:08x}" for i in fields).encode()
            data = header + name + b"\0"
            data += bytes(-len(data) % 4) + body
            return data + bytes(-len(data) % 4)

        metadata = {}
        meta = record(b"lib/modules/modules.dep", b"deps")
        self.assertEqual(list(entries(meta + record(b"TRAILER!!!", b""), metadata)), [])
        self.assertEqual(metadata["lib/modules/modules.dep"], b"deps")
        with self.assertRaises(ValueError):
            list(entries(meta + meta + record(b"TRAILER!!!", b""), {}))
        data = record(b"lib/modules/test.ko", b"binary")
        self.assertEqual(list(entries(data + record(b"TRAILER!!!", b""))), [("test.ko", b"binary")])
        with self.assertRaises(ValueError):
            list(entries(data[:-4]))


class Vendor(unittest.TestCase):
    def test_depmod_transitive(self):
        from scripts.module_abi import verify_dep
        names = ["a.ko", "b.ko", "c-d.ko"]
        a, b, c = ["/vendor/lib/modules/" + n for n in names]
        graph = {"b": ["a"], "c_d": ["b"]}
        text = f"{a}:\n{b}: {a}\n{c}: {b} {a}"
        verify_dep(text, names, graph)
        for bad in [text.rsplit(" ", 1)[0], text.replace(c, "/tmp/c-d.ko"),
                    text + f"\n{a}:", text + f" {a}", text.splitlines()[0]]:
            with self.assertRaises(ValueError):
                verify_dep(bad, names, graph)
