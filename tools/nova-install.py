"""Install a locally built NOVA APK on one explicitly named Android TV. No system settings are changed."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys

PACKAGE = "dev.novatv.launcher"


def sdk_tool(name, sdk, folder):
    binary = name + (".exe" if os.name == "nt" else "")
    found = shutil.which(binary)
    if found:
        return found
    if sdk:
        root = Path(sdk)
        if folder == "build-tools":
            candidates = sorted((root / folder).glob("*/" + binary), reverse=True)
            if candidates:
                return str(candidates[0])
        elif (root / folder / binary).is_file():
            return str(root / folder / binary)
    raise ValueError(f"Set ANDROID_HOME or place {name} on PATH.")


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--serial", required=True)
    p.add_argument("--dry-run", action="store_true")
    p.add_argument("apk", type=Path)
    args = p.parse_args()
    apk = args.apk.resolve(strict=True)
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    aapt = sdk_tool("aapt2", sdk, "build-tools")
    identity = subprocess.check_output([aapt, "dump", "packagename", str(apk)], text=True).strip()
    if identity != PACKAGE:
        raise ValueError("The APK must have NOVA's application ID.")
    adb = [sdk_tool("adb", sdk, "platform-tools"), "-s", args.serial]
    def read(*cmd):
        return subprocess.check_output(adb + list(cmd), text=True, timeout=15).strip()
    if read("get-state") != "device":
        raise ValueError("Authorize the selected device first.")
    if int(read("shell", "getprop", "ro.build.version.sdk")) < 26 or "feature:android.software.leanback" not in read("shell", "pm", "list", "features").splitlines():
        raise ValueError("An Android TV device on API 26 or higher is required.")
    command = adb + ["install", "-r", str(apk)]
    print(subprocess.list2cmdline(command), flush=True)
    if not args.dry_run:
        subprocess.run(command, check=True)


if __name__ == "__main__":
    try:
        main()
    except (ValueError, OSError, subprocess.SubprocessError) as exc:
        sys.exit(str(exc))
