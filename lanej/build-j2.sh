#!/usr/bin/env bash
# Lane J: the framework jar, the framework resources, the boot image, the
# denizen-art launcher and the test APK, on top of an ART build from
# art/build-macos.sh. Then runs the test APK and four unmodified F-Droid APKs
# (DadosD, Mindful scale, BmiCalc, Clean Timer) through scripted mouse and
# keyboard input, and enforces lane J's budgets on each.
#
#   lanej/build-j2.sh <art_standalone checkout> [--out DIR] [--build DIR] [--work DIR] [--no-test] [--install]
#
# --work DIR holds the intermediates (default <build>/lanej), so builds from several checkouts
# can share one ART build without overwriting each other.
# --install copies the runtime (bin/, lib/) to ~/Library/Application Support/Denizen/art,
# where `denizen install` and `denizen run` find denizen-art (DENIZEN_ART_ROOT overrides that path).
# DENIZEN_DADOSD_APK, DENIZEN_MINDFUL_APK, DENIZEN_BMICALC_APK and DENIZEN_CLEANTIMER_APK override where
# the F-Droid APKs are read from (each is fetched from f-droid.org and checked
# against its published SHA-256 when missing).
#
# Budgets, per app: peak memory footprint < 60 MB, first frame < 200 ms
# (median of 3 warm launches), idle CPU < 1% (cpu time over 3 s), one process.
#
# Installs into the ART output tree:
#   <out>/bin/denizen-art                              launcher: denizen-art <app.apk>
#   <out>/lib/java/dex/art/denizen-framework.jar       android.* (our own framework), dex
#   <out>/lib/java/res/denizen-framework-res.apk       @android: resources (from the SDK's android.jar)
#   <out>/lib/java/dex/art/oat/arm64/boot*         boot image of core-oj, core-libart, bouncycastle, okhttp, denizen-framework
#   <out>/bin/denizen-compile                          denizen-compile <app.apk>: verify its dex ahead of time
#   <out>/lib/art/libdenizen-tls.dylib                 TLS (OpenSSL, macOS trust), opened on first use
#   <out>/lib/java/dex/art/org.apache.http.legacy.jar  Apache HTTP client, for apps that ask for it
#
# Needs, besides what art/build-macos.sh needs: Homebrew openssl@3 (its static libraries are linked in).
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
die() { echo "build-j2: $*" >&2; exit 1; }
step() { echo "==> $*"; }
trap 'echo "build-j2: failed at line $LINENO" >&2' ERR

[[ $# -ge 1 ]] || { sed -n '2,26p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'; exit 2; }
ART_SRC="$(cd "$1" && pwd)" || die "no such directory: $1"
shift
lane_root="$(dirname "$ART_SRC")"
OUT_DIR="$lane_root/out-macos"
BUILD_DIR="$lane_root/build-macos"
WORK_DIR=""
RUN_TEST=1
INSTALL=0
while [[ $# -gt 0 ]]; do
  case "$1" in
    --out) OUT_DIR="$2"; shift 2 ;;
    --build) BUILD_DIR="$2"; shift 2 ;;
    --work) WORK_DIR="$2"; shift 2 ;;
    --no-test) RUN_TEST=0; shift ;;
    --install) INSTALL=1; shift ;;
    *) die "unknown argument: $1" ;;
  esac
done

FOOTPRINT_BUDGET_MB=60
FIRST_FRAME_BUDGET_MS=200
IDLE_BUDGET_CPU_S=0.03   # over 3 s: 1%
DADOSD_URL="https://f-droid.org/repo/com.tmendes.dadosd_4.apk"
DADOSD_SHA256="fc5b2785dabae3b824bf309764d99441ea2365db00b664eed25d7eb9b51ad2f7"
# J4 step 1: the smallest F-Droid AppCompat app with only activities, a Toolbar and plain widgets.
MINDFUL_URL="https://f-droid.org/repo/biz.binarysolutions.mindfulscale_9.apk"
MINDFUL_SHA256="af8db5fa8b4cdf385725f06033e2831740c5eaeba4606c7660896c354a38923b"
# J4 step 2: an AppCompat app built on Fragments (two <fragment> tags, one replaced at run time).
BMICALC_URL="https://f-droid.org/repo/com.ei.bmicalc_1.apk"
BMICALC_SHA256="973d23867addd028431409b2d7d1c441954b10a0a060f3715d1cd2aee754873f"
# J4 step 3: an AppCompat app with a RecyclerView (LinearLayoutManager, ItemTouchHelper swipe to remove).
CLEANTIMER_URL="https://f-droid.org/repo/com.mzhang.cleantimer_2.apk"
CLEANTIMER_SHA256="7220acf551e8c729a0df8e1809209f2dff8eec0ec77cc88456f211b05a375cec"

core_classes="$BUILD_DIR/java/core-oj-classes.jar:$BUILD_DIR/java/core-libart-classes.jar"
for f in "$BUILD_DIR/java/core-oj-classes.jar" "$BUILD_DIR/java/core-libart-classes.jar" \
         "$OUT_DIR/lib/art/libart.so" "$OUT_DIR/lib/art/libandroidfw.so"; do
  [[ -f "$f" ]] || die "missing $f: run art/build-macos.sh first"
done
export JAVA_HOME="${JAVA_HOME:-$(brew --prefix)/opt/openjdk@21}"
sdk="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
d8="$(ls -d "$sdk"/build-tools/*/d8 2> /dev/null | sort -V | tail -1)"
[[ -x "$d8" ]] || die "no d8 under $sdk/build-tools"
work="${WORK_DIR:-$BUILD_DIR/lanej}"
mkdir -p "$work"

step "crypto: external/bouncycastle -> bouncycastle-hostdex.jar (com.android.org.bouncycastle)"
# libcore's security.properties names com.android.org.bouncycastle.jce.provider.BouncyCastleProvider
# for ciphers, digests, MACs and key factories (AES/GCM, SHA-256, HMAC, RSA, EC). The ART tree
# carries AOSP's stripped-down BouncyCastle; AOSP's one jarjar rule (org.bouncycastle.** ->
# com.android.@0) is applied to the sources here, code and class-name strings alike.
bc_root="$ART_SRC/external/bouncycastle/bcprov/src/main/java"
[[ -d "$bc_root/org/bouncycastle" ]] || die "no BouncyCastle sources under $bc_root"
rm -rf "$work/bc-src" "$work/bc-classes" "$work/bc-dex"
mkdir -p "$work/bc-src/com/android" "$work/bc-classes" "$work/bc-dex"
# OpenSSLDigest needs Conscrypt, which this runtime does not have (as ATL's host build).
rsync -a --exclude AndroidDigestFactoryOpenSSL.java --exclude OpenSSLDigest.java \
  "$bc_root/org" "$work/bc-src/com/android/"
find "$work/bc-src" -name '*.java' -print0 | xargs -0 perl -pi -e \
  's/(?<![\w.])org\.bouncycastle/com.android.org.bouncycastle/g; s/(?<![\w\/])org\/bouncycastle/com\/android\/org\/bouncycastle/g'
"$JAVA_HOME/bin/javac" -source 8 -target 8 -encoding UTF-8 -nowarn -Xlint:-options \
  -bootclasspath "$core_classes" -d "$work/bc-classes" \
  $(find "$work/bc-src" -name '*.java') > "$work/bc-javac.log" 2>&1 \
  || { cat "$work/bc-javac.log"; die "BouncyCastle javac failed"; }
