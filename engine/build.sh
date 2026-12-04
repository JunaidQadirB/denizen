#!/bin/bash
# Build the Denizen Flutter engine: FlutterEmbedder.framework for
# macOS arm64, compressed pointers, accepting Android AOT snapshots.
#
#   engine/build.sh [engine-root] [--debug]     default /Volumes/denizen-src/flutter, release mode
#
# Release (out/mac_release_arm64_denizen) runs installed apps' AOT code. Debug
# (out/mac_debug_arm64_denizen) runs Dart in the JIT VM from a debug APK's kernel,
# with the VM service on, for `denizen dev` and hot reload.
#
# The engine tree must already be synced (gclient sync) at the revision
# the target APK was built with; `denizen probe` prints it.
set -euo pipefail

MODE=release
ROOT=/Volumes/denizen-src/flutter
for arg in "$@"; do
  case "$arg" in
    --debug) MODE=debug ;;
    *) ROOT=$arg ;;
  esac
done
SRC=$ROOT/engine/src
DART=$SRC/flutter/third_party/dart/runtime
OUT=${DENIZEN_ENGINE_OUT:-mac_${MODE}_arm64_denizen}  # build-for.sh gives each version its own
export PATH=$ROOT/../depot_tools:$PATH:/opt/homebrew/bin DEPOT_TOOLS_UPDATE=0

# Patch 1: the VM reports "android" in its snapshot feature string, so an
# android-arm64 AOT snapshot passes verification. Generated Dart code is
# OS-independent on arm64 (x18 is never used); only FFI calling
# conventions differ, and those are handled per library.
# A checkout patched before the rename from apk-on-mac carries the old markers in patches
# 1 and 2: put both files back so they are patched again with the current ones.
if grep -q 'apk-on-mac' "$DART/vm/dart.cc" "$DART/../tools/make_version.py"; then
  git -C "$DART/.." checkout -q -- runtime/vm/dart.cc tools/make_version.py
fi
if ! grep -q 'denizen: accept android snapshots' "$DART/vm/dart.cc"; then
  perl -0pi -e 's/(#if defined\(DART_TARGET_OS_MACOS_IOS\)\n    buffer\.AddString\(" ios"\);\n#else\n)    buffer\.AddString\(" macos"\);/$1    buffer.AddString(" android");  \/\/ denizen: accept android snapshots/' "$DART/vm/dart.cc"
  grep -q 'denizen: accept android snapshots' "$DART/vm/dart.cc" || { echo "patch 1 did not apply" >&2; exit 1; }
fi

# Patch 2: dart.cc is one of the files hashed into the snapshot version, so
# hash it as if unpatched. Otherwise the VM rejects every stock snapshot
# with "Wrong full snapshot version".
HERE=$(cd "$(dirname "$0")" && pwd)
python3 "$HERE/patch_make_version.py" "$SRC/flutter/third_party/dart/tools/make_version.py"

# Patch 3: the embedder's view insets become system-bar padding (MediaQuery.padding),
# the way Android reports its status and navigation bars. The host never sends keyboard
# insets (a Mac keyboard doesn't cover the app), and `--surface` recordings need the
# status-bar padding so apps lay out exactly as on a phone.
EMB=$SRC/flutter/shell/platform/embedder/embedder.cc
if ! grep -q 'denizen: insets as system-bar padding' "$EMB"; then
  perl -0pi -e 's/(  metrics\.display_id = SAFE_ACCESS\(flutter_metrics, display_id, 0\);\n)/  \/\/ denizen: insets as system-bar padding\n  metrics.physical_padding_top = metrics.physical_view_inset_top;\n  metrics.physical_padding_right = metrics.physical_view_inset_right;\n  metrics.physical_padding_bottom = metrics.physical_view_inset_bottom;\n  metrics.physical_padding_left = metrics.physical_view_inset_left;\n  metrics.physical_view_inset_top = metrics.physical_view_inset_right = 0;\n  metrics.physical_view_inset_bottom = metrics.physical_view_inset_left = 0;\n$1/' "$EMB"
  grep -q 'denizen: insets as system-bar padding' "$EMB" || { echo "patch 3 did not apply" >&2; exit 1; }
