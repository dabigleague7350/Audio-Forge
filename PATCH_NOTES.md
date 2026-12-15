# AudioForge rhythm-game polish patch

This is an overlay patch for the uploaded `Audio-Forge-main(1).zip` source snapshot.
Copy the included `android/` files over the matching paths in the project, keeping the directory structure.

## Included

- Hide the Now Playing sheet while Clean Screen rhythm gameplay is active, preventing the game layer from covering player controls and leaving the player UI visibly stacked underneath.
- Change landscape Now Playing lyrics to a compact 30% side panel, with less padding and compact lyric sizing.
- Add a visible “Find this song in music apps” shortcut on Now Playing that opens the existing Spotify, Apple Music, YouTube Music, Deezer, Bandcamp and SoundCloud search links.
- Make combined melody + backing detection the default for Beat Bubbles and lower chart spacing/thresholds so quieter audible events are less likely to be skipped.
- Increase Beat Tiles note density and persist/display its best score, combo and rank.
- Adjust Beat Bubbles sizes: Easy is smaller than before; Hard is a little larger than before.
- Add a Beat Tiles route and a launch button from the Beat Bubbles hub, with rotation support and saved-page restoration.
- Make Aurora and Dark Aero respond to the app's Light / Dark / System setting instead of forcing a night palette.
- Rename the built-in preview to Audacity and extend its ending with a short fade and tail; duration metadata is updated to 41 seconds.

## Validation

- Kotlin delimiter checks passed for all changed Kotlin files.
- Android resource XML parsing passed.
- Feature-wiring assertions passed.
- Kotlin parser reported no syntax errors when checked without the Android/Compose classpath.
- A full Gradle build could not run in this environment: the Gradle wrapper needed to download Gradle 8.14.3, but network DNS access to `services.gradle.org` was unavailable. This patch is therefore **not build-verified**.

## Not included yet

A proper hold/sustain note needs chart metadata plus pointer-down / pointer-up timing and dedicated judgement logic in both engines. I have not faked that with a normal tap: the recommended design is a **Sustain Ring** in Bubbles (hold while its outer ring contracts) and a **Hold Tile** in Tiles (a tile with a tail; keep the lane pressed until the tail reaches the pad). These should score by hold completion and break combo on early release.
