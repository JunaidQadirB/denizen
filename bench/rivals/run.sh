#!/usr/bin/env bash
# Runs the rivals benchmark for the given rivals on every app, rival by rival per app (so each rival's
# numbers for an app are taken minutes apart from denizen's, under the same machine load).
#
#   bench/rivals/run.sh <out-dir> <rival>... [-- <app>...]
#
# Rivals: denizen macapk mlauncher-jvm mlauncher-art bluestacks (each must be installed; see docs/RIVALS.md).
# Apps default to all six. Needs the probe tool: bench/rivals/build-probe.sh.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
out="${1:?usage: run.sh <out-dir> <rival>... [-- <app>...]}"
shift
rivals=()
while [[ $# -gt 0 && "$1" != "--" ]]; do rivals+=("$1"); shift; done
[[ "${1:-}" == "--" ]] && shift
apps=("$@")
[[ ${#apps[@]} -gt 0 ]] || apps=(dadosd mindful bmicalc cleantimer material_3_demo wonderous)
[[ ${#rivals[@]} -gt 0 ]] || { echo "no rivals given" >&2; exit 2; }

mkdir -p "$out"
for app in "${apps[@]}"; do
  for rival in "${rivals[@]}"; do
    python3 -I "$here/rivals.py" run --rival "$rival" --app "$app" --runs "${RUNS:-3}" --out "$out" \
      || echo "[run.sh] $rival/$app failed (exit $?), continuing" >&2
  done
done
