import unittest
from scripts.resume import pending


class Resume(unittest.TestCase):
    def test_known_active_and_unknown_failures(self):
        runs = [dict(status="in_progress", databaseId=101),
                dict(status="completed", conclusion="failure", databaseId=102),
                dict(status="completed", conclusion="success", databaseId=103),
                dict(status="completed", conclusion="cancelled", databaseId=104)]
        self.assertEqual([r["databaseId"] for _, r in pending(runs, "101 102")], [101, 104])

    def test_long_running_build_outside_history(self):
        import json
        from unittest.mock import patch
        from scripts.resume import actions

        active = dict(databaseId=1, status="in_progress", workflowName="kernel")

        def reply(*args):
            if "--workflow" in args:
                return json.dumps([active] if "kernel-config.yml" in args else [])
            if "in_progress" in args:
                return json.dumps([active, dict(active, databaseId=2)])
            return "[]"

        with patch("scripts.resume.command", side_effect=reply):
            self.assertEqual([r["databaseId"] for r in actions()], [1, 2])
