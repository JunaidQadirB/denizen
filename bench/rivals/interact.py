#!/usr/bin/env python3
"""Does the app work? The same basic interaction our own Lane J tests do, driven from outside on every runtime.

  interact.py --rival <name> --app dadosd|bmicalc [--out DIR] [--wait S] [--steps JSON]

DadosD: tap "Gerar dados"; pass if a new CPF number replaces 111.111.111.111 (the window changes, and the
after-screenshot is checked by eye). BmiCalc: pick a date, enter 5 ft 9 in and 70 kg, tap Calculate; pass if a
row with BMI 22.79 appears.

Input goes through probe click/type: the app is activated, the click is refused unless the app's window is the
topmost window at that point, and the cursor is put back. The clipboard is saved before and restored after,
because DadosD copies its number to it and the rivals use the real Mac clipboard.

Coordinates are points from the window's top-left corner, title bar included, and depend on each runtime's
window size and layout; they were read off each runtime's own first screenshot.
"""
import argparse
import json
import subprocess
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import rivals as R  # noqa: E402

# per rival, per app: the steps of the interaction
STEPS = {
    ("denizen", "dadosd"): [["click", 240, 264]],
    ("denizen", "bmicalc"): [["click", 173, 334], ["click", 98, 511], ["type", "5"], ["click", 235, 511], ["type", "9"],
                         ["click", 230, 561], ["type", "70"], ["click", 50, 639]],
    ("macapk", "dadosd"): [["click", 900, 194]],
    # Mac.apk shows no CalendarView in its 1800x1097 pt window, so there is no date to pick
    ("macapk", "bmicalc"): [["click", 270, 192], ["type", "5"], ["click", 1050, 192], ["type", "9"],
                            ["click", 750, 245], ["type", "70"], ["click", 44, 324]],
}


def window_of(sel):
    ws = R.probe("windows", *sel)
    if isinstance(ws, list) and ws:
        return max(ws, key=lambda w: w["w"] * w["h"])
    return None


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--rival", required=True)
    ap.add_argument("--app", required=True, choices=["dadosd", "bmicalc"])
    ap.add_argument("--out", default=str(R.OUT_DEFAULT))
    ap.add_argument("--wait", type=float, default=8.0, help="seconds from the first window to the first step")
    ap.add_argument("--steps", help="JSON list of steps, overriding the table (for finding coordinates)")
    a = ap.parse_args()

    app = dict(R.APPS[a.app], label=a.app)
    rival = R.rival_for(a.rival, app)
    steps = json.loads(a.steps) if a.steps else STEPS.get((a.rival, a.app))
    out = Path(a.out) / "interaction" / f"{a.rival}-{a.app}"
    out.mkdir(parents=True, exist_ok=True)
    clip = out / ".clipboard.plist"
    rec = {"rival": a.rival, "app": a.app, "steps": steps, "load": R.C.host_load()}

    rival.before_run(app)
    R.probe("clip-save", "--file", str(clip))
    cmd, env = rival.command(app)
    log = open(out / "stderr.log", "w")
    t0 = time.time()
    p = subprocess.Popen(cmd, env=env, stdout=subprocess.DEVNULL, stderr=log, stdin=subprocess.DEVNULL)
    sel = rival.selection(p.pid)
    try:
        w = R.probe("watch", *sel, "--t0", repr(t0), "--timeout", str(R.WINDOW_TIMEOUT_S), "--settle", "1",
                    timeout=R.WINDOW_TIMEOUT_S + 30)
        rec["first_window_ms"] = w.get("first_window_ms")
        time.sleep(a.wait)
        win = window_of(sel)
        if not win:
            rec["result"] = "fail: no window"
        elif not steps:
            R.probe("capture", "--wid", str(win["wid"]), "--png", str(out / "before.png"))
            rec["result"] = "no steps defined: screenshot only"
            rec["window"] = win
        else:
            rec["window"] = win
            R.probe("capture", "--wid", str(win["wid"]), "--png", str(out / "before.png"))
            done = []
            for s in steps:
                if s[0] == "click":
                    r = R.probe("click", "--wid", str(win["wid"]), "--x", str(s[1]), "--y", str(s[2]))
                elif s[0] == "type":
                    r = R.probe("type", "--wid", str(win["wid"]), "--text", s[1])
                else:
                    raise SystemExit(f"unknown step {s}")
                done.append({"step": s, "probe": r})
                if "error" in r:
                    break
                time.sleep(0.35)
            time.sleep(1.0)
            win2 = window_of(sel) or win
            R.probe("capture", "--wid", str(win2["wid"]), "--png", str(out / "after.png"))
            rec["done"] = done
            same = subprocess.run(["cmp", "-s", str(out / "before.png"), str(out / "after.png")]).returncode == 0
            rec["screen_changed"] = not same
            rec["result"] = "changed (check after.png by eye)" if not same else "fail: the window did not change"
            if any("error" in d["probe"] for d in done):
                rec["result"] = "fail: " + next(d["probe"]["error"] for d in done if "error" in d["probe"])
    finally:
        R.stop_tree(p)
        log.close()
        rec["clipboard_restore"] = R.probe("clip-restore", "--file", str(clip))
        clip.unlink(missing_ok=True)
    R.C.write_json(out / "result.json", rec)
    print(json.dumps({k: rec.get(k) for k in ("rival", "app", "first_window_ms", "screen_changed", "result")}))


if __name__ == "__main__":
    main()
