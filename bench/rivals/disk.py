#!/usr/bin/env python3
"""Disk used by each runtime and by the test apps under it: `du -sk` (allocated blocks) of every place it writes.

  disk.py <results-dir>     writes <results-dir>/disk.json

Only paths that exist are measured; a missing one is listed with kb = null. The MacLauncher user-data
directory and the BlueStacks data paths are read from environment variables (see docs/RIVALS.md).
"""
import json
import os
import subprocess
import sys
from pathlib import Path

HOME = Path.home()
ROOT = Path(os.environ.get("RIVALS_ROOT", "/Volumes/denizen-src/rivals"))
SUPPORT = HOME / "Library/Application Support/Denizen"
MACAPK_APPS = ["DadosD", "Mindful-Attention-Awareness-Scale", "BmiCalc", "Clean-Timer", "material_3_demo", "wonders"]
MACAPK_PKGS = ["com.tmendes.dadosd", "biz.binarysolutions.mindfulscale", "com.ei.bmicalc", "com.mzhang.cleantimer",
               "dev.aomcompat.material_3_demo", "dev.aomcompat.wonders"]


def du_kb(paths):
    paths = [str(p) for p in paths if Path(p).exists() or Path(p).is_symlink()]
    if not paths:
        return None
    # -P: do not follow symlinks (Mac.apk app bundles link into the shared runtime and data folders)
    out = subprocess.run(["du", "-skP", *paths], capture_output=True, text=True).stdout
    return sum(int(line.split()[0]) for line in out.splitlines() if line.strip())


def items():
    ml = Path(os.environ.get("MLAUNCHER_HOME", ROOT / "maclauncher"))
    rows = [
        ("denizen", "Java lane runtime (ART, framework, boot image)", [SUPPORT / "art"]),
        ("denizen", "Flutter runtime (engine + host)", [SUPPORT / "runtime"]),
        ("denizen", "Library substitutes (TFLite, llama.cpp)", [SUPPORT / "substitutes"]),
        ("denizen", "4 Java apps: odex/vdex made at install", [ROOT / "apks/oat"]),
        ("denizen", "4 Java apps: app data after the runs", [ROOT / "work/denizen-apps"]),
        ("denizen", "2 Flutter apps: unpacked bundles", [ROOT / "work/denizen-flutter-apps"]),
        ("Mac.apk", "Mac.apk.app (control panel, ships a runtime copy)", [Path("/Applications/Mac.apk.app")]),
        ("Mac.apk", "Shared runtime (installed from the app)", [HOME / "Library/Application Support/Mac.apk"]),
        ("Mac.apk", "6 app bundles in /Applications", [Path("/Applications") / f"{a}.app" for a in MACAPK_APPS]),
        ("Mac.apk", "6 apps: data and converted code", [HOME / "Library/Application Support/MacApk" / p for p in MACAPK_PKGS]),
        ("MacLauncher", "MacLauncher.app", [ml / "app/MacLauncher.app"]),
        ("MacLauncher", "User data: runtimes, Java, system image, apps", [ml / "userdata"]),
        ("BlueStacks Air", "BlueStacks.app", [Path("/Applications/BlueStacks.app")]),
        ("BlueStacks Air", "Data (VM disk images, settings)", [HOME / "Library/BlueStacks"]),
    ]
    return [{"runtime": r, "label": f"{r}: {label}", "paths": [str(p) for p in ps], "kb": du_kb(ps)} for r, label, ps in rows]


def main():
    out = Path(sys.argv[1])
    data = items()
    (out / "disk.json").write_text(json.dumps(data, indent=1) + "\n")
    for d in data:
        print(f"{d['label']}: {'–' if d['kb'] is None else round(d['kb'] / 1024)} MB")


if __name__ == "__main__":
    main()
