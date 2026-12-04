#!/usr/bin/env bash
# Builds the measuring tool used by bench/rivals/rivals.py. Output: $RIVALS_ROOT/bin/probe
# (default /Volumes/denizen-src/rivals/bin/probe). Needs the Xcode command line tools.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
root="${RIVALS_ROOT:-/Volumes/denizen-src/rivals}"
mkdir -p "$root/bin"
swiftc -O -o "$root/bin/probe" "$here/probe.swift"
echo "$root/bin/probe"
