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
RT=${2:-"$HOME/Library/Application Support/Denizen/runtime/$REV"}

[ -d "$OUT/FlutterEmbedder.framework" ] || { echo "no FlutterEmbedder.framework in $OUT" >&2; exit 1; }
mkdir -p "$RT"
rm -rf "$RT/FlutterEmbedder.framework"
cp -R "$OUT/FlutterEmbedder.framework" "$RT/"
cp "$OUT/icudtl.dat" "$RT/"

OBJ=$(mktemp -d)
trap 'rm -rf "$OBJ"' EXIT
CFLAGS=(-O2 -fobjc-arc -Wall -Werror -I"$HERE" -F"$RT")
for src in main.m DZChannels.m DZCodec.m DZCamera.m DZPermissions.m DZCameraX.m DZNotifications.m DZSystemPlugins.m DZDataPlugins.m DZLocation.m DZVideo.m DZLocalAuth.m DZRecorder.m; do
  clang "${CFLAGS[@]}" -c "$HERE/$src" -o "$OBJ/${src%.*}.o"
done
for src in DZKeys.mm third_party/flutter_keymap/KeyCodeMap.g.mm; do
  clang++ "${CFLAGS[@]}" -std=c++17 -c "$HERE/$src" -o "$OBJ/$(basename "${src%.*}").o"
done

clang++ "$OBJ"/*.o \
  -F"$RT" \
  -framework AppKit -framework Metal -framework QuartzCore -framework FlutterEmbedder \
  -framework AVFoundation -framework CoreMedia -framework CoreVideo -framework CoreImage -framework ImageIO -framework UniformTypeIdentifiers \
  -lsqlite3 -framework Security -framework CoreLocation -framework Contacts -framework EventKit -framework Photos -framework UserNotifications -framework LocalAuthentication -framework CoreText \
  -Wl,-sectcreate,__TEXT,__info_plist,"$HERE/Info.plist" \
  -Wl,-rpath,@executable_path -Wl,-headerpad_max_install_names \
  -o "$RT/denizen-host"

echo "runtime staged: $RT"

# APK Installer.app's executable (assembled by `denizen setup`).
clang -O2 -fobjc-arc -Wall -Werror "$HERE/installer/DZInstaller.m" -framework AppKit -o "$RT/denizen-installer"
echo "installer staged: $RT/denizen-installer"
