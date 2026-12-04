"""Shared helpers for the denizen vs Android Emulator benchmark. Standard library only."""
import json
import os
import re
import statistics
import subprocess
import time
from pathlib import Path

REPO = Path(__file__).resolve().parent.parent
HOME = Path.home()

# --- inputs (override with environment variables) -----------------------------------

APKS = {
    "note_a_spend": os.environ.get("APK_NOTESPEND", ""),
    "aom_bench": os.environ.get("APK_BENCH", "/Volumes/denizen-src/testapps/bench/build/app/outputs/flutter-apk/app-release.apk"),
    "material_3_demo": os.environ.get("APK_M3", "/Volumes/denizen-src/compat/samples/material_3_demo/build/app/outputs/flutter-apk/app-release.apk"),
    "wonderous": os.environ.get("APK_WONDEROUS", "/Volumes/denizen-src/compat/wonderous/build/app/outputs/flutter-apk/app-release.apk"),
}
BENCH_LABEL = "aom_bench"  # the app that prints "BENCH <name> <value> <unit>" lines

DENIZEN_BIN = os.environ.get("DENIZEN_BIN", str(REPO / ".build/release/denizen"))
DENIZEN_APPS_DIR = os.environ.get("DENIZEN_APPS_DIR", "/tmp/denizen-bench-apps")
DENIZEN_SUPPORT = HOME / "Library/Application Support/Denizen"

SDK = Path(os.environ.get("ANDROID_SDK_ROOT", HOME / "Library/Android/sdk"))
EMULATOR = os.environ.get("EMULATOR_BIN", str(SDK / "emulator/emulator"))
ADB = os.environ.get("ADB_BIN", str(SDK / "platform-tools/adb"))
AVD = os.environ.get("AVD_NAME", "Pixel_9_Test")
SERIAL = os.environ.get("EMU_SERIAL", "emulator-5554")


def aapt2() -> str:
    cands = sorted((SDK / "build-tools").glob("*/aapt2"))
    if not cands:
        raise SystemExit("aapt2 not found under the Android SDK build-tools")
    return str(cands[-1])


# --- small utilities -------------------------------------------------------------------

def sh(cmd, timeout=120, check=False, input=None):
    """Run a command, return (rc, stdout). Never raises on non-zero unless check=True."""
    try:
        r = subprocess.run(cmd, capture_output=True, text=True, timeout=timeout, input=input)
    except subprocess.TimeoutExpired:
        if check:
            raise
        return 124, ""  # timed out: callers treat the value as missing
    if check and r.returncode != 0:
        raise RuntimeError(f"{cmd} failed ({r.returncode}): {r.stderr.strip()}")
    return r.returncode, r.stdout


def apk_identity(apk: str):
    """(package, launchable activity) from aapt2 dump badging."""
    _, out = sh([aapt2(), "dump", "badging", apk])
    pkg = re.search(r"^package: name='([^']+)'", out, re.M)
    act = re.search(r"launchable-activity: name='([^']+)'", out)
    return (pkg.group(1) if pkg else None, act.group(1) if act else None)


def stats(values):
    v = [x for x in values if x is not None]
    if not v:
        return None
    return {"n": len(v), "median": statistics.median(v), "min": min(v), "max": max(v), "values": v}


def descendants(pid: int):
    """pid plus all its descendant pids."""
    _, out = sh(["ps", "-axo", "pid=,ppid="])
    kids = {}
    for line in out.splitlines():
        a = line.split()
        if len(a) == 2:
            kids.setdefault(int(a[1]), []).append(int(a[0]))
    found, todo = [], [pid]
    while todo:
        p = todo.pop()
        found.append(p)
        todo.extend(kids.get(p, []))
    return found


def cputime_s(pids) -> float:
    """Total CPU seconds (user+system) consumed so far by the given pids."""
    if not pids:
        return 0.0
    _, out = sh(["ps", "-o", "time=", "-p", ",".join(map(str, pids))])
    total = 0.0
    for line in out.split("\n"):
        line = line.strip()
        if not line:
            continue
        parts = line.split(":")
        secs = 0.0
        for p in parts:
            secs = secs * 60 + float(p)
        total += secs
    return total


def cpu_percent(get_pids, window=5.0):
    """CPU use over `window` seconds, in percent of ONE core (can exceed 100)."""
    p0 = get_pids()
    c0, t0 = cputime_s(p0), time.perf_counter()
    time.sleep(window)
    p1 = get_pids()
    c1, t1 = cputime_s(p1), time.perf_counter()
    return round(100.0 * (c1 - c0) / (t1 - t0), 2)


def rss_kb(pids) -> int:
    if not pids:
        return 0
    _, out = sh(["ps", "-o", "rss=", "-p", ",".join(map(str, pids))])
    return sum(int(x) for x in out.split())


def footprint_detail(pids):
    """phys_footprint (what Activity Monitor calls Memory) per pid; None where footprint could not read it."""
    per = {}
    for p in pids:
        # footprint can hang on a busy process (seen on qemu, and once system-wide); give up quickly and record None
        rc, out = sh(["footprint", "-p", str(p), "-f", "bytes"], timeout=20)
        m = re.search(r"Footprint:\s+(\d+) B", out)
        per[str(p)] = int(m.group(1)) if rc == 0 and m else None
        if per[str(p)] is None and rc == 124:
            break
    return per


