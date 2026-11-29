#!/usr/bin/env bash
# Regenerate lanej/framework/preloaded-classes: run the four test apps' scripted
# flows with -verbose:class and keep the core-library classes they load
# (denizen-framework classes are always added by the build, so they are left out).
#
#   lanej/framework/tools/collect-preloaded-classes.sh <out-macos> <hello.apk> <dadosd.apk> <mindful.apk> <bmicalc.apk>
set -euo pipefail
[[ $# -eq 5 ]] || { sed -n '2,7p' "$0"; exit 2; }
out="$1"; shift
here="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
data="$(mktemp -d)"
trap 'rm -rf "$data"' EXIT
run() {
  DENIZEN_ART_OPTS="-verbose:class" DENIZEN_APPS_DIR="$data" DENIZEN_TEST_PASTEBOARD=1 DENIZEN_TEST_NO_OPEN_URL=1 \
    DENIZEN_SCRIPT="$2" "$out/bin/denizen-art" "$1" 2>&1 | grep "Loaded class" || true
}
answers=""
for q in $(seq 1 15); do
  x=$(( (q % 6) * 80 + 40 ))
  answers="$answers;click:$x,200;click:$x,245;wait:120;click:390,776;wait:300"
done
{
  run "$1" "click:270,175;type:Ada;key:left;key:del;type:d;click:95,232;drag:100,420,300,600;down:310,232;wait:80;up:310,232;wait:400;key:back;wait:300;click:310,232;wait:300;click:240,449;wait:300;quit"
  run "$2" "click:240,232;wait:200;click:240,90;wait:200;click:240,290;wait:400;key:back;wait:400;quit"
  run "$3" "wait:300;click:240,776;wait:400;click:240,776;wait:500$answers;wait:400;click:240,680;wait:500;key:back;wait:300;click:240,776;wait:600;key:back;wait:300;key:back;wait:400;quit"
  run "$4" "wait:900;click:173,302;click:98,479;type:5;click:235,479;type:9;click:230,529;type:70;click:50,607;wait:400;down:400,496;up:400,496;wait:500;click:383,557;wait:500;click:458,28;wait:500;click:360,28;wait:600;click:28,28;wait:600;key:back;wait:400;quit"
} | grep -E "from .*/(core-oj-hostdex|core-libart-hostdex)\.jar" \
  | sed -E 's/.*Loaded class L(.*); from .*/\1/' | tr '/' '.' | sort -u > "$data/classes"
{
  sed -n '1,3p' "$here/framework/preloaded-classes"
  cat "$data/classes"
} > "$here/framework/preloaded-classes.new"
mv "$here/framework/preloaded-classes.new" "$here/framework/preloaded-classes"
echo "$(wc -l < "$data/classes") classes -> $here/framework/preloaded-classes"
