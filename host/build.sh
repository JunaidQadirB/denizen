#!/bin/bash
# Build denizen-host against our engine and stage a runtime directory:
#
#   host/build.sh <engine-out-dir> [runtime-dir]
#
# runtime-dir defaults to ~/Library/Application Support/Denizen/runtime/<rev>
# where <rev> is the engine revision recorded in the out dir (or "dev").
set -euo pipefail

OUT=${1:?usage: host/build.sh <engine-out-dir> [runtime-dir]}
HERE=$(cd "$(dirname "$0")" && pwd)
REV=$(cat "$OUT/denizen-engine-revision" 2>/dev/null || cat "$OUT/aom-engine-revision" 2>/dev/null || echo dev)
# A debug engine (JIT, VM service: `flutter run -d denizen`) gets its own runtime, <rev>-debug.
case "$(basename "$OUT")" in *debug*) REV=$REV-debug ;; esac
RT=${2:-"$HOME/Library/Application Support/Denizen/runtime/$REV"}

[ -d "$OUT/FlutterEmbedder.framework" ] || { echo "no FlutterEmbedder.framework in $OUT" >&2; exit 1; }
mkdir -p "$RT"
rm -rf "$RT/FlutterEmbedder.framework"
cp -R "$OUT/FlutterEmbedder.framework" "$RT/"
cp "$OUT/icudtl.dat" "$RT/"
# Roboto, Android's system font: apps expect it without bundling it. From the Flutter
# SDK's material_fonts cache (Apache 2.0); the host registers every font in fonts/.
FLUTTER_ROOT=${FLUTTER_ROOT:-$(cd "$(dirname "$(readlink -f "$(command -v flutter)")")/.." && pwd)}
FONTS=$FLUTTER_ROOT/bin/cache/artifacts/material_fonts
if ls "$FONTS"/Roboto-*.ttf > /dev/null 2>&1; then
  mkdir -p "$RT/fonts"
  cp "$FONTS"/Roboto-*.ttf "$RT/fonts/"
else
  echo "warning: no Roboto in $FONTS (run 'flutter precache'); apps will use the Mac's system font" >&2
fi

OBJ=$(mktemp -d)
trap 'rm -rf "$OBJ"' EXIT
CFLAGS=(-O2 -fobjc-arc -Wall -Werror -I"$HERE" -F"$RT")
for src in main.m DZChannels.m DZCodec.m DZCamera.m DZPermissions.m DZCameraX.m DZNotifications.m DZSystemPlugins.m DZDataPlugins.m DZLocation.m DZVideo.m DZLocalAuth.m DZWakelock.m DZAudio.m DZJustAudio.m DZRecorder.m; do
  clang "${CFLAGS[@]}" -c "$HERE/$src" -o "$OBJ/${src%.*}.o"
done
for src in DZKeys.mm third_party/flutter_keymap/KeyCodeMap.g.mm; do
  clang++ "${CFLAGS[@]}" -std=c++17 -c "$HERE/$src" -o "$OBJ/$(basename "${src%.*}").o"
done

clang++ "$OBJ"/*.o \
  -F"$RT" \
  -framework AppKit -framework Metal -framework QuartzCore -framework FlutterEmbedder \
  -framework AVFoundation -framework CoreMedia -framework CoreVideo -framework CoreImage -framework ImageIO -framework UniformTypeIdentifiers \
  -lsqlite3 -framework Security -framework CoreLocation -framework Contacts -framework EventKit -framework Photos -framework UserNotifications -framework LocalAuthentication -framework CoreText -framework IOKit \
  -Wl,-sectcreate,__TEXT,__info_plist,"$HERE/Info.plist" \
  -Wl,-rpath,@executable_path -Wl,-headerpad_max_install_names \
  -o "$RT/denizen-host"

echo "runtime staged: $RT"

# Denizen Installer.app's executable (assembled by `denizen setup`).
clang -O2 -fobjc-arc -Wall -Werror "$HERE/installer/DZInstaller.m" -framework AppKit -framework CoreServices -o "$RT/denizen-installer"
echo "installer staged: $RT/denizen-installer"
# Its icon (assets/icon: make-icon.py, then build-icns.sh, regenerate it).
cp "$HERE/../assets/icon/Denizen.icns" "$RT/Denizen.icns"