"$d8" --min-api 28 --classpath "$BUILD_DIR/java/core-oj-classes.jar" \
  --classpath "$BUILD_DIR/java/core-libart-classes.jar" --output "$work/bc-dex" \
  $(find "$work/bc-classes" -name '*.class')
rm -f "$work/bc-unaligned.jar"
(cd "$work/bc-dex" && zip -q -0 -X "$work/bc-unaligned.jar" classes*.dex)
"$(dirname "$d8")/zipalign" -f -p 4 "$work/bc-unaligned.jar" "$OUT_DIR/lib/java/dex/art/bouncycastle-hostdex.jar"

step "http: external/okhttp -> okhttp-hostdex.jar (com.android.okhttp)"
# libcore's java.net.URL hands http: and https: to com.android.okhttp.HttpHandler and HttpsHandler
# (HttpURLConnection; javax.crypto's JceSecurity makes an http: URL the first time a Cipher is
# initialised). The ART tree carries Android's okhttp; its jarjar rules (com.squareup.** ->
# com.android.@1, okio.** -> com.android.okhttp.okio.@1) are applied to the sources here, and its
# Android Platform.java replaces the common one, as AOSP's build does. https needs a TLS provider,
# which this runtime does not have yet: https connections fail when they handshake.
ok_root="$ART_SRC/external/okhttp"
[[ -d "$ok_root/android/main/java" ]] || die "no okhttp sources under $ok_root"
rm -rf "$work/ok-src" "$work/ok-classes" "$work/ok-dex"
mkdir -p "$work/ok-src/plain" "$work/ok-src/com/android/okhttp/okio" "$work/ok-classes" "$work/ok-dex"
for d in okhttp/src/main/java okhttp-urlconnection/src/main/java okhttp-android-support/src/main/java \
         okio/okio/src/main/java android/main/java; do  # android/ last: its Platform.java wins
  rsync -a "$ok_root/$d/" "$work/ok-src/plain/"
done
rsync -a "$work/ok-src/plain/com/squareup/" "$work/ok-src/com/android/"
rsync -a "$work/ok-src/plain/okio/" "$work/ok-src/com/android/okhttp/okio/"
rm -rf "$work/ok-src/plain"
find "$work/ok-src" -name '*.java' -print0 | xargs -0 perl -pi -e \
  's/(?<![\w.])com\.squareup\./com.android./g; s/(?<![\w.])okio\./com.android.okhttp.okio./g; s/^package okio;/package com.android.okhttp.okio;/'
"$JAVA_HOME/bin/javac" -source 8 -target 8 -encoding UTF-8 -nowarn -Xlint:-options \
  -bootclasspath "$core_classes" -d "$work/ok-classes" \
  $(find "$work/ok-src" -name '*.java') > "$work/ok-javac.log" 2>&1 \
  || { cat "$work/ok-javac.log"; die "okhttp javac failed"; }
"$d8" --min-api 28 --classpath "$BUILD_DIR/java/core-oj-classes.jar" \
  --classpath "$BUILD_DIR/java/core-libart-classes.jar" --output "$work/ok-dex" \
  $(find "$work/ok-classes" -name '*.class')
rm -f "$work/ok-unaligned.jar"
(cd "$work/ok-dex" && zip -q -0 -X "$work/ok-unaligned.jar" classes*.dex)
"$(dirname "$d8")/zipalign" -f -p 4 "$work/ok-unaligned.jar" "$OUT_DIR/lib/java/dex/art/okhttp-hostdex.jar"

step "http legacy: external/apache-http -> org.apache.http.legacy.jar (not on the boot class path)"
# Android's Apache HTTP client (org.apache.http, commons-codec, commons-logging), which Volley and
# older apps use. As on Android 9 and later it is a shared library, not a boot jar: ActivityThread
# adds it after the APK for apps that declare <uses-library android:name="org.apache.http.legacy">
# or target API 27 or lower, so other apps neither load it nor see its classes.
ah_root="$ART_SRC/external/apache-http/src"
[[ -d "$ah_root/org/apache/http" ]] || die "no apache-http sources under $ah_root"
rm -rf "$work/ah-classes" "$work/ah-dex"
mkdir -p "$work/ah-classes" "$work/ah-dex"
"$JAVA_HOME/bin/javac" -source 8 -target 8 -encoding UTF-8 -nowarn -Xlint:-options \
  -bootclasspath "$core_classes" -d "$work/ah-classes" \
  $(find "$ah_root" -name '*.java') > "$work/ah-javac.log" 2>&1 \
  || { cat "$work/ah-javac.log"; die "apache-http javac failed"; }
"$d8" --min-api 28 --classpath "$BUILD_DIR/java/core-oj-classes.jar" \
  --classpath "$BUILD_DIR/java/core-libart-classes.jar" --output "$work/ah-dex" \
  $(find "$work/ah-classes" -name '*.class')
rm -f "$work/ah-unaligned.jar"
(cd "$work/ah-dex" && zip -q -0 -X "$work/ah-unaligned.jar" classes*.dex)
"$(dirname "$d8")/zipalign" -f -p 4 "$work/ah-unaligned.jar" "$OUT_DIR/lib/java/dex/art/org.apache.http.legacy.jar"

step "framework: android.* -> denizen-framework.jar"
rm -rf "$work/fw-classes" "$work/fw-dex"
mkdir -p "$work/fw-classes" "$work/fw-dex"
"$JAVA_HOME/bin/javac" -source 8 -target 8 -encoding UTF-8 -nowarn -Xlint:-options \
  -bootclasspath "$core_classes" -d "$work/fw-classes" \
  $(find "$here/framework/src" -name '*.java') > "$work/fw-javac.log" 2>&1 \
  || { cat "$work/fw-javac.log"; die "framework javac failed"; }
"$d8" --min-api 28 --classpath "$BUILD_DIR/java/core-oj-classes.jar" \
  --classpath "$BUILD_DIR/java/core-libart-classes.jar" --output "$work/fw-dex" \
  $(find "$work/fw-classes" -name '*.class')
rm -f "$work/denizen-framework.jar"
rm -f "$work/fw-unaligned.jar"
(cd "$work/fw-dex" && zip -q -0 -X "$work/fw-unaligned.jar" classes*.dex)  # stored: ART maps it
"$(dirname "$d8")/zipalign" -f -p 4 "$work/fw-unaligned.jar" "$work/denizen-framework.jar"
cp "$work/denizen-framework.jar" "$OUT_DIR/lib/java/dex/art/"

step "framework resources: android.jar (android-35) -> denizen-framework-res.apk"
# The SDK's android.jar carries the platform's compiled framework resources
# (resources.arsc + res/): the @android: styles, themes, drawables and colors.
# resources.arsc stays stored so libandroidfw maps it instead of inflating
# 17 MB; watch, car, TV and ldpi variants are never selected here and are left out.
platform_jar="$sdk/platforms/android-35/android.jar"
[[ -f "$platform_jar" ]] || die "missing $platform_jar (install platforms;android-35)"
rm -rf "$work/fwres" "$work/fwres-unaligned.apk"
mkdir -p "$work/fwres" "$OUT_DIR/lib/java/res"
(cd "$work/fwres" \
  && unzip -q "$platform_jar" resources.arsc AndroidManifest.xml 'res/*' \
       -x 'res/*-ldpi*' 'res/*watch*' 'res/*-car*' 'res/*television*' \
  && zip -q -0 -X "$work/fwres-unaligned.apk" resources.arsc \
  && zip -q -X -r "$work/fwres-unaligned.apk" AndroidManifest.xml res)
