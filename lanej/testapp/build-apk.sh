#!/usr/bin/env bash
# Build the lane J test APK with the Android SDK: aapt2 (resources, manifest),
# javac against android.jar, d8, zipalign, apksigner (a throwaway debug key).
#
#   lanej/testapp/build-apk.sh <out-dir> [<app-dir> <name>]   -> <out-dir>/<name>.apk
#
# <app-dir> holds AndroidManifest.xml, res/, src/ and optionally assets/; it defaults to this directory (hello).
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
out="${1:?usage: build-apk.sh <out-dir>}"
mkdir -p "$out"
out="$(cd "$out" && pwd)"
app="$(cd "${2:-$here}" && pwd)"
name="${3:-hello}"

sdk="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
bt="$(ls -d "$sdk"/build-tools/*/ | sort -V | tail -1)"
platform="$sdk/platforms/android-35/android.jar"
[[ -f "$platform" ]] || { echo "build-apk: missing $platform" >&2; exit 1; }
export JAVA_HOME="${JAVA_HOME:-$(brew --prefix)/opt/openjdk@21}"

work="$out/apk-build-$name"
rm -rf "$work"
mkdir -p "$work/compiled" "$work/gen" "$work/classes" "$work/dex"

"$bt/aapt2" compile --dir "$app/res" -o "$work/compiled/res.zip"
assets=()
[[ -d "$app/assets" ]] && assets=(-A "$app/assets")  # stored uncompressed when media, as AGP does
"$bt/aapt2" link -I "$platform" --manifest "$app/AndroidManifest.xml" ${assets[@]+"${assets[@]}"} \
  --java "$work/gen" -o "$work/unaligned.apk" "$work/compiled/res.zip"

# The SDK's optional Apache HTTP stubs: apps that declare <uses-library org.apache.http.legacy> compile against them.
legacy="$(dirname "$platform")/optional/org.apache.http.legacy.jar"
"$JAVA_HOME/bin/javac" --release 8 -nowarn -classpath "$platform:$legacy" -d "$work/classes" \
  $(find "$app/src" "$work/gen" -name '*.java') 2> "$work/javac.log" \
  || { cat "$work/javac.log"; exit 1; }
"$bt/d8" --min-api 28 --lib "$platform" --lib "$legacy" --output "$work/dex" $(find "$work/classes" -name '*.class')
(cd "$work/dex" && zip -q -0 "$work/unaligned.apk" classes.dex)  # stored, as AGP does for API 23+

"$bt/zipalign" -f -p 4 "$work/unaligned.apk" "$work/aligned.apk"
key="$work/debug.keystore"
"$JAVA_HOME/bin/keytool" -genkeypair -keystore "$key" -storepass android -keypass android \
  -alias debug -keyalg RSA -keysize 2048 -validity 365 -dname "CN=denizen test" > /dev/null 2>&1
"$bt/apksigner" sign --ks "$key" --ks-pass pass:android --key-pass pass:android \
  --out "$out/$name.apk" "$work/aligned.apk"
echo "$out/$name.apk"