fi

# Patch 4: dart:ui natives whose stack arguments Android and Apple lay out differently
# (SemanticsUpdateBuilder::updateNode, NativeSemanticsFlags::initSemanticsFlags,
# Canvas::drawAtlas) are reached through generated thunks that repack those arguments,
# so semantics (integration tests, accessibility) and drawAtlas work. See gen_abi_thunks.py.
UI=$SRC/flutter/lib/ui
mkdir -p "$UI/denizen"
python3 "$HERE/gen_abi_thunks.py" "$UI" "$UI/denizen"
cp "$HERE/android_abi.cc" "$UI/denizen/android_abi.cc"
if ! grep -q 'denizen/android_abi.cc' "$UI/BUILD.gn"; then
  perl -0pi -e 's/(\n  sources = \[\n)/$1    "denizen\/android_abi.cc",\n    "denizen\/android_abi_thunks.S",\n/' "$UI/BUILD.gn"
  grep -q 'denizen/android_abi.cc' "$UI/BUILD.gn" || { echo "patch 4 (BUILD.gn) did not apply" >&2; exit 1; }
fi
if ! grep -q 'WrapAndroidAbiNatives' "$UI/dart_ui.cc"; then
  perl -0pi -e 's/(namespace \{\n\nstd::once_flag g_dispatchers_init_flag;)/namespace denizen {\nvoid WrapAndroidAbiNatives(std::unordered_map<std::string_view, void*>& dispatchers);\n}  \/\/ namespace denizen\n\n$1/; s/(  FFI_METHOD_LIST\(FFI_METHOD_INSERT\)\n)/$1  denizen::WrapAndroidAbiNatives(g_function_dispatchers);\n/' "$UI/dart_ui.cc"
  grep -q 'denizen::WrapAndroidAbiNatives(g_function_dispatchers)' "$UI/dart_ui.cc" || { echo "patch 4 (dart_ui.cc) did not apply" >&2; exit 1; }
fi

# Patch 5: Platform.operatingSystem is "android". An AOT snapshot has that folded in at
# compile time, but a debug build's JIT asks the VM, which would say "macos": the app would
# take iOS/macOS styling and its Android plugin implementations would not register.
PLAT=$DART/bin/platform.h
if ! grep -q 'denizen: android' "$PLAT"; then
  perl -0pi -e 's/static const char\* OperatingSystem\(\) \{ return kHostOperatingSystemName; \}/static const char* OperatingSystem() { return "android"; }  \/\/ denizen: android, as an AOT snapshot has it/' "$PLAT"
  grep -q 'denizen: android' "$PLAT" || { echo "patch 5 did not apply" >&2; exit 1; }
fi

cd "$SRC"
python3 flutter/tools/gn \
  --runtime-mode "$MODE" --mac-cpu arm64 --no-lto --no-rbe --no-goma \
  --target-dir "$OUT" \
  --gn-args "dart_use_compressed_pointers=true" \
  ${DENIZEN_MAC_SDK:+--gn-args "mac_sdk_path=\"$DENIZEN_MAC_SDK\""}  # build-for.sh: an SDK an older toolchain can link against

OUTDIR=$SRC/out/$OUT
grep -q 'dart_use_compressed_pointers = true' "$OUTDIR/args.gn" || { echo "compressed pointers not set in $OUTDIR/args.gn" >&2; exit 1; }
ninja -C "$OUTDIR" flutter/shell/platform/embedder:flutter_engine
git -C "$ROOT" rev-parse HEAD > "$OUTDIR/denizen-engine-revision"
echo "built: $OUTDIR/FlutterEmbedder.framework"