"$(dirname "$d8")/zipalign" -f -p 4 "$work/fwres-unaligned.apk" "$OUT_DIR/lib/java/res/denizen-framework-res.apk"


step "boot image: core-oj + core-libart + bouncycastle + okhttp + denizen-framework -> lib/java/dex/art/oat/arm64"
# Every denizen-framework class and the core classes in framework/preloaded-classes
# go into the boot image: verified, their strings and types resolved and, where
# dex2oat can do it safely, initialised. The image maps at the address it was
# built for, inside the heap's reference window (kHeapReferenceBase + 0x70000000),
# so its pages stay clean and file-backed. quicken compiles no machine code.
# The boot jars are recorded under fixed names (/denizen/art/<jar>, which the launcher and
# denizen-compile pass as -Xbootclasspath-locations), not their paths here, so the image and
# odex files compiled against it still match when the runtime is installed elsewhere.
dex2oat="$OUT_DIR/bin/dex2oat"
[[ -x "$dex2oat" ]] || die "no $dex2oat (run art/build-macos.sh first)"
dexdump="$(dirname "$d8")/dexdump"
jars="$OUT_DIR/lib/java/dex/art"
{
  grep -v '^#' "$here/framework/preloaded-classes"
  # LC_ALL=C: dexdump prints string constants as raw MUTF-8 (android.util.Patterns has surrogates).
  "$dexdump" "$work/fw-dex/classes.dex" | LC_ALL=C sed -n "s/^  Class descriptor  : 'L\(.*\);'$/\1/p" | tr '/' '.'
} | sort -u > "$work/image-classes.txt"
rm -rf "$jars/oat"
mkdir -p "$jars/oat/arm64"
"$dex2oat" --runtime-arg -Xms64m --runtime-arg -Xmx1g \
  --dex-file="$jars/core-oj-hostdex.jar" --dex-location=/denizen/art/core-oj-hostdex.jar \
  --dex-file="$jars/core-libart-hostdex.jar" --dex-location=/denizen/art/core-libart-hostdex.jar \
  --dex-file="$jars/bouncycastle-hostdex.jar" --dex-location=/denizen/art/bouncycastle-hostdex.jar \
  --dex-file="$jars/okhttp-hostdex.jar" --dex-location=/denizen/art/okhttp-hostdex.jar \
  --dex-file="$jars/denizen-framework.jar" --dex-location=/denizen/art/denizen-framework.jar \
  --image="$jars/oat/arm64/boot.art" --oat-file="$jars/oat/arm64/boot.oat" \
  --oat-location="$jars/oat/arm64/boot.oat" --base=0x200070000000 --instruction-set=arm64 \
  --compiler-filter=quicken --image-classes="$work/image-classes.txt" \
  > "$work/boot-image.log" 2>&1 || { cat "$work/boot-image.log"; die "dex2oat failed on the boot image"; }
echo "    $(wc -l < "$work/image-classes.txt" | tr -d ' ') image classes, $(du -ch "$jars"/oat/arm64/boot* | tail -1 | cut -f1) on disk"
install -m 755 "$here/launcher/denizen-compile" "$OUT_DIR/bin/denizen-compile"
# An installed app's executable (JavaAppBundle copies it into Contents/MacOS).
clang -O2 -Wall -Werror "$here/launcher/denizen_app_stub.c" -o "$OUT_DIR/bin/denizen-app-stub"

step "launcher: denizen-art"
# Ogg Vorbis for MediaPlayer and SoundPool (Core Audio has no Vorbis decoder): stb_vorbis, vendored.
clang -O2 -g -w -c "$here/launcher/third_party/stb_vorbis.c" -o "$work/stb_vorbis.o"
clang++ -std=gnu++17 -fobjc-arc -O2 -g -Wall -Wno-unused-parameter \
  -I"$ART_SRC/libnativehelper/include/nativehelper" -I"$ART_SRC/libandroidfw/include" \
  "$here/launcher/denizen_art.mm" "$here/launcher/denizen_sqlite.mm" "$here/launcher/denizen_audio.mm" \
  "$here/launcher/denizen_media.mm" "$work/stb_vorbis.o" \
  -o "$OUT_DIR/bin/denizen-art" \
  -L"$OUT_DIR/lib/art" -lart -landroidfw -lsqlite3 -Wl,-rpath,@executable_path/../lib/art \
  -Wl,-sectcreate,__TEXT,__info_plist,"$here/launcher/denizen-art-Info.plist" \
  -framework AppKit -framework CoreText -framework CoreGraphics -framework ImageIO -framework QuartzCore -framework IOSurface \
  -framework AudioToolbox
# android.media plays and records on AudioToolbox alone: AVFoundation would cost every app its load time.
if otool -L "$OUT_DIR/bin/denizen-art" | grep -q AVFoundation.framework; then die "denizen-art links AVFoundation"; fi

step "launcher: libdenizen-webkit.dylib (android.webkit on WKWebView, opened on first use)"
clang++ -std=gnu++17 -fobjc-arc -O2 -g -Wall -Wno-unused-parameter -dynamiclib \
  -I"$ART_SRC/libnativehelper/include/nativehelper" \
  "$here/launcher/denizen_webview.mm" -o "$OUT_DIR/lib/art/libdenizen-webkit.dylib" \
  -install_name @rpath/libdenizen-webkit.dylib -framework WebKit -framework AppKit
# denizen-art itself must not link WebKit: apps without a WebView would pay its launch cost.
if otool -L "$OUT_DIR/bin/denizen-art" | grep -q WebKit.framework; then die "denizen-art links WebKit"; fi

step "launcher: libdenizen-tls.dylib (javax.net.ssl on OpenSSL and macOS trust, opened on first use)"
# OpenSSL 3 (Apache License 2.0) is linked in from Homebrew's static libraries, so the runtime
# does not depend on Homebrew's OpenSSL being installed; only DzRegisterTlsNatives is exported.
openssl_prefix="$(brew --prefix 2> /dev/null || echo /opt/homebrew)/opt/openssl@3"
[[ -f "$openssl_prefix/lib/libssl.a" && -f "$openssl_prefix/lib/libcrypto.a" ]] \
  || die "missing Homebrew openssl@3 static libraries under $openssl_prefix (brew install openssl@3)"
# -ffile-prefix-map: __FILE__ (OpenSSL's error macros) names the file without this Mac's checkout path.
clang++ -std=gnu++17 -O2 -g -Wall -Wextra -Wno-unused-parameter -Werror -dynamiclib \
  -ffile-prefix-map="$(cd "$here/.." && pwd)"=denizen \
  -I"$ART_SRC/libnativehelper/include/nativehelper" -I"$openssl_prefix/include" \
  "$here/launcher/denizen_tls.cc" "$openssl_prefix/lib/libssl.a" "$openssl_prefix/lib/libcrypto.a" \
  -o "$OUT_DIR/lib/art/libdenizen-tls.dylib" -install_name @rpath/libdenizen-tls.dylib \
  -Wl,-dead_strip -Wl,-exported_symbol,_DzRegisterTlsNatives -framework Security -framework CoreFoundation
