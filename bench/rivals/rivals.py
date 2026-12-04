#!/usr/bin/env python3
"""Rivals benchmark: the same apps and metrics on denizen and on the other ways to run Android apps on a Mac.

One external clock and one memory reader for every runtime (bench/rivals/probe.swift), so no number depends on
a runtime's own logging. Standard library only.

  rivals.py run --rival <name> --app <label> [--runs 3] [--out DIR]
  rivals.py disk [--out DIR]

Per run (after one untimed warm-up launch, which is recorded separately as the first launch):
  1. wait for the Mac to be mostly idle (other work shares it); record load average and CPU idle
  2. spawn the app's own executable; t0 = just before spawn (time.time())
  3. probe watch: first on-screen window owned by the runtime's processes, then window captures for SETTLE s
       first_window_ms       t0 -> first window of at least 120x120 pt on screen (CGWindowList, 5 ms poll)
       visually_complete_ms  t0 -> first capture after which the window stays within 1 grey level of its final look
  4. memory sampled every 0.5 s from spawn to the end (sum of phys_footprint over the runtime's processes): peak
  5. at first window + 15 s: settled footprint and RSS per process, process count
  6. CPU time of the runtime's processes over the next 5 s (100% = one core)
  7. SIGTERM to the processes this harness started (SIGKILL after 10 s); shared helpers are left running
"""
import argparse
import json
import os
import re
import signal
import subprocess
import sys
import threading
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import common as C  # noqa: E402  (bench/common.py: wait_quiet, host_load, footprint_detail, write_json, stats)

HOME = Path.home()
ROOT = Path(os.environ.get("RIVALS_ROOT", "/Volumes/denizen-src/rivals"))
PROBE = str(ROOT / "bin/probe")
APKS = ROOT / "apks"
OUT_DEFAULT = C.REPO / "bench/results/2026-11-29-rivals"

SETTLE_S = float(os.environ.get("RIVALS_SETTLE_S", "12"))
SETTLED_AT_S = 15.0
CPU_WINDOW_S = 5.0
WINDOW_TIMEOUT_S = float(os.environ.get("RIVALS_WINDOW_TIMEOUT_S", "120"))
USER_IDLE_S = float(os.environ.get("RIVALS_USER_IDLE_S", "20"))
USER_IDLE_MAX_WAIT_S = float(os.environ.get("RIVALS_USER_IDLE_MAX_WAIT_S", "300"))

APPS = {
    "dadosd": {"apk": "com.tmendes.dadosd_4.apk", "kind": "java", "pkg": "com.tmendes.dadosd"},
    "mindful": {"apk": "biz.binarysolutions.mindfulscale_9.apk", "kind": "java", "pkg": "biz.binarysolutions.mindfulscale"},
    "bmicalc": {"apk": "com.ei.bmicalc_1.apk", "kind": "java", "pkg": "com.ei.bmicalc"},
    "cleantimer": {"apk": "com.mzhang.cleantimer_2.apk", "kind": "java", "pkg": "com.mzhang.cleantimer"},
    "material_3_demo": {"apk": "material_3_demo.apk", "kind": "flutter", "pkg": "dev.aomcompat.material_3_demo"},
    "wonderous": {"apk": "wonderous.apk", "kind": "flutter", "pkg": "dev.aomcompat.wonders"},
}


def probe(*args, timeout=None):
    r = subprocess.run([PROBE, *args], capture_output=True, text=True, timeout=timeout)
    out = r.stdout.strip()
    try:
        return json.loads(out) if out else {"error": r.stderr.strip() or f"probe exit {r.returncode}"}
    except json.JSONDecodeError:
        return {"error": f"bad probe output: {out[:200]}"}


# --- rivals ------------------------------------------------------------------------------------------------

class Rival:
    """How to start one app on one runtime, which processes belong to it, and where it keeps its files."""
    name = ""

    def command(self, app: dict) -> tuple[list[str], dict]:
        raise NotImplementedError

    def selection(self, pid: int) -> list[str]:
        return ["--root", str(pid)]

    def before_run(self, app: dict) -> None:
        """Make sure no instance of the app is still running (single-instance runtimes refuse a second one)."""

    def version(self) -> dict:
        return {}


