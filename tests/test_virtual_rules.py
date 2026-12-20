import importlib.util
from pathlib import Path
import unittest
from unittest.mock import patch

spec = importlib.util.spec_from_file_location(
    "virtual", Path(__file__).resolve().parents[1] / "packages/apps/ReignLauncher/tests/virtual.py")
v = importlib.util.module_from_spec(spec)
spec.loader.exec_module(v)


class RuleTests(unittest.TestCase):
    def test_only_disposable_api35(self):
        with patch.object(v, "verify_device") as guard, patch.object(v, "shell") as adb, \
                patch.object(v.secrets, "randbelow") as pin:
            for api, control in (("37", "false"), ("35", "true"), ("35", "false")):
                with patch.dict(v.os.environ, REIGN_API=api, REIGN_CONTROL=control):
                    adb.return_value = "37"
                    with self.assertRaises(RuntimeError):
                        v.credential_flow("original")
            self.assertEqual(guard.call_count, 3)
            pin.assert_not_called()

    def test_private_failure_does_not_log_command_or_output(self):
        marker = "test-only"
        with patch.object(v.subprocess, "run") as run:
            run.return_value = v.subprocess.CompletedProcess([], 1, marker.encode(), marker.encode())
            with self.assertRaises(RuntimeError) as error:
                v.private_command(marker)
            self.assertNotIn(marker, str(error.exception))
            self.assertNotIn(marker, str(run.call_args.args))
            self.assertTrue(run.call_args.kwargs["capture_output"])

    def test_prompt_requires_expected_secure_focused_field_and_action(self):
        for package, field, window in (
                ("com.android.settings", "password_entry",
                 "com.android.settings/.password.ConfirmLockPassword"),
                ("com.android.systemui", "lockPassword", "BiometricPrompt")):
            tree = v.ET.fromstring(f"""
                <hierarchy>
                    <node package="{package}" text="edit target"/>
                    <node package="{package}" resource-id="{package}:id/{field}"
                          text="" enabled="true" focused="true" password="true"/>
                </hierarchy>""")
            focus = ("mCurrentFocus=Window{aa u0 " + window + "}\n"
                     "mFocusedApp=ActivityRecord{aa u0 com.android.settings/"
                     ".password.ConfirmDeviceCredentialActivity t9}")
            with patch.object(v, "ui_trees", return_value=[tree]), patch.object(v, "shell") as adb:
                adb.return_value = focus
                v.credential_prompt("edit target")
                with self.assertRaises(RuntimeError):
                    v.credential_prompt("other target")
                adb.return_value = focus.replace(window, window + "Fake")
                with self.assertRaises(RuntimeError):
                    v.credential_prompt("edit target")
                adb.return_value = focus
                for key, wrong in (("password", "false"), ("focused", "false"),
                                   ("package", "other"), ("resource-id", "other"), ("text", "x")):
                    old = tree[1].get(key)
                    tree[1].set(key, wrong)
                    with self.assertRaises(RuntimeError):
                        v.credential_prompt("edit target")
                    tree[1].set(key, old)

    def test_failed_challenge_never_sends_input(self):
        with patch.object(v, "tap"), patch.object(v, "rule_detail"), \
                patch.object(v, "credential_prompt", side_effect=RuntimeError), \
                patch.object(v, "private_command") as private:
            with self.assertRaises(RuntimeError):
                v.confirm_rule("com.android.test", "test-only")
            private.assert_not_called()

    def test_failure_still_restores_temporary_state(self):
        with patch.dict(v.os.environ, REIGN_API="35", REIGN_CONTROL="false"), \
                patch.object(v, "verify_device"), patch.object(v, "wait_home") as home, \
                patch.object(v, "shell", side_effect=["35", "0", "", "null", "", "", ""]) as adb, \
                patch.object(v, "root_screen"), patch.object(v, "private_command") as private, \
                patch.object(v.secrets, "randbelow", return_value=0), \
                patch.object(v, "test_rules", side_effect=RuntimeError("challenge failed")):
            with self.assertRaisesRegex(RuntimeError, "challenge failed"):
                v.credential_flow("original")
            self.assertTrue(private.call_args_list[0].args[0].startswith("locksettings set-pin"))
            self.assertTrue(private.call_args_list[1].args[0].startswith("locksettings clear"))
            self.assertEqual(adb.call_args_list[-2].args, ("settings", "delete", "global",
                                                         "development_settings_enabled"))
            home.assert_called_with("original", focus=True)
