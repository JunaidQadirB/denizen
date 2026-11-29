#!/usr/bin/env bash
# Build Google's ART runtime (dalvikvm64) natively for macOS on arm64.
#
#   art/build-macos.sh <art_standalone checkout> [--out DIR] [--build DIR] [--no-test]
#
# Source: android_translation_layer's art_standalone (ART 10 + libcore), with
# the patches in art/patches applied. Output layout (mirrors the Linux install):
#
#   <out>/bin/dalvikvm64, <out>/bin/dex2oat (boot image and ahead-of-time app compiles)
#   <out>/lib/art/*.so              libart and the libraries it needs (Mach-O)
#   <out>/lib/java/dex/art/*.jar    boot class path: core-oj, core-libart (dex)
#
# Then:  <out>/bin/dalvikvm64 -cp hello.dex Hello
#
# Needs: Xcode clang, cmake, ninja, python3, Homebrew lz4/xz/icu4c, a JDK 17+
# (JAVA_HOME, else Homebrew openjdk@21) and Android build-tools d8
# (ANDROID_HOME, else ~/Library/Android/sdk). See docs/ART_PORT.md.
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

usage() {
  sed -n '2,17p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'
  exit 2
}

die() { echo "build-macos: $*" >&2; exit 1; }
step() { echo "==> $*"; }

[[ $# -ge 1 ]] || usage
ART_SRC="$(cd "$1" && pwd)" || die "no such directory: $1"
shift
lane_root="$(dirname "$ART_SRC")"
OUT_DIR="$lane_root/out-macos"
BUILD_DIR="$lane_root/build-macos"
RUN_TEST=1
while [[ $# -gt 0 ]]; do
  case "$1" in
    --out) OUT_DIR="$2"; shift 2 ;;
    --build) BUILD_DIR="$2"; shift 2 ;;
    --no-test) RUN_TEST=0; shift ;;
    -h|--help) usage ;;
    *) die "unknown argument: $1" ;;
  esac
done

[[ "$(uname -s)" == Darwin && "$(uname -m)" == arm64 ]] || die "macOS on arm64 only"
[[ -f "$ART_SRC/art/runtime/runtime.cc" ]] || die "$ART_SRC is not an art_standalone checkout"

# ------------------------------------------------------------------ tools
for tool in cmake ninja python3 git zip; do
  command -v "$tool" > /dev/null || die "missing $tool (brew install $tool)"
done
brew_prefix="$(brew --prefix 2> /dev/null || echo /opt/homebrew)"
for formula in lz4 xz icu4c; do
  [[ -d "$brew_prefix/opt/$formula" ]] || die "missing Homebrew $formula (brew install $formula)"
done
if [[ -z "${JAVA_HOME:-}" ]]; then
  JAVA_HOME="$brew_prefix/opt/openjdk@21"
fi
[[ -x "$JAVA_HOME/bin/javac" ]] || die "no javac under JAVA_HOME=$JAVA_HOME (brew install openjdk@21)"
export JAVA_HOME
javac="$JAVA_HOME/bin/javac"
jar="$JAVA_HOME/bin/jar"
sdk="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
d8="$(ls -d "$sdk"/build-tools/*/d8 2> /dev/null | sort -V | tail -1)"
[[ -x "$d8" ]] || die "no d8 under $sdk/build-tools (install Android build-tools)"
zipalign="$(dirname "$d8")/zipalign"
[[ -x "$zipalign" ]] || die "no zipalign next to $d8"

started=$(date +%s)

