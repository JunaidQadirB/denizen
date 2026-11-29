#!/usr/bin/env python3
"""Android Emulator side of the benchmark.

Boots the AVD once (with a window, host GPU, cold boot, read-only so the AVD on disk is untouched), lets it
settle, then for every APK, N times each:
  cold  force-stop + guest page cache dropped (needs adb root) -> am start -W, "Fully drawn" from logcat
        then 10 s idle -> app PSS (dumpsys meminfo), qemu host RSS/footprint, qemu host CPU over 5 s, gfxinfo
  warm  force-stop only (guest page cache warm) -> am start -W, Fully drawn
  hot   HOME, then am start -W with the process still alive
Output: <out>/emu/...
"""
import argparse
import os
import re
import signal
import subprocess
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import common as C  # noqa: E402


def adb(*args, timeout=60):
    return C.sh([C.ADB, "-s", C.SERIAL, *args], timeout=timeout)


def shell(cmd, timeout=60):
    return adb("shell", cmd, timeout=timeout)[1]


def dur_ms(s: str):
    """'+1s234ms' / '+850ms' / '+1m2s3ms' -> ms"""
    m = re.match(r"\+?(?:(\d+)m)?(?:(\d+)s)?(\d+)ms", s.strip())
    if not m:
        return None
    return (int(m.group(1) or 0) * 60 + int(m.group(2) or 0)) * 1000 + int(m.group(3))


def logcat():
    return adb("logcat", "-d", "-s", "ActivityTaskManager:I", "flutter:I", timeout=60)[1]


def wait_log(pattern, timeout):
    end = time.time() + timeout
    while time.time() < end:
        text = logcat()
        m = re.search(pattern, text)
        if m:
            return text, m
        time.sleep(0.25)
    return logcat(), None


def start_w(component):
    out = shell(f"am start -W -n {component}", timeout=90)
    g = lambda k: (int(m.group(1)) if (m := re.search(rf"^{k}: (\d+)", out, re.M)) else None)
    state = re.search(r"^LaunchState: (\w+)", out, re.M)
    return {"total_ms": g("TotalTime"), "this_ms": g("ThisTime"), "wait_ms": g("WaitTime"),
            "launch_state": state.group(1) if state else None,
            "status": (re.search(r"^Status: (\w+)", out, re.M) or [None, None])[1], "raw": out.strip()}


def emu_pids(emu):
    return C.descendants(emu.pid)


def qemu_host(emu, window=5):
    pids = emu_pids(emu)
    tm = C.top_mem(pids)
    rec = {"pids": pids, "procs": C.proc_names(pids), "rss_kb": C.rss_kb(pids), "top_by_pid": tm,
           "top_mem_mib": round(sum(v["mem_mib"] for v in tm.values() if v and v["mem_mib"]), 1),
           "top_cmprs_mib": round(sum(v["cmprs_mib"] for v in tm.values() if v and v["cmprs_mib"]), 1)}
    rec["cpu_pct_5s"] = C.cpu_percent(lambda: emu_pids(emu), window)
    fp = C.footprint_detail(pids)  # last: it may hang, and then costs only its 20 s timeout
    vals = [v for v in fp.values() if v is not None]
    rec["footprint_by_pid"] = fp
    rec["footprint_bytes"] = sum(vals) if vals else None
    return rec


def boot(out):
    if "emulator-" in C.sh([C.ADB, "devices"])[1]:
        raise SystemExit("an emulator is already running; stop it first (adb emu kill) so the measurement is clean")
    log = open(out / "emulator.log", "w")
    args = [C.EMULATOR, "-avd", C.AVD, "-gpu", "host", "-no-snapshot", "-read-only", "-no-boot-anim",
            "-no-audio", "-verbose"]
    t0 = time.perf_counter()
    emu = subprocess.Popen(args, stdout=log, stderr=subprocess.STDOUT)
    deadline = time.time() + 420
    booted = False
    while time.time() < deadline:
        if emu.poll() is not None:
            raise SystemExit(f"emulator exited early rc={emu.returncode}; see {out}/emulator.log")
        rc, o = C.sh([C.ADB, "-s", C.SERIAL, "shell", "getprop", "sys.boot_completed"], timeout=15)
        if rc == 0 and o.strip() == "1":
            booted = True
            break
        time.sleep(1)
    boot_s = time.perf_counter() - t0
    if not booted:
        emu.terminate()
        raise SystemExit("emulator did not finish booting in 420 s")
    return emu, args, round(boot_s, 1)


