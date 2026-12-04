#!/bin/bash
# Run each probed Flutter APK headless for a few seconds and classify the result.
#   run_sweep.sh <out-dir> [seconds]
# Writes <out>/<pkg>.log and <out>/results.tsv: pkg  verdict  first_frame_ms  detail
set -uo pipefail
REPO=$(cd "$(dirname "$0")/../.." && pwd)
cd "${FFLUTTER_DIR:-/Volumes/denizen-src/compat/fflutter}"
OUT=$(mkdir -p "$1" && cd "$1" && pwd)
SECS=${2:-6}
DENIZEN=$REPO/.build/release/denizen
export DENIZEN_HEADLESS=1 DENIZEN_APPS_DIR="$OUT/apps"
: > "$OUT/results.tsv"
for j in probe/*.json; do
  pkg=$(basename "$j" .json)
  apk=$(sed -n 's/^  "apk" : "\(.*\)",$/\1/p' "$j" | sed 's#\\/#/#g')
  [ -f "$apk" ] || continue
  log="$OUT/$pkg.log"
  "$DENIZEN" run "$apk" > "$log" 2>&1 &
  pid=$!
  n=0
  while kill -0 $pid 2>/dev/null && [ $n -lt $((SECS * 10)) ]; do
    perl -e 'select(undef,undef,undef,0.1)'; n=$((n + 1))
  done
  alive=0
  if kill -0 $pid 2>/dev/null; then alive=1; pkill -TERM -P $pid 2>/dev/null; kill $pid 2>/dev/null; fi
  wait $pid 2>/dev/null
  ff=$(sed -n 's/.*first frame presented at \([0-9]*\) ms.*/\1/p' "$log" | head -1)
  if grep -q "has no runtime" "$log"; then v=NO_ENGINE; d=$(grep -o "engine [0-9a-f]\{10\}" "$log" | head -1)
  elif [ -n "$ff" ] && [ $alive = 1 ]; then v=RUNS; d=""
  elif [ -n "$ff" ]; then v=EXITED_AFTER_FRAME; d=$(grep -iE "error|exception|fatal|abort" "$log" | head -1 | cut -c1-160)
  else v=NO_FRAME; d=$(grep -iE "error|exception|fatal|abort|not supported" "$log" | head -1 | cut -c1-160)
  fi
  eng=exact; grep -q "which has the same Dart version" "$log" && eng=same-dart
  unh=$(grep -o "unhandled: [^ ]*" "$log" | sort -u | sed 's/unhandled: //' | tr '\n' ',' )
  printf '%s\t%s\t%s\t%s\tengine=%s\tunhandled=%s\n' "$pkg" "$v" "${ff:--}" "$d" "$eng" "$unh" >> "$OUT/results.tsv"
done
cut -f2 "$OUT/results.tsv" | sort | uniq -c
