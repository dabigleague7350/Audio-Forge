# Android 10 port (minSdk 29)

Changes from upstream (minSdk 31):

- `build.gradle.kts`: `minSdk = 29`; in-app update check turned off (upstream APKs need Android 12+).
- `MediaStoreSource.kt`: GENRE / BITRATE MediaStore columns only exist on Android 11+; skipped on Android 10.
- `Theme.kt`, `ThemeSettings.kt`: Material You colours only on Android 12+ (option hidden below that).
- `WidgetRenderer.kt`: `RemoteViews.setColorStateList` is Android 12+; older versions get a flat widget background and the default progress colour.

UNTESTED: not compiled or run. Build, run Lint (Build > Analyze > Inspect Code) and test on an Android 10 device or emulator.
Licensed GPL-3.0 like upstream: keep the LICENSE, and share source if you distribute the APK.

## Extras
- Page transitions (`AudioForgeApp.kt`): Now Playing rises from the bottom like a sheet; other pages slide in a short way with fade + slight zoom (mirrored on close); the library dims behind open pages; page-to-page swaps fade through.
- Now Playing: the video wallpaper plays inside the cover-art square (like Spotify Canvas); the background is the blurred cover. The cover shows while the video loads or if it fails (`NowPlayingScreen.kt`).
- Song change: the cover and title slide sideways (old one out, new one in; direction follows next/previous) instead of snapping (`NowPlayingScreen.kt`).
- Smoother transitions: the dim behind pages is drawn instead of recomposed every frame (it was re-running the library UI on each animation frame), longer and gentler easing, and the covers next to the playing song are loaded ahead so a skip slides in a finished cover.
- Waveform seek bar (`Waveform.kt`, Settings > Appearance): the song's loudness as thin bars that fill as it plays; tap or drag to seek. Local songs under 10 minutes; others keep the slider.
- Video size (Settings > Video wallpaper): how big the song's video plays on Now Playing, from the cover's square (0) to filling the room (100). Default 60.
- Release builds: the workflow now builds the *release* APK by default (R8-optimized, no Compose debug overhead; signed with the debug key). Debug builds were running the animations at 8-9 fps. Pick `debug` in the workflow's variant menu if a release build ever fails.
- Waveform seek bar (`Waveform.kt`): zoomed in (about 18 s visible) and scrolling past a playhead in the middle; drag to scrub, tap to jump relative to the playhead. Loads in two steps: the first 45 s almost at once, then the rest.
- Background (`SoftBlur.kt`, `VideoWallpaper.kt`, `NowPlayingScreen.kt`): Compose's `blur()` does nothing before Android 12, so the cover (and, while a video plays, a copy of the video's frames, about 12 per second) is shrunk to about 96 px, blurred with three box-blur passes (close to a Gaussian, the frosted-glass look) and scaled up behind everything.
- Video wallpaper: one player above the sliding covers, so a song change no longer restarts it (the same wallpaper keeps playing and just nudges sideways with a spring). It pauses on its current frame when the song is paused.
- Waveform + controls: with the waveform on, the transport buttons sit on top of it (the playhead is behind the play button), as in the reference screenshot.
- Notification (`PlaybackService.kt`): an X button that pauses and removes it, so playing music can be closed without opening the app.

## Latest round

- Crash fix: `MediaStore.createWriteRequest` / `createDeleteRequest` only exist on Android 11+. New `data/MediaWriteAccess.kt` uses them there and, on Android 10, uses the system's per-song `RecoverableSecurityException` prompt instead (tag editor, Clean up names, delete).
- Beat Bubbles: difficulty applies to every song and only sets bubble size (Easy small, Normal medium, Hard big). Bubbles follow the music's main notes, several can be on screen, and they drift along a gentle path instead of jumping around. The preview album page and the game background are unchanged.
- Renamed to Track Fusion in all user-visible text (package name, applicationId and the Music/AudioForge folder are unchanged so installs, data and files keep working).
- Beat Bubbles section: its page now has its own background (the preview song's cover, blurred, like Colours follow the cover) and the game shows the playing song's blurred cover behind the bubbles. The Home card is off by default (turn it on in Settings); the preview song stays reachable from Settings > Extras > Beat Bubbles.
