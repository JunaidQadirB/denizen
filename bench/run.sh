#!/usr/bin/env bash
# Reproduce the denizen vs Android Emulator benchmark end to end.
#
#   APK_NOTESPEND=/path/to/base.apk bench/run.sh
#
# Prerequisites
#   - Apple Silicon Mac, AC power, nothing heavy running (the harness waits for a quiet CPU and records load).
#   - denizen built:            swift build -c release          (DENIZEN_BIN, default .build/release/denizen) + staged runtime
#   - Android SDK:          emulator, platform-tools (adb), build-tools (aapt2) under ~/Library/Android/sdk
#   - An arm64 AVD:         default Pixel_9_Test (AVD_NAME). It is started read-only, so the AVD on disk is not modified.
#   - python3 (stdlib only), footprint, ps, top (all ship with macOS / Xcode tools)
#   - The release APKs (arm64). Defaults are in bench/common.py; override with
#       APK_NOTESPEND  APK_BENCH  APK_M3  APK_WONDEROUS
#     An APK whose path does not exist is skipped with a message.
#
# Environment knobs
#   RUNS=3              runs per APK and metric
#   BENCH_DATE=...      results folder name under bench/results (default: today)
#   DENIZEN_APPS_DIR=...    where denizen keeps unpacked apps and data (default /tmp/denizen-bench-apps; never your real apps dir)
#   SKIP_DENIZEN=1 / SKIP_EMU=1   run only one side
#   EMU_SETTLE=60       seconds to wait after sys.boot_completed before measuring
#
# The emulator opens a window on purpose (GPU acceleration is on). Leave the Mac alone while it runs, about
# 25 minutes in total. Processes started here are stopped at the end; any other denizen-host you have running is left alone.
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
export DENIZEN_APPS_DIR="${DENIZEN_APPS_DIR:-/tmp/denizen-bench-apps}"
RUNS="${RUNS:-3}"
OUT="$HERE/results/${BENCH_DATE:-$(date +%F)}"
mkdir -p "$OUT"

command -v python3 >/dev/null || { echo "python3 not found" >&2; exit 1; }
command -v footprint >/dev/null || { echo "footprint not found (Xcode command line tools)" >&2; exit 1; }

python3 -u "$HERE/env.py" --out "$OUT"

if [ -z "${SKIP_DENIZEN:-}" ]; then
  python3 -u "$HERE/denizen_bench.py" --out "$OUT" --runs "$RUNS" 2>&1 | tee "$OUT/denizen.out"
fi
if [ -z "${SKIP_EMU:-}" ]; then
  python3 -u "$HERE/emu_bench.py" --out "$OUT" --runs "$RUNS" --settle "${EMU_SETTLE:-60}" 2>&1 | tee "$OUT/emu.out"
fi
python3 -u "$HERE/disk.py" --out "$OUT"
python3 -u "$HERE/summarize.py" "$OUT"
echo "results in $OUT"
