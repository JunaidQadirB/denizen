#!/bin/bash
# Run one swept app headless for a few seconds and show the interesting log lines.
#   one.sh <pkg> [seconds]
REPO=$(cd "$(dirname "$0")/../.." && pwd)
cd "${FFLUTTER_DIR:-/Volumes/denizen-src/compat/fflutter}"
pkg=$1; secs=${2:-7}
apk=$(ls apks/${pkg}_*.apk | head -1)
out=one/$pkg
rm -rf "$out"; mkdir -p "$out"
DENIZEN_HEADLESS=1 DENIZEN_APPS_DIR="$PWD/$out/apps" "$REPO/.build/release/denizen" run "$apk" > "$out/log" 2>&1 &
p=$!
perl -e "select(undef,undef,undef,$secs)"
pkill -P $p 2>/dev/null; kill $p 2>/dev/null; wait $p 2>/dev/null
grep -E "denizenjni\] throw|Exception|first frame|unhandled|No handler" "$out/log" | cut -c1-220 | head -15
