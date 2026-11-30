#!/bin/bash
# Builds Denizen.icns from denizen.svg (128px and up) and denizen-small.svg (16-64px).
#   assets/icon/build-icns.sh [out.icns]     default: assets/icon/Denizen.icns
# Needs rsvg-convert (brew install librsvg).
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
OUT=${1:-$HERE/Denizen.icns}
SET=$(mktemp -d)/Denizen.iconset
mkdir -p "$SET"
render() {  # px name
  local src=$HERE/denizen.svg
  [ "$1" -le 64 ] && src=$HERE/denizen-small.svg
  rsvg-convert -w "$1" -h "$1" "$src" -o "$SET/$2"
}
for s in 16 32 128 256 512; do
  render "$s" "icon_${s}x${s}.png"
  render $((s * 2)) "icon_${s}x${s}@2x.png"
done
iconutil -c icns "$SET" -o "$OUT"
echo "built: $OUT"