echo "    OpenSSL $(sed -n 's/^# *define OPENSSL_FULL_VERSION_STR "\(.*\)"/\1/p' "$openssl_prefix/include/openssl/opensslv.h"), $(du -h "$OUT_DIR/lib/art/libdenizen-tls.dylib" | cut -f1)"
# denizen-art must not link TLS: apps that never use it would pay to load it.
if otool -L "$OUT_DIR/bin/denizen-art" | grep -q -e libdenizen-tls -e libssl -e libcrypto; then die "denizen-art links TLS"; fi

step "launcher: libdenizen-speech.dylib (android.speech.tts on AVSpeechSynthesizer, opened on first use)"
clang++ -std=gnu++17 -fobjc-arc -O2 -g -Wall -Wno-unused-parameter -dynamiclib \
  -I"$ART_SRC/libnativehelper/include/nativehelper" \
  "$here/launcher/denizen_speech.mm" -o "$OUT_DIR/lib/art/libdenizen-speech.dylib" \
  -install_name @rpath/libdenizen-speech.dylib -framework AVFoundation -framework Foundation
# Nor AVFoundation: only apps that speak pay for it.
if otool -L "$OUT_DIR/bin/denizen-art" | grep -q AVFoundation.framework; then die "denizen-art links AVFoundation"; fi

step "test app: hello.apk"
"$here/testapp/build-apk.sh" "$work/testapp" > /dev/null
apk="$work/testapp/hello.apk"
# What denizen install does: verify and quicken the dex once (oat/arm64/hello.odex next to it).
"$OUT_DIR/bin/denizen-compile" "$apk"

# ---------------------------------------------------------------- test helpers

proof="$work/proof"
apps_dir="$work/test-apps-data"

# Test windows stay off screen and never take focus (DENIZEN_HEADLESS=0 to watch them).
export DENIZEN_HEADLESS="${DENIZEN_HEADLESS:-1}"

# denizen-art with test isolation: app data under the build dir, a private clipboard,
# and URLs the app opens logged instead of opened in the browser.
run_app() {
  DENIZEN_APPS_DIR="$apps_dir" DENIZEN_TEST_PASTEBOARD=1 DENIZEN_TEST_NO_OPEN_URL=1 "$OUT_DIR/bin/denizen-art" "$@"
}

footprint_mb() { awk '/peak memory footprint/ {printf "%.1f", $1 / 1048576}' "$1"; }
rss_mb() { awk '/maximum resident set size/ {printf "%.1f", $1 / 1048576}' "$1"; }
cpu_seconds() { ps -o cputime= -p "$1" | awk -F: '{ printf "%.2f", $1 * 60 + $2 }'; }

# Median warm first frame of one APK, in ms (one warm-up launch first).
first_frame_median() {
  local app="$1" i times=()
  DENIZEN_QUIT_AFTER_MS=100 run_app "$app" > /dev/null 2>&1 || true
  for i in 1 2 3; do
    times+=("$(DENIZEN_QUIT_AFTER_MS=100 DENIZEN_FIRST_FRAME_LOG=1 run_app "$app" 2>&1 \
      | sed -n 's/.*first frame \([0-9]*\) ms.*/\1/p' | head -1)")
  done
  printf '%s\n' "${times[@]}" | sort -n | sed -n 2p
}

# Runs one APK through a script under /usr/bin/time -l; log in $2. Then runs the same script
# again with DENIZEN_DAMAGE_CHECK=1 (fresh app data, snapshots aside): at every snapshot the
# launcher redraws the whole window and compares it with what the tiles show, so a change some
# view never invalidated fails the test. That run is kept apart from the measured one, since
# the check's full-window bitmaps would add to its peak footprint.
run_scripted() {
  local app="$1" log="$2" script="$3"
  DENIZEN_APPS_DIR="$apps_dir" DENIZEN_TEST_PASTEBOARD=1 DENIZEN_TEST_NO_OPEN_URL=1 DENIZEN_SCRIPT="$script" DENIZEN_FIRST_FRAME_LOG=1 \
    /usr/bin/time -l "$OUT_DIR/bin/denizen-art" "$app" \
    > /dev/null 2> "$log" < /dev/null || { cat "$log"; die "denizen-art exited non-zero on $app"; }
  local dc="$work/damage-check"
  rm -rf "$dc"
  mkdir -p "$dc/apps" "$dc/proof"
  DENIZEN_APPS_DIR="$dc/apps" DENIZEN_TEST_PASTEBOARD=1 DENIZEN_TEST_NO_OPEN_URL=1 DENIZEN_DAMAGE_CHECK=1 \
    DENIZEN_SCRIPT="${script//$proof\//$dc/proof/}" "$OUT_DIR/bin/denizen-art" "$app" \
    > /dev/null 2> "$log.damage" < /dev/null || { cat "$log.damage"; die "denizen-art exited non-zero on $app (damage check)"; }
  ! grep -q "damage check FAILED" "$log.damage" \
    || { grep "damage check FAILED" "$log.damage"; die "$(basename "$app"): the redrawn tiles differ from a full redraw"; }
  local checks
  checks=$(grep -c "damage check ok" "$log.damage" || true)
  [[ "$checks" -gt 0 ]] || die "$(basename "$app"): no damage checks ran"
  echo "    $(basename "$app" .apk): $checks snapshots match a full redraw"
}

expect_log() {
  local log="$1"; shift
  local line
  for line in "$@"; do
    grep -qF "$line" "$log" || { cat "$log"; die "expected '$line' in $log"; }
  done
}

# The runtime must boot from the boot image and run the app from its odex
# (quickened, verified ahead of time), not from the raw dex.
expect_ahead_of_time() {
  expect_ahead_of_time_with "$OUT_DIR" "$@"
}

# The same, with the runtime under <root> (a copy installed elsewhere).
expect_ahead_of_time_with() {
  local root="$1" app="$2" name="$3" log
  log="$work/$(echo "$3" | tr -c 'A-Za-z0-9.\n' '_')-aot.err"
  DENIZEN_APPS_DIR="$apps_dir" DENIZEN_TEST_PASTEBOARD=1 DENIZEN_TEST_NO_OPEN_URL=1 DENIZEN_ART_OPTS="-verbose:oat" \
    DENIZEN_QUIT_AFTER_MS=100 "$root/bin/denizen-art" "$app" > /dev/null 2> "$log" \
    || { cat "$log"; die "$name failed with -verbose:oat"; }
  ! grep -q "Could not create image space\|Failed to match oat boot class path" "$log" \
    || { grep "image space\|boot class path" "$log"; die "$name did not boot from the boot image"; }
  grep -q "$(basename "$app" .apk).odex is kOatUpToDate with filter quicken" "$log" \
    || { grep -i "odex\|oat" "$log" | head; die "$name did not run from its odex"; }
  echo "    $name: boot image and quickened odex in use"
}

