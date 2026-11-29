#!/bin/bash
# Build the Denizen Flutter engine: FlutterEmbedder.framework for
# macOS arm64, release mode, compressed pointers, accepting Android AOT
# snapshots.
#
#   engine/build.sh [engine-root]      default /Volumes/aom/flutter
#
# The engine tree must already be synced (gclient sync) at the revision
# the target APK was built with; `denizen probe` prints it.
set -euo pipefail

ROOT=${1:-/Volumes/aom/flutter}
SRC=$ROOT/engine/src
DART=$SRC/flutter/third_party/dart/runtime
OUT=mac_release_arm64_aom
export PATH=$ROOT/../depot_tools:$PATH:/opt/homebrew/bin DEPOT_TOOLS_UPDATE=0

# Patch 1: the VM reports "android" in its snapshot feature string, so an
# android-arm64 AOT snapshot passes verification. Generated Dart code is
# OS-independent on arm64 (x18 is never used); only FFI calling
# conventions differ, and those are handled per library.
if ! grep -q 'apk-on-mac' "$DART/vm/dart.cc"; then
  perl -0pi -e 's/(#if defined\(DART_TARGET_OS_MACOS_IOS\)\n    buffer\.AddString\(" ios"\);\n#else\n)    buffer\.AddString\(" macos"\);/$1    buffer.AddString(" android");  \/\/ apk-on-mac: accept android snapshots/' "$DART/vm/dart.cc"
  grep -q 'apk-on-mac' "$DART/vm/dart.cc" || { echo "patch 1 did not apply" >&2; exit 1; }
fi

# Patch 2: dart.cc is one of the files hashed into the snapshot version, so
# hash it as if unpatched. Otherwise the VM rejects every stock snapshot
# with "Wrong full snapshot version".
HERE=$(cd "$(dirname "$0")" && pwd)
python3 "$HERE/patch_make_version.py" "$SRC/flutter/third_party/dart/tools/make_version.py"

cd "$SRC"
python3 flutter/tools/gn \
  --runtime-mode release --mac-cpu arm64 --no-lto --no-rbe --no-goma \
  --target-dir "$OUT" \
  --gn-args "dart_use_compressed_pointers=true"

OUTDIR=$SRC/out/$OUT
grep -q 'dart_use_compressed_pointers = true' "$OUTDIR/args.gn" || { echo "compressed pointers not set in $OUTDIR/args.gn" >&2; exit 1; }
ninja -C "$OUTDIR" flutter/shell/platform/embedder:flutter_engine
git -C "$ROOT" rev-parse HEAD > "$OUTDIR/denizen-engine-revision"
echo "built: $OUTDIR/FlutterEmbedder.framework"