# ------------------------------------------------------------------ patches
# Each patch is applied once; a patch that is already in the tree is skipped,
# one that neither applies nor reverses means the checkout has diverged.
step "patches"
for patch in "$here"/patches/*.patch; do
  name="$(basename "$patch")"
  if git -C "$ART_SRC" apply --reverse --check "$patch" 2> /dev/null; then
    echo "    $name: already applied"
  elif git -C "$ART_SRC" apply --check "$patch" 2> /dev/null; then
    git -C "$ART_SRC" apply "$patch"
    echo "    $name: applied"
  else
    die "$name neither applies nor is already applied to $ART_SRC"
  fi
done

# ------------------------------------------------------------------ vixl
# dex2oat's arm64 backend assembles with VIXL. The compiler sources in
# art_standalone use VIXL's 2020 register classes, first in android12-release.
VIXL_SRC="$lane_root/vixl12"
VIXL_COMMIT=04abb294be51e0a74716309c552dd95c7bc21a3a
if [[ ! -f "$VIXL_SRC/src/aarch64/macro-assembler-aarch64.h" ]]; then
  step "vixl: fetch android12-release"
  git clone -q --depth 1 -b android12-release https://android.googlesource.com/platform/external/vixl "$VIXL_SRC" \
    || die "could not fetch vixl"
fi
[[ "$(git -C "$VIXL_SRC" rev-parse HEAD)" == "$VIXL_COMMIT" ]] \
  || die "$VIXL_SRC is not vixl $VIXL_COMMIT (android12-release)"

# ------------------------------------------------------------------ native
step "native: cmake + ninja ($BUILD_DIR)"
mkdir -p "$BUILD_DIR"
cmake -S "$here" -B "$BUILD_DIR" -G Ninja -DART_SRC="$ART_SRC" -DVIXL_SRC="$VIXL_SRC" \
  -DHOMEBREW_PREFIX="$brew_prefix" > "$BUILD_DIR/cmake-configure.log" 2>&1 \
  || { cat "$BUILD_DIR/cmake-configure.log"; die "cmake configure failed"; }
ninja -C "$BUILD_DIR"

# ------------------------------------------------------------------ java
# libcore's own lists decide what is OpenJDK (core-oj) and what is Android
# (core-libart, which also carries ICU4J as android.icu).
step "java: libcore + ICU4J -> core-oj / core-libart dex jars"
jbuild="$BUILD_DIR/java"
rm -rf "$jbuild"
mkdir -p "$jbuild/classes" "$jbuild/empty-bootclasspath"
cat > "$jbuild/lists.mk" <<'EOF'
include openjdk_java_files.mk
include non_openjdk_java_files.mk
$(info OJ $(sort $(openjdk_java_files)))
$(info LIBART $(sort $(non_openjdk_java_files)))
all: ;
EOF
(cd "$ART_SRC/libcore" && make -s -f "$jbuild/lists.mk") > "$jbuild/lists.txt"
grep '^OJ ' "$jbuild/lists.txt" | tr ' ' '\n' | grep '\.java$' > "$jbuild/oj-srcs.txt"
grep '^LIBART ' "$jbuild/lists.txt" | tr ' ' '\n' | grep '\.java$' > "$jbuild/libart-srcs.txt"
[[ -s "$jbuild/oj-srcs.txt" && -s "$jbuild/libart-srcs.txt" ]] || die "could not read libcore source lists"
{
  sed "s|^|$ART_SRC/libcore/|" "$jbuild/oj-srcs.txt" "$jbuild/libart-srcs.txt"
  find "$ART_SRC/external/icu/android_icu4j/src/main/java" -name '*.java'
} > "$jbuild/all-srcs.txt"

# The core library is its own boot class path: compile everything in one
# javac run against an empty one, at the Java 8 language level libcore uses.
"$javac" -J-Xmx6g -source 8 -target 8 -encoding UTF-8 -nowarn -Xmaxerrs 50 \
  -bootclasspath "$jbuild/empty-bootclasspath" -XDignore.symbol.file \
  -d "$jbuild/classes" @"$jbuild/all-srcs.txt" > "$jbuild/javac.log" 2>&1 \
  || { tail -40 "$jbuild/javac.log"; die "javac failed"; }

# Split class files by origin: a class (and its nested classes) belongs to
# core-oj when its source is in openjdk_java_files.
(cd "$jbuild/classes" && find . -name '*.class' | sed 's|^\./||') > "$jbuild/all-classes.txt"
awk -v ojlist="$jbuild/oj-srcs.txt" '
  BEGIN {
    while ((getline line < ojlist) > 0) {
      sub(/^ojluni\/src\/(main|lambda)\/java\//, "", line); sub(/\.java$/, "", line); oj[line] = 1
    }
  }
  { outer = $0; sub(/\.class$/, "", outer); sub(/\$.*$/, "", outer)
    if (outer in oj) print $0 > "/dev/stdout"; else print $0 > "/dev/stderr" }
' "$jbuild/all-classes.txt" > "$jbuild/oj-classes.txt" 2> "$jbuild/libart-classes.txt"
(cd "$jbuild/classes" && "$jar" cf "$jbuild/core-oj-classes.jar" @"$jbuild/oj-classes.txt")
(cd "$jbuild/classes" && "$jar" cf "$jbuild/core-libart-classes.jar" @"$jbuild/libart-classes.txt")

# min-api 28: keeps default/static interface methods as-is (no companion
# classes in the boot class path) and emits dex 039, which ART 10 reads.
dex_jar() {  # name classes.jar other.jar resource-dir...
  local name="$1" classes="$2" other="$3"; shift 3
  local work="$jbuild/$name"
  mkdir -p "$work/dex" "$work/res"
  "$d8" --min-api 28 --output "$work/dex" --classpath "$other" "$classes" > "$work/d8.log" 2>&1 \
    || { cat "$work/d8.log"; die "d8 failed for $name"; }
  for res in "$@"; do
    # Java resources: every non-source file under the resource root.
    rsync -a --exclude '*.java' "$res/" "$work/res/"
  done
  find "$work/res" -type d -empty -delete
  rm -f "$jbuild/$name.jar" "$work/unaligned.jar"
  # classes.dex is stored (not deflated) and 4-byte aligned, so ART maps it
  # from the file instead of inflating a private copy: Hello's peak memory
  # footprint goes from 16 MB to 9 MB.
  (cd "$work/dex" && zip -q -0 -X "$work/unaligned.jar" classes*.dex)
  if [[ -n "$(ls -A "$work/res")" ]]; then
    (cd "$work/res" && zip -q -X -r "$work/unaligned.jar" .)
  fi
  "$zipalign" -f -p 4 "$work/unaligned.jar" "$jbuild/$name.jar"
}
dex_jar core-oj-hostdex "$jbuild/core-oj-classes.jar" "$jbuild/core-libart-classes.jar" \
  "$ART_SRC/libcore/ojluni/src/main/resources" "$ART_SRC/libcore/luni/src/main/java"
dex_jar core-libart-hostdex "$jbuild/core-libart-classes.jar" "$jbuild/core-oj-classes.jar" \
  "$ART_SRC/external/icu/android_icu4j/resources"

# ------------------------------------------------------------------ install
step "install -> $OUT_DIR"
rm -rf "$OUT_DIR/bin" "$OUT_DIR/lib"
mkdir -p "$OUT_DIR/bin" "$OUT_DIR/lib/art" "$OUT_DIR/lib/java/dex/art"
cp -p "$BUILD_DIR/bin/dalvikvm64" "$BUILD_DIR/bin/dex2oat" "$OUT_DIR/bin/"
ln -sf dalvikvm64 "$OUT_DIR/bin/dalvikvm"
cp -p "$BUILD_DIR"/lib/art/*.so "$OUT_DIR/lib/art/"
cp -p "$jbuild/core-oj-hostdex.jar" "$jbuild/core-libart-hostdex.jar" "$OUT_DIR/lib/java/dex/art/"

elapsed=$(( $(date +%s) - started ))
echo "    built in ${elapsed}s"

# ------------------------------------------------------------------ smoke test
if [[ "$RUN_TEST" == 1 ]]; then
  step "test: Hello.dex"
  tdir="$BUILD_DIR/test"
  rm -rf "$tdir"
  mkdir -p "$tdir/classes" "$tdir/android-data"
  "$javac" --release 8 -nowarn -d "$tdir/classes" "$here/test/Hello.java" 2> /dev/null
  "$d8" --min-api 28 --output "$tdir" "$tdir/classes/Hello.class"
  mv "$tdir/classes.dex" "$tdir/hello.dex"
  got="$(ANDROID_DATA="$tdir/android-data" "$OUT_DIR/bin/dalvikvm64" -cp "$tdir/hello.dex" Hello 2> "$tdir/stderr.log")" \
    || { cat "$tdir/stderr.log"; die "dalvikvm64 exited non-zero"; }
  [[ "$got" == "Hello from ART on macOS" ]] || { cat "$tdir/stderr.log"; die "unexpected output: $got"; }
  echo "    $OUT_DIR/bin/dalvikvm64 -cp hello.dex Hello -> $got"

  # Broader runtime checks (threads, monitors, park/unpark, GC with a small
  # heap, reflection, file I/O); Smoke exits with its failure count.
  step "test: Smoke.dex"
  mkdir -p "$tdir/smoke-classes"
  "$javac" --release 8 -nowarn -d "$tdir/smoke-classes" "$here/test/Smoke.java" 2> /dev/null
  "$d8" --min-api 28 --output "$tdir" "$tdir"/smoke-classes/*.class
  mv "$tdir/classes.dex" "$tdir/smoke.dex"
  ANDROID_DATA="$tdir/android-data" "$OUT_DIR/bin/dalvikvm64" -Xmx16m -cp "$tdir/smoke.dex" Smoke \
    > "$tdir/smoke.out" 2> "$tdir/smoke.err" \
    || { cat "$tdir/smoke.out" "$tdir/smoke.err"; die "Smoke failed"; }
  sed 's/^/    /' "$tdir/smoke.out"

  # JNI calls with stack-passed arguments (Apple arm64 calling convention).
  step "test: JniArgs.dex + libjniargs.dylib"
  mkdir -p "$tdir/jni-classes"
  clang -dynamiclib -O1 -I"$ART_SRC/libnativehelper/include/nativehelper" \
    -o "$tdir/libjniargs.dylib" "$here/test/jniargs.c"
  "$javac" --release 8 -nowarn -d "$tdir/jni-classes" "$here/test/JniArgs.java" 2> /dev/null
  "$d8" --min-api 28 --output "$tdir" "$tdir"/jni-classes/*.class
  mv "$tdir/classes.dex" "$tdir/jniargs.dex"
  ANDROID_DATA="$tdir/android-data" "$OUT_DIR/bin/dalvikvm64" -cp "$tdir/jniargs.dex" JniArgs \
    "$tdir/libjniargs.dylib" > "$tdir/jniargs.out" 2> "$tdir/jniargs.err" \
    || { cat "$tdir/jniargs.out" "$tdir/jniargs.err"; die "JniArgs failed"; }
  sed 's/^/    /' "$tdir/jniargs.out"

  # Footprint budgets (pass criteria next to J1, see docs/ART_PORT.md):
  # runtime on disk < 100 MB; Hello max RSS < 60 MB and startup < 300 ms
  # (median of 3 warm runs); idle CPU ~0%.
  step "budgets"
  disk_kb=$(du -sk "$OUT_DIR/bin" "$OUT_DIR/lib" | awk '{s += $1} END {print s}')
  echo "    disk: $((disk_kb / 1024)) MB (bin + lib, budget 100 MB)"
  [[ $disk_kb -lt $((100 * 1024)) ]] || die "runtime is ${disk_kb} KB on disk, over 100 MB"

  ANDROID_DATA="$tdir/android-data" "$OUT_DIR/bin/dalvikvm64" -cp "$tdir/hello.dex" Hello \
    > /dev/null 2>&1  # warm the file cache and dyld's closure for the new binaries
  : > "$tdir/hello-time.txt"
  for _ in 1 2 3; do
    ANDROID_DATA="$tdir/android-data" /usr/bin/time -l "$OUT_DIR/bin/dalvikvm64" \
      -cp "$tdir/hello.dex" Hello 2>&1 > /dev/null \
      | awk '/ real /{r=$1} /maximum resident set size/{m=$1} END {print r, m}' >> "$tdir/hello-time.txt"
  done
  read -r real_s rss_b < <(sort -n "$tdir/hello-time.txt" | sed -n 2p)
  rss_max=$(awk '{print $2}' "$tdir/hello-time.txt" | sort -n | tail -1)
  echo "    hello: median ${real_s} s, max RSS $((rss_max / 1048576)) MB (budgets 0.3 s, 60 MB)"
  [[ $rss_max -lt $((60 * 1048576)) ]] || die "hello max RSS ${rss_max} B is over 60 MB"
  awk -v r="$real_s" 'BEGIN {exit !(r < 0.3)}' || die "hello took ${real_s} s, over 300 ms"

  mkdir -p "$tdir/idle-classes"
  "$javac" --release 8 -nowarn -d "$tdir/idle-classes" "$here/test/Idle.java" 2> /dev/null
  "$d8" --min-api 28 --output "$tdir" "$tdir/idle-classes/Idle.class"
  mv "$tdir/classes.dex" "$tdir/idle.dex"
  ANDROID_DATA="$tdir/android-data" "$OUT_DIR/bin/dalvikvm64" -cp "$tdir/idle.dex" Idle 6000 \
    > "$tdir/idle.out" 2> /dev/null &
  idle_pid=$!
  for _ in $(seq 50); do grep -q idle "$tdir/idle.out" 2> /dev/null && break; sleep 0.1; done
  cpu_cs() {  # CPU time of a process in centiseconds, from ps's [h:]mm:ss.cc
    ps -o cputime= -p "$1" | awk -F'[:.]' '{n = NF; print ((n > 3 ? $(n-3) * 3600 : 0) + $(n-2) * 60 + $(n-1)) * 100 + $n}'
  }
  sleep 1
  cpu0=$(cpu_cs "$idle_pid")
  sleep 3
  cpu1=$(cpu_cs "$idle_pid")
  idle_rss_kb=$(ps -o rss= -p "$idle_pid" | tr -d ' ')
  wait "$idle_pid" || die "Idle exited non-zero"
  echo "    idle: $((cpu1 - cpu0)) cs CPU over 3 s, RSS $((idle_rss_kb / 1024)) MB, 1 process"
  [[ $((cpu1 - cpu0)) -le 3 ]] || die "idle VM used $((cpu1 - cpu0)) cs CPU in 3 s (budget ~0%)"
fi
