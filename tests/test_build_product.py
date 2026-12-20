# SPDX-License-Identifier: Apache-2.0
"""Exercise the product selector without downloading or compiling Android."""
import hashlib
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
        for name in ('BootAnimation.java', 'check_boot_animation.py'):
            self.write('vendor/reign/scripts/' + name, SCRIPT.with_name(name).read_text())
        self.write('.repo/reign.xml', '<manifest/>')
        for file in ('sources.py', 'integrate.py', 'check-product-out.sh'):
            self.write('vendor/reign/scripts/' + file, 'exit 0' if file.endswith('.sh') else '')
        for tool in ('apksigner', 'aapt'):
            self.write('build-tools/35.0.0/' + tool, '').chmod(0o755)
        # Only the default happy path needs to render a real animation.
        self.write('bin/java', '#!/bin/sh\nprintf fixture > "$3"\n').chmod(0o755)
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
    export ANDROID_PRODUCT_OUT="$PWD/out" TARGET_BUILD_TYPE=release
}
m() {
    echo "m $*" >> commands
    if [[ -z "$*" && -n "$TARGET_BOOTANIMATION" ]]; then
        mkdir -p out/product/media
        cp "$TARGET_BOOTANIMATION" out/product/media/bootanimation.zip || return 1
        ln -sf bootanimation.zip out/product/media/bootanimation-dark.zip || return 1
        case "$FAULT" in
            swap-zip) echo invalid >> out/product/media/bootanimation.zip ;;
            swap-link) ln -sf other.zip out/product/media/bootanimation-dark.zip ;;
            swap-both) echo invalid >> "$TARGET_BOOTANIMATION"
                cp "$TARGET_BOOTANIMATION" out/product/media/bootanimation.zip ;;
        esac
    elif [[ "$*" == target-files-package && -n "$TARGET_BOOTANIMATION" ]]; then
        python3 package.py
    fi
}
""")
        self.write('package.py', r"""
import os
from pathlib import Path
import stat
import zipfile

fault = os.environ['FAULT']
product = os.environ['TARGET_PRODUCT']
target = Path('out/obj/PACKAGING/target_files_intermediates') / (product + '-target_files.zip')
target.parent.mkdir(parents=True, exist_ok=True)
source = Path('out/product/media/bootanimation.zip')
with zipfile.ZipFile(target, 'w', zipfile.ZIP_DEFLATED) as package:
    data = source.read_bytes()
    name = 'PRODUCT/media/bootanimation.zip'
    package.writestr(name, b'corrupt' if fault == 'target-zip' else data)
    if fault == 'duplicate':
        package.writestr(name, data)
    link = zipfile.ZipInfo('PRODUCT/media/bootanimation-dark.zip')
    if fault != 'regular':
        link.external_attr = (stat.S_IFLNK | 0o777) << 16
    if fault != 'missing-link':
        package.writestr(link, b'other.zip' if fault == 'target-link' else b'bootanimation.zip')
if fault == 'late-swap':
    source.write_bytes(b'changed during packaging')
if fault == 'stale':
    target.rename(target.with_name('lineage_fogos-target_files.zip'))
""")

    def write(self, name, data):
        file = self.top / name
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(data)
        return file

    def build_virtual(self, animation=None, fault=''):
        env = dict(os.environ, ANDROID_HOME=str(self.top), TOP='/some/old/tree',
                   USE_LEFTOVERS='1', TARGET_PRODUCT='lineage_fogos', FAULT=fault,
                   TARGET_BOOTANIMATION='untrusted-old-input',
                   PATH=str(self.top / 'bin') + os.pathsep + os.environ['PATH'])
        if animation is None:
            env.pop('REIGN_BOOT_ANIMATION', None)
        else:
            env['REIGN_BOOT_ANIMATION'] = animation
        return subprocess.run(['bash', self.build, 'virtual'], cwd=self.top, capture_output=True,
                              env=env, timeout=60)

    def test_uses_verified_checkout_and_generates_animation_by_default(self):
        (self.top / 'bin/java').unlink()
        result = self.build_virtual()
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual((self.top / 'commands').read_text().splitlines(), [
            'm ReignLauncher ReignMonitor reignctl', 'm ', 'm target-files-package'])
        self.assertFalse((self.top / 'unexpected-sync').exists())
        installed = self.top / 'out/product/media/bootanimation.zip'
        digest = hashlib.sha256(installed.read_bytes()).hexdigest()
        evidence, = self.top.glob('.repo/reign-check.*/animation.sha256')
        self.assertEqual(evidence.read_text().split()[0], digest)

    def test_explicit_fallback_clears_inherited_override(self):
        result = self.build_virtual('0')
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertFalse((self.top / 'vendor/reign/out').exists())
        self.assertIn('m target-files-package', (self.top / 'commands').read_text())

    def test_missing_product_stops_without_sync(self):
        self.write('missing-product', '')
        result = self.build_virtual()
        self.assertNotEqual(result.returncode, 0)
        self.assertFalse((self.top / 'commands').exists())
        self.assertFalse((self.top / 'unexpected-sync').exists())

    def test_product_verified_before_target_files(self):
        for fault in ('swap-zip', 'swap-link', 'swap-both'):
            with self.subTest(fault=fault):
                result = self.build_virtual('1', fault)
                self.assertNotEqual(result.returncode, 0)
                self.assertNotIn('target-files-package', (self.top / 'commands').read_text())

    def test_invalid_target_files_or_late_change_blocks_success(self):
        for fault in ('target-zip', 'target-link', 'missing-link', 'regular', 'duplicate',
                      'late-swap', 'stale'):
            with self.subTest(fault=fault):
                result = self.build_virtual(fault=fault)
                self.assertNotEqual(result.returncode, 0)
                self.assertIn(b'Falha ao verificar', result.stderr)
                self.assertNotIn(b'Produto de engenharia', result.stdout)

    def test_invalid_animation_option_aborts(self):
        for value in ('yes', ''):
            self.assertEqual(self.build_virtual(value).returncode, 2)
        self.assertFalse((self.top / 'commands').exists())
