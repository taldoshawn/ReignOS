# SPDX-License-Identifier: Apache-2.0
import hashlib
from pathlib import Path
import struct
import subprocess
import tempfile
import unittest
import zipfile

ROOT = Path(__file__).resolve().parents[1]


class BootAnimationTests(unittest.TestCase):
    def test_packed_frames(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder)/'bootanimation.zip'
            subprocess.run(['java', '-Djava.awt.headless=true', ROOT/'scripts/BootAnimation.java', path],
                           timeout=60, check=True)
            with zipfile.ZipFile(path) as archive:
                self.assertIsNone(archive.testzip())
                self.assertEqual(archive.read('desc.txt'), b'360 264 24\np 1 0 part0\np 0 0 part1\n')
                self.assertEqual(archive.namelist(), ['desc.txt'] + [
                    f'part{i//42}/{i:04d}.png' for i in range(84)])
                frames = []
                for info in archive.infolist():
                    self.assertEqual(info.compress_type, zipfile.ZIP_STORED)
                    if info.filename.endswith('.png'):
                        data = archive.read(info)
                        self.assertEqual(data[:8], b'\x89PNG\r\n\x1a\n')
                        self.assertEqual(struct.unpack('>IIBB', data[16:26]), (360, 264, 8, 2))
                        frames.append(hashlib.sha256(data).digest())
                # The introduction settles into the same motion as the loop.
                self.assertEqual(len(set(frames[:42])), 42)
                self.assertEqual(len(set(frames[42:])), 42)
                self.assertNotEqual(frames[41], frames[42])
                self.assertNotEqual(frames[-1], frames[42])
