#!/usr/bin/env bash
# Lane J audio check: builds audiotest.apk and runs it headless on denizen-art with a fake
# microphone (a 440 Hz tone) and muted output, then checks what it logged, that nothing keeps
# the CPU busy once every sound has stopped, and that denizen-art does not link AVFoundation.
#
#   lanej/audiotest/check.sh <out dir (bin/denizen-art)> <work dir>
#
# Output is verified through the log, not by ear: frames played per MediaPlayer, the SoundPool
# mixer starting and stopping, frames captured per recording (DENIZEN_AUDIO_LOG).
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
out="$(cd "${1:?usage: check.sh <out dir> <work dir>}" && pwd)"
work="${2:?usage: check.sh <out dir> <work dir>}"
mkdir -p "$work"
work="$(cd "$work" && pwd)"
die() { echo "audiotest: FAIL: $*" >&2; exit 1; }

"$here/../testapp/build-apk.sh" "$work" "$here" audiotest > /dev/null
apk="$work/audiotest.apk"
"$out/bin/denizen-compile" "$apk" > /dev/null 2>&1 || true

log="$work/audiotest.log"
rm -rf "$work/data"
# The process binary itself in the background, so $! is denizen-art.
DENIZEN_AUDIO_LOG=1 DENIZEN_TEST_MUTE=1 DENIZEN_TEST_FAKE_MIC=1 DENIZEN_HEADLESS=1 DENIZEN_APPS_DIR="$work/data" \
  DENIZEN_TEST_PASTEBOARD=1 DENIZEN_TEST_NO_OPEN_URL=1 DENIZEN_QUIT_AFTER_MS=16000 \
  DYLD_PRINT_LIBRARIES=1 "$out/bin/denizen-art" "$apk" > "$log" 2>&1 &
pid=$!

cpu_seconds() { ps -o cputime= -p "$1" | awk -F'[:.]' '{ printf "%.2f", $1 * 60 + $2 + $3 / 100 }'; }
for _ in $(seq 1 40); do
  grep -q "^audiotest: done" "$log" && break
  kill -0 "$pid" 2> /dev/null || break
  sleep 0.5
done
grep -q "^audiotest: done" "$log" || { kill "$pid" 2> /dev/null || true; cat "$log"; die "the app did not finish"; }
# Every player has completed or been released and the mixer stops ~70 ms after its last stream:
# from 1 s after "done", the process should idle like an app that never played a sound.
sleep 1
t0=$(cpu_seconds "$pid")
sleep 3
t1=$(cpu_seconds "$pid")
wait "$pid" || die "denizen-art exited non-zero (log: $log)"
used=$(awk -v a="$t0" -v b="$t1" 'BEGIN { printf "%.2f", b - a }')
echo "    idle after the last sound: ${used} s cpu over 3 s"
awk -v u="$used" 'BEGIN { exit !(u < 0.03) }' || die "idle CPU ${used} s over 3 s after the sounds stopped"

expect() {
  for line in "$@"; do
    grep -qF -- "$line" "$log" || { grep '^audiotest:\|^denizen-art: ' "$log"; die "missing: $line"; }
  done
}
expect \
  "audiotest: soundpool ids 1 2 3, play before load: 0" \
  "audiotest: soundpool loaded 1 status 0 on main" \
  "audiotest: soundpool loaded 2 status 0 on main" \
  "audiotest: soundpool loaded 3 status 0 on main" \
  "denizen-art: SoundPool mixer: started" \
  "audiotest: soundpool streams true true lowpriority=0" \
  "audiotest: soundpool steal true" \
  "audiotest: soundpool unload true again false" \
  "denizen-art: SoundPool mixer: stopped (no stream playing)" \
  "audiotest: mediaplayer ogg duration 500" \
  "audiotest: mediaplayer ogg playing true" \
  "completed, 22080 frames played" \
  "audiotest: mediaplayer ogg completed after about 0.5 s, playing false" \
  "audiotest: mediaplayer next info started as next, playing true" \
  "audiotest: mediaplayer next completed" \
  "audiotest: mediaplayer setDataSource twice: IllegalStateException" \
  "audiotest: mediaplayer m4a prepared, duration 800 on main" \
  "completed, 38400 frames played" \
  "audiotest: mediaplayer m4a completed" \
  "audiotest: mediaplayer wav duration 1500" \
  "audiotest: mediaplayer wav position after 300 ms in range" \
  "audiotest: mediaplayer wav paused true, seek to 1000, paused where it was" \
  "audiotest: mediaplayer seek complete" \
  "audiotest: mediaplayer wav looping, position wrapped, playing true" \
  "audiotest: mediaplayer mp4 audio duration 1000, video 0x0" \
  "audiotest: mediaplayer idle error -38,0" \
  "completed, 44100 frames played" \
  "audiotest: mediaplayer mp4 completed" \
  "audiotest: mediaplayer unplayable: IOException" \
  "audiotest: audiorecord min buffer true, bad format -2" \
  "audiotest: audiorecord state 1" \
  "audiotest: audiorecord recording true" \
  "audiotest: audiorecord read 16000 samples in about 1 s, peak loud" \
  "audiotest: mediarecorder start before prepare: IllegalStateException" \
  "audiotest: mediarecorder stopped, amplitude loud, file true" \
  "audiotest: mediarecorder playback duration about 1 s"
# Each SoundPool start is followed by a stop: nothing left running between bursts.
starts=$(grep -c "SoundPool mixer: started" "$log")
stops=$(grep -c "SoundPool mixer: stopped" "$log")
[[ "$starts" == "$stops" ]] || die "the SoundPool mixer started $starts times but stopped $stops times"
echo "    SoundPool, MediaPlayer (ogg, m4a, wav by URI, mp4 audio), AudioRecord, MediaRecorder: as expected"
# AppKit itself maps AVFoundation from the shared cache (hello.apk shows it under DYLD_PRINT_LIBRARIES
# too), so the check is that denizen-art doesn't link it and android.media opens no dylib of its own.
! otool -L "$out/bin/denizen-art" | grep -q AVFoundation.framework || die "denizen-art links AVFoundation"
! grep -q "libdenizen-" "$log" || die "android.media opened a denizen dylib: $(grep -o 'libdenizen-[a-z]*' "$log" | head -1)"
echo "    denizen-art: AudioToolbox only (no AVFoundation link, no extra dylib)"
