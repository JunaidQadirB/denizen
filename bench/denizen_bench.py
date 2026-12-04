#!/usr/bin/env python3
"""denizen side of the benchmark.

For every APK, N times each:
  cold  fresh app folder (DENIZEN_APPS_DIR/<pkg> wiped): unpack + launch, until "first frame presented"
  warm  app folder already unpacked: launch, first frame, 10 s idle, then memory and 5 s CPU, then SIGTERM
Output: <out>/denizen/<label>/{cold,warm}-<n>.{json,log}
"""
import argparse
import os
import shutil
import signal
import subprocess
import sys
import threading
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import common as C  # noqa: E402

FIRST_FRAME = "first frame presented at"


def safe_apps_dir() -> Path:
    d = Path(C.DENIZEN_APPS_DIR).resolve()
    real = (C.DENIZEN_SUPPORT / "apps").resolve()
    if d == real or real in d.parents or d == Path.home():
        raise SystemExit(f"refusing to use {d} as DENIZEN_APPS_DIR: that is where real installed apps keep data")
    return d


def run_once(label, apk, pkg, kind, idx, out_dir, apps_dir, idle_s=10, cpu_window=5, measure=True):
    rec = {"label": label, "kind": kind, "run": idx, "quiet": C.wait_quiet()}
    if kind == "cold":
        target = apps_dir / pkg
        if target.exists():
            shutil.rmtree(target)

    env = dict(os.environ, DENIZEN_APPS_DIR=str(apps_dir))
    log_path = out_dir / f"{kind}-{idx}.log"
    lines, marks = [], {}
    lock = threading.Lock()

    t0 = time.perf_counter()
    p = subprocess.Popen([C.DENIZEN_BIN, "run", apk], env=env, stdout=subprocess.DEVNULL,
                         stderr=subprocess.PIPE, text=True, bufsize=1)

    def reader():
        for line in p.stderr:
            t = time.perf_counter() - t0
            with lock:
                lines.append(f"{t * 1000:9.1f}  {line.rstrip()}")
                if FIRST_FRAME in line and "first_frame" not in marks:
                    marks["first_frame"] = t
                    marks["host_ms"] = float(line.split(FIRST_FRAME)[1].split("ms")[0])
                if "BENCH done" in line:
                    marks["bench_done"] = t

    th = threading.Thread(target=reader, daemon=True)
    th.start()

    def wait_for(key, timeout):
        end = time.time() + timeout
        while time.time() < end:
            with lock:
                if key in marks:
                    return True
            if p.poll() is not None:
                return key in marks
            time.sleep(0.01)
        return key in marks

    try:
        if not wait_for("first_frame", 90):
            rec["error"] = "no first frame within 90 s" if p.poll() is None else f"exited early rc={p.returncode}"
        else:
            rec["wall_ms"] = round(marks["first_frame"] * 1000, 1)
            rec["host_ms"] = marks["host_ms"]
            rec["pre_host_ms"] = round(rec["wall_ms"] - rec["host_ms"], 1)  # CLI probe/unpack + exec + dyld

            if measure:
                if label == C.BENCH_LABEL:
                    if not wait_for("bench_done", 120):
                        rec["bench_error"] = "BENCH done not seen within 120 s"
                time.sleep(idle_s)
                pids = C.descendants(p.pid)
                rec["pids"] = pids
                rec["rss_kb"] = C.rss_kb(pids)
                rec["footprint_bytes"] = C.footprint_bytes(pids)
                rec["cpu_pct_5s"] = C.cpu_percent(lambda: C.descendants(p.pid), cpu_window)
            else:
                time.sleep(1.5)
    finally:
        if p.poll() is None:
            p.send_signal(signal.SIGTERM)
            try:
                p.wait(timeout=15)
            except subprocess.TimeoutExpired:
                p.kill()
                rec["needed_sigkill"] = True
        th.join(timeout=3)

    with lock:
        text = "\n".join(lines)
    log_path.write_text(text + "\n")
    rec["renderer"] = "impeller" if "Using the Impeller rendering backend" in text else (
        "skia" if "Skia" in text else "skia(default)")
    rec["substituted"] = next((l.split("substituted:")[1].strip() for l in lines if "substituted:" in l), None)
    bench, done = C.parse_bench(text)
    if bench:
        rec["bench"] = bench
        rec["bench_done"] = done
    rec["apps_dir_kb"] = int(C.sh(["du", "-sk", str(apps_dir / pkg)])[1].split()[0]) if (apps_dir / pkg).exists() else None
    C.write_json(out_dir / f"{kind}-{idx}.json", rec)
    return rec


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", required=True)
    ap.add_argument("--runs", type=int, default=3)
    ap.add_argument("--only", nargs="*", help="labels to run")
    a = ap.parse_args()

    apps_dir = safe_apps_dir()
    apps_dir.mkdir(parents=True, exist_ok=True)
    out = Path(a.out) / "denizen"
    if not os.path.exists(C.DENIZEN_BIN):
        raise SystemExit(f"denizen binary not found: {C.DENIZEN_BIN} (swift build -c release)")

    already = C.sh(["pgrep", "-f", "denizen-host --aot"])[1].split()
    if already:
        print(f"[denizen] note: {len(already)} other denizen-host process(es) already running; they are left alone: {already}")

    apks = C.available_apks()
    for label, apk in apks.items():
        if a.only and label not in a.only:
            continue
        pkg, _ = C.apk_identity(apk)
        d = out / label
        d.mkdir(parents=True, exist_ok=True)
        print(f"[denizen] {label} ({pkg})")
        C.write_json(d / "meta.json", {"label": label, "apk": apk, "package": pkg, "apk_bytes": os.path.getsize(apk)})
        for i in range(1, a.runs + 1):
            r = run_once(label, apk, pkg, "cold", i, d, apps_dir, measure=False)
            print(f"  cold {i}: wall {r.get('wall_ms')} ms, host {r.get('host_ms')} ms {r.get('error', '')}")
        for i in range(1, a.runs + 1):
            r = run_once(label, apk, pkg, "warm", i, d, apps_dir)
            print(f"  warm {i}: wall {r.get('wall_ms')} ms, host {r.get('host_ms')} ms, rss {r.get('rss_kb')} KB, "
                  f"footprint {r.get('footprint_bytes')}, cpu {r.get('cpu_pct_5s')}% {r.get('error', '')}")


if __name__ == "__main__":
    main()
