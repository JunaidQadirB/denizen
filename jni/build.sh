#!/bin/bash
# Build libdartjni for macOS on top of denizenjni (the fake JVM):
#
#   jni/build.sh [jni-version] [out-dir]
#
# Compiles package:jni's own native source (from the pub cache, so it matches
# the Dart side exactly) plus denizenjni.m. Output: <out-dir>/libdartjni-<ver>.dylib
# (default out-dir: the shared substitutes folder).
set -euo pipefail

HERE=$(cd "$(dirname "$0")" && pwd)
PUB=${PUB_CACHE:-$HOME/.pub-cache}/hosted/pub.dev
VER=${1:-$(ls -d "$PUB"/jni-* | sed 's/.*jni-//' | sort -V | tail -1)}
SRC=$PUB/jni-$VER/src
OUT=${2:-"$HOME/Library/Application Support/Denizen/substitutes"}
[ -f "$SRC/dartjni.c" ] || { echo "no jni $VER source at $SRC (run flutter pub get in a project that uses it)" >&2; exit 1; }

mkdir -p "$OUT"
OBJ=$(mktemp -d)
trap 'rm -rf "$OBJ"' EXIT
INC=(-I"$HERE/third_party" -I"$SRC" -I"$SRC/include")
# The variadic exports are replaced by denizenjni_abi.c (Android vs Apple vararg ABI);
# compile the originals under other names.
RENAME=()
for n in NewObject CallObjectMethod CallBooleanMethod CallByteMethod CallCharMethod CallShortMethod CallIntMethod CallLongMethod CallFloatMethod CallDoubleMethod CallVoidMethod CallStaticObjectMethod CallStaticBooleanMethod CallStaticByteMethod CallStaticCharMethod CallStaticShortMethod CallStaticIntMethod CallStaticLongMethod CallStaticFloatMethod CallStaticDoubleMethod CallStaticVoidMethod CallNonvirtualObjectMethod CallNonvirtualBooleanMethod CallNonvirtualByteMethod CallNonvirtualCharMethod CallNonvirtualShortMethod CallNonvirtualIntMethod CallNonvirtualLongMethod CallNonvirtualFloatMethod CallNonvirtualDoubleMethod CallNonvirtualVoidMethod; do RENAME+=("-DglobalEnv_$n=denizen_variadic_$n"); done
for f in dartjni.c include/dart_api_dl.c; do
  clang -O2 -fPIC -w "${INC[@]}" -c "$SRC/$f" -o "$OBJ/$(basename "${f%.c}").o"
done
clang -O2 -fPIC -w "${INC[@]}" "${RENAME[@]}" -c "$SRC/third_party/global_jni_env.c" -o "$OBJ/global_jni_env.o"
clang -O2 -fPIC -Wall -Wno-unused-function "${INC[@]}" -c "$HERE/denizenjni_abi.c" -o "$OBJ/denizenjni_abi.o"
clang -O2 -fPIC -w "${INC[@]}" "${RENAME[@]}" -c "$HERE/denizenjni_patch.c" -o "$OBJ/denizenjni_patch.o"
clang -O2 -fPIC -fobjc-arc -Wall -Wno-unused-function "${INC[@]}" -c "$HERE/denizenjni.m" -o "$OBJ/denizenjni.o"
clang -dynamiclib "$OBJ"/*.o -framework Foundation \
  -install_name "@rpath/libdartjni.so" \
  -o "$OUT/libdartjni-$VER.dylib"
codesign --force --sign - "$OUT/libdartjni-$VER.dylib" >/dev/null 2>&1 || true
echo "built: $OUT/libdartjni-$VER.dylib"
