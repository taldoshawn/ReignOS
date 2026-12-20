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
            with patch.object(v, "wait_visible_home") as visible:
                v.check_home("restore", original)
                visible.assert_called_once_with(v.component(original))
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
            with patch.object(v, "wait_visible_home") as visible:
                v.check_home("restore", original)
                visible.assert_called_once_with(v.component(original))
            out.assert_called_once_with("HOME resolvida e em foco", v.component(original))

    def test_old_frame_before_launcher(self):
        previous = v.ET.fromstring('<hierarchy><node package="org.reignos.monitor" /></hierarchy>')
        current = v.ET.fromstring('<hierarchy><node package="com.android.launcher3" /></hierarchy>')
        expected = "com.android.launcher3/.Launcher"
        with patch.object(v, "ui_trees", return_value=iter([previous, current])), \
                patch.object(v.time, "sleep"), patch.object(v, "wait_home") as focus:
            v.wait_visible_home(expected)
            focus.assert_called_once_with(expected, focus=True)

    def test_wrong_window_does_not_count_as_home(self):
        wrong = v.ET.fromstring('<hierarchy><node package="org.reignos.monitor" /></hierarchy>')
        with patch.object(v, "ui_trees", return_value=iter([wrong, v.ET.fromstring("<hierarchy/>")])):
            with self.assertRaises(RuntimeError):
                v.wait_visible_home("com.android.launcher3/.Launcher")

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


class ForegroundTests(unittest.TestCase):
    def test_exact_activity_in_shared_package(self):
        with patch.object(v, "shell", return_value="mCurrentFocus=Window{u0 org.reignos.monitor/.RootActivity}"):
            self.assertFalse(v.focused(v.MONITOR))
            self.assertTrue(v.focused(v.ROOT))

    def test_find_and_tap_dynamic_search(self):
        xml = v.ET.fromstring("""
        <hierarchy>
            <node package="other.app" resource-id="org.reignos.launcher:id/search"/>
            <node package="org.reignos.launcher" resource-id="org.reignos.launcher:id/search"
                  text="Buscar" bounds="[200,1720][600,1840]"/>
        </hierarchy>""")
        with patch.object(v, "ui_trees", return_value=[xml]), patch.object(v, "shell") as adb, \
                patch.object(v.time, "sleep"):
            v.tap(v.find("search"))
            adb.assert_called_once_with("input", "tap", "400", "1780")

    def test_root_screen_requires_disabled_status(self):
        with patch.object(v, "shell", return_value="Status: ok") as adb, \
                patch.object(v, "wait_activity"), patch.object(v, "capture") as capture, \
                patch.object(v, "find", side_effect=[None, RuntimeError("wrong status")]) as find:
            with self.assertRaisesRegex(RuntimeError, "wrong status"):
                v.launch_panel(v.ROOT, "Reign Root", "ReignRoot")
            adb.assert_called_once_with("am", "start", "-W", "-n", v.ROOT)
            find.assert_called_with(value="Acesso desativado", activity=v.ROOT)
            capture.assert_not_called()

    def test_memory_reports(self):
        sample = {"schema": 1, "source": "memory", "mem_total_kib": 4000,
                  "mem_available_kib": 2500, "estimated_unavailable_kib": 1500, "target_both": False}
        line = v.json.dumps(sample) + "\n"
        self.assertEqual(v.memory_samples(line * 3), [sample] * 3)
        for data in (line * 2, line * 4, line * 2 + v.json.dumps({**sample, "mem_available_kib": 33})):
            with self.assertRaises(RuntimeError):
                v.memory_samples(data)
        report = "TOTAL PSS:    36638       TOTAL RSS:  175244    TOTAL SWAP PSS: 0"
        self.assertEqual(v.process_totals(report), {"pss_kib": 36638, "rss_kib": 175244})
        for data in ("TOTAL PSS: 36638", "TOTAL PSS: 36,638 TOTAL RSS: 175244"):
            with self.assertRaises(RuntimeError):
                v.process_totals(data)

    def test_api35_order_and_game_filter(self):
        with patch.dict(v.os.environ, REIGN_API="35"), patch.object(v, "shell") as adb, \
                patch.object(v, "tap") as tap, patch.object(v, "find", side_effect=lambda *args, **kw: args), \
                patch.object(v, "capture") as capture, patch.object(v, "wait_activity"), \
                patch.object(v, "launch_panel") as panels:
            v.accessibility_flow()
            self.assertEqual([c.args[0] for c in capture.call_args_list],
                             ["ReignLauncher", "ReignGames", "ReignLauncherSearch", "ReignMonitor"])
            self.assertEqual([c.args[0] for c in tap.call_args_list],
                             [("games", "Jogos"), ("games", "Todos"), ("mode",),
                              ("search",), ("name", "Reign Monitor")])
            adb.assert_called_once_with("input", "text", "org.reignos.monitor")
            self.assertEqual([c.args[0] for c in panels.call_args_list], [v.ROOT, v.CONTROL])
