from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory
import unittest

from scripts.audit import audit, inspect, manifest, workflow


class AuditTest(unittest.TestCase):
    def test_sensitive_files(self):
        for name in ("boot.img", "data.ZIP", ".env", "key.pk8", "debug.keystore"):
            with self.subTest(name=name):
                self.assertTrue(inspect(Path(name), b""))
        for sample in (b"-----BEGIN " + b"RSA PRIVATE KEY-----", b"ghp_" + b"a" * 36,
                       b"github_pat_" + b"A" * 60, b"\x7fELF", b"PK\x03\x04"):
            with self.subTest(sample=sample[:3]):
                self.assertTrue(inspect(Path("notes"), sample))
        self.assertFalse(inspect(Path("key.pem"), b"-----BEGIN PUBLIC KEY-----"))

    def test_workflow_pins(self):
        self.assertFalse(workflow(b"  - uses: actions/checkout@" + b"1" * 40 + b" # v4"))
        self.assertFalse(workflow(b"    uses: ./.github/workflows/build.yml"))
        self.assertFalse(workflow(b"# uses: actions/checkout@v4"))
        for line in (b"- uses: actions/checkout@v4", b"  uses: 'repo/action@main'",
                     b"- {uses: x/y@123}", b"permissions: write-all", b"on: [pull_request_target]"):
            with self.subTest(line=line):
                self.assertTrue(workflow(line))

    def test_manifest(self):
        start = b'<manifest xmlns:a="http://schemas.android.com/apk/res/android"><application'
        end = b'</application></manifest>'
        self.assertFalse(manifest(start + b'><activity a:exported="true"><intent-filter/></activity>' + end))
        for body in (b' a:debuggable="true">', b' a:usesCleartextTraffic="true">',
                     b'><activity><intent-filter/></activity>', b'><service a:exported="true"/>'):
            with self.subTest(body=body):
                self.assertTrue(manifest(start + body + end))
        self.assertTrue(manifest(b"<invalid"))
        self.assertTrue(manifest(b"<!DOCTYPE manifest><manifest/>"))

    def test_staged_content_and_ignored_file(self):
        with TemporaryDirectory() as temp:
            root = Path(temp).resolve()
            subprocess.run(["git", "init", "-q"], cwd=root, check=True)
            (root / ".gitignore").write_text("out/\n")
            (root / "out").mkdir()
            (root / "out" / "key.pk8").touch()
            target = root / "key.txt"
            target.write_bytes(b"-----BEGIN " + b"PRIVATE KEY-----")
            subprocess.run(["git", "add", "."], cwd=root, check=True)
            target.write_text("public")
            self.assertEqual(audit(root), (2, []))
            self.assertEqual(len(audit(root, index=True)[1]), 1)
            (root / "link").symlink_to(target)
            self.assertEqual(len(audit(root)[1]), 1)


class AvbTest(unittest.TestCase):
    @staticmethod
    def header(rollback=36, flags=0):
        # Exercita só a estrutura e o digest. Não representa uma assinatura.
        import hashlib
        import struct
        header = bytearray(256)
        struct.pack_into(">4s2I2QI11Q2I", header, 0, b"AVB0", 1, 0, 320, 576, 1,
                         0, 32, 32, 256, 0, 520, 520, 0, 0, 0, rollback, flags, 0)
        aux = (2048).to_bytes(4, "big") + bytes(572)
        digest = hashlib.sha256(header + aux).digest()
        return header + digest + bytes(288) + aux

    def test_avb_policy(self):
        from scripts.audit import vbmeta
        info, issues = vbmeta(self.header())
        self.assertFalse(info["signature_verified"])
        self.assertEqual(issues, [])
        self.assertTrue(vbmeta(self.header(), expected_key="f" * 64)[1])
        self.assertTrue(vbmeta(self.header(rollback=35))[1])
        self.assertTrue(vbmeta(self.header(), minimum=37)[1])
        for flags in (1, 2, 3):
            self.assertIn("flags AVB não nulas", vbmeta(self.header(flags=flags))[1])

    def test_avb_rejects_malformed_fields(self):
        from scripts.audit import vbmeta
        for data in (b"AVB0", self.header()[:-1], bytes(256)):
            with self.assertRaises(ValueError):
                vbmeta(data)
        for pos, value in [(31, 0), (55, 1), (70, 255), (176, 1)]:
            data = self.header()
            data[pos] = value
            with self.assertRaises(ValueError):
                vbmeta(data)
        data = self.header()
        data[-1] ^= 1
        self.assertIn("digest interno divergente", vbmeta(data)[1])