def top_mem(pids):
    """`top` MEM and CMPRS columns per pid, in MiB. MEM tracks phys_footprint closely for a normal process
    (76M vs footprint 78M on denizen-host) and, unlike footprint, never hung on qemu."""
    def mib(s):
        m = re.match(r"([\d.]+)([BKMG])", s or "")
        if not m:
            return None
        return float(m.group(1)) * {"B": 1 / 2**20, "K": 1 / 1024, "M": 1, "G": 1024}[m.group(2)]
    res = {}
    for p in pids:
        rc, out = sh(["top", "-l", "1", "-pid", str(p), "-stats", "pid,mem,cmprs"], timeout=30)
        last = out.strip().splitlines()[-1].split() if out.strip() else []
        if len(last) >= 3 and last[0] == str(p):
            res[str(p)] = {"mem_mib": mib(last[1]), "cmprs_mib": mib(last[2])}
        else:
            res[str(p)] = None
    return res


def footprint_bytes(pids):
    vals = [v for v in footprint_detail(pids).values() if v is not None]
    return sum(vals) if vals else None


def proc_names(pids):
    _, out = sh(["ps", "-o", "pid=,comm=", "-p", ",".join(map(str, pids))]) if pids else (0, "")
    return {l.split(None, 1)[0]: l.split(None, 1)[1].strip().rsplit("/", 1)[-1] for l in out.splitlines() if l.strip()}


def host_load():
    l1, l5, l15 = os.getloadavg()
    return {"load1": round(l1, 2), "load5": round(l5, 2)}


def cpu_idle_pct():
    _, out = sh(["top", "-l", "2", "-s", "2", "-n", "0"], timeout=30)
    idle = re.findall(r"([\d.]+)% idle", out)
    return float(idle[-1]) if idle else None


def wait_quiet(min_idle=80.0, max_wait=120.0):
    """Wait until the Mac is mostly idle (other work shares this machine). Returns a record."""
    start = time.time()
    while True:
        idle = cpu_idle_pct()
        if idle is None or idle >= min_idle or time.time() - start > max_wait:
            return {"cpu_idle_pct": idle, "waited_s": round(time.time() - start, 1), **host_load()}


def collect_env():
    def sysctl(k):
        return sh(["sysctl", "-n", k])[1].strip()

    env = {
        "date": time.strftime("%Y-%m-%d %H:%M:%S %z"),
        "hw_model": sysctl("hw.model"),
        "chip": sysctl("machdep.cpu.brand_string"),
        "cores_physical": sysctl("hw.physicalcpu"),
        "cores_logical": sysctl("hw.logicalcpu"),
        "ram_gb": round(int(sysctl("hw.memsize")) / 2**30, 1),
        "macos": sh(["sw_vers", "-productVersion"])[1].strip(),
        "macos_build": sh(["sw_vers", "-buildVersion"])[1].strip(),
        "power": sh(["pmset", "-g", "batt"])[1].splitlines()[0].strip() if sh(["pmset", "-g", "batt"])[0] == 0 else None,
        "displays": [l.strip() for l in sh(["system_profiler", "SPDisplaysDataType"], timeout=60)[1].splitlines()
                     if re.search(r"Resolution|Chipset Model|Total Number of Cores|Refresh|UI Looks like", l)],
        "denizen_bin": DENIZEN_BIN,
        "denizen_git": sh(["git", "-C", str(REPO), "rev-parse", "--short", "HEAD"])[1].strip(),
        "emulator_version": (re.search(r"version ([\d.]+)", sh([EMULATOR, "-version"])[1]) or [None, None])[1],
        "avd": AVD,
        "avd_config": {},
        "load": host_load(),
    }
    cfg = HOME / ".android/avd" / f"{AVD}.avd/config.ini"
    if cfg.exists():
        keep = ("hw.cpu.ncore", "hw.ramSize", "hw.gpu.mode", "hw.gpu.enabled", "hw.lcd.width", "hw.lcd.height",
                "hw.lcd.density", "hw.lcd.vsync", "image.sysdir.1", "tag.id", "abi.type")
        for line in cfg.read_text().splitlines():
            k, _, v = line.partition("=")
            if k.strip() in keep:
                env["avd_config"][k.strip()] = v.strip()
    return env


def write_json(path: Path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2, sort_keys=False) + "\n")


def parse_bench(text: str):
    """BENCH <name> <value> <unit> lines -> {name: {"value": float, "unit": str}}; sets done flag."""
    res = {}
    done = False
    for m in re.finditer(r"BENCH (\w+) (-?[\d.]+) (\S+)", text):
        res[m.group(1)] = {"value": float(m.group(2)), "unit": m.group(3)}
    if re.search(r"BENCH done", text):
        done = True
    return res, done


def available_apks():
    out = {}
    for label, path in APKS.items():
        if path and os.path.exists(path):
            out[label] = path
        else:
            print(f"[bench] skipping {label}: APK not found ({path or 'path not set'})")
    return out
