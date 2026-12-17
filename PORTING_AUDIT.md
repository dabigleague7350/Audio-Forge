# Website-to-native port audit

The two supplied redesign archives are React/Vite web applications. Track Fusion's target is a Kotlin/Jetpack Compose Android app, so this patch ports their settings and behavior into the existing Android implementation; it does not copy the web source or attempt to render a website inside the APK.

## Combined settings and behavior now ported

| Website capability | Native Android implementation |
|---|---|
| Visualizer colours: Cover / Accent / Rainbow (both sites) | One shared visualizer palette; cover hues vary across bands, accent uses the app accent, and rainbow rotates hues over time. |
| Visualizer sensitivity (both sites) | Persistent 10–100 slider, applied to frequency bands using the second site's frequency weighting. |
| Visualizer smoothing (site 2) | Persistent 0–100 rise/fall smoothing using the site's response curve. |
| Visualizer frame rate (site 2) | Persistent 30/60 FPS cap, including the Settings previews. |
| Lyrics size (site 1) | Small / Medium / Large applied to synced and plain lyrics in Now Playing and the full-lyrics page. |
| Mascot size and side (site 1) | Small / Medium / Large and Left / Right applied to the Android app's existing roaming mascot. |
| No-fail mode (site 1) | A health meter, passive drain, hit recovery and failure handling in the three existing Android rhythm games. No-fail defaults on; with it off, depletion ends the run with rank F. |
| Hit sounds (site 1) | Optional quiet hit and miss ticks, separate from the general UI-sound switch. Defaults off. |
| Game audio offset (site 1) | Persistent −200 to +200 ms timing adjustment used by the native games' note scheduling/judging. |
| Spread artists in shuffle (site 2) | Greedy artist separation in Play Shuffled, random next-picks and Smart Shuffle whenever a different artist is available. |
| Wallpaper fit (site 1) | Fill (cover), Fit (contain) and Zoom (cover plus 1.25×) for the Android app's existing video-wallpaper path. |
| Translations | Added/updated labels and descriptions in English, French, Simplified Chinese, Traditional Chinese and Malay. |

## Existing test-patch work retained

The combined source includes the test patch's album-following Studio Vibe mapping and bubble notifications, along with its related settings and native UI changes. The test patch's files are merged with the new settings/behavior in the same Android source tree, so the resulting APK is one application rather than two separate patches or websites.

## Differences that are not literal 1:1 copies

- The websites choose looks from invented demo-track metadata. The Android app uses real library/playback metadata and the test patch's native genre-to-look mapping; that cannot be a literal copy of the sites' demo data.
- The first site's Coral mascot is not the Android app's existing mascot. The size/side controls are applied to the Android mascot rather than replacing the app's mascot artwork with the site's character.
- The first site's wallpaper picker accepts pictures, GIFs and videos. The current Android wallpaper repository is video-only; this patch ports the Fit/Fill/Zoom behavior to that existing video wallpaper path, but does not add a new still-image/GIF wallpaper picker.
- The web minigames and Android minigames are different engines. This patch retains the app's three native games and ports the no-fail health behavior, hit ticks and timing offset into those engines rather than replacing them with browser game code.
- The prototypes contain web-only layout/animation details that have no direct Android equivalent. Those are not represented as an embedded website.

## Validation status

Resource XML was parsed and the added translation keys checked. A local Android build could not be completed in this environment: the Gradle wrapper needs to download Gradle from `services.gradle.org`, but network DNS access is unavailable here, and no Android SDK is installed in the workspace. The repository's own GitHub Actions workflow is therefore the required full build check. The supplied `Audio-Forge-main.zip` is an Android source project, not a prebuilt APK; no compiled APK was supplied to inspect or install-test.
