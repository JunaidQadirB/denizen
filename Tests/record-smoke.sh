#!/bin/bash
# Recorder smoke test: launches an APK headless on a phone-sized surface, records ~2.5 s
# through the control FIFO, and checks the video's size and length.
#
#   Tests/record-smoke.sh <app.apk> <out.mp4> [surface] [insets]
#     surface default 1080x2424@2.625, insets default 141,63 (the emulator the
#     Note A Spend marketing takes were recorded on)
set -euo pipefail
APK=$1 OUT=$2 SURFACE=${3:-1080x2424@2.625} INSETS=${4:-141,63}
HERE=$(cd "$(dirname "$0")/.." && pwd)
WORK=$(mktemp -d)
trap 'kill -TERM "$PID" 2> /dev/null || true; rm -rf "$WORK"' EXIT
FIFO="$WORK/control" LOG="$WORK/host.log"
nap() { perl -e "select(undef, undef, undef, $1)"; }
wait_for() {  # pattern, tries of 20 ms
  local n=0
  until grep -q "$1" "$LOG" || [ $n -gt "$2" ]; do nap 0.02; n=$((n + 1)); done
  grep -q "$1" "$LOG"
}

DENIZEN_HEADLESS=1 DENIZEN_APPS_DIR="$WORK/apps" "$HERE/.build/release/denizen" run "$APK" \
  --surface "$SURFACE" --insets "$INSETS" --record-control "$FIFO" > "$LOG" 2>&1 &
PID=$!
wait_for 'first frame presented' 1500 || { cat "$LOG"; echo "record-smoke: no first frame" >&2; exit 1; }
rm -f "$OUT"
echo "start $OUT" > "$FIFO"
nap 2.5
echo stop > "$FIFO"
wait_for 'recorded\|recording failed' 500 || { cat "$LOG"; echo "record-smoke: recorder never finished" >&2; exit 1; }
grep -q "recorded $OUT" "$LOG" || { grep recording "$LOG"; exit 1; }

IFS=, read -r w h dur < <(ffprobe -v error -select_streams v:0 -show_entries stream=width,height,duration -of csv=p=0 "$OUT")
want_w=${SURFACE%%x*} rest=${SURFACE#*x} want_h=${rest%%@*}
echo "recorded $OUT: ${w}x${h}, ${dur} s"
[ "$w" = "$want_w" ] && [ "$h" = "$want_h" ] || { echo "record-smoke: size ${w}x${h}, wanted ${want_w}x${want_h}" >&2; exit 1; }
awk -v d="$dur" 'BEGIN { exit !(d >= 2.0 && d <= 3.5) }' || { echo "record-smoke: length $dur s, wanted about 2.5" >&2; exit 1; }

# settle: waits for the screen to go quiet, then snaps a PNG.
SNAP="$WORK/settled.png"
echo "settle 300 $SNAP" > "$FIFO"
wait_for 'settled after\|still animating after' 600 || { cat "$LOG"; echo "record-smoke: settle never answered" >&2; exit 1; }
n=0; until [ -s "$SNAP" ] || [ $n -gt 100 ]; do nap 0.02; n=$((n + 1)); done
[ -s "$SNAP" ] || { echo "record-smoke: settle wrote no PNG" >&2; exit 1; }
grep -o 'settled after [0-9]* ms\|still animating after [0-9]* ms' "$LOG" | tail -1
echo "record-smoke: ok"
