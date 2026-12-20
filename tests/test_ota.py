import base64
import hashlib
import io
import struct
import unittest
import zipfile
from scripts.ota import properties, read_payload


class OtaTest(unittest.TestCase):
    def test_properties(self):
        self.assertEqual(properties(b"hash=a==\n"), {"hash": "a=="})
        for text in [b"x", b"x=a\nx=b", b"=a"]:
            with self.assertRaises(ValueError):
                properties(text)

    def payload(self, device="fogos", kind="AB", magic=b"CrAU", corrupt=False):
        # Synthetic unit fixture with no signature, not accepted by the CLI.
        data = struct.pack(">4sQQI", magic, 2, 1, 1) + b"X"
        full = data + b"yz"

        def digest(b):
            return base64.b64encode(hashlib.sha256(b).digest()).decode()

        stream = io.BytesIO()
        with zipfile.ZipFile(stream, "w") as z:
            z.writestr("META-INF/com/android/metadata",
                       f"pre-device={device}\nota-type={kind}\npost-sdk-level=37\n")
            z.writestr("payload.bin", full if not corrupt else data+b"zy")
            z.writestr("payload_properties.txt", f"FILE_SIZE=27\nFILE_HASH={digest(full)}\n"
                       f"METADATA_SIZE=25\nMETADATA_HASH={digest(data)}\n")
        with zipfile.ZipFile(stream) as z:
            return read_payload(z)

    def test_v2_boundaries(self):
        self.assertEqual(self.payload()[:2], (b"X", 26))

    def test_rejections(self):
        for args in [dict(device="other"), dict(kind="BLOCK"), dict(magic=b"XXXX"), dict(corrupt=True)]:
            with self.subTest(args=args), self.assertRaises(ValueError):
                self.payload(**args)