class DzJava(Rival):
    name = "denizen"
    ART = HOME / "Library/Application Support/Denizen/art/bin/denizen-art"
    APPS_DIR = ROOT / "work/denizen-apps"

    def command(self, app):
        env = dict(os.environ, DENIZEN_APPS_DIR=str(self.APPS_DIR), DENIZEN_TEST_PASTEBOARD="1", DENIZEN_TEST_NO_OPEN_URL="1",
                   DENIZEN_FIRST_FRAME_LOG="1")
        return [str(self.ART), str(APKS / app["apk"])], env

    def version(self):
        return {"denizen_art": str(self.ART), "denizen_art_sha256": C.sh(["shasum", "-a", "256", str(self.ART)])[1].split()[0],
                "denizen_art_mtime": time.strftime("%Y-%m-%d %H:%M:%S", time.localtime(self.ART.stat().st_mtime))}


class DzFlutter(Rival):
    name = "denizen"
    APPS_DIR = ROOT / "work/denizen-flutter-apps"

    def command(self, app):
        env = dict(os.environ, DENIZEN_APPS_DIR=str(self.APPS_DIR))
        return [C.DENIZEN_BIN, "run", str(APKS / app["apk"])], env

    def version(self):
        return {"denizen_bin": C.DENIZEN_BIN, "denizen_git": C.sh(["git", "-C", str(C.REPO), "rev-parse", "--short", "HEAD"])[1].strip()}


class MacApk(Rival):
    """Mac.apk: each APK becomes /Applications/<Name>.app whose stub execs the shared runtime (a JVM in-process)."""
    name = "macapk"
    APP = Path("/Applications/Mac.apk.app")
    RUNTIME = HOME / "Library/Application Support/Mac.apk"
    BUNDLES = {"dadosd": "DadosD", "mindful": "Mindful-Attention-Awareness-Scale", "bmicalc": "BmiCalc",
               "cleantimer": "Clean-Timer", "material_3_demo": "material_3_demo", "wonderous": "wonders"}

    def bundle(self, app):
        return Path("/Applications") / f"{self.BUNDLES[app['label']]}.app"

    def command(self, app):
        b = self.bundle(app)
        return [str(b / "Contents/MacOS" / self.BUNDLES[app["label"]])], dict(os.environ)

    def selection(self, pid):
        # the app process (the stub execs the runtime in place), plus anything else running from the runtime
        # or the Mac.apk bundle (the org.macapk.system broker, started by launchd)
        return ["--root", str(pid), "--prefix", str(self.RUNTIME) + "/", "--prefix", str(self.APP) + "/"]

    def before_run(self, app):
        pidfile = self.RUNTIME / "run"
        for f in pidfile.glob(f"{app['pkg']}_*.pid") if pidfile.exists() else []:
            try:
                pid = int(f.read_text().strip() or "0")
            except ValueError:
                continue
            if pid > 0 and C.sh(["ps", "-p", str(pid)])[0] == 0:
                raise SystemExit(f"{app['label']} already running under Mac.apk (pid {pid}); stop it first")

    def version(self):
        info = C.sh(["plutil", "-extract", "CFBundleShortVersionString", "raw", str(self.APP / "Contents/Info.plist")])[1]
        build = (self.APP / "Contents/Resources/build-id.txt").read_text().split() if self.APP.exists() else []
        return {"macapk_version": info.strip(), "macapk_build": build}


class MacApkPhone(MacApk):
    """Not Mac.apk's default: its window budget forced to denizen's phone-sized window (480x800 pt content), to show
    how much of Mac.apk's memory and CPU follows from drawing a 1800x1097 pt window. MACAPK_WINDOW_BUDGET is a
    runtime environment variable ("WxH[~sw], points"), not a user-facing setting."""
    name = "macapk-phone"

    def command(self, app):
        cmd, env = super().command(app)
        return cmd, dict(env, MACAPK_WINDOW_BUDGET="480x800")


RIVALS = {"denizen": None, "macapk": MacApk, "macapk-phone": MacApkPhone}


def rival_for(name: str, app: dict) -> Rival:
    if name == "denizen":
        return DzFlutter() if app["kind"] == "flutter" else DzJava()
    if name in RIVALS and RIVALS[name]:
        return RIVALS[name]()
    raise SystemExit(f"unknown rival {name}")


# --- one run -------------------------------------------------------------------------------------------------

def hid_idle_s():
    _, out = C.sh(["ioreg", "-c", "IOHIDSystem", "-d", "4"], timeout=10)
    m = re.search(r'"HIDIdleTime" = (\d+)', out)
    return int(m.group(1)) / 1e9 if m else None


