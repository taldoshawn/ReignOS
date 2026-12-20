import unittest
from scripts.resume import pending


class Resume(unittest.TestCase):
    def test_known_active_and_unknown_failures(self):
        runs = [dict(status="in_progress", databaseId=101),
                dict(status="completed", conclusion="failure", databaseId=102),
                dict(status="completed", conclusion="success", databaseId=103),
                dict(status="completed", conclusion="cancelled", databaseId=104)]
        self.assertEqual([r["databaseId"] for _, r in pending(runs, "101 102")], [101, 104])
