# Track Fusion

Track Fusion is an Android music-player fork of [Audio-Forge](https://github.com/biasnil/Audio-Forge). This repository contains the Android app source, GitHub-specific downloader integration, custom themes, and rhythm mini-games.

## Features

- Local music library with songs, albums, artists, genres, folders, playlists, and search.
- Playback queue, Now Playing, synced/plain lyrics, waveform seeking, and playback controls.
- Equalizer, effects, visualizers, and on-device music analysis.
- Appearance choices including Classic, Aero, Aqua, Eco, Aurora, Metro, Dark Aero, Technozen, Cosmos, Synthwave, custom accents, and light/dark variants.
- Cover-based backgrounds, animated scenery, a light doodle texture, visualizer media, and video wallpapers.
- Beat Bubbles, Beat Tiles, Bubbles Orbit, and Bubbles Slice.
- Radio, podcasts, audiobooks, and chart pages.
- In-app discovery for music catalogue matches, YouTube video results, and Bandcamp track results from the Now Playing source-search tool.
- Direct tool pages for Wallpapers, Effects, and Visualizers from the Now Playing long-press shortcuts.

Availability of download and update features depends on the selected build flavour.

## Requirements

- Android 10 or newer (minimum SDK 29).
- JDK 17.
- Android SDK / Build Tools compatible with compile and target SDK 36.
- Kotlin and Jetpack Compose (versions managed by the Gradle version catalog).

Material You dynamic colours and other Android 12+ features fall back to the app palette on older Android versions.

## Build locally

```bash
git clone https://github.com/dabigleague7350/Track-Fusion.git
cd Track-Fusion/android
chmod +x gradlew
./gradlew assembleGithubDebug
./gradlew assembleGithubRelease
```

APK outputs are written under `android/app/build/outputs/apk/`.

The GitHub flavour includes the GitHub-specific link downloader. The Play flavour uses its Play-compatible implementation. To build a Play App Bundle:

```bash
./gradlew bundlePlayRelease
```

When no `android/keystore.properties` file is supplied, the GitHub workflow uses the debug signing key for its release APK. That is suitable for direct testing/installing, not a Play Store upload.

## Build with GitHub Actions

1. Open the repository's **Actions** tab.
2. Select **Build APK**.
3. Choose `release` (default) or `debug`.
4. Select **Run workflow**.
5. Download the `TrackFusion-android10-<variant>` artifact when the run succeeds.

The workflow is manually dispatched and builds the GitHub flavour. A trusted `patch.zip` placed in the repository root is extracted before the build. For the corrected consolidated archive, rename `TrackFusion-Ultimate-Patch-FIXED.zip` to `patch.zip` before adding it to the repository root. This version also fixes the failed build's `NowPlayingScreen.kt` callback-scope error. The Actions build must still be rerun to verify compilation. Only apply patch archives whose source you trust.

## Repository layout

- `.github/workflows/build-apk.yml` — GitHub Actions APK workflow.
- `android/app/src/main/` — shared Android source and resources.
- `android/app/src/github/` — GitHub-flavour source.
- `android/app/src/play/` — Play-flavour source.
- `android/gradle/` and `android/gradlew` — Gradle wrapper/configuration.

## Licence

GNU General Public License v3.0. See [LICENSE](LICENSE).
