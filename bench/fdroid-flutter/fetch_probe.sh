#!/bin/bash
# Download each Flutter APK listed in flutter.tsv and save `denizen probe --json` for it.
#   fetch_probe.sh [max-size-bytes]
set -uo pipefail
REPO=$(cd "$(dirname "$0")/../.." && pwd)
cd "${FFLUTTER_DIR:-/Volumes/denizen-src/compat/fflutter}"
mkdir -p apks probe
MAX=${1:-80000000}
DENIZEN=$REPO/.build/release/denizen
one() {
  apk=$2; pkg=$1
  [ -s "probe/$pkg.json" ] && return
  [ -s "apks/$apk" ] || curl -fsSL -A denizen-compat-scan -o "apks/$apk.part" "https://f-droid.org/repo/$apk" && mv "apks/$apk.part" "apks/$apk" 2>/dev/null
  [ -s "apks/$apk" ] || { echo "fetch failed $apk"; return; }
  "$DENIZEN" probe "apks/$apk" --json > "probe/$pkg.json" 2> "probe/$pkg.err" || echo "probe failed $pkg"
}
export -f one; export DENIZEN
awk -F'\t' -v m="$MAX" '$1 < m { print $2, $3 }' flutter.tsv | xargs -P 6 -n 2 bash -c 'one "$0" "$1"'
echo "done: $(ls probe/*.json | wc -l) probed"