def main():
    # a SIGTERM (e.g. from killing run.sh) runs the `finally` below, so the emulator is always stopped
    signal.signal(signal.SIGTERM, lambda *_: (_ for _ in ()).throw(KeyboardInterrupt()))
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", required=True)
    ap.add_argument("--runs", type=int, default=3)
    ap.add_argument("--settle", type=int, default=60, help="seconds to wait after boot_completed")
    ap.add_argument("--only", nargs="*")
    a = ap.parse_args()

    out = Path(a.out) / "emu"
    out.mkdir(parents=True, exist_ok=True)
    apks = {k: v for k, v in C.available_apks().items() if not a.only or k in a.only}

    emu, emu_args, boot_s = boot(out)
    info = {"emulator_args": emu_args, "boot_to_boot_completed_s": boot_s, "settle_s": a.settle}
    print(f"[emu] boot_completed after {boot_s} s; settling {a.settle} s")
    try:
        rc, o = C.sh([C.ADB, "-s", C.SERIAL, "root"], timeout=30)
        C.sh([C.ADB, "-s", C.SERIAL, "wait-for-device"], timeout=60)
        time.sleep(2)
        info["adb_root"] = "uid=0" in shell("id")  # needed to drop the guest page cache for the cold runs
        shell("input keyevent KEYCODE_WAKEUP; svc power stayon true; wm dismiss-keyguard; "
              "settings put global stay_on_while_plugged_in 7")
        time.sleep(a.settle)

        info["guest"] = {
            "model": shell("getprop ro.product.model").strip(),
            "android": shell("getprop ro.build.version.release").strip(),
            "sdk": shell("getprop ro.build.version.sdk").strip(),
            "abi": shell("getprop ro.product.cpu.abi").strip(),
            "build_tags": shell("getprop ro.build.tags").strip(),
            "nproc": shell("nproc").strip(),
            "mem_total_kb": (re.search(r"MemTotal:\s+(\d+)", shell("cat /proc/meminfo")) or [None, None])[1],
            "wm_size": shell("wm size").strip(),
            "wm_density": shell("wm density").strip(),
        }
        (out / "guest-graphics-props.txt").write_text(
            shell("getprop | grep -iE 'qemu|gles|vulkan|egl|gralloc|hwui|renderer'"))
        sf = shell("dumpsys SurfaceFlinger", timeout=60)
        (out / "guest-surfaceflinger-head.txt").write_text("\n".join(
            l for l in sf.splitlines() if re.search(r"GLES|Vulkan|RenderEngine|renderer|vendor", l, re.I))[:20000])
        info["guest"]["gles"] = next((l.strip() for l in sf.splitlines() if "GLES" in l), None)
        elog = (out / "emulator.log").read_text(errors="replace")
        info["host_graphics_log_lines"] = [l for l in elog.splitlines()
                                           if re.search(r"gfxstream|vulkan|metal|moltenvk|renderer|gpu", l, re.I)][:25]

        info["baseline_idle_no_app"] = {**qemu_host(emu), "quiet": C.wait_quiet(min_idle=0, max_wait=0)}
        print(f"[emu] baseline qemu (no app): {info['baseline_idle_no_app']}")
        C.write_json(out / "emulator.json", info)

        for label, apk in apks.items():
            pkg, act = C.apk_identity(apk)
            d = out / label
            d.mkdir(parents=True, exist_ok=True)
            meta = {"label": label, "apk": apk, "package": pkg, "apk_bytes": os.path.getsize(apk)}
            t = time.perf_counter()
            rc, o = C.sh([C.ADB, "-s", C.SERIAL, "install", "-r", "-t", "-g", apk], timeout=600)
            meta["install_s"] = round(time.perf_counter() - t, 1)
            meta["install_output"] = o.strip()[-200:]
            print(f"[emu] {label} ({pkg}) install: {o.strip()[-30:]} in {meta['install_s']} s")
            if "Success" not in o:
                meta["error"] = "install failed"
                C.write_json(d / "meta.json", meta)
                continue
            # aapt2 does not always report a launchable activity (e.g. activity-alias); ask the guest instead
            res = shell(f"cmd package resolve-activity --brief -c android.intent.category.LAUNCHER {pkg}").strip().splitlines()
            comp = res[-1].strip() if res and "/" in res[-1] else (f"{pkg}/{act}" if act else None)
            meta["component"] = comp
            if not comp:
                meta["error"] = "no launcher activity"
                C.write_json(d / "meta.json", meta)
                continue
            path = shell(f"pm path {pkg}").strip().replace("package:", "")
            code_dir = os.path.dirname(path)
            du = shell(f"du -sk {code_dir}")
            meta["guest_code_dir_kb"] = int(du.split()[0]) if du.strip() and du.split()[0].isdigit() else None
            C.write_json(d / "meta.json", meta)

            for i in range(1, a.runs + 1):
                rec = {"label": label, "run": i, "quiet": C.wait_quiet()}
                # ---- cold
                shell(f"am force-stop {pkg}")
                time.sleep(1)
                shell("sync; echo 3 > /proc/sys/vm/drop_caches")
                adb("logcat", "-c")
                s = start_w(comp)
                text, m = wait_log(rf"Fully drawn {re.escape(pkg)}[^\n]*?: (\+\S+)", 12)
                (d / f"logcat-cold-{i}.txt").write_text(text)
                cold = {"am_start": s, "fully_drawn_ms": dur_ms(m.group(1)) if m else None}
                if label == C.BENCH_LABEL:
                    text, mm = wait_log(r"BENCH done", 120)
                    (d / f"logcat-cold-{i}.txt").write_text(text)
                    bench, done = C.parse_bench(text)
                    cold["bench"], cold["bench_done"] = bench, done
                else:
                    time.sleep(2)
                time.sleep(10)  # idle
                pid = shell(f"pidof {pkg}").strip()
                mi = shell(f"dumpsys meminfo {pkg}", timeout=60)
                (d / f"meminfo-{i}.txt").write_text(mi)
                pss = re.search(r"TOTAL PSS:\s+(\d+)", mi) or re.search(r"^\s*TOTAL\s+(\d+)", mi, re.M)
                rss = re.search(r"TOTAL RSS:\s+(\d+)", mi)
                gi = shell(f"dumpsys gfxinfo {pkg}", timeout=60)
                (d / f"gfxinfo-{i}.txt").write_text(gi)
                fr = re.search(r"Total frames rendered: (\d+)", gi)
                jk = re.search(r"Janky frames: (\d+)", gi)
                rb = re.search(r"Using the Impeller rendering backend \((\w+)\)", text)
                cold["flutter_renderer"] = f"impeller/{rb.group(1)}" if rb else "unknown (no log line)"
                cold["app_pid"] = pid
                cold["app_pss_kb"] = int(pss.group(1)) if pss else None
                cold["app_rss_kb"] = int(rss.group(1)) if rss else None
                cold["gfxinfo_frames"] = int(fr.group(1)) if fr else None
                cold["gfxinfo_janky"] = int(jk.group(1)) if jk else None
                cold["qemu"] = qemu_host(emu)
                dd = shell(f"du -sk /data/data/{pkg}")
                cold["guest_data_kb"] = int(dd.split()[0]) if dd.strip() and dd.split()[0].isdigit() else None
                rec["cold"] = cold
                print(f"  cold {i}: TotalTime {s['total_ms']} ms, fully drawn {cold['fully_drawn_ms']} ms, "
                      f"PSS {cold['app_pss_kb']} KB, qemu rss {cold['qemu']['rss_kb']} KB, cpu {cold['qemu']['cpu_pct_5s']}%")

                # ---- warm (process restart, caches warm)
                shell(f"am force-stop {pkg}")
                time.sleep(2)
                adb("logcat", "-c")
                s = start_w(comp)
                text, m = wait_log(rf"Fully drawn {re.escape(pkg)}[^\n]*?: (\+\S+)", 12)
                rec["warm"] = {"am_start": s, "fully_drawn_ms": dur_ms(m.group(1)) if m else None}
                if label == C.BENCH_LABEL:
                    text, mm = wait_log(r"BENCH done", 120)
                    bench, done = C.parse_bench(text)
                    rec["warm"]["bench"], rec["warm"]["bench_done"] = bench, done
                else:
                    time.sleep(3)
                print(f"  warm {i}: TotalTime {s['total_ms']} ms, fully drawn {rec['warm']['fully_drawn_ms']} ms")

                # ---- hot (process alive, brought back)
                shell("input keyevent KEYCODE_HOME")
                time.sleep(2)
                adb("logcat", "-c")
                s = start_w(comp)
                rec["hot"] = {"am_start": s}
                print(f"  hot  {i}: TotalTime {s['total_ms']} ms ({s['launch_state']})")
                time.sleep(1)
                shell(f"am force-stop {pkg}")
                C.write_json(d / f"run-{i}.json", rec)
            shell(f"pm uninstall {pkg}")
    finally:
        C.sh([C.ADB, "-s", C.SERIAL, "emu", "kill"], timeout=30)
        try:
            emu.wait(timeout=90)
        except subprocess.TimeoutExpired:
            emu.terminate()
            try:
                emu.wait(timeout=30)
            except subprocess.TimeoutExpired:
                emu.kill()
        print("[emu] emulator stopped")


if __name__ == "__main__":
    main()
