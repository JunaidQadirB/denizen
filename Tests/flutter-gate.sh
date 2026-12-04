#!/bin/bash
# Flutter lane speed gate: launches real release APKs headless and fails if any goes over
# budget. Lane J has the same kind of gate in lanej/build-j2.sh.
#
#   Tests/flutter-gate.sh            measure and enforce
#   Tests/flutter-gate.sh --report   measure only, never fail
#
# Per app (median of 3 warm launches): first frame by the host's own clock, and the wall
# time from `denizen run` to that frame. Then, settled 3 s after the first frame: memory
# footprint (what Activity Monitor shows) and idle CPU over the next 3 s.
# App data goes to a throwaway folder; installed apps are never touched.
set -euo pipefail

HERE=$(cd "$(dirname "$0")/.." && pwd)
DENIZEN="$HERE/.build/release/denizen"
REPORT=0
[ "${1:-}" = "--report" ] && REPORT=1

# Budgets, about 30-45% over the worst app measured on 2026-11-30 (M-series MacBook Pro):
# first frame 186-206 ms, wall 617-852 ms, footprint 48-97 MB, idle CPU 0%.
MAX_FIRST_FRAME_MS=300
MAX_WALL_MS=1100
MAX_FOOTPRINT_MB=130
MAX_IDLE_CPU_PCT=1.0

APPS=(
  "counter:/Volumes/denizen-src/testapps/counter/build/app/outputs/flutter-apk/app-release.apk"
  "material_3_demo:/Volumes/denizen-src/compat/samples/material_3_demo/build/app/outputs/flutter-apk/app-release.apk"
  "wonderous:/Volumes/denizen-src/compat/wonderous/build/app/outputs/flutter-apk/app-release.apk"
  "note_a_spend:$HOME/Library/Application Support/Denizen/apps/com.noteaspend.noteaspend/app.apk"
)

[ -x "$DENIZEN" ] || { echo "flutter-gate: build the CLI first: swift build -c release" >&2; exit 1; }
WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
export DENIZEN_APPS_DIR="$WORK/apps" DENIZEN_HEADLESS=1

now_ms() { perl -MTime::HiRes=time -e 'printf "%d\n", time * 1000'; }
nap() { perl -e "select(undef, undef, undef, $1)"; }
cpu_seconds() { ps -o cputime= -p "$1" | awk -F: '{ printf "%.2f", $1 * 60 + $2 }'; }
footprint_mb() { footprint -p "$1" -f bytes 2> /dev/null | awk '/Footprint:/ { printf "%.1f", $(NF-5) / 1048576; exit }'; }

# Starts `denizen run "$1" "${@:2}"` in the background with output in $LAUNCH_OUT, waits for
# its first frame and sets LAUNCH_PID, LAUNCH_WALL (ms from start to the line) and LAUNCH_FRAME.
launch() {
  local apk="$1"; shift
  LAUNCH_OUT="$WORK/launch.out"
  : > "$LAUNCH_OUT"
  local start; start=$(now_ms)
  "$DENIZEN" run "$apk" "$@" > "$LAUNCH_OUT" 2>&1 &
  LAUNCH_PID=$!
  local n=0
  until grep -q 'first frame presented' "$LAUNCH_OUT" || [ $n -gt 1000 ]; do
    nap 0.01; n=$((n + 1))
  done
  LAUNCH_WALL=$(( $(now_ms) - start ))
  LAUNCH_FRAME=$(sed -n 's/.*first frame presented at \([0-9]*\) ms.*/\1/p' "$LAUNCH_OUT" | head -1)
}

failed=0
over() {  # label what value limit
  echo "    OVER BUDGET: $1 $2 = $3 (budget $4)"
  failed=1
}

for entry in "${APPS[@]}"; do
  label=${entry%%:*} apk=${entry#*:}
  if [ ! -f "$apk" ]; then
    echo "==> $label: skipped (no APK at $apk)"
    continue
  fi
  echo "==> $label"
  "$DENIZEN" run "$apk" --quit-after-first-frame > /dev/null 2>&1 || true  # unpack once

  frames=() walls=()
  for i in 1 2 3; do
    launch "$apk" --quit-after-first-frame
    wait "$LAUNCH_PID" 2> /dev/null || true
    [ -n "$LAUNCH_FRAME" ] || { echo "    no first frame:"; tail -5 "$LAUNCH_OUT"; failed=1; continue 2; }
    frames+=("$LAUNCH_FRAME")
    walls+=("$LAUNCH_WALL")
  done
  frame=$(printf '%s\n' "${frames[@]}" | sort -n | sed -n 2p)
  wall=$(printf '%s\n' "${walls[@]}" | sort -n | sed -n 2p)

  # One longer run: settle, then memory and idle CPU. `denizen run` execs the host, so the
  # launched pid is the app process.
  launch "$apk"
  nap 3
  foot=$(footprint_mb "$LAUNCH_PID")
  c0=$(cpu_seconds "$LAUNCH_PID")
  nap 3
  c1=$(cpu_seconds "$LAUNCH_PID")
  kill -TERM "$LAUNCH_PID" 2> /dev/null || true
  wait "$LAUNCH_PID" 2> /dev/null || true
  idle=$(awk -v a="$c0" -v b="$c1" 'BEGIN { printf "%.1f", (b - a) / 3 * 100 }')

  echo "    first frame ${frame} ms (median of 3), wall ${wall} ms, footprint ${foot} MB, idle CPU ${idle}%"
  [ "$frame" -le "$MAX_FIRST_FRAME_MS" ] || over "$label" "first frame ms" "$frame" "$MAX_FIRST_FRAME_MS"
  [ "$wall" -le "$MAX_WALL_MS" ] || over "$label" "wall ms" "$wall" "$MAX_WALL_MS"
  awk -v v="$foot" -v m="$MAX_FOOTPRINT_MB" 'BEGIN { exit !(v <= m) }' || over "$label" "footprint MB" "$foot" "$MAX_FOOTPRINT_MB"
  awk -v v="$idle" -v m="$MAX_IDLE_CPU_PCT" 'BEGIN { exit !(v <= m) }' || over "$label" "idle CPU %" "$idle" "$MAX_IDLE_CPU_PCT"
done

if [ "$failed" -ne 0 ] && [ "$REPORT" -eq 0 ]; then
  echo "flutter-gate: FAILED" >&2
  exit 1
fi
echo "flutter-gate: ok"