# Idle: cpu time used from 2 s to 5 s after launch, and the process count. On a busy machine
# start-up can run past 2 s and land in the window, so a run over budget gets one more try;
# an app that really works while idle fails both.
idle_check() {
  local app="$1" name="$2" pid t0 t1 children used attempt
  for attempt in 1 2; do
    # The binary itself in the background (not run_app, whose subshell would be $!).
    DENIZEN_APPS_DIR="$apps_dir" DENIZEN_TEST_PASTEBOARD=1 DENIZEN_TEST_NO_OPEN_URL=1 DENIZEN_QUIT_AFTER_MS=6000 \
      "$OUT_DIR/bin/denizen-art" "$app" > /dev/null 2>&1 &
    pid=$!
    sleep 2
    t0=$(cpu_seconds "$pid")
    sleep 3
    t1=$(cpu_seconds "$pid")
    children=$( (pgrep -P "$pid" || true) | wc -l | tr -d ' ')  # pgrep exits 1 when there are none
    wait "$pid" || die "$name exited non-zero in the idle test"
    [[ "$children" == 0 ]] || die "$name started $children child processes"
    used=$(awk -v a="$t0" -v b="$t1" 'BEGIN { printf "%.2f", b - a }')
    echo "    $name idle: ${used} s cpu from 2 s to 5 s (total ${t0} s then ${t1} s), $((children + 1)) process (budget < ${IDLE_BUDGET_CPU_S} s, 1 process)"
    awk -v u="$used" -v b="$IDLE_BUDGET_CPU_S" 'BEGIN { exit !(u < b) }' && return 0
  done
  die "$name idle CPU over budget twice: ${used} s"
}

# Footprint and first-frame budgets for one app.
check_budgets() {
  local name="$1" log="$2" ff="$3" fp
  fp=$(footprint_mb "$log")
  echo "    $name: first frame ${ff} ms (median of 3 warm), peak footprint ${fp} MB, max RSS $(rss_mb "$log") MB"
  [[ -n "$ff" ]] || die "$name logged no first frame"
  (( ff < FIRST_FRAME_BUDGET_MS )) || die "$name first frame ${ff} ms is over ${FIRST_FRAME_BUDGET_MS} ms"
  awk -v f="$fp" -v b="$FOOTPRINT_BUDGET_MB" 'BEGIN { exit !(f < b) }' \
    || die "$name peak footprint ${fp} MB is over ${FOOTPRINT_BUDGET_MB} MB"
}

