import unittest

from nova_tv_diagnostics import collect


class ReportTest(unittest.TestCase):
    def test_scoped_report_filters_unrelated_device_data(self):
        def shell(*args):
            if args[:2] == ("dumpsys", "package"):
                return "  versionName=1.2.3\n private=https://private.example/account\n"
            if args[:2] == ("cmd", "package"):
                return "dev.novatv.launcher/dev.plume.NovaHomeActivity\n"
            if args == ("wm", "size"):
                return "Physical size: 3840x2160\nOverride size: 1920x1080\n"
            return "private=https://private.example/account\n"
        report = collect(shell)
        self.assertEqual(["3840x2160", "1920x1080"], report["wm_size"])
        self.assertEqual("dev.novatv.launcher", report["home_package"])
        self.assertNotIn("private.example", str(report))
        self.assertIsNone(report["nova_resumed"])
        self.assertIsNone(report["reported_tuner_type_entries"])

    def test_unavailable_fields_remain_absent(self):
        report = collect(lambda *args: "")
        self.assertIsNone(report["ro.build.id"])
        self.assertIsNone(report["home_package"])
        self.assertEqual([], report["nova_pss_kib"])


if __name__ == "__main__":
    unittest.main()
