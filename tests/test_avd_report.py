import unittest
from scripts.avd_report import samples


class SampleChecks(unittest.TestCase):
    def setUp(self):
        self.rows = [dict(schema=1, source='memory', mem_free_kib=1024,
                          mem_total_kib=2_929_687, mem_available_kib=1_953_125,
                          estimated_unavailable_kib=976_562, unix_ms=i*1000,
                          target_available_2gb=True, target_unavailable_1gb=True,
                          target_both=True) for i in range(3)]

    def test_decimal_boundary(self):
        self.assertEqual(samples(self.rows)['mem_available_kib'], 1_953_125)

    def test_rounded_false_positive(self):
        self.rows[1].update(mem_available_kib=1_953_124, estimated_unavailable_kib=976_563)
        with self.assertRaises(ValueError):
            samples(self.rows)
        self.rows[1].update(target_both=False, target_available_2gb=False, target_unavailable_1gb=False)
        self.assertEqual(samples(self.rows)['estimated_unavailable_kib'], 976_562)

    def test_duplicate_or_incomplete(self):
        with self.assertRaises(ValueError):
            samples(self.rows[:2])
        with self.assertRaises(ValueError):
            samples(self.rows[::-1])
