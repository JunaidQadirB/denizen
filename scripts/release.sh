#!/bin/bash
# Builds a Denizen release for the Homebrew tap from what this Mac has built:
#   dist/denizen-<version>-macos-arm64.tar.gz   bin/denizen + share/denizen (runtimes, ART, substitutes)
#   dist/denizen.rb                             the formula, pointing at the tarball's release URL
#
# usage: scripts/release.sh [--rev <engine-rev>]... [--out <dir>]
#   --rev   engine revisions whose runtimes go in (release, and debug when staged);
#           default: the engine of the Flutter SDK on your PATH
#   DENIZEN_TAP_REPO   the public repo holding the formula and releases (default JunaidQadirB/homebrew-denizen)
set -euo pipefail
cd "$(dirname "$0")/.."

SUPPORT="$HOME/Library/Application Support/Denizen"
OUT=dist
REVS=()
TAP_REPO=${DENIZEN_TAP_REPO:-JunaidQadirB/homebrew-denizen}
while [ $# -gt 0 ]; do
  case $1 in
    --rev) REVS+=("$2"); shift 2 ;;
    --out) OUT=$2; shift 2 ;;
    *) echo "unknown option $1" >&2; exit 1 ;;
  esac
done

VERSION=$(sed -n 's/.*static let number = "\(.*\)".*/\1/p' Sources/DenizenCore/DenizenVersion.swift)
[ -n "$VERSION" ] || { echo "no version in DenizenVersion.swift" >&2; exit 1; }
if [ ${#REVS[@]} -eq 0 ]; then
  sdk=$(dirname "$(dirname "$(readlink -f "$(command -v flutter)")")")
  REVS=("$(cat "$sdk/bin/cache/engine.stamp")")
fi
COMMIT=$(git rev-parse --short HEAD)
[ -z "$(git status --porcelain -- Sources Package.swift)" ] || echo "warning: Sources has uncommitted changes" >&2

NAME="denizen-$VERSION-macos-arm64"
STAGE="$OUT/$NAME"
PAY="$OUT/payload"  # runtimes, ART and substitutes: packed into share/denizen/runtimes.tar
rm -rf "$STAGE" "$PAY" "$OUT/$NAME.tar.gz"
mkdir -p "$STAGE/bin" "$STAGE/share/denizen" "$PAY/runtime" "$PAY/substitutes"

swift build -c release >&2
cp .build/release/denizen "$STAGE/bin/"

for rev in "${REVS[@]}"; do
  [ -x "$SUPPORT/runtime/$rev/denizen-host" ] || { echo "no release runtime for $rev (host/build.sh)" >&2; exit 1; }
  ditto "$SUPPORT/runtime/$rev" "$PAY/runtime/$rev"
  if [ -x "$SUPPORT/runtime/$rev-debug/denizen-host" ]; then
    ditto "$SUPPORT/runtime/$rev-debug" "$PAY/runtime/$rev-debug"
  else
    echo "note: no debug runtime for $rev, so flutter run on it needs denizen runtime sdk --build" >&2
  fi
done

# Lane J: ART and the framework, without debug symbols.
if [ -x "$SUPPORT/art/bin/denizen-art" ]; then
  ditto "$SUPPORT/art" "$PAY/art"
  find "$PAY/art" -name '*.dSYM' -prune -exec rm -rf {} +
fi
# Substitutes built from Denizen's own sources only (libllamadart is built from an app's checkout).
cp "$SUPPORT"/substitutes/libdartjni-*.dylib "$PAY/substitutes/"

echo "$VERSION $COMMIT" > "$STAGE/share/denizen/RELEASE"
cp THIRD_PARTY_NOTICES.md "$STAGE/"

# Nothing about this Mac ships. Debug symbols record source and object paths
# under $HOME: strip them (then sign again, since stripping breaks the signature).
grep -rlaF "$HOME/" "$STAGE" "$PAY" | while read -r f; do
  file -b "$f" | grep -q Mach-O || continue
  strip -S "$f"
  codesign -f -s - "$f" 2> /dev/null
done
# The owner's name and email may ship (they are in the public git history); paths under $HOME may not.
private=$(grep -rlaF "$HOME/" "$STAGE" "$PAY" || true)
[ -z "$private" ] || { echo "this Mac's home path left in:"$'\n'"$private" >&2; exit 1; }

# Every Mach-O must still be signed (ad-hoc is enough when the download isn't quarantined).
unsigned=$(find "$STAGE" "$PAY" -type f -perm -u+x -o -type f -name '*.dylib' -o -type f -name '*.so' | while read -r f; do
  file -b "$f" | grep -q Mach-O || continue
  # A framework's binary is linker-signed, not sealed as a bundle: it needs its own signature.
  case $f in (*.framework/*) codesign -d "$f" 2>/dev/null || echo "$f"; continue ;; esac
  codesign -v "$f" 2>/dev/null || echo "$f"
done)
[ -z "$unsigned" ] || { echo "unsigned binaries:"$'\n'"$unsigned" >&2; exit 1; }

# One archive, so Homebrew never sees (and rewrites) the runtime's Mach-O files.
tar --no-mac-metadata -C "$PAY" -cf "$STAGE/share/denizen/runtimes.tar" runtime art substitutes
rm -rf "$PAY"
tar --no-mac-metadata -C "$OUT" -czf "$OUT/$NAME.tar.gz" "$NAME"
SHA=$(shasum -a 256 "$OUT/$NAME.tar.gz" | cut -d' ' -f1)
URL="https://github.com/$TAP_REPO/releases/download/v$VERSION/$NAME.tar.gz"
sed -e "s|@VERSION@|$VERSION|g" -e "s|@URL@|$URL|g" -e "s|@SHA256@|$SHA|g" -e "s|@TAP_REPO@|$TAP_REPO|g" \
  packaging/homebrew/denizen.rb.in > "$OUT/denizen.rb"

echo "$OUT/$NAME.tar.gz  $(du -h "$OUT/$NAME.tar.gz" | cut -f1)  sha256 $SHA"
echo "$OUT/denizen.rb  (url $URL)"
