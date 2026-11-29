#!/bin/bash
# End-to-end: launch an APK, play scripted input, screenshot the window.
#   tests/e2e.sh <app.apk> "<test-input script>" <out.png> [seconds]
# Prints the host log. The screenshot is taken after [seconds] (default 4).
set -euo pipefail
APK=$1 SCRIPT=$2 OUT=$3 WAIT=${4:-4}
HERE=$(cd "$(dirname "$0")/.." && pwd)
# Tests get their own app folders; real installed apps keep their data.
export DENIZEN_APPS_DIR=${DENIZEN_APPS_DIR:-/tmp/denizen-test-apps}
LOG=$(mktemp)
"$HERE/.build/debug/denizen" run "$APK" --test-input "$SCRIPT" >"$LOG" 2>&1 &
PID=$!
sleep "$WAIT"
WIN=$(swift "$HERE/tests/window-id.swift" denizen-host 2>/dev/null | head -1)
[ -n "$WIN" ] && screencapture -x -o -l "$WIN" "$OUT" || echo "no window found" >&2
kill "$PID" 2>/dev/null || true
pkill -f "denizen-host --aot" 2>/dev/null || true
cat "$LOG"
rm -f "$LOG"
