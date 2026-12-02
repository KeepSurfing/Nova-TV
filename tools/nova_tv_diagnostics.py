"""Read selected Android TV metrics from one already authorized ADB device."""
import argparse
import json
import re
import subprocess
import sys

NOVA = "dev.novatv.launcher"
PACKAGES = [NOVA, "com.netflix.ninja", "com.amazon.amazonvideo.livingroom",
            "com.disney.disneyplus", "fr.tf1.mytf1", "fr.m6.m6replay", "tv.molotov.app",
            "com.canal.android.canal", "com.nbaimd.gametime.nba2011", "com.google.android.youtube.tv"]


def run(args):
    try:
        p = subprocess.run(args, stdin=subprocess.DEVNULL, capture_output=True, timeout=15,
                           encoding="utf-8", errors="replace", check=False)
    except (OSError, subprocess.TimeoutExpired):
        return ""
    return p.stdout if p.returncode == 0 else ""


def extract(pattern, data):
    return [match.group(1) for match in re.finditer(pattern, data, re.MULTILINE)][:32]


def collect(shell):
    report = {}
    for prop in ("ro.product.manufacturer", "ro.product.model", "ro.build.version.release",
                 "ro.build.version.sdk", "ro.build.id", "ro.build.version.security_patch"):
        value = shell("getprop", prop).strip()
        report[prop] = value if re.fullmatch(r"[\w. +()-]{1,80}", value) else None
    for cmd in ("size", "density"):
        report["wm_" + cmd] = extract(r"^(?:Physical|Override) (?:size|density): ([0-9]+(?:x[0-9]+)?)\s*$", shell("wm", cmd))
    display = shell("dumpsys", "display")
    report["display_modes"] = extract(r"\b(width=\d{2,5}, height=\d{2,5}, fps=[\d.]{1,10})", display)
    report["display_window"] = extract(r"\b(cur=\d+x\d+ app=\d+x\d+)", shell("dumpsys", "window", "displays"))
    report["nova_pss_kib"] = extract(r"TOTAL PSS:\s*(\d+)", shell("dumpsys", "meminfo", NOVA))
    gfx = shell("dumpsys", "gfxinfo", NOVA)
    for label in ("Total frames rendered", "Janky frames"):
        report[label] = extract(r"^" + label + r":\s*(\d+)", gfx)
    activity = shell("dumpsys", "activity", "activities", NOVA)
    report["nova_resumed"] = (any(NOVA + "/" in line and "ResumedActivity" in line for line in activity.splitlines())
                              if "ACTIVITY MANAGER" in activity else None)
    home = shell("cmd", "package", "resolve-activity", "--brief", "-a", "android.intent.action.MAIN",
                 "-c", "android.intent.category.HOME")
    report["home_package"] = next(iter(extract(r"^([a-zA-Z][\w.]*)/[\w.$]+\s*$", home)), None)
    inputs = shell("dumpsys", "tv_input")
    report["reported_tuner_type_entries"] = (len(re.findall(r"\btype[:=]\s*(?:TUNER|0)\b", inputs))
                                              if "TV INPUT" in inputs.upper() else None)
    report["visible_versions"] = {}
    for pkg in PACKAGES:
        report["visible_versions"][pkg] = next(iter(extract(r"^\s*versionName=([\w.+()-]{1,64})\s*$",
                                                            shell("dumpsys", "package", pkg))), None)
    return report


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--adb", default="adb")
    parser.add_argument("--serial", help="Choose one previously authorized Android TV")
    parser.add_argument("--authorized-tv", action="store_true", required=True,
                        help="Confirm that this TV is yours or explicitly authorized for diagnostics")
    args = parser.parse_args()
    devices = [line.split()[0] for line in run([args.adb, "devices"]).splitlines()
               if len(line.split()) == 2 and line.split()[1] == "device"]
    serial = args.serial or (devices[0] if len(devices) == 1 else None)
    if serial not in devices:
        parser.exit(2, "Select a single connected and authorized TV with --serial.\n")
    shell = lambda *command: run([args.adb, "-s", serial, "shell", *command])
    if "feature:android.software.leanback" not in shell("pm", "list", "features"):
        parser.exit(2, "Android TV feature unavailable. No report collected.\n")
    json.dump(collect(shell), sys.stdout, ensure_ascii=True, indent=2)
    print()


if __name__ == "__main__":
    main()
