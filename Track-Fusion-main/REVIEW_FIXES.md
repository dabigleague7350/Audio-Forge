# Track Fusion — UI regression review fixes

Reviewed against GitHub `main` at `0554ae1fd98c2e2445a6f39fa1c220ae8e035601` (2026-12-26). The uploaded project source matches the current repository files reviewed.

## Changes in this review

- Restored the `showBubbles`, `showTouchEffects`, `dimBackground`, and `listenToTouch` options on the Aero, Aqua, and Eco legacy backdrop composables. The hybrid-scene underlays can now actually suppress their seven-bubble field, duplicate touch reactions, extra dim layer, and second touch timer as their callers already requested. This also resolves the named-argument/signature mismatch in `CoreRichThemeBlend`.
- Suppressed the global bubble field and bubble tap handling on album, artist, and genre detail pages, not just album pages.
- Fixed the globally mounted Beat Bubbles overlay so its Canvas stays visible during the game's pause menu but is removed after exiting Clear screen or disabling the game. A monotonically increasing redraw version is no longer treated as an activity flag.
- Kept incoming Bubbles Orbit notes and their spokes hidden until they have cleared the top HUD. The safe area is reduced when the score HUD is disabled.
- Removed a redundant full-screen background `Crossfade` beneath the page slide. The existing 280 ms horizontal page transition remains; that transition predates the latest patch and is not changed here.
- Capped the full-resolution Canvas fallback for Ray Light at High quality. The downsampled Android 13+ shader path still honors Ultra. This bounds fallback drawing work on older devices such as Android 10.
- Replaced the cartoon-face switch thumb with a neutral glass orb while preserving the switch's spring movement and behavior.
- Removed an empty full-screen graphics layer around the frozen hybrid-theme underlay.

## Validation

- The edited Kotlin files passed Kotlin PSI syntax parsing.
- Changed function call sites and named backdrop options were checked against their declarations.
- A full Gradle/Android compile, APK build, emulator run, and device/GPU profiling were not completed. The Gradle wrapper requires Gradle 8.14.3 from `services.gradle.org`, but this environment could not resolve the host; no Android build result is claimed.
- The app should still be built with `./gradlew assembleGithubDebug` and then checked on-device, especially for Orbit HUD spacing and the theme transitions.

## Not changed in this pass

The screenshots also include broader design requests (album transport-button balancing, mini-player/navigation outlines, source-search layout, Tiles Bubbles tab/action layout, and first-run settings cleanup). Those are separate UI redesigns, rather than fixes for the reported duplicate/stray bubbles and animation/performance regressions, so they were left untouched in this patch.
