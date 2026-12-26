# Track Fusion — compatibility merge patch

This archive is a changed-files overlay, not a full project export. Extract it into the root of the existing Track Fusion repository and allow matching files to be replaced. It is designed to be applied after `patch(1).zip`; it also contains those eight files unchanged, so the archive can be applied as one cumulative overlay.

This is the compatibility replacement for the earlier `Track-Fusion-complete-patch.zip`. Apply this archive last; do not re-apply the earlier complete patch afterward.

## Included work

- Retains the full hybrid-scene compositor required by the newer `AudioForgeApp.kt`, including `ColourSynced(scene, …)` and `CoreRichThemeBlend`, while adding the backdrop controls needed to suppress duplicate bubbles, touch observers, and dimming in decorative underlays.
- Fixes the paused/exited Bubbles Beat overlay and keeps Orbit notes/spokes behind the top HUD until they enter the play area.
- Restores the legacy Aero, Aqua, and Eco backdrop options used by hybrid scenes; bounds the Ray Light fallback workload on older Android versions.
- Keeps the newer animation implementations from `patch(1).zip` byte-for-byte, including its page transitions, mini-player settling, Now Playing cover/swipe behavior, and waveform transitions. Carries the remaining tab, dock, and game-picker motion refinements from the cumulative patch.
- Updates the bundled UI/game sound effects (bubble intro/rare, keypad, album/page/sheet open and close) and invalidates synthesized-game sound caches. The bundled minigame preview music is intentionally unchanged.
- Adds the four-game hub and includes Bubbles Slice in the Now Playing game picker; localizes the game menus, game picker, search dialog, and first-run wizard.
- Completes all 926 default string/plural resource identifiers in the nine shipped locale folders: Arabic, German, Spanish, French, Italian, Brazilian Portuguese, Russian, Simplified Chinese, and Traditional Chinese. This includes the 20 plural resources that were absent from six locale files in the earlier combined archive.
- Reads genre metadata from file tags and falls back to Android MediaStore's genre membership index when the media projection does not provide a genre; existing track values are preserved when a tag is blank.
- Updates the Android playback notification's small icon, close icon, and previous/play/pause/next action glyphs with the Track Fusion accent.
- Includes the screenshot-driven waveform, album action spacing, mini-player/dock treatment, setup simplification, source-search, metadata-recovery, and Android 10 rendering changes.

## Validation performed

- All 65 resource XML files parse; all 926 default string/plural resource identifiers are present in every shipped locale folder.
- The merged Kotlin source scan found 901 distinct `R.string`/`R.plurals` references and no undefined resource keys.
- All eight files from `patch(1).zip` are preserved byte-for-byte. The original full `MixedScenes.kt` is restored because the newer app file depends on its hybrid compositor APIs; the supplied `MotionTokens.kt` with page-transition constants is also retained unchanged.
- The nine changed audio assets pass `ffprobe` decoding checks.
- The changed-file archive was rebuilt from the original project baseline, contains 59 project-relative files, passes ZIP integrity, retains all paths from both earlier patches, and keeps all eight user-patch files unchanged.

## Build limitation

A full Android Gradle compile could not start because the Gradle wrapper needs Gradle 8.14.3 from `services.gradle.org`, and this environment cannot resolve that host (`UnknownHostException`). No successful APK build, emulator run, or device/frame-performance test is claimed. After applying the patch, run `./gradlew :app:compileGithubDebugKotlin` (or the repository's normal build task) and perform the relevant device checks.
