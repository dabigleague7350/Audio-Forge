# Track Fusion repair patch

This is a follow-up patch for the version already applied by the GitHub Actions workflow. It fixes the reported Kotlin compilation failure and repairs the settings audit findings.

## Build failure

- `BeatCascadePage` now snapshots the delegated Compose `track` value into a stable local `currentTrack` before nullable checks and later use. This resolves Kotlin's “smart cast ... impossible, because `track` is a delegated property” errors without changing the selected-track behavior.

## Settings audit and fixes

- Connects the existing `ThemeSettings` controls to Settings > Appearance so Pure black and Colours / accent swatches are no longer unreachable.
- Adds missing Settings search entries and anchors for Appearance, Playback, Music services, rhythm games, anime options, Visualizer and Tab bar controls. The catalog has 63 unique searchable entries, each with one matching anchor.
- Keeps the Clear mode/minigame lyrics preference available regardless of selected theme. Theme-only bubble, Clear mode and sky-tint controls stay visible in search, but are disabled where the active theme does not support them (including Metro for sky tint).
- Corrects the Papyrus help text: the Papyrus font asset is already included in the project.
- Persists the global headphone-correction profile when settings are saved. Previously it was loaded but not written back.
- Removes `beatMusicGate`, which had no runtime consumer, from the settings model and JSON writes. Existing saved values are ignored safely.
- Removes the obsolete `windows7Look` and `aeroSeven` model flags; older saved values still migrate into the current Frutiger Aero look.

## Checks performed

- 107 `AppSettings` fields checked: every field is loaded and serialized.
- 63 Settings search IDs checked: no duplicates, no missing anchors, no orphan anchors, and no missing string resources.
- Default Android strings XML parsed successfully and contains no duplicate string names.
- Kotlin source was screened for parser-level errors. A full Android/Gradle build could not be run in this environment because Gradle distribution access and a local Android SDK were unavailable; GitHub Actions must confirm the final Android build.
