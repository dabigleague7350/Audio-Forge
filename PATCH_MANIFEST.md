# Track Fusion combined patch v3

## Apply this patch

This is an overlay patch for the uploaded `Track-Fusion-main.zip` project. Extract the archive into the repository root and allow existing files to be overwritten. The Android module being patched is the top-level `android/` directory (the one containing `gradlew` and `settings.gradle.kts`). The nested `Audio-Forge-main/` copy is not the active Gradle project and is intentionally not patched.

The archive is not a full project backup. It contains only changed/new project files plus the More-page design reference and this manifest.

## Consolidation and completeness

- Inputs: `patch.zip`, `patch (1).zip`, `patch (2).zip`, and `patch (3).zip`.
- The four input archives have identical SHA-256: `5ce8c98602988ec4f572c34f814a29d2e560e6e85f9a98fca1f319b8274e3618`.
- Their shared 23 project paths are included once; no unique change was discarded because there were no unique changes among the four archives.
- The previous combined v2 archive contained those 23 paths plus `ShowcaseSearchRepository.kt`. All 24 are retained here.
- This v3 archive adds the native More-page layout model, its unit tests, and design-reference assets.

## More page implementation

The redesigned More page is implemented in Jetpack Compose; it does not require Figma or an external design file.

- Destinations are grouped under **Your library**, **Discover**, **Audio tools**, and **Settings**.
- A curated order is stored against stable destination keys, not translated labels, runtime indices, or random shuffling.
- Each destination has a stable accent tint keyed by destination ID. Reordering, filtering or hiding a different tile does not change its color.
- Search results reuse the same fixed page order and destination tints.
- The grid is represented as stable LazyColumn header/row items, so the Language search return can scroll to the Language row itself.
- The grid remains two columns; an odd final item aligns with the first column.
- The active tab-bar configuration is respected: pages already shown in the main tab bar are not duplicated in More. Section counts and rows adapt to the pages actually assigned to More.
- `MorePageLayoutTest.kt` checks the 21 known/reserved destination positions, section assignment, color identity, and fallback behavior.

## Design reference

`design/more-page/MorePage-Reference.svg` is an editable vector layout reference and `MorePage-Reference.png` is its rendered preview. The vector is a representative long-screen composition showing the grouped destinations; live More tiles depend on the user's tab-bar setup. The reference uses a dark glass example, while the app continues to use its active Track Fusion theme surfaces and colors.

## Existing patch features retained

The 23 unique files from the supplied patch remain intact, including:
- widget appearance/model updates and the new `widget_fill_shape.xml` drawable;
- video trimming and cut-dialog changes;
- wallpaper importer, yt-dlp integration, in-app showcase searching, Internet Archive support, and wallpaper draft handling;
- all corresponding Android source/resource/test files from the original unique patch.

The supplemental `ShowcaseSearchRepository.kt` from v2 is also retained.

## Recheck results

- All four input archives compared identical by content and SHA-256.
- No duplicate paths inside an input archive.
- All 23 unique source-patch paths are retained; all 24 v2 source paths are retained.
- All 10 XML files in the original source patch parse successfully.
- All 8 widget layouts that reference `@drawable/widget_fill_shape` have the corresponding drawable in the patch.
- The More-page ordering smoke test passed for all 21 known/reserved keys: all positions are unique, section order is explicit, colors are keyed and deterministic, and unknown keys use the stable fallback.
- White icon contrast across the explicit accent palette is at least 4.76:1.
- The More-page SVG parses successfully and the PNG preview was rendered.
- A standalone Kotlin 1.9 parser pass over the 16 changed/new Kotlin files reported no syntax/parser diagnostics. This is not a full Kotlin/Android compile: Android, Compose, Media3, and project dependencies were not present on that standalone compiler classpath.
- The resulting ZIP was re-opened and its CRC/integrity check passed; every expected source and design path was verified inside it.

## Not verified in this environment

The Gradle wrapper pins Gradle 8.14.3. A real `:app:testDebugUnitTest` run could not start because the wrapper distribution was not cached and this environment could not resolve `services.gradle.org` (`UnknownHostException`). Therefore no successful Android build or passing Gradle test run is claimed. Run the tests/build in Android Studio or CI with the Gradle distribution and Android SDK available before releasing an APK.
