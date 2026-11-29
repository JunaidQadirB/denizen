#!/usr/bin/env python3
"""Record the machine and tool versions the benchmark ran on. Output: <out>/env.json"""
import argparse
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import common as C  # noqa: E402

ap = argparse.ArgumentParser()
ap.add_argument("--out", required=True)
a = ap.parse_args()
env = C.collect_env()
env["apks"] = {k: {"path": v, "bytes": Path(v).stat().st_size} for k, v in C.available_apks().items()}
C.write_json(Path(a.out) / "env.json", env)
print(f"[env] {env['hw_model']} {env['chip']} {env['ram_gb']} GB, macOS {env['macos']}, emulator {env['emulator_version']}")
