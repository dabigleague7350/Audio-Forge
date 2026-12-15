# Track Fusion Android patch summary

## This follow-up patch
- Replaces the six website-based "Find this song" destinations with package-targeted links to installed third-party music apps only: Spotify, YouTube Music, Deezer, SoundCloud, Apple Music and Bandcamp. Missing apps are omitted; there is no browser fallback.
- Renames the built-in minigame preview/test track to **Audacity**.
- Starts two on-device analyses when a local song begins playing: BPM/key/silence analysis for library and smart-playback features, and the cached note chart used by Beat Bubbles / Beat Tiles.
- Shows synced lyrics in Clear mode and both rhythm games. The lyrics setting can hide them; Beat Bubbles and Beat Tiles also have an in-game lyrics toggle.
- Rebalances Beat Bubbles' landscape note chart over the left and right playfields instead of assigning melody exclusively to one screen and backing exclusively to the other.
- Splits artist tags on commas and semicolons for artist pages, sorting, counts and listening statistics while leaving the stored tag unchanged.
- Adds a **Minigames** action to the Now Playing extras row, and simplifies the rhythm-games landing page.
- Connects the existing four-lane VSRG implementation as **Beat Tiles** alongside Beat Bubbles, using the same song-note analysis, combo/grade/results language and cover-colour styling.
- Adds day/light palettes for Aurora and Dark Aero, while keeping Metro's flat scene and Technozen's animated environment. The four extra scenes already have their own animated scenery and touch reactions; tap and swipe interactions remain available beyond the floating bubbles.
- Keeps the theme provider tree stable during theme changes. Metro remains flat (without glass panels) but no longer changes the composition structure, addressing the Settings page being recreated when switching between Classic and Metro.

## Existing custom scenes preserved
Aqua, Aurora, Metro, Dark Aero and Technozen remain code-drawn scenes with independent animation and theme-specific touch reactions. This patch keeps their visual systems rather than replacing them with static wallpapers.

## Build note
The source-level Kotlin check for the plain-JVM library grouping model passed. A full Android Gradle build could not be run in this environment because the Gradle wrapper distribution (Gradle 8.14.3) was not present locally and `services.gradle.org` could not be reached. Run the repository's **Build APK** GitHub Actions workflow after applying `patch.zip` to validate the Android/Compose compilation and produce the APK.
