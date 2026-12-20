# SPDX-License-Identifier: Apache-2.0
"""Exercise the product selector without downloading or compiling Android."""
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory
import unittest


SCRIPT = Path(__file__).resolve().parents[1] / 'scripts/build-product.sh'


class ProductSelectionTests(unittest.TestCase):
    def setUp(self):
        temp = TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.top = Path(temp.name)
        self.build = self.write('vendor/reign/scripts/build-product.sh', SCRIPT.read_text())
        self.write('.repo/reign.xml', '<manifest/>')
        for file in ('sources.py', 'integrate.py', 'check-product-out.sh'):
            self.write('vendor/reign/scripts/' + file, 'exit 0' if file.endswith('.sh') else '')
        for tool in ('apksigner', 'aapt'):
            self.write('build-tools/35.0.0/' + tool, '').chmod(0o755)
        self.write('vendor/lineage/vars/aosp_target_release', 'aosp_target_release=cp2a\n')
        self.write('build/envsetup.sh', r"""
[[ -z "$TOP" && "$USE_LEFTOVERS" == 0 && -z "$TARGET_PRODUCT" ]] || return 1
export ANDROID_BUILD_TOP="$PWD"
breakfast() { touch unexpected-sync; return 1; }
check_product() {
    [[ "$1" == lineage_cf_phone_x86_64 && "$2" == cp2a && ! -e missing-product ]]
}
_lunch_meat() {
    export TARGET_PRODUCT="$1" TARGET_RELEASE="$2" TARGET_BUILD_VARIANT="$3"
    export ANDROID_PRODUCT_OUT="$PWD/out"
}
m() {
    echo "m $*" >> commands
    if [[ -z "$*" && -n "$TARGET_BOOTANIMATION" ]]; then
        mkdir -p out/product/media
        cp "$TARGET_BOOTANIMATION" out/product/media/bootanimation.zip || return 1
        if [[ -e swap-zip ]]; then echo invalid >> out/product/media/bootanimation.zip; fi
    fi
}
""")

    def write(self, name, data):
        file = self.top / name
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(data)
        return file

    def build_virtual(self, animation='0'):
        return subprocess.run(
            ['bash', self.build, 'virtual'], cwd=self.top, capture_output=True,
            env=dict(os.environ, ANDROID_HOME=str(self.top), TOP='/some/old/tree',
                     USE_LEFTOVERS='1', TARGET_PRODUCT='lineage_fogos',
                     REIGN_BOOT_ANIMATION=animation), timeout=60)

    def test_uses_verified_checkout(self):
        result = self.build_virtual()
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual((self.top / 'commands').read_text().splitlines(), [
            'm ReignLauncher ReignMonitor reignctl', 'm ', 'm target-files-package'])
        self.assertFalse((self.top / 'unexpected-sync').exists())

    def test_missing_product_stops_without_sync(self):
        self.write('missing-product', '')
        result = self.build_virtual()
        self.assertNotEqual(result.returncode, 0)
        self.assertFalse((self.top / 'commands').exists())
        self.assertFalse((self.top / 'unexpected-sync').exists())

    def test_boot_package_verified_before_target_files(self):
        self.write('vendor/reign/scripts/BootAnimation.java',
                   SCRIPT.with_name('BootAnimation.java').read_text())
        result = self.build_virtual('1')
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertTrue((self.top/'out/product/media/bootanimation.zip').is_file())
        (self.top/'commands').unlink()
        self.write('swap-zip', '')
        self.assertNotEqual(self.build_virtual('1').returncode, 0)
        self.assertNotIn('target-files-package', (self.top/'commands').read_text())

    def test_invalid_animation_option_aborts(self):
        self.assertNotEqual(self.build_virtual('yes').returncode, 0)
        self.assertFalse((self.top/'commands').exists())