def wait_user_idle(min_idle_s=USER_IDLE_S, max_wait_s=USER_IDLE_MAX_WAIT_S):
    """Start a run only when nobody has touched the keyboard, mouse or trackpad for min_idle_s, because the app
    windows open on the shared screen and a click or scroll in one changes the run (seen twice in session 1)."""
    start = time.time()
    while True:
        idle = hid_idle_s()
        if idle is None or idle >= min_idle_s or time.time() - start > max_wait_s:
            return {"hid_idle_s": idle, "waited_s": round(time.time() - start, 1)}
        time.sleep(max(1.0, min_idle_s - idle))


def stop_tree(p: subprocess.Popen, extra_pids=()):
    pids = [x for x in C.descendants(p.pid)] + list(extra_pids)
    for pid in reversed(pids):
        try:
            os.kill(pid, signal.SIGTERM)
        except ProcessLookupError:
            pass
    end = time.time() + 10
    killed = False
    while time.time() < end and any(C.sh(["ps", "-p", str(x)])[0] == 0 for x in pids):
        time.sleep(0.2)
    for pid in pids:
        if C.sh(["ps", "-p", str(pid)])[0] == 0:
            try:
                os.kill(pid, signal.SIGKILL)
                killed = True
            except ProcessLookupError:
                pass
    try:
        p.wait(timeout=5)
    except subprocess.TimeoutExpired:
        pass
    return killed


def run_once(rival: Rival, app: dict, out_dir: Path, tag: str, measure=True):
    rival.before_run(app)
    rec = {"rival": rival.name, "app": app["label"], "run": tag, "user_idle_wait": wait_user_idle(),
           "quiet": C.wait_quiet(min_idle=70.0, max_wait=90.0)}
    cmd, env = rival.command(app)
    rec["command"] = cmd
    log = open(out_dir / f"{tag}.stderr.log", "w")
    samples, stop = [], threading.Event()

    t0 = time.time()
    p = subprocess.Popen(cmd, env=env, stdout=subprocess.DEVNULL, stderr=log, stdin=subprocess.DEVNULL)
    sel = rival.selection(p.pid)

    def sampler():
        while not stop.is_set():
            m = probe("mem", *sel, timeout=10)
            f = probe("focus", *sel, timeout=10)
            if "footprint" in m:
                samples.append({"t_ms": round((m["t"] - t0) * 1000), "footprint": m["footprint"],
                                "resident": m["resident"], "nproc": len(m["procs"]),
                                "cursor_over": f.get("cursor_over"), "frontmost": f.get("frontmost")})
            stop.wait(0.5)

    th = threading.Thread(target=sampler, daemon=True)
    th.start()
    try:
        settle = SETTLE_S if measure else min(SETTLE_S, 4.0)
        w = probe("watch", *sel, "--t0", repr(t0), "--timeout", str(WINDOW_TIMEOUT_S), "--settle", str(settle),
                  "--png", str(out_dir / f"{tag}.png"), timeout=WINDOW_TIMEOUT_S + settle + 30)
        rec["watch"] = w
        if "first_window_ms" not in w:
            rec["error"] = w.get("error", "no window")
        elif measure:
            settled_at = t0 + w["first_window_ms"] / 1000 + SETTLED_AT_S
            time.sleep(max(0.0, settled_at - time.time()))
            m = probe("mem", *sel, timeout=10)
            rec["settled"] = {"t_ms": round((m["t"] - t0) * 1000), "footprint": m["footprint"], "resident": m["resident"],
                              "nproc": len(m["procs"]), "load": C.host_load(),
                              "procs": [{k: x[k] for k in ("pid", "ppid", "comm", "path", "footprint", "peak_footprint", "resident", "cpu_s")}
                                        for x in m["procs"]]}
            c0 = probe("mem", *sel, timeout=10)
            time.sleep(CPU_WINDOW_S)
            c1 = probe("mem", *sel, timeout=10)
            rec["cpu_pct_5s"] = round(100.0 * (c1["cpu_s"] - c0["cpu_s"]) / (c1["t"] - c0["t"]), 2)
            rec["cpu_window_load"] = C.host_load()
            rec["peak_footprint_lifetime_sum"] = c1["peak_footprint_sum"]
            if tag.endswith("-1"):
                # cross-check with Apple's footprint tool on the first timed run only (it is slow, and has hung before)
                rec["footprint_tool"] = C.footprint_detail([x["pid"] for x in c1["procs"]])
    finally:
        stop.set()
        th.join(timeout=12)
        rec["needed_sigkill"] = stop_tree(p)
        log.close()
    rec["samples"] = samples
    # Someone using the Mac can click into the window that just opened (it happened once: a click on a
    # Mac.apk window ran "Gerar dados" mid-run). HIDIdleTime is the time since the last keyboard, mouse or
    # trackpad event on this Mac; less than the run's length means a person touched the input devices.
    idle = hid_idle_s()
    rec["hid_idle_s_at_end"] = idle
    rec["user_input_during_run"] = idle is not None and idle < time.time() - t0
    # Input somewhere on the Mac is common while someone works; it can only reach the app by a click or scroll
    # with the cursor over its window. A run is left out when there was input and the cursor was over the
    # app's window at any 0.5 s sample. (Keys typed while the app is active also reach it; the run records
    # whether it was active, and these apps have no focused text field at launch.)
    rec["cursor_over_app_window"] = any(s.get("cursor_over") for s in samples)
    rec["app_was_frontmost"] = any(s.get("frontmost") for s in samples)
    rec["touched"] = rec["user_input_during_run"] and rec["cursor_over_app_window"]
    text = (out_dir / f"{tag}.stderr.log").read_text(errors="replace")
    m = re.search(r"first frame (\d+) ms after process start", text) or re.search(r"first frame presented at ([\d.]+) ?ms", text)
    if m:
        rec["runtime_reported_first_frame_ms"] = float(m.group(1))  # the runtime's own clock, for reference only
    if samples:
        rec["peak_footprint_sampled"] = max(s["footprint"] for s in samples)
        rec["peak_resident_sampled"] = max(s["resident"] for s in samples)
        rec["max_nproc"] = max(s["nproc"] for s in samples)
    C.write_json(out_dir / f"{tag}.json", rec)
    return rec


