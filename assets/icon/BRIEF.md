# Denizen Logo Brief

As of 2026-11-30. Owner: Junaid Qadir Shekhanzai. Same process as Note A Spend's
(`note-a-spend/marketing/logo/BRIEF.md`): flat rounds of geometric marks, then a final
touch by hand in Inkscape.

## The product

Denizen installs Android apps on a Mac and runs them natively, as real Mac apps: no
emulator, no VM. Double-click an APK and it becomes an app in Applications, with its own
icon, window, Dock entry and data. A denizen is a resident: the apps move in and live there.

- **Name styling:** Denizen. Helper app: Denizen Installer.
- **Audience:** Mac users who want an Android app on their desktop, and Flutter and Android
  developers (`flutter run -d denizen`).
- **Stage:** working locally; not distributed yet (needs the Apple Developer ID).
- **The logo should feel:** native, calm, quietly clever. A resident, not a visitor. A tool
  you trust, not a toy.

## Direction

**Keep (from Note A Spend's taste)**

- Flat construction: no gradients, glows or shadows.
- One bold shape plus one deliberate detail that carries the idea.
- Two or three colours at most.

**Avoid**

- The Android robot, Android's green (#3DDC84) as the main colour, and the Apple logo.
- Glossy 3D illustration, portals, glowing doors: rounds 1-3 (2026-11-30) were rejected as
  "slop".
- Literal scenes (suitcases, houses, keys) that fail at 16 px.
- Generic merge/sync symbols (overlapping circle and square).

**The idea to carry:** something from the phone world settled into the Mac world, at home.

## Colour (proposed)

| Role | Hex |
| --- | --- |
| Ink / dark ground | `#0F172A` |
| Paper / light ground | `#F5F6F7` |
| Accent | `#0E9F6E` (a deep green, distinct from Android's) |

## Deliverables

| Deliverable | Spec |
| --- | --- |
| Master mark | Vector SVG: full colour, one-colour dark, one-colour light |
| macOS icon | `.icns`, 16 to 1024 px (`assets/icon/build-icns.sh`); Apple's grid: an 824 px body in 1024 |
| Small-size variant | Simplified for 16 to 64 px if the master needs it |

## Acceptance tests

- [ ] Recognisable at 16 px in Finder and 32 px in the Dock.
- [ ] Works in one colour.
- [ ] Reads as the same brand on Denizen Installer, its alerts and the README.
- [ ] Holds up next to other Mac apps in the Dock, light and dark.
