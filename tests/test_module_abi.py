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
