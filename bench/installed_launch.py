"""Launch an installed denizen .app N times; wall clock from exec to the "first frame presented" log line.
Usage: python3 bench/installed_launch.py ~/Applications/<Name>.app  (use a test app: it writes to that app's data)
"""
import json, os, subprocess, sys, time
app = os.path.expanduser(sys.argv[1])
pkg = json.load(open(f"{app}/Contents/Resources/denizen.json"))["package"]
log = os.path.expanduser(f"~/Library/Logs/Denizen/{pkg}.log")
exe = f"{app}/Contents/MacOS/" + os.listdir(f"{app}/Contents/MacOS")[0]
for i in range(4):
    m0 = os.path.getmtime(log) if os.path.exists(log) else 0
    t0 = time.time(); p = subprocess.Popen([exe]); line = None
    while time.time() - t0 < 20 and line is None:
        if os.path.exists(log) and os.path.getmtime(log) > m0:
            with open(log) as f:
                pass
                for l in f:
                    if "first frame presented at" in l: line = l.strip()
        time.sleep(0.005)
    print(f"run {i+1}: wall {round((time.time()-t0)*1000)} ms | {line}")
    p.terminate(); p.wait(10)
