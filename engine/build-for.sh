#!/bin/bash
# Build an engine runtime for another Flutter version, so APKs built with it
# run too. Each APK needs the engine revision it was built with; get it from
#   denizen probe app.apk      ->  "engine: <rev> ..."
#
#   engine/build-for.sh <engine-revision> [engine-root]
#
# Reuses the one checkout (default /Volumes/aom/flutter): fetches the
# revision, checks it out, re-syncs dependencies, applies the Denizen
# patches, builds into out/mac_release_arm64_aom_<rev>, then stages
# ~/Library/Application Support/Denizen/runtime/<rev>.
#
# Works for revisions from the flutter/flutter monorepo era (the engine moved
# into flutter/flutter in 2024). Expect ~1 hour and several GB per version.
set -euo pipefail

REV=${1:?usage: engine/build-for.sh <engine-revision> [engine-root]}
ROOT=${2:-/Volumes/aom/flutter}
HERE=$(cd "$(dirname "$0")" && pwd)
export PATH=$ROOT/../depot_tools:$PATH:/opt/homebrew/bin DEPOT_TOOLS_UPDATE=0

cd "$ROOT"
# Undo the previous revision's patches before switching.
git -C engine/src/flutter/third_party/dart checkout -- runtime/vm/dart.cc tools/make_version.py 2>/dev/null || true
git fetch -q --depth 1 origin "$REV"
git checkout -q FETCH_HEAD
gclient sync -D --no-history --shallow

OUT_NAME=mac_release_arm64_aom_${REV:0:10}
sed "s/^OUT=mac_release_arm64_aom$/OUT=$OUT_NAME/" "$HERE/build.sh" > "$HERE/.build-for-tmp.sh"
bash "$HERE/.build-for-tmp.sh" "$ROOT"
rm -f "$HERE/.build-for-tmp.sh"

"$HERE/../host/build.sh" "$ROOT/engine/src/out/$OUT_NAME"
echo "runtime for $REV is ready; denizen picks it automatically for APKs built with it."
