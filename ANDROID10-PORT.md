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
