#!/bin/bash
# Runs a Flutter project's integration tests on Denizen: each test file is built as a
# release APK and run headless, with throwaway app data. Exit code: failed files.
#
#   Tests/flutter-integration.sh <flutter project> [integration_test/x_test.dart ...]
#     default: every integration_test/*_test.dart
#   TIMEOUT=300 (seconds per file)   SKIP="showcase screenshot" (name words to leave out)
#
# Build in a project copy nobody ships from (e.g. a git worktree): `flutter build apk`
# overwrites build/app/outputs/flutter-apk/app-release.apk.
set -uo pipefail
PROJECT=$(cd "$1" && pwd); shift
HERE=$(cd "$(dirname "$0")/.." && pwd)
DENIZEN="$HERE/.build/release/denizen"
TIMEOUT=${TIMEOUT:-300}
OUT=${OUT:-$(mktemp -d)}
mkdir -p "$OUT"

cd "$PROJECT"
if [ $# -gt 0 ]; then tests=("$@"); else tests=(integration_test/*_test.dart); fi
nap() { perl -e "select(undef, undef, undef, $1)"; }

pass=() fail=()
for t in "${tests[@]}"; do
  name=$(basename "$t" .dart)
  skip=0
  for w in ${SKIP:-}; do [[ "$name" == *"$w"* ]] && skip=1; done
  [ $skip = 1 ] && { echo "==> $name: skipped"; continue; }

  echo "==> $name"
  start=$(date +%s)
  if ! flutter build apk --release --target-platform android-arm64 -t "$t" > "$OUT/$name.build.log" 2>&1; then
    echo "    BUILD FAILED (log: $OUT/$name.build.log)"; fail+=("$name (build)"); continue
  fi
  cp build/app/outputs/flutter-apk/app-release.apk "$OUT/$name.apk"
  built=$(date +%s)

  DENIZEN_HEADLESS=1 DENIZEN_APPS_DIR="$OUT/apps-$name" "$DENIZEN" run "$OUT/$name.apk" > "$OUT/$name.log" 2>&1 &
  pid=$!
  waited=0
  while kill -0 "$pid" 2> /dev/null && [ $waited -lt $((TIMEOUT * 10)) ]; do nap 0.1; waited=$((waited + 1)); done
  if kill -0 "$pid" 2> /dev/null; then
    kill -TERM "$pid" 2> /dev/null; wait "$pid" 2> /dev/null
    echo "    TIMED OUT after ${TIMEOUT}s (log: $OUT/$name.log)"; fail+=("$name (timeout)"); continue
  fi
  wait "$pid"; code=$?
  result=$(grep -o 'integration tests finished: .*' "$OUT/$name.log" | tail -1)
  echo "    ${result:-no result (exit $code)}; build $((built - start)) s, run $(( $(date +%s) - built )) s"
  if [ $code -eq 0 ] && [ -n "$result" ]; then pass+=("$name"); else fail+=("$name"); echo "    log: $OUT/$name.log"; fi
done

echo
echo "passed ${#pass[@]}, failed ${#fail[@]}"
for f in "${fail[@]}"; do echo "  FAILED: $f"; done
exit ${#fail[@]}
