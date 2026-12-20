from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch
import xml.etree.ElementTree as ET

from scripts import sources


class SourcesTest(unittest.TestCase):
    def setUp(self):
        temp = TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.folder = Path(temp.name)
        for file in ("fogos.xml", "platform.xml"):
            (self.folder / file).write_bytes((sources.MANIFESTS / file).read_bytes())

    def test_lock(self):
        projects = sources.check(self.folder)
        self.assertEqual(len(projects), 317)
        self.assertEqual(projects["android"]["upstream"], sources.BRANCH)
        self.assertEqual(projects["device/motorola/fogos"]["name"],
                         "LineageOS/android_device_motorola_fogos")

    def test_bad_device_manifest(self):
        target = self.folder / "fogos.xml"
        initial = target.read_text()
        for field, value in (
            ("revision", "lineage-24.0"), ("upstream", "refs/heads/main"),
            ("name", "LineageOS/android_device_motorola_other"),
            ("remote", "aosp"), ("path", "../fogos"), ("groups", "all"),
        ):
            with self.subTest(field=field):
                root = ET.fromstring(initial)
                root[0].set(field, value)
                ET.ElementTree(root).write(target)
                with self.assertRaises(ValueError):
                    sources.check(self.folder)

    def test_duplicate_and_missing_paths(self):
        target = self.folder / "platform.xml"
        tree = ET.parse(target)
        root = tree.getroot()
        root.append(root[0])
        tree.write(target)
        with self.assertRaisesRegex(ValueError, "duplicado"):
            sources.check(self.folder)
        root.remove(root[0])
        root.remove(root[0])
        tree.write(target)
        with self.assertRaisesRegex(ValueError, "incompleta"):
            sources.check(self.folder)

    def test_changed_checkout(self):
        projects = sources.check()
        with patch("scripts.sources.subprocess.check_output", return_value="0" * 40):
            with self.assertRaisesRegex(ValueError, "HEAD"):
                sources.verify_tree(projects, self.folder)

    def test_unresolved_composition(self):
        target = self.folder / "composed.xml"
        target.write_text(
            '<manifest><remote name="github" fetch=".."/>'
            '<remote name="aosp" fetch="https://android.googlesource.com"/>'
            '<default remote="github"/><project name="LineageOS/android" '
            'path="android" revision="refs/heads/lineage-24.0"/></manifest>'
        )
        with self.assertRaisesRegex(ValueError, "divergente"):
            sources.verify(sources.check(), target)

    def test_detect_changes_without_overwriting_lock(self):
        projects = sources.check()
        before = projects["android"]["revision"]
        with patch("scripts.sources.query", return_value=(
            "LineageOS/android", {sources.BRANCH: "1" * 40}
        )):
            changes = sources.upstream(projects, {"android"})
        self.assertEqual(changes, [f"android: {before} -> " + "1" * 40])
        self.assertEqual(projects["android"]["revision"], before)

    def test_resolved_heads(self):
        import subprocess
        root = self.folder / "project"
        git = ["git", "-C", str(root)]
        subprocess.run(["git", "init", "-q", root], check=True)
        subprocess.run(git + ["-c", "user.name=Test", "-c", "user.email=test@example.invalid",
                              "-c", "commit.gpgSign=false", "commit", "-qm", "one", "--allow-empty"],
                       check=True)
        head = subprocess.check_output(git + ["rev-parse", "HEAD"], text=True).strip()
        subprocess.run(git + ["tag", "version"], check=True)
        xml = self.folder / "manifest.xml"
        xml.write_text('<manifest><remote name="aosp" revision="refs/tags/version"/>'
                       '<default remote="aosp"/><project name="project"/></manifest>')
        self.assertEqual(sources.full_heads(self.folder, xml), {"project": head})
        with self.assertRaisesRegex(ValueError, "ausente"):
            sources.checkout_revision(self.folder, "missing", head)
        with patch("scripts.sources.subprocess.check_output",
                   return_value=f"{root}\n{head}\n{'0' * 40}\n"):
            with self.assertRaisesRegex(ValueError, "divergente"):
                sources.checkout_revision(self.folder, "project", head)


if __name__ == "__main__":
    unittest.main()
