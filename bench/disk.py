#!/usr/bin/env python3
"""Disk footprint: denizen runtime + per-app folders vs the emulator's binaries, system image and AVD.
Run after denizen_bench.py (so DENIZEN_APPS_DIR holds the unpacked benchmark apps). Output: <out>/disk.json"""
import argparse
import os
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import common as C  # noqa: E402


def du_kb(path):
    p = Path(path)
    if not p.exists():
        return None
    rc, out = C.sh(["du", "-sk", str(p)], timeout=300)
    return int(out.split()[0]) if out.strip() else None


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", required=True)
    a = ap.parse_args()

    res = {"unit": "KiB (du -sk, allocated blocks)", "denizen": {}, "emulator": {}}
    rt = C.DENIZEN_SUPPORT / "runtime"
    res["denizen"]["runtime_dirs"] = {p.name: du_kb(p) for p in sorted(rt.glob("*"))} if rt.exists() else {}
    res["denizen"]["runtime_total"] = du_kb(rt)
    res["denizen"]["substitutes"] = du_kb(C.DENIZEN_SUPPORT / "substitutes")
    res["denizen"]["cli_binary"] = du_kb(os.path.realpath(C.DENIZEN_BIN))
    apps = Path(C.DENIZEN_APPS_DIR)
    res["denizen"]["per_app"] = {}
    for label, apk in C.available_apks().items():
        pkg, _ = C.apk_identity(apk)
        res["denizen"]["per_app"][label] = {"package": pkg, "apk_bytes": os.path.getsize(apk),
                                        "unpacked_kb": du_kb(apps / pkg)}

    avd = C.HOME / ".android/avd" / f"{C.AVD}.avd"
    sysdir = None
    cfg = avd / "config.ini"
    if cfg.exists():
        for line in cfg.read_text().splitlines():
            if line.startswith("image.sysdir.1"):
                sysdir = C.SDK / line.split("=", 1)[1].strip()
    res["emulator"]["emulator_dir"] = du_kb(C.SDK / "emulator")
    res["emulator"]["system_image"] = du_kb(sysdir) if sysdir else None
    res["emulator"]["system_image_path"] = str(sysdir) if sysdir else None
    res["emulator"]["avd_total"] = du_kb(avd)
    res["emulator"]["avd_snapshots"] = du_kb(avd / "snapshots")
    res["emulator"]["avd_userdata"] = du_kb(avd / "userdata-qemu.img.qcow2")
    res["emulator"]["note"] = ("AVD size is whatever this AVD has accumulated (userdata, snapshots); a fresh AVD is smaller. "
                               "Per-app guest sizes (installed code dir) are in emu/<label>/meta.json.")
    C.write_json(Path(a.out) / "disk.json", res)
    print(f"[disk] denizen runtime {res['denizen']['runtime_total']} KiB; emulator dir {res['emulator']['emulator_dir']} KiB, "
          f"system image {res['emulator']['system_image']} KiB, AVD {res['emulator']['avd_total']} KiB")


if __name__ == "__main__":
    main()
