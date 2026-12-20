# SPDX-License-Identifier: Apache-2.0
import hashlib
from pathlib import Path
import re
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
            subprocess.run(['java', '-Xmx256m', '-Djava.awt.headless=true', ROOT/'scripts/BootAnimation.java', path],
                           timeout=80, check=True)
            with zipfile.ZipFile(path) as archive:
                self.assertIsNone(archive.testzip())
                self.assertEqual(archive.read('desc.txt'), b'432 352 30\np 1 0 part0\np 0 0 part1\n')
                names = ['desc.txt']
                for part, start, count in [(0, 0, 90), (1, 90, 54)]:
                    offsets = f'part{part}/trim.txt'
                    lines = archive.read(offsets).decode('ascii').splitlines()
                    self.assertEqual(len(lines), count)
                    frames, pixels = [], 0
                    for i, line in enumerate(lines, start):
                        match = re.fullmatch(r'(\d+)x(\d+)\+(\d+)\+(\d+)', line)
                        self.assertIsNotNone(match)
                        w, h, x, y = map(int, match.groups())
                        self.assertEqual((w | h | x | y) % 4, 0)
                        self.assertTrue(0 < w <= 432-x and 0 < h <= 352-y)
                        pixels += w*h
                        name = f'part{part}/{i:04d}.png'
                        names.append(name)
                        data = archive.read(name)
                        self.assertEqual(data[:8], b'\x89PNG\r\n\x1a\n')
                        self.assertEqual(struct.unpack('>IIBB', data[16:26]), (w, h, 8, 2))
                        frames.append(hashlib.sha256(data).digest())
                    self.assertGreaterEqual(len(set(frames)), count-5)
                    if part == 1:
                        self.assertNotEqual(frames[-1], frames[0])
                        # Compare raw pixel count only. GPU allocations may differ.
                        self.assertLess(pixels, 42*360*264)
                    names.append(offsets)
                self.assertEqual(archive.namelist(), names)
                self.assertTrue(all(i.compress_type == zipfile.ZIP_STORED for i in archive.infolist()))
