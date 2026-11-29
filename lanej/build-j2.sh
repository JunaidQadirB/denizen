#!/usr/bin/env bash
# Lane J2: the framework jar, the aom-art launcher and the test APK, on top of
# an ART build from art/build-macos.sh. Then runs the APK once and checks it.
#
#   lanej/build-j2.sh <art_standalone checkout> [--out DIR] [--build DIR] [--no-test] [--install]
#
# --install copies the runtime (bin/, lib/) to ~/Library/Application Support/apk-on-mac/art,
# where `aom install` and `aom run` find aom-art (AOM_ART_ROOT overrides that path).
#
# Installs into the ART output tree:
#   <out>/bin/aom-art                          launcher: aom-art <app.apk>
#   <out>/lib/java/dex/art/aom-framework.jar   android.* (our own framework), dex
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
die() { echo "build-j2: $*" >&2; exit 1; }
step() { echo "==> $*"; }

[[ $# -ge 1 ]] || { sed -n '2,10p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'; exit 2; }
ART_SRC="$(cd "$1" && pwd)" || die "no such directory: $1"
shift
lane_root="$(dirname "$ART_SRC")"
OUT_DIR="$lane_root/out-macos"
BUILD_DIR="$lane_root/build-macos"
RUN_TEST=1
INSTALL=0
while [[ $# -gt 0 ]]; do
  case "$1" in
    --out) OUT_DIR="$2"; shift 2 ;;
    --build) BUILD_DIR="$2"; shift 2 ;;
    --no-test) RUN_TEST=0; shift ;;
    --install) INSTALL=1; shift ;;
    *) die "unknown argument: $1" ;;
  esac
done

core_classes="$BUILD_DIR/java/core-oj-classes.jar:$BUILD_DIR/java/core-libart-classes.jar"
for f in "$BUILD_DIR/java/core-oj-classes.jar" "$BUILD_DIR/java/core-libart-classes.jar" \
         "$OUT_DIR/lib/art/libart.so" "$OUT_DIR/lib/art/libandroidfw.so"; do
  [[ -f "$f" ]] || die "missing $f: run art/build-macos.sh first"
done
export JAVA_HOME="${JAVA_HOME:-$(brew --prefix)/opt/openjdk@21}"
sdk="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
d8="$(ls -d "$sdk"/build-tools/*/d8 2> /dev/null | sort -V | tail -1)"
[[ -x "$d8" ]] || die "no d8 under $sdk/build-tools"
work="$BUILD_DIR/lanej"
mkdir -p "$work"

step "framework: android.* -> aom-framework.jar"
rm -rf "$work/fw-classes" "$work/fw-dex"
mkdir -p "$work/fw-classes" "$work/fw-dex"
"$JAVA_HOME/bin/javac" -source 8 -target 8 -encoding UTF-8 -nowarn -Xlint:-options \
  -bootclasspath "$core_classes" -d "$work/fw-classes" \
  $(find "$here/framework/src" -name '*.java') > "$work/fw-javac.log" 2>&1 \
  || { cat "$work/fw-javac.log"; die "framework javac failed"; }
"$d8" --min-api 28 --classpath "$BUILD_DIR/java/core-oj-classes.jar" \
  --classpath "$BUILD_DIR/java/core-libart-classes.jar" --output "$work/fw-dex" \
  $(find "$work/fw-classes" -name '*.class')
rm -f "$work/aom-framework.jar"
rm -f "$work/fw-unaligned.jar"
(cd "$work/fw-dex" && zip -q -0 -X "$work/fw-unaligned.jar" classes*.dex)  # stored: ART maps it
"$(dirname "$d8")/zipalign" -f -p 4 "$work/fw-unaligned.jar" "$work/aom-framework.jar"
cp "$work/aom-framework.jar" "$OUT_DIR/lib/java/dex/art/"

step "launcher: aom-art"
clang++ -std=gnu++17 -fobjc-arc -O2 -g -Wall -Wno-unused-parameter \
  -I"$ART_SRC/libnativehelper/include/nativehelper" -I"$ART_SRC/libandroidfw/include" \
  "$here/launcher/aom_art.mm" -o "$OUT_DIR/bin/aom-art" \
  -L"$OUT_DIR/lib/art" -lart -landroidfw -Wl,-rpath,@executable_path/../lib/art \
  -framework AppKit -framework CoreText -framework CoreGraphics

step "test app: hello.apk"
"$here/testapp/build-apk.sh" "$work/testapp" > /dev/null
apk="$work/testapp/hello.apk"

if [[ "$RUN_TEST" == 1 ]]; then
  step "test: aom-art hello.apk (window, snapshot, clean close)"
  snap="$work/hello-window.png"
  rm -f "$snap"
  # Warm-up launch: the first run after a relink pays dyld and code-signature checks.
  AOM_QUIT_AFTER_MS=100 "$OUT_DIR/bin/aom-art" "$apk" > /dev/null 2>&1 || true
  AOM_SNAPSHOT="$snap" AOM_QUIT_AFTER_MS=800 AOM_FIRST_FRAME_LOG=1 \
    /usr/bin/time -l "$OUT_DIR/bin/aom-art" "$apk" > "$work/run.out" 2> "$work/run.err" \
    || { cat "$work/run.err"; die "aom-art exited non-zero"; }
  grep -q "resumed work.aom.hello.MainActivity" "$work/run.err" || { cat "$work/run.err"; die "Activity did not resume"; }
  grep -q "destroyed work.aom.hello.MainActivity" "$work/run.err" || { cat "$work/run.err"; die "Activity was not destroyed on close"; }
  [[ -s "$snap" ]] || die "no window snapshot at $snap"
  grep -E "first frame|ActivityThread|maximum resident|peak memory|real" "$work/run.err" | sed 's/^ */    /'
  echo "    snapshot: $snap"
fi

if [[ "$RUN_TEST" == 1 ]]; then
  # The installed-app path: `aom install` makes a .app whose executable execs
  # aom-art on the APK. Everything goes under the build dir (no ~/Applications).
  step "test: aom install hello.apk -> .app, launched through its executable"
  (cd "$here/.." && swift build -c release > "$work/swift-build.log" 2>&1) \
    || { cat "$work/swift-build.log"; die "swift build failed"; }
  aom="$here/../.build/release/aom"
  rm -rf "$work/Applications" "$work/apps"
  AOM_ART_ROOT="$OUT_DIR" AOM_APPS_DIR="$work/apps" AOM_APPLICATIONS_DIR="$work/Applications" \
    "$aom" install "$apk" > "$work/install.out" 2>&1 || { cat "$work/install.out"; die "aom install failed"; }
  app_exe=$(/usr/libexec/PlistBuddy -c "Print :CFBundleExecutable" "$work/Applications/Hello ART.app/Contents/Info.plist")
  AOM_QUIT_AFTER_MS=500 "$work/Applications/Hello ART.app/Contents/MacOS/$app_exe" \
    > "$work/app-run.out" 2> "$work/app-run.err" || { cat "$work/app-run.err"; die "installed app failed"; }
  grep -q "destroyed work.aom.hello.MainActivity" "$work/app-run.err" \
    || { cat "$work/app-run.err"; die "installed app did not run its lifecycle"; }
  echo "    $(cat "$work/install.out")"
  echo "    launched, resumed, closed, destroyed: exit 0"
fi

if [[ "$INSTALL" == 1 ]]; then
  dest="$HOME/Library/Application Support/apk-on-mac/art"
  step "install runtime -> $dest"
  mkdir -p "$dest"
  rsync -a --delete "$OUT_DIR/bin" "$OUT_DIR/lib" "$dest/"
fi
