import importlib.util
from pathlib import Path
import unittest
from unittest.mock import patch

spec = importlib.util.spec_from_file_location(
    "virtual", Path(__file__).resolve().parents[1] / "packages/apps/ReignLauncher/tests/virtual.py")
v = importlib.util.module_from_spec(spec)
spec.loader.exec_module(v)


class HomeTests(unittest.TestCase):
    def test_component(self):
        self.assertEqual(v.component("com.home/.Main"), "com.home/com.home.Main")
        for value in ("No activity found", "android/.ResolverActivity", "x.a/.Home;exit", "a.b/."):
            with self.assertRaises(ValueError):
                v.component(value)

    def test_restore(self):
        original = "com.home/com.home.Main"
        with patch.object(v, "verify_device") as guard, patch.object(v, "shell") as adb:
            adb.side_effect = [v.REIGN, "Success", original, "", original,
                               "mCurrentFocus=Window{abcdef u0 com.home/.Main}"]
            v.check_home("restore", original)
            guard.assert_called_once()
            self.assertEqual(adb.call_args_list[1].args[-1], original)
            self.assertIn("KEYCODE_HOME", adb.call_args_list[3].args)

    def test_wrong_focus(self):
        with patch.object(v.time, "sleep"), patch.object(v, "resolve_home", return_value=v.component(v.REIGN)), \
                patch.object(v, "shell", return_value="mCurrentFocus=Window{u0 com.home/.Main}"):
            with self.assertRaises(RuntimeError):
                v.wait_home(v.REIGN, focus=True)

    def test_restore_during_role_transition(self):
        original = "com.android.launcher3/.uioverrides.QuickstepLauncher"
        chooser = "android/com.android.internal.app.ResolverActivity"
        resolved = "priority=0 preferredOrder=0\n" + original
        focus = "mCurrentFocus=Window{4a8e9ab u0 " + v.component(original) + "}"
        with patch.object(v, "verify_device"), patch.object(v.time, "sleep"), \
                patch.object(v, "shell") as adb, patch("builtins.print") as out:
            adb.side_effect = [v.REIGN, "Success", "", "No activity found", chooser, resolved, "",
                               resolved, "mCurrentFocus=Window{u0 " + chooser + "}",
                               resolved, "mCurrentFocus=null", resolved, focus]
            v.check_home("restore", original)
            out.assert_called_once_with("HOME resolvida e em foco", v.component(original))

    def test_permanent_chooser_fails(self):
        chooser = "android/com.android.internal.app.ResolverActivity"
        with patch.object(v.time, "sleep"), patch.object(v, "shell", return_value=chooser):
            with self.assertRaises(RuntimeError):
                v.wait_home(v.REIGN)

    def test_adb_failure_is_not_a_transition(self):
        with patch.object(v, "shell", side_effect=v.subprocess.CalledProcessError(1, "adb")):
            with self.assertRaises(v.subprocess.CalledProcessError):
                v.wait_home(v.REIGN)

    def test_guard(self):
        with patch.dict(v.os.environ, {}, clear=True), patch.object(v, "shell") as adb:
            with self.assertRaises(SystemExit):
                v.check_home("restore", "com.home/.Main")
            adb.assert_not_called()

    def test_temporary_setup_home(self):
        with patch.object(v, "verify_device"), patch.object(v.time, "sleep"), \
                patch.object(v, "shell", side_effect=["0", "1", "com.android.sdksetup/.DefaultActivity",
                                                      "1", "com.android.launcher3/.Launcher"]), \
                patch("builtins.print") as out:
            v.check_home("original")
            out.assert_called_once_with("com.android.launcher3/com.android.launcher3.Launcher")
