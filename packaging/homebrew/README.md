# Denizen for Homebrew

Denizen runs Android apps (APKs) as native macOS apps on Apple Silicon: no emulator, no VM.
For Flutter developers it is also a fast test device: `flutter run -d denizen` with hot reload,
and `denizen test` for integration tests with a live results panel.

```sh
brew install junaidqadirb/denizen/denizen
```

Needs an Apple Silicon Mac on macOS 15 or later, and the Android SDK build-tools (`aapt2`).
This release carries the runtimes for Flutter 3.50.0.

```sh
denizen device                 # then, in your Flutter project:
flutter run -d denizen         # hot reload, DevTools, as with an emulator
denizen test                   # integration_test/ with a results panel
denizen install app.apk        # a Mac app in ~/Applications
```

![The denizen test panel](denizen-test-panel.png)

This repository holds the formula and the release downloads. Denizen is an early release:
please open an issue here for anything that doesn't work. Third-party licenses are in
`THIRD_PARTY_NOTICES.md` inside each release.
