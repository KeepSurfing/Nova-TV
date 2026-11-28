"""Package-only installer regression checks; no device or SDK is required."""
import importlib.util
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

spec = importlib.util.spec_from_file_location("nova_install", Path(__file__).with_name("nova-install.py"))
installer = importlib.util.module_from_spec(spec)
spec.loader.exec_module(installer)


class InstallerTest(unittest.TestCase):
    def invoke(self, dry=False, identity=installer.PACKAGE, leanback=True):
        with tempfile.TemporaryDirectory() as folder:
            apk = Path(folder) / "nova.apk"
            apk.touch()
            args = ["nova-install", "--serial", "sample-tv", str(apk)] + (["--dry-run"] if dry else [])
            replies = [identity, "device", "34", "feature:android.software.leanback" if leanback else ""]
            with patch.object(sys, "argv", args), patch.object(installer, "sdk_tool", side_effect=["aapt2", "adb"]), \
                    patch.object(installer.subprocess, "check_output", side_effect=replies), patch.object(installer.subprocess, "run") as install:
                try:
                    installer.main()
                finally:
                    if dry or identity != installer.PACKAGE or not leanback:
                        install.assert_not_called()
                    else:
                        install.assert_called_once_with(["adb", "-s", "sample-tv", "install", "-r", str(apk.resolve())], check=True)

    def test_dry_run(self):
        self.invoke(dry=True)

    def test_package_only(self):
        self.invoke()

    def test_wrong_apk(self):
        with self.assertRaises(ValueError):
            self.invoke(identity="dev.plume")

    def test_non_tv(self):
        with self.assertRaises(ValueError):
            self.invoke(leanback=False)


if __name__ == "__main__":
    unittest.main()
