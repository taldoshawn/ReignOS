import hashlib
from pathlib import Path
import struct
import tempfile
import unittest

from scripts.fogos_images import descriptors, layout, verify, REFERENCE_KEY
from scripts.fogos_vendor import check_local, records
from scripts.ota import BOOT, CHAIN, LOCK


class FogosTests(unittest.TestCase):
    def test_locked(self):
        self.assertEqual(len(set(CHAIN)), 9)
        for n in CHAIN:
            spec = LOCK["files" if n in BOOT else "payload_images"][n + ".img"]
            self.assertGreater(spec["size"], 0)
            self.assertRegex(spec["sha256"], "^[a-f0-9]{64}$")

    def test_reject_reference_key(self):
        with self.assertRaises(ValueError):
            verify(Path("."), None, REFERENCE_KEY, "2" * 64)

    def test_chain_location(self):
        chain = ("    Chain Partition descriptor:\n      Partition Name: vbmeta_system\n"
                 "      Rollback Index Location: 2\n      Flags: 0\n")
        expected = {"Chain Partition": {"vbmeta_system"}}
        descriptors(chain, expected)
        for invalid in (chain * 2, "", chain.replace(": 2", ": 1"), chain.replace("Flags: 0", "Flags: 1")):
            with self.assertRaises(ValueError):
                descriptors(invalid, expected)

    def test_boot_headers(self):
        with tempfile.TemporaryDirectory() as folder:
            base = Path(folder)
            boot = bytearray(4096)
            struct.pack_into("<8s4I", boot, 0, b"ANDROID!", 10, 100, 0, 1580)
            struct.pack_into("<I", boot, 40, 3)
            (base / "boot.img").write_bytes(boot)
            vendor = bytearray(8192)
            struct.pack_into("<8s5I", vendor, 0, b"VNDRBOOT", 3, 4096, 0, 0, 1)
            struct.pack_into("<II", vendor, 2096, 2112, 40)
            tree = struct.pack(">2I", 0xd00dfeed, 40) + bytes(32)
            (base / "vendor_boot.img").write_bytes(vendor + tree)
            dtbo = struct.pack(">10I", 0xd7b7ab1e, 104, 32, 32, 1, 32, 4096, 0, 40, 64)
            (base / "dtbo.img").write_bytes(dtbo + bytes(24) + tree)
            self.assertEqual(layout(base)["dtbo_entries"], 1)
            (base / "dtbo.img").write_bytes(dtbo + bytes(64))
            with self.assertRaises(ValueError):
                layout(base)

    def test_extracted(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            pin = hashlib.sha1(b"fixed").hexdigest()
            rows = [("list", Path("blob"), pin)]
            for data in (None, b"", b"wrong", b"fixed"):
                if data is not None:
                    (root / "blob").write_bytes(data)
                result = check_local(root, rows)
                self.assertEqual(bool(result["missing_empty_link_or_mismatch"]), data != b"fixed")
            (root / "blob").rename(root / "file")
            (root / "blob").symlink_to(root / "file")
            self.assertEqual(check_local(root, rows)["matching_final_pins"], 0)

    def test_changed_list(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            (root / "fogos").mkdir()
            (root / "fogos/proprietary-files.txt").write_text("bad")
            with self.assertRaises(ValueError):
                list(records(root))


class LineageTests(unittest.TestCase):
    def test_prebuilt_integrity(self):
        from scripts.lineage_apps import check_apk
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "ExactCalculator.apk"
            path.write_bytes(b"wrong")
            with self.assertRaises(ValueError):
                check_apk(path, "ExactCalculator", Path(folder))

    def test_import_definitions(self):
        from scripts.lineage_apps import APPS, BP, MAKE
        text = BP.read_text()
        self.assertEqual(text.count("preprocessed: true"), len(APPS))
        for app, (_, name, _) in APPS.items():
            self.assertIn(name, MAKE.split())
            self.assertIn('name: "' + name + '"', text)
            self.assertIn('apk: "' + app + '.apk"', text)
