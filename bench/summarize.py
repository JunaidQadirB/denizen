#!/usr/bin/env python3
"""Fold the raw per-run JSON in a results directory into summary.json and tables.md.
   python3 bench/summarize.py bench/results/2026-11-29"""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import common as C  # noqa: E402


def load(p):
    return json.loads(Path(p).read_text()) if Path(p).exists() else None


def fmt(s, scale=1.0, digits=0, unit=""):
    if not s:
        return "n/a"
    f = lambda x: f"{x * scale:,.{digits}f}"
    return f"{f(s['median'])}{unit} ({f(s['min'])}–{f(s['max'])})"


def ratio_cell(a, e, higher_better):
    if not a or not e or not e["median"]:
        return "", ""
    r = a["median"] / e["median"]
    if abs(r - 1) < 0.05:
        who = "tie"
    else:
        who = "denizen" if (r > 1) == higher_better else "emulator"
    return f"{r:.2f}×", who


def main():
    root = Path(sys.argv[1])
    env = load(root / "env.json") or {}
    emu_info = load(root / "emu/emulator.json") or {}
    disk = load(root / "disk.json") or {}
    # Denizen's runs; results from before the rename keep them in aom/.
    side = root / "denizen" if (root / "denizen").exists() else root / "aom"
    labels = [p.name for p in sorted(side.glob("*")) if p.is_dir()]
    labels += [p.name for p in sorted((root / "emu").glob("*")) if p.is_dir() and p.name not in labels]

    S = {"env": env, "emulator": {k: v for k, v in emu_info.items() if k != "host_graphics_log_lines"}, "apps": {}}
    base = emu_info.get("baseline_idle_no_app") or {}
    for lab in labels:
        am = load(side / lab / "meta.json") or {}
        em = load(root / f"emu/{lab}/meta.json") or {}
        denizen = {k: [load(f) for f in sorted((side / lab).glob(f"{k}-*.json"))] for k in ("cold", "warm")}
        emu = [load(f) for f in sorted((root / f"emu/{lab}").glob("run-*.json"))]
        g = lambda recs, key: C.stats([r.get(key) for r in recs if r and "error" not in r])
        a = {
            "package": am.get("package") or em.get("package"),
            "apk_bytes": am.get("apk_bytes") or em.get("apk_bytes"),
            "denizen_cold_wall_ms": g(denizen["cold"], "wall_ms"), "denizen_cold_host_ms": g(denizen["cold"], "host_ms"),
            "denizen_warm_wall_ms": g(denizen["warm"], "wall_ms"), "denizen_warm_host_ms": g(denizen["warm"], "host_ms"),
            "denizen_rss_mb": C.stats([r["rss_kb"] / 1024 for r in denizen["warm"] if r and r.get("rss_kb")]),
            "denizen_footprint_mb": C.stats([r["footprint_bytes"] / 2**20 for r in denizen["warm"] if r and r.get("footprint_bytes")]),
            "denizen_cpu_pct": g(denizen["warm"], "cpu_pct_5s"),
            "denizen_renderer": sorted({r.get("renderer") for r in denizen["warm"] if r}),
            "denizen_unpacked_mb": C.stats([r["apps_dir_kb"] / 1024 for r in denizen["warm"] if r and r.get("apps_dir_kb")]),
            "emu_cold_total_ms": C.stats([r["cold"]["am_start"]["total_ms"] for r in emu]),
            "emu_cold_drawn_ms": C.stats([r["cold"]["fully_drawn_ms"] for r in emu]),
            "emu_warm_total_ms": C.stats([r["warm"]["am_start"]["total_ms"] for r in emu]),
            "emu_warm_drawn_ms": C.stats([r["warm"]["fully_drawn_ms"] for r in emu]),
            "emu_hot_total_ms": C.stats([r["hot"]["am_start"]["total_ms"] for r in emu]),
            "emu_app_pss_mb": C.stats([r["cold"]["app_pss_kb"] / 1024 for r in emu if r["cold"].get("app_pss_kb")]),
            "emu_qemu_rss_mb": C.stats([r["cold"]["qemu"]["rss_kb"] / 1024 for r in emu]),
            "emu_qemu_top_mem_mb": C.stats([r["cold"]["qemu"].get("top_mem_mib") for r in emu]),
            "emu_qemu_cmprs_mb": C.stats([r["cold"]["qemu"].get("top_cmprs_mib") for r in emu]),
            "emu_flutter_renderer": sorted({r["cold"].get("flutter_renderer") for r in emu if r}),
            "emu_qemu_footprint_mb": C.stats([r["cold"]["qemu"]["footprint_bytes"] / 2**20 for r in emu
                                              if r["cold"]["qemu"].get("footprint_bytes")]),
            "emu_qemu_cpu_pct": C.stats([r["cold"]["qemu"]["cpu_pct_5s"] for r in emu]),
            "emu_guest_code_mb": (em.get("guest_code_dir_kb") or 0) / 1024 or None,
            "emu_install_s": em.get("install_s"),
            "emu_launch_states": sorted({r["cold"]["am_start"]["launch_state"] for r in emu if r}),
        }
        # BENCH results (denizen: warm runs; emulator: the post-force-stop cold launch of each run)
        if lab == C.BENCH_LABEL:
            ab = [r["bench"] for r in denizen["warm"] if r and r.get("bench")]
            eb = [r["cold"]["bench"] for r in emu if r and r["cold"].get("bench")]
            names = list(ab[0].keys()) if ab else (list(eb[0].keys()) if eb else [])
            a["bench"] = {}
            for n in names:
                unit = (ab[0] if ab else eb[0])[n]["unit"]
                a["bench"][n] = {"unit": unit,
                                 "denizen": C.stats([b[n]["value"] for b in ab if n in b]),
                                 "emu": C.stats([b[n]["value"] for b in eb if n in b])}
        S["apps"][lab] = a

    S["baseline_no_app"] = {
        "qemu_rss_mb": round(base["rss_kb"] / 1024, 1) if base.get("rss_kb") else None,
        "qemu_footprint_mb": round(base["footprint_bytes"] / 2**20, 1) if base.get("footprint_bytes") else None,
        "qemu_top_mem_mb": base.get("top_mem_mib"), "qemu_cmprs_mb": base.get("top_cmprs_mib"),
        "qemu_cpu_pct": base.get("cpu_pct_5s")}
    S["disk"] = disk
    C.write_json(root / "summary.json", S)

    # ---------------- tables.md
    md = []
    apps = S["apps"]
    md += ["### Start time to first frame (ms, median (min–max), 3 runs)", "",
           "| App | denizen cold, wall | denizen cold, host | denizen warm, wall | denizen warm, host | emu cold | emu warm | emu hot |",
           "|---|---|---|---|---|---|---|---|"]
    for lab, a in apps.items():
        md.append(f"| {lab} | {fmt(a['denizen_cold_wall_ms'])} | {fmt(a['denizen_cold_host_ms'])} | {fmt(a['denizen_warm_wall_ms'])} | "
                  f"{fmt(a['denizen_warm_host_ms'])} | {fmt(a['emu_cold_total_ms'])} | {fmt(a['emu_warm_total_ms'])} | "
                  f"{fmt(a['emu_hot_total_ms'])} |")
    md += ["", "### Memory after 10 s idle (MB, median (min–max))", "",
           "| App | denizen RSS | denizen footprint | emu app PSS (guest) | emu qemu RSS (host) | emu qemu `top` MEM (host) | emu qemu compressed (host) |",
           "|---|---|---|---|---|---|---|"]
    for lab, a in apps.items():
        md.append(f"| {lab} | {fmt(a['denizen_rss_mb'])} | {fmt(a['denizen_footprint_mb'])} | {fmt(a['emu_app_pss_mb'])} | "
                  f"{fmt(a['emu_qemu_rss_mb'])} | {fmt(a['emu_qemu_top_mem_mb'])} | {fmt(a['emu_qemu_cmprs_mb'])} |")
    b = S["baseline_no_app"]
    md += ["", f"Emulator with no app running (after boot + settle): qemu RSS {b['qemu_rss_mb']} MB, "
               f"`top` MEM {b['qemu_top_mem_mb']} MB, compressed {b['qemu_cmprs_mb']} MB, "
               f"footprint {b['qemu_footprint_mb']} MB (None = footprint hung), CPU {b['qemu_cpu_pct']}% of one core.", "",
           "### Idle CPU over 5 s after 10 s idle (% of one core, median (min–max))", "",
           "| App | denizen-host | emulator (qemu, whole VM) |", "|---|---|---|"]
    for lab, a in apps.items():
        md.append(f"| {lab} | {fmt(a['denizen_cpu_pct'], digits=1)} | {fmt(a['emu_qemu_cpu_pct'], digits=1)} |")
    bench = apps.get(C.BENCH_LABEL, {}).get("bench")
    if bench:
        md += ["", "### aom_bench (median (min–max) over 3 runs; higher is better except ms/s)", "",
               "| Test | denizen | Emulator | denizen ÷ emu | better |", "|---|---|---|---|---|"]
        for n, v in bench.items():
            hb = v["unit"] in ("runs/s", "fps")
            neutral = v["unit"] in ("count",)
            r, who = ratio_cell(v["denizen"], v["emu"], hb)
            if neutral:
                who = ""
            d = 2 if v["unit"] in ("ms", "s") else (1 if v["denizen"] and v["denizen"]["median"] < 100 else 0)
            md.append(f"| {n} ({v['unit']}) | {fmt(v['denizen'], digits=d)} | {fmt(v['emu'], digits=d)} | {r} | {who} |")
    if disk:
        ao, em = disk.get("denizen", {}), disk.get("emulator", {})
        mb = lambda kb: "n/a" if kb is None else f"{kb / 1024:,.0f} MB"
        md += ["", "### Disk", "",
               "| Item | Size |", "|---|---|",
               f"| denizen runtime (engine + host, shared by all apps) | {mb(ao.get('runtime_total'))} |",
               f"| denizen library substitutes (TFLite, llama.cpp) | {mb(ao.get('substitutes'))} |",
               f"| denizen CLI binary | {mb(ao.get('cli_binary'))} |"]
        for lab, v in ao.get("per_app", {}).items():
            md.append(f"| denizen per-app folder, {lab} (APK {v['apk_bytes'] / 2**20:,.0f} MB) | {mb(v['unpacked_kb'])} |")
        md += [f"| Emulator binaries | {mb(em.get('emulator_dir'))} |",
               f"| Emulator system image (android-36 google_apis arm64) | {mb(em.get('system_image'))} |",
               f"| AVD {env.get('avd', '')} (userdata + snapshots) | {mb(em.get('avd_total'))} |"]
        for lab, a in apps.items():
            if a.get("emu_guest_code_mb"):
                md.append(f"| Emulator guest install dir, {lab} | {a['emu_guest_code_mb']:,.0f} MB |")
    (root / "tables.md").write_text("\n".join(md) + "\n")
    print((root / "tables.md").read_text())


if __name__ == "__main__":
    main()
