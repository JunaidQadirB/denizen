# Denizen: working rules

## Testing while building a feature

- **During the work, run only fast checks:** `swift test`, the unit test for the piece being
  changed (e.g. `host/tests/local_auth_test.m`, `host/tests/codec_test.m`), and one launch of the
  affected app (`Tests/e2e.sh` for Flutter, a scripted `denizen-art` run for lane J).
- **Once the feature is complete, before commit and push:** run both speed gates once, headless
  and in the background:
  - Flutter lane: `Tests/flutter-gate.sh` (about 1 minute; first frame, wall time, memory, idle CPU)
  - Lane J: `lanej/build-j2.sh /Volumes/denizen-src/lanej/art_standalone --build /Volumes/denizen-src/lanej/build-macos-denizen --install`
- **Exception:** a change to the ART launcher (`lanej/launcher/`), the framework jar or the boot
  image gets the lane J suite when it is made, since fast checks don't cover those.

## Build commands

- Host + runtime: `host/build.sh /Volumes/denizen-src/flutter/engine/src/out/mac_release_arm64_denizen`
- libdartjni: `jni/build.sh`
- CLI: `swift build -c release`; refresh installed apps with `.build/release/denizen upgrade`
  and Denizen Installer with `.build/release/denizen setup`.

## Testing a release (Homebrew) install

- Never move, rename or delete `~/Library/Application Support/Denizen`: it holds the installed
  apps' APKs and data. To test a fresh install, give the release its own home:
  `DENIZEN_HOME=$(mktemp -d) denizen …`. (On 2026-12-06 a test moved the folder aside to
  `Denizen.bak-…` and every installed app lost its APK until it was moved back.)

## Repo

- Push with plain `git push` (this repo's credential helper uses the personal gh login).
- No co-author trailers or tool references in commit messages.
