#!/bin/bash
# Build an engine runtime for another Flutter version, so APKs built with it
# run too. Each APK needs the engine revision it was built with; `denizen probe
# app.apk` lists candidates ("engine: <rev>, <rev>"), and `denizen runtime build
# app.apk` runs this script with them in the background.
#
#   engine/build-for.sh [--modes release,debug] <revision> [<revision>...]
#     --modes               which runtimes to build (default release): release runs
#                           installed APKs, debug runs `flutter run -d denizen` (JIT, hot reload)
#     DENIZEN_ENGINE_ROOT   the engine checkout (default /Volumes/denizen-src/flutter)
#
# Of the candidates, the first one that exists as a flutter/flutter commit is
# built. The one checkout is shared: this takes a lock, undoes the Denizen
# patches, checks the revision out, re-syncs dependencies, builds into
# out/mac_release_arm64_denizen_<rev10>, stages ~/Library/Application
# Support/Denizen/runtime/<rev>, then puts the checkout back on the revision it
# was on, so the main engine still rebuilds as before.
#
# Works for revisions from the flutter/flutter monorepo era (the engine moved
# into flutter/flutter in 2024). Expect ~1 hour and ~4 GB per version.
set -euo pipefail

MODES=release
if [ "${1:-}" = --modes ]; then MODES=${2:?--modes needs release, debug or both}; shift 2; fi
[ $# -gt 0 ] || { echo "usage: engine/build-for.sh [--modes release,debug] <revision> [<revision>...]" >&2; exit 2; }
ROOT=${DENIZEN_ENGINE_ROOT:-/Volumes/denizen-src/flutter}
HERE=$(cd "$(dirname "$0")" && pwd)
export PATH=$ROOT/../depot_tools:$PATH:/opt/homebrew/bin DEPOT_TOOLS_UPDATE=0
RUNTIMES="$HOME/Library/Application Support/Denizen/runtime"
step() { echo "==> $(date +%H:%M:%S) $*"; }

# The runtime directory a mode stages: <rev> for release, <rev>-debug for debug.
rtdir() { if [ "$2" = debug ]; then echo "$RUNTIMES/$1-debug"; else echo "$RUNTIMES/$1"; fi; }
# Drop modes already staged for any candidate revision; stop if none are left.
WANT=
for mode in ${MODES//,/ }; do
  case "$mode" in release | debug) ;; *) echo "unknown mode $mode (release or debug)" >&2; exit 2 ;; esac
  have=
  for rev in "$@"; do
    if [ -x "$(rtdir "$rev" "$mode")/denizen-host" ]; then
      echo "$mode runtime for $rev is already staged: $(rtdir "$rev" "$mode")"
      have=1
      break
    fi
  done
  [ -n "$have" ] || WANT="$WANT $mode"
done
[ -n "$WANT" ] || exit 0

LOCK="$ROOT/.denizen-build-lock"
if ! mkdir "$LOCK" 2> /dev/null; then
  echo "another engine build is using $ROOT ($(cat "$LOCK/info" 2> /dev/null || echo unknown)); try again when it finishes" >&2
  exit 3
fi
echo "pid $$, revisions $*,$WANT, since $(date)" > "$LOCK/info"

cd "$ROOT"
ORIGINAL=$(git rev-parse HEAD)
SRC=$ROOT/engine/src

unpatch() {
  git -C "$ROOT" checkout -q -- engine/src/flutter/shell/platform/embedder/embedder.cc \
    engine/src/flutter/lib/ui/BUILD.gn engine/src/flutter/lib/ui/dart_ui.cc 2> /dev/null || true
  git -C "$SRC/flutter/third_party/dart" checkout -q -- runtime/vm/dart.cc runtime/bin/platform.h tools/make_version.py 2> /dev/null || true
}

restore() {
  local code=$?
  if [ "$(git -C "$ROOT" rev-parse HEAD)" != "$ORIGINAL" ]; then
    step "putting the checkout back on ${ORIGINAL:0:10}"
    unpatch
    git -C "$ROOT" fetch -q --depth 1 origin "$ORIGINAL" 2> /dev/null || true
    git -C "$ROOT" checkout -q "$ORIGINAL" && gclient sync -D --no-history --shallow > /dev/null 2>&1 ||
      echo "WARNING: could not restore $ROOT to $ORIGINAL; run: git checkout $ORIGINAL && gclient sync -D" >&2
  fi
  rm -rf "$LOCK"
  exit $code
}
trap restore EXIT

REV=
for rev in "$@"; do
  step "looking for $rev upstream"
  if git fetch -q --depth 1 origin "$rev" 2> /dev/null; then
    REV=$rev
    break
  fi
done
[ -n "$REV" ] || { echo "none of $* is a flutter/flutter commit; can't build an engine for this app" >&2; exit 4; }

step "checking out $REV"
unpatch
git checkout -q FETCH_HEAD
step "syncing dependencies (gclient)"
gclient sync -D --no-history --shallow

# An older engine's bundled clang/lld may not read the newest macOS SDK (its .tbd files
# name architectures the older linker doesn't know). Use the newest SDK it can link with:
# the checkout's own, then the Command Line Tools' older ones.
CLANG=$SRC/flutter/buildtools/mac-arm64/clang/bin/clang
SDK=
PROBE=$(mktemp -d)
for sdk in $(ls -d "$SRC"/flutter/prebuilts/SDKs/MacOSX*.sdk 2> /dev/null) \
  $(ls -d /Library/Developer/CommandLineTools/SDKs/MacOSX[0-9]*.sdk 2> /dev/null | sort -rV); do
  if echo 'int main(void) { return 0; }' |
    "$CLANG" -x c - -isysroot "$sdk" -target arm64-apple-macos12 -fuse-ld=lld -o "$PROBE/a.out" 2> /dev/null; then
    SDK=$sdk
    break
  fi
done
rm -rf "$PROBE"
[ -n "$SDK" ] || { echo "no macOS SDK on this Mac links with this engine's toolchain" >&2; exit 5; }
step "macOS SDK: $SDK"

for mode in $WANT; do
  OUT_NAME=mac_${mode}_arm64_denizen_${REV:0:10}
  step "building the $mode engine into out/$OUT_NAME"
  if [ "$mode" = debug ]; then
    DENIZEN_ENGINE_OUT=$OUT_NAME DENIZEN_MAC_SDK=$SDK bash "$HERE/build.sh" "$ROOT" --debug
  else
    DENIZEN_ENGINE_OUT=$OUT_NAME DENIZEN_MAC_SDK=$SDK bash "$HERE/build.sh" "$ROOT"
  fi
  step "staging the $mode runtime"
  "$HERE/../host/build.sh" "$SRC/out/$OUT_NAME"
done
step "$REV:$WANT runtime ready; denizen picks it automatically for apps built with it"