if [[ "$RUN_TEST" == 1 ]]; then
  rm -rf "$proof" "$apps_dir"
  mkdir -p "$proof"

  step "test: hello.apk: click, type, touch, Intent, Back (scripted input)"
  # Points in the 480x800 dp window: EditText, Greet, the touch pad, Next, Back.
  run_scripted "$apk" "$work/hello-run.err" "wsnap:$proof/hello-1-before.png;\
click:270,175;type:Ada;key:left;key:del;type:d;click:95,232;drag:100,420,300,600;\
down:310,232;wait:80;wsnap:$proof/hello-2-pressed.png;up:310,232;wait:400;\
wsnap:$proof/hello-3-second.png;key:back;wait:300;wsnap:$proof/hello-4-after.png;\
click:310,232;wait:300;click:240,449;wait:300;quit"
  expect_log "$work/hello-run.err" \
    "resumed work.denizen.hello.MainActivity" "J4 selftest: 64 checks passed" "J4 background selftest: 24 checks passed" "greet: Hello, Ada!" "touch down at" "touch up at" \
    "next clicked" "resumed work.denizen.hello.SecondActivity" "destroyed work.denizen.hello.SecondActivity" \
    "back button clicked" "destroyed work.denizen.hello.MainActivity"
  [[ "$(grep -c 'resumed work.denizen.hello.SecondActivity' "$work/hello-run.err")" == 2 ]] \
    || die "SecondActivity should have been started twice"
  for s in 1-before 2-pressed 3-second 4-after; do
    [[ -s "$proof/hello-$s.png" ]] || die "no snapshot $proof/hello-$s.png"
  done
  check_budgets "hello.apk" "$work/hello-run.err" "$(first_frame_median "$apk")"
  idle_check "$apk" "hello.apk"
  expect_ahead_of_time "$apk" "hello.apk"

  step "test: hello.apk throws (on the main thread, then on a background thread): the user is told why"
  # hello.apk starts through a disabled activity-alias (every launcher disabled: the first one),
  # as DuckDuckGo does. -Ddenizen.test.crash makes its MainActivity throw. A launch from Finder would
  # show an alert; automated runs print its text. Either way the trace goes to the log file.
  for where in main thread; do
    logs="$work/crash-logs-$where"
    rm -rf "$logs"
    if DENIZEN_LOG_DIR="$logs" DENIZEN_ART_OPTS="-Ddenizen.test.crash=$where" DENIZEN_QUIT_AFTER_MS=1500 run_app "$apk" \
        > /dev/null 2>&1; then
      die "hello.apk exited 0 after throwing on the $where thread"
    fi
    grep -q "denizen-art: alert: Hello ART stopped: java.lang.IllegalStateException: test crash on" "$logs/hello.log" \
      || { cat "$logs/hello.log"; die "no alert for an exception on the $where thread"; }
    grep -q "at work.denizen.hello.MainActivity" "$logs/hello.log" \
      || { cat "$logs/hello.log"; die "the log has no trace for an exception on the $where thread"; }
    echo "    $where thread: $(grep -o 'Hello ART stopped: .*' "$logs/hello.log"); trace in the log"
  done

  step "test: webtest.apk: WebView on WKWebView (bridge, console, evaluate, override, cookies, a drawn button over the page)"
  "$here/testapp/build-apk.sh" "$work/testapp" "$here/webtest" webtest > /dev/null
  webtest="$work/testapp/webtest.apk"
  "$OUT_DIR/bin/denizen-compile" "$webtest"
  # Points in the window (the action bar takes 0-56): the page's top bar (page y 94), the drawn
  # Native button lying over that bar, and the page's denizen:// link, which the app overrides.
  run_scripted "$webtest" "$work/webtest-run.err" \
    "wait:4000;wsnap:$proof/webtest-1-page.png;click:100,150;wait:500;click:390,96;wait:500;\
click:60,373;wait:800;wsnap:$proof/webtest-2-after.png;quit"
  expect_log "$work/webtest-run.err" \
    "cookie: flavor=mint" "console: page ready, bridge says hello web, cookie flavor=mint" \
    "page finished: https://denizen.test/" 'evaluate: "Web Test Page"' "console: mousedown at 100,94" \
    "web clicked: top" "native button clicked" "override: denizen://next"
  # The Native button covers the page's top bar: its click must reach the button only.
  [[ "$(grep -c 'web clicked: top' "$work/webtest-run.err")" == 1 ]] \
    || die "the click on the drawn button also reached the page under it"
  check_budgets "webtest.apk" "$work/webtest-run.err" "$(first_frame_median "$webtest")"
  idle_check "$webtest" "webtest.apk"
  # WebKit's own processes (WebContent, Networking, GPU) are launchd's XPC services, not children.
  echo "    webtest.apk: WebKit's helper processes are outside the 1-process budget (WKWebView runs pages out of process)"
  # android.webkit loads WebKit on first use: an app without a WebView never opens libdenizen-webkit.
  DYLD_PRINT_LIBRARIES=1 DENIZEN_QUIT_AFTER_MS=1500 run_app "$apk" > /dev/null 2> "$work/hello-dyld.err" || true
  ! grep -q libdenizen-webkit "$work/hello-dyld.err" || die "hello.apk (no WebView) opened libdenizen-webkit.dylib"
  ! grep -q libdenizen-speech "$work/hello-dyld.err" || die "hello.apk (no TextToSpeech) opened libdenizen-speech.dylib"
  DYLD_PRINT_LIBRARIES=1 DENIZEN_QUIT_AFTER_MS=1500 run_app "$webtest" > /dev/null 2> "$work/webtest-dyld.err" || true
  grep -q libdenizen-webkit "$work/webtest-dyld.err" || die "webtest.apk ran without libdenizen-webkit.dylib"
  echo "    libdenizen-webkit.dylib: opened by webtest.apk, not by hello.apk"

  step "test: tlstest.apk: TLS against a local server (a private CA: rejected by default, trusted from a KeyStore)"
  # Hermetic: openssl s_server serves one file over TLS with a certificate from a throwaway CA.
  # The app's internet checks (example.com, badssl.com) are left out here; run the APK by hand
  # without -Ddenizen.tlstest.offline for them.
  "$here/testapp/build-apk.sh" "$work/testapp" "$here/tlstest" tlstest > /dev/null
  tlstest="$work/testapp/tlstest.apk"
  "$OUT_DIR/bin/denizen-compile" "$tlstest"
  tls_dir="$work/tls-server"
  rm -rf "$tls_dir"
  mkdir -p "$tls_dir"
  ossl="$openssl_prefix/bin/openssl"
  (cd "$tls_dir" \
    && "$ossl" req -x509 -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -keyout ca.key -out ca.pem -days 2 \
         -subj "/CN=Denizen Test CA" -addext "basicConstraints=critical,CA:TRUE" -addext "keyUsage=critical,keyCertSign" \
    && "$ossl" req -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -keyout server.key -out server.csr -subj "/CN=localhost" \
    && printf 'subjectAltName=DNS:localhost\nextendedKeyUsage=serverAuth\n' > ext.cnf \
    && "$ossl" x509 -req -in server.csr -CA ca.pem -CAkey ca.key -CAcreateserial -out server.pem -days 2 -extfile ext.cnf \
    && echo "denizen local tls" > index.html) > "$tls_dir/certs.log" 2>&1 || { cat "$tls_dir/certs.log"; die "could not make test certificates"; }
  tls_pid=""
  for attempt in 1 2 3 4 5; do
    tls_port=$((20000 + RANDOM % 20000))
    (cd "$tls_dir" && exec "$ossl" s_server -accept "$tls_port" -cert server.pem -key server.key -WWW -quiet) \
      > "$tls_dir/server.log" 2>&1 &
    tls_pid=$!
    for i in 1 2 3 4 5 6 7 8 9 10; do nc -z localhost "$tls_port" 2> /dev/null && break; sleep 0.2; done
    nc -z localhost "$tls_port" 2> /dev/null && break
    kill "$tls_pid" 2> /dev/null || true
    tls_pid=""
  done
  [[ -n "$tls_pid" ]] || { cat "$tls_dir/server.log"; die "could not start a local TLS server"; }
  DENIZEN_ART_OPTS="-Ddenizen.tlstest.local=https://localhost:$tls_port/index.html -Ddenizen.tlstest.ca=$tls_dir/ca.pem -Ddenizen.tlstest.offline=1" \
    DYLD_PRINT_LIBRARIES=1 DENIZEN_QUIT_AFTER_MS=8000 run_app "$tlstest" > "$work/tlstest-run.out" 2> "$work/tlstest-run.err" || true
  kill "$tls_pid" 2> /dev/null || true
  wait "$tls_pid" 2> /dev/null || true  # reaped quietly (no "Terminated" line)
  grep "^tls:" "$work/tlstest-run.out" | sed 's/^/    /'
  expect_log "$work/tlstest-run.out" "tls: done: 4 passed, 0 failed"
  # TLS loads on first use: an app that makes no TLS connection never opens libdenizen-tls.
  grep -q libdenizen-tls "$work/tlstest-run.err" || die "tlstest.apk ran without libdenizen-tls.dylib"
  ! grep -q libdenizen-tls "$work/hello-dyld.err" || die "hello.apk (no TLS) opened libdenizen-tls.dylib"
  echo "    libdenizen-tls.dylib: opened by tlstest.apk, not by hello.apk"

  step "test: DadosD (unmodified F-Droid APK): onClick, Toast, Intent, Back"
  dadosd="${DENIZEN_DADOSD_APK:-$lane_root/fdroid/apks/com.tmendes.dadosd_4.apk}"
  if [[ ! -f "$dadosd" ]]; then
    mkdir -p "$(dirname "$dadosd")"
    curl -fsSL -o "$dadosd.part" "$DADOSD_URL" || die "could not fetch $DADOSD_URL"
    mv "$dadosd.part" "$dadosd"
  fi
  [[ "$(shasum -a 256 "$dadosd" | cut -d' ' -f1)" == "$DADOSD_SHA256" ]] \
    || die "$dadosd does not match F-Droid's published SHA-256"
  "$OUT_DIR/bin/denizen-compile" "$dadosd"
  run_scripted "$dadosd" "$work/dadosd-run.err" "wsnap:$proof/dadosd-1-before.png;\
click:240,232;wait:200;wsnap:$proof/dadosd-2-generated.png;click:240,90;wait:200;\
click:240,290;wait:400;wsnap:$proof/dadosd-3-about.png;key:back;wait:400;\
wsnap:$proof/dadosd-4-back.png;quit"
  expect_log "$work/dadosd-run.err" \
    "resumed com.tmendes.dadosd.MainActivity" "resumed com.tmendes.dadosd.AboutUsActivity" \
    "destroyed com.tmendes.dadosd.AboutUsActivity" "destroyed com.tmendes.dadosd.MainActivity"
  for s in 1-before 2-generated 3-about 4-back; do
    [[ -s "$proof/dadosd-$s.png" ]] || die "no snapshot $proof/dadosd-$s.png"
  done
  # The CPF number changes when "Gerar dados" runs: the two screenshots must differ.
  ! cmp -s "$proof/dadosd-1-before.png" "$proof/dadosd-2-generated.png" \
    || die "Gerar dados did not change the screen"
  check_budgets "DadosD" "$work/dadosd-run.err" "$(first_frame_median "$dadosd")"
  idle_check "$dadosd" "DadosD"

  step "test: Mindful Attention Awareness Scale (unmodified F-Droid AppCompat APK): Toolbar, radio buttons, dialogs, Back"
  mindful="${DENIZEN_MINDFUL_APK:-$lane_root/fdroid/apks/biz.binarysolutions.mindfulscale_9.apk}"
  if [[ ! -f "$mindful" ]]; then
    mkdir -p "$(dirname "$mindful")"
    curl -fsSL -o "$mindful.part" "$MINDFUL_URL" || die "could not fetch $MINDFUL_URL"
    mv "$mindful.part" "$mindful"
  fi
  [[ "$(shasum -a 256 "$mindful" | cut -d' ' -f1)" == "$MINDFUL_SHA256" ]] \
    || die "$mindful does not match F-Droid's published SHA-256"
  "$OUT_DIR/bin/denizen-compile" "$mindful"
  mindful_data="$apps_dir/biz.binarysolutions.mindfulscale"
  # A fresh install opens on the intro; a finished test reopens on the score.
  rm -rf "$mindful_data"
  ff_mindful=$(first_frame_median "$mindful")
  rm -rf "$mindful_data"
  # Intro -> Start; Pretest -> Start; 15 questions: pick an answer (two clicks
  # cover the answer row whether the question takes 1 to 4 lines), Next;
  # Score -> "About the score" dialog -> Back closes it -> Back leaves the app.
  answers=""
  for q in $(seq 1 15); do
    x=$(( (q % 6) * 80 + 40 ))
    answers="$answers;click:$x,200;click:$x,245;wait:120"
    [[ "$q" == 1 ]] && answers="$answers;wsnap:$proof/mindful-3-answer.png"
    answers="$answers;click:390,776;wait:300"
  done
  run_scripted "$mindful" "$work/mindful-run.err" "wait:300;wsnap:$proof/mindful-1-intro.png;\
click:240,776;wait:400;wsnap:$proof/mindful-2-pretest.png;click:240,776;wait:500$answers;\
wait:400;wsnap:$proof/mindful-4-score.png;click:240,680;wait:500;wsnap:$proof/mindful-5-about.png;\
key:back;wait:300;wsnap:$proof/mindful-6-back.png;key:back;wait:400;quit"
  expect_log "$work/mindful-run.err" \
    "resumed biz.binarysolutions.mindfulscale.IntroActivity" "resumed biz.binarysolutions.mindfulscale.PretestActivity" \
    "resumed biz.binarysolutions.mindfulscale.TestActivity" "resumed biz.binarysolutions.mindfulscale.ScoreActivity" \
    "destroyed biz.binarysolutions.mindfulscale.ScoreActivity"
  [[ "$(grep -c 'resumed biz.binarysolutions.mindfulscale.TestActivity' "$work/mindful-run.err")" == 15 ]] \
    || die "Mindful scale should have shown 15 questions"
  ! grep -q "uncaught exception" "$work/mindful-run.err" || { cat "$work/mindful-run.err"; die "Mindful scale threw"; }
  for s in 1-intro 2-pretest 3-answer 4-score 5-about 6-back; do
    [[ -s "$proof/mindful-$s.png" ]] || die "no snapshot $proof/mindful-$s.png"
  done
  # The dialog draws over the score screen, and Back takes it away again.
  ! cmp -s "$proof/mindful-4-score.png" "$proof/mindful-5-about.png" || die "the About dialog did not show"
  check_budgets "Mindful scale" "$work/mindful-run.err" "$ff_mindful"
  idle_check "$mindful" "Mindful scale"

  step "test: BmiCalc (unmodified F-Droid AppCompat APK): Fragments, ConstraintLayout, CalendarView, Spinner, menu, Up"
  bmicalc="${DENIZEN_BMICALC_APK:-$lane_root/fdroid/apks/com.ei.bmicalc_1.apk}"
  if [[ ! -f "$bmicalc" ]]; then
    mkdir -p "$(dirname "$bmicalc")"
    curl -fsSL -o "$bmicalc.part" "$BMICALC_URL" || die "could not fetch $BMICALC_URL"
    mv "$bmicalc.part" "$bmicalc"
  fi
  [[ "$(shasum -a 256 "$bmicalc" | cut -d' ' -f1)" == "$BMICALC_SHA256" ]] \
    || die "$bmicalc does not match F-Droid's published SHA-256"
  "$OUT_DIR/bin/denizen-compile" "$bmicalc"
  rm -rf "$apps_dir/com.ei.bmicalc"
  ff_bmicalc=$(first_frame_median "$bmicalc")
  rm -rf "$apps_dir/com.ei.bmicalc"
  # Pick the 17th, enter 5 ft 9 in and 70 kg, Calculate (a row joins the table
  # fragment); open the units Spinner and pick "metric" (the height fragment is
  # replaced, 5 ft 9 in becomes 175 cm); open the overflow menu, "About BmiCalc",
  # the Toolbar's Up arrow back, then Back leaves the app.
  run_scripted "$bmicalc" "$work/bmicalc-run.err" "wait:900;wsnap:$proof/bmicalc-1-start.png;\
click:173,302;click:98,479;type:5;click:235,479;type:9;click:230,529;type:70;click:50,607;wait:400;\
wsnap:$proof/bmicalc-2-calculated.png;down:400,496;up:400,496;wait:500;wsnap:$proof/bmicalc-3-spinner.png;\
click:383,557;wait:500;wsnap:$proof/bmicalc-4-metric.png;click:458,28;wait:500;wsnap:$proof/bmicalc-5-menu.png;\
click:360,28;wait:600;wsnap:$proof/bmicalc-6-about.png;click:28,28;wait:600;wsnap:$proof/bmicalc-7-up.png;\
key:back;wait:400;quit"
  expect_log "$work/bmicalc-run.err" \
    "resumed com.ei.bmicalc.MainActivity" "resumed com.ei.bmicalc.AboutActivity" \
    "destroyed com.ei.bmicalc.AboutActivity" "destroyed com.ei.bmicalc.MainActivity"
  ! grep -q "uncaught exception" "$work/bmicalc-run.err" || { cat "$work/bmicalc-run.err"; die "BmiCalc threw"; }
  for s in 1-start 2-calculated 3-spinner 4-metric 5-menu 6-about 7-up; do
    [[ -s "$proof/bmicalc-$s.png" ]] || die "no snapshot $proof/bmicalc-$s.png"
  done
  # Each step must change the screen: the new table row, the drop-down, the replaced fragment, the menu.
  for pair in "1-start 2-calculated" "2-calculated 3-spinner" "3-spinner 4-metric" "4-metric 5-menu"; do
    set -- $pair
    ! cmp -s "$proof/bmicalc-$1.png" "$proof/bmicalc-$2.png" || die "BmiCalc: $2 did not change the screen"
  done
  check_budgets "BmiCalc" "$work/bmicalc-run.err" "$ff_bmicalc"
  idle_check "$bmicalc" "BmiCalc"
  expect_ahead_of_time "$bmicalc" "BmiCalc"

  step "test: Clean Timer (unmodified F-Droid AppCompat APK): RecyclerView, GestureDetector, swipe to remove, theme restart"
  cleantimer="${DENIZEN_CLEANTIMER_APK:-$lane_root/fdroid/apks/com.mzhang.cleantimer_2.apk}"
  if [[ ! -f "$cleantimer" ]]; then
    mkdir -p "$(dirname "$cleantimer")"
    curl -fsSL -o "$cleantimer.part" "$CLEANTIMER_URL" || die "could not fetch $CLEANTIMER_URL"
    mv "$cleantimer.part" "$cleantimer"
  fi
  [[ "$(shasum -a 256 "$cleantimer" | cut -d' ' -f1)" == "$CLEANTIMER_SHA256" ]] \
    || die "$cleantimer does not match F-Droid's published SHA-256"
  "$OUT_DIR/bin/denizen-compile" "$cleantimer"
  rm -rf "$apps_dir/com.mzhang.cleantimer"
  ff_cleantimer=$(first_frame_median "$cleantimer")
  rm -rf "$apps_dir/com.mzhang.cleantimer"
  # Hold to start the inspection countdown (a long press), release to start the
  # timer, tap to stop it; 21 more solves so the list scrolls. A vertical fling
  # opens the stats screen, whose RecyclerView lists every solve: scroll it with
  # the wheel, fling it, swipe a row away. Back returns; the bulb restarts the
  # activity in the light theme.
  solves=""
  for i in $(seq 1 21); do solves="${solves}down:240,500;wait:450;up:240,500;wait:$((60 + i * 7));click:240,500;"; done
  run_scripted "$cleantimer" "$work/cleantimer-run.err" "wait:300;wsnap:$proof/cleantimer-1-start.png;\
down:240,500;wait:500;wsnap:$proof/cleantimer-2-inspection.png;up:240,500;wait:300;\
wsnap:$proof/cleantimer-3-running.png;click:240,500;wait:200;wsnap:$proof/cleantimer-4-solved.png;${solves}\
fling:240,650,240,250,120;wait:800;wsnap:$proof/cleantimer-5-stats.png;scroll:360,500,-200;wait:400;\
wsnap:$proof/cleantimer-6-scrolled.png;fling:360,700,360,250,100;wait:1500;wsnap:$proof/cleantimer-7-flung.png;\
fling:300,400,470,400,120;wait:1200;wsnap:$proof/cleantimer-8-swiped.png;key:back;wait:500;\
wsnap:$proof/cleantimer-9-back.png;click:428,748;wait:800;wsnap:$proof/cleantimer-10-light.png;quit"
  expect_log "$work/cleantimer-run.err" \
    "resumed com.mzhang.cleantimer.MainActivity" "resumed com.mzhang.cleantimer.stats" \
    "destroyed com.mzhang.cleantimer.stats"
  # The bulb's finish() + startActivity(): the new MainActivity resumes before the old one is destroyed.
  [[ "$(grep -c 'resumed com.mzhang.cleantimer.MainActivity' "$work/cleantimer-run.err")" == 2 ]] \
    || die "Clean Timer: the theme restart did not start a new MainActivity"
  ! grep -q "uncaught exception" "$work/cleantimer-run.err" || { cat "$work/cleantimer-run.err"; die "Clean Timer threw"; }
  for s in 1-start 2-inspection 3-running 4-solved 5-stats 6-scrolled 7-flung 8-swiped 9-back 10-light; do
    [[ -s "$proof/cleantimer-$s.png" ]] || die "no snapshot $proof/cleantimer-$s.png"
  done
  # Each step must change the screen: the countdown, the running timer, the solve,
  # the stats list, the wheel scroll, the fling, the removed row, the light theme.
  for pair in "1-start 2-inspection" "2-inspection 3-running" "3-running 4-solved" "4-solved 5-stats" \
      "5-stats 6-scrolled" "6-scrolled 7-flung" "7-flung 8-swiped" "9-back 10-light"; do
    set -- $pair
    ! cmp -s "$proof/cleantimer-$1.png" "$proof/cleantimer-$2.png" || die "Clean Timer: $2 did not change the screen"
  done
  # Solve times are what the script held: well under a second each. A main looper that
  # starved input while the timer reposts itself would record seconds here.
  ct_list=$(sed -n 's/.*<string name="list">\([0-9,]*\)<\/string>.*/\1/p' \
    "$apps_dir/com.mzhang.cleantimer/data/shared_prefs/com.mzhang.cleantimer.solvesList.xml")
  [[ -n "$ct_list" ]] || die "Clean Timer saved no solves"
  for ms in ${ct_list//,/ }; do
    (( ms < 1000 )) || die "Clean Timer recorded a ${ms} ms solve (saved: $ct_list)"
  done
  echo "    Clean Timer: saved solves $ct_list ms"
  check_budgets "Clean Timer" "$work/cleantimer-run.err" "$ff_cleantimer"
  idle_check "$cleantimer" "Clean Timer"
  expect_ahead_of_time "$cleantimer" "Clean Timer"

  step "budgets: disk"
  disk_mb=$(du -sm "$OUT_DIR/bin" "$OUT_DIR/lib" | awk '{ s += $1 } END { print s }')
  echo "    runtime on disk: ${disk_mb} MB (bin + lib, budget 100 MB)"
  (( disk_mb < 100 )) || die "runtime is ${disk_mb} MB on disk"
  echo "    snapshots: $proof"
fi

if [[ "$RUN_TEST" == 1 ]]; then
  # The installed-app path, against a runtime copied elsewhere the way --install copies it
  # (everything under the build dir: no ~/Applications, no ~/Library). `denizen install` makes a
  # .app whose executable execs denizen-art on the APK, and compiles the APK with that copy.
  step "test: denizen install hello.apk with a relocated runtime -> .app, launched through its executable"
  (cd "$here/.." && swift build -c release > "$work/swift-build.log" 2>&1) \
    || { cat "$work/swift-build.log"; die "swift build failed"; }
  denizen="$here/../.build/release/denizen"
  installed="$work/installed runtime/art"  # a space, as in "Application Support"
  rm -rf "$work/installed runtime" "$work/Applications" "$work/apps"
  mkdir -p "$installed"
  rsync -a --delete "$OUT_DIR/bin" "$OUT_DIR/lib" "$installed/"
  DENIZEN_ART_ROOT="$installed" DENIZEN_APPS_DIR="$work/apps" DENIZEN_APPLICATIONS_DIR="$work/Applications" \
    "$denizen" install "$apk" > "$work/install.out" 2>&1 || { cat "$work/install.out"; die "denizen install failed"; }
  app_exe=$(/usr/libexec/PlistBuddy -c "Print :CFBundleExecutable" "$work/Applications/Hello ART.app/Contents/Info.plist")
  DENIZEN_ART_OPTS="-verbose:oat" DENIZEN_QUIT_AFTER_MS=500 "$work/Applications/Hello ART.app/Contents/MacOS/$app_exe" \
    > "$work/app-run.out" 2> "$work/app-run.err" || { cat "$work/app-run.err"; die "installed app failed"; }
  grep -q "destroyed work.denizen.hello.MainActivity" "$work/app-run.err" \
    || { cat "$work/app-run.err"; die "installed app did not run its lifecycle"; }
  echo "    $(cat "$work/install.out")"
  [[ -s "$work/apps/work.denizen.hello/oat/arm64/app.odex" ]] \
    || die "denizen install did not compile the app ahead of time"
  # The boot image records the boot jars under fixed names, so the copy must boot from it, and
  # the app run from the odex denizen install wrote, not fall back to interpreting the raw dex.
  ! grep -q "Could not create image space\|Failed to match oat boot class path" "$work/app-run.err" \
    || { grep "image space\|boot class path" "$work/app-run.err"; die "the relocated runtime did not boot from its boot image"; }
  grep -q "app.odex is kOatUpToDate with filter quicken" "$work/app-run.err" \
    || { grep -i "odex" "$work/app-run.err" | head; die "the installed app did not run from its odex"; }
  echo "    launched, resumed, closed, destroyed: exit 0; boot image and quickened odex in use from $installed"
  # An odex compiled by the build tree's runtime stays valid under the copy.
  expect_ahead_of_time_with "$installed" "$bmicalc" "BmiCalc (odex from the build tree, relocated runtime)"
fi

if [[ "$INSTALL" == 1 ]]; then
  dest="$HOME/Library/Application Support/Denizen/art"
  step "install runtime -> $dest"
  mkdir -p "$dest"
  rsync -a --delete "$OUT_DIR/bin" "$OUT_DIR/lib" "$dest/"
fi
