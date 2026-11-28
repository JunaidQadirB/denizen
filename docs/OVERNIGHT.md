# Overnight run, 2026-11-29 (from 03:47 PKT, principal back ~12:00)

Goal: lane F (Flutter APKs) feature-complete and stable. Lane J (Java/Kotlin) stays a
documented plan unless there is time left.

## Queue (done items get a commit hash)
- [ ] Notifications: flutter_local_notifications -> UNUserNotificationCenter (show, schedule, cancel)
- [ ] App menu bar: Quit, Hide, Edit (Cut/Copy/Paste/Select All), Window; Cmd-Q works
- [ ] Lifecycle: flutter/lifecycle resumed/inactive/hidden/paused on focus/minimize/quit
- [ ] url_launcher (open links in the browser), share_plus (macOS share sheet)
- [ ] file_picker -> NSOpenPanel / NSSavePanel
- [ ] Quiet plugins: receive_sharing_intent etc. answer "nothing" instead of throwing
- [ ] Mouse: hover, right-click, trackpad pan/zoom, mouse back button = Android Back
- [ ] Window size/position remembered per app
- [ ] llama.cpp substitution (llamadart) if a macOS build exists
- [ ] Double-click .apk installs it (APK Installer.app + file association)
- [ ] Compatibility sweep: several real Flutter apps built from source
- [ ] Stability: crash guard, logs to ~/Library/Logs/apk-on-mac, reinstall flow
- [ ] Lane J plan (ART on darwin) written up

## Log
