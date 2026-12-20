import unittest
from scripts import kernel


class KernelTest(unittest.TestCase):
    def test_parse(self):
        self.assertEqual(kernel.parse_config('CONFIG_PSI=y\n# CONFIG_KSU is not set\n'),
                         {"PSI": "y", "KSU": "n"})
        with self.assertRaises(ValueError):
            kernel.parse_config('CONFIG_PSI=y\nCONFIG_PSI=n')

    def test_admin(self):
        with self.assertRaises(ValueError):
            kernel.require({"KSU": "y"}, {})
        with self.assertRaises(ValueError):
            kernel.require({"SECURITY_SELINUX": "n"}, {"SECURITY_SELINUX": "y"})

    def test_reject_wrong_kernel(self):
        with self.assertRaises(ValueError):
            kernel.check_config("# Linux/x86 5.4.302 Kernel Configuration\n")
        with self.assertRaises(ValueError):
            kernel.verified(b"modified", "0" * 64, "config")

    def test_module_inventory(self):
        from scripts.kernel_report import names
        self.assertEqual(names("zram.ko\nwlan.ko\n"), {"zram.ko", "wlan.ko"})
        for text in ["", "zram.ko\nzram.ko", "../other.ko", "kernel.o"]:
            with self.assertRaises(ValueError):
                names(text)