def cmd_run(a):
    if a.app not in APPS:
        raise SystemExit(f"unknown app {a.app}; one of {', '.join(APPS)}")
    app = dict(APPS[a.app], label=a.app)
    rival = rival_for(a.rival, app)
    out_dir = Path(a.out) / a.rival / a.app
    out_dir.mkdir(parents=True, exist_ok=True)
    C.write_json(out_dir / "meta.json", {"rival": a.rival, "app": app, "version": rival.version(),
                                         "settle_s": SETTLE_S, "settled_at_s": SETTLED_AT_S, "cpu_window_s": CPU_WINDOW_S,
                                         "date": time.strftime("%Y-%m-%d %H:%M:%S %z")})
    if not a.no_warmup:
        r = run_once(rival, app, out_dir, "warmup", measure=False)
        print(f"[{a.rival}/{a.app}] warm-up: window {fmt(r, 'first_window_ms')} ms, complete {fmt(r, 'visually_complete_ms')} ms "
              f"{r.get('error', '')}", flush=True)
    # Keep going until `runs` runs nobody touched (a touched run is kept on disk, flagged, and left out of the
    # tables by summarize.py), up to twice as many attempts.
    clean, i = 0, a.first_index
    while clean < a.runs and i < a.first_index + 2 * a.runs:
        r = run_once(rival, app, out_dir, f"warm-{i}")
        i += 1
        clean += 0 if r.get("touched") or "error" in r else 1
        print(f"[{a.rival}/{a.app}] {r['run']}: window {fmt(r, 'first_window_ms')} ms, complete {fmt(r, 'visually_complete_ms')} ms, "
              f"settled {mb(r.get('settled', {}).get('footprint'))} MB fp / {mb(r.get('settled', {}).get('resident'))} MB rss, "
              f"peak {mb(r.get('peak_footprint_sampled'))} MB, cpu {r.get('cpu_pct_5s')}%, procs {r.get('settled', {}).get('nproc')}, "
              f"load1 {r['quiet'].get('load1')} input={r.get('user_input_during_run')} touched={r.get('touched')} {r.get('error', '')}", flush=True)


def fmt(r, k):
    v = r.get("watch", {}).get(k)
    return None if v is None else round(v)


def mb(b):
    return None if b is None else round(b / 2**20, 1)


def main():
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest="cmd", required=True)
    r = sub.add_parser("run")
    r.add_argument("--rival", required=True)
    r.add_argument("--app", required=True)
    r.add_argument("--runs", type=int, default=3)
    r.add_argument("--out", default=str(OUT_DEFAULT))
    r.add_argument("--no-warmup", action="store_true")
    r.add_argument("--first-index", type=int, default=1, help="number of the first warm run (to add runs without overwriting)")
    a = ap.parse_args()
    if a.cmd == "run":
        cmd_run(a)


if __name__ == "__main__":
    main()
