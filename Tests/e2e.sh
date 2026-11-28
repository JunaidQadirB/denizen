#!/bin/bash
# End-to-end: launch an APK, play scripted input, screenshot the window.
#   tests/e2e.sh <app.apk> "<test-input script>" <out.png> [seconds]
# Prints the host log. The screenshot is taken after [seconds] (default 4).
set -euo pipefail
APK=$1 SCRIPT=$2 OUT=$3 WAIT=${4:-4}
HERE=$(cd "$(dirname "$0")/.." && pwd)
# Tests get their own app folders; real installed apps keep their data.
export AOM_APPS_DIR=${AOM_APPS_DIR:-/tmp/aom-test-apps}
LOG=$(mktemp)
"$HERE/.build/debug/aom" run "$APK" --test-input "$SCRIPT" >"$LOG" 2>&1 &
PID=$!
sleep "$WAIT"
WIN=$(swift "$HERE/tests/window-id.swift" aom-host 2>/dev/null | head -1)
[ -n "$WIN" ] && screencapture -x -o -l "$WIN" "$OUT" || echo "no window found" >&2
kill "$PID" 2>/dev/null || true
pkill -f "aom-host --aot" 2>/dev/null || true
cat "$LOG"
rm -f "$LOG"
