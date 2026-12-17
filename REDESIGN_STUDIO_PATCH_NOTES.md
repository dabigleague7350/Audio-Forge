# Track Fusion Redesign Studio patch

## Apply
Extract this ZIP into the root of the existing `Audio-Forge-main` repository and allow the listed files to merge/overwrite. The patch is based on the December 16, 2026 Android fork baseline.

## Where to find the controls
Open **Settings -> Appearance**.

- **Enable redesigned experience**: master switch for the redesigned Home, mini-player, startup intro and oceanic accent palette.
- **Restore original appearance**: restores the original Home layout, intro and mini-player treatment, OLED black preference and original blue accent. It does not delete music, playlists, library folders, audio settings or other saved preferences.
- **Redesigned Home — Songs, Genres and Artists**: independently enables the expandable Home blades.
- **Redesigned mini-player**: independently enables the cyan mini-player progress treatment.
- **Redesigned startup intro**: independently enables the refreshed bubble transition. Turning it off also releases the startup overlay immediately.
- **Navigation bar and tab order**: opens the existing Tabs settings page, where the user's tab order and visibility can be customized.

## Compatibility notes
- New installations default to the redesign enabled.
- Existing settings files without the new keys default the master and new optional components to off, preserving existing installations' previous behavior.
- All new preferences are stored in the existing AppStore settings JSON.
- Existing playback, playlists, audio effects, lyrics and minigames are not intentionally modified.

## Build status
Compilation was attempted with the repository Gradle wrapper, but the environment could not download Gradle 8.14.3 because network DNS access was unavailable. Build status is therefore unverified; run the project's GitHub Actions Android build after applying the patch.
