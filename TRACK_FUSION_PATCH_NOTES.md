# Track Fusion — Combined Patch

This is the merged successor to Patch 1 and Patch 2, built as an overlay for the fresh `Audio-Forge-main.zip` uploaded on 18 December 2026. All five source files changed by Patch 1 are also present in Patch 2; Patch 2 versions were retained where they supersede the earlier versions. This ZIP additionally includes a multi-source wallpaper video importer.

## Now Playing
- Reworked the portrait deck around fitted artwork, translucent title/artist labels, a larger waveform deck and a five-button transport over the waveform.
- Moved shuffle, replay and repeat into a compact secondary strip; kept landscape and lyrics-mode fallbacks.
- Removed Love from player controls/extras; old saved layouts migrate the former Love slot to Volume. Volume is enabled by default.

## Home, More and navigation
- Added a current-track/resume card to Home with artwork and a play/pause action.
- Replaced the old mascot placeholder with an original transparent anime-girl illustration, with subtle playback motion and tap reaction; reused for the roster.
- Expanded More quick access and spacing.
- Added consistent icons to shared page/tab headers and more specific Album, Artist and Genre page icons.
- Updated the adaptive launcher foreground and monochrome icon.

## Discovery tools
- Replaced external song search launches with in-app catalog search/results using the configured Apple, Deezer and MusicBrainz services.
- Moved the level showcase finder out of the minigame pause menu and into Wallpapers. Search results are rendered in Track Fusion with in-app preview.
- Added **Download & assign to album** for video search results in the GitHub build.
- Added **Download a video wallpaper**: paste a video URL from YouTube or another yt-dlp-supported extractor, download in the app, save into `Movies/Track Fusion Wallpapers/`, then apply as the global Track Fusion wallpaper. The same feature can download and assign a search result to the album currently playing.
- This uses the existing GitHub-flavor yt-dlp/FFmpeg third-party stack; it does not require a separate downloader app. Format selection prefers MP4 up to 1080p and accepts supported MKV/WebM/MOV fallback containers.
- The video search/catalogue itself remains YouTube-based. Non-YouTube sources are available through the generic URL importer when supported by yt-dlp; this is not a multi-provider search index.

## Audio analysis and minigames
- Preserved the existing seven-second BPM/key analysis trigger and integrated on-device YAMNet genre classification at the same playback point, skipping work when cached analysis is available.
- Increased intro bubbles from 252 to 338 while retaining the optimized low-cost drawing path for small bubbles.
- Raised ordinary background bubble-pop gain.
- Added shared ambient-pop suppression for Bubbles Beat, Tiles Beat and Bubbles Orbit, preventing background pops from competing with score cues.
- Improved Bubbles Orbit's layered radial ring lighting and tightened test-preview start conditions to the active track/plan/ready state.
- Suppressed the floating bubble field on Album collection pages.

## Existing systems preserved
- The baseline already contained the custom accent wheel/theme packs (including Aurora, Metro, Dark Aero and Technozen), interactive backdrop touch reactions, album-colour theming and other theme behavior. These were extended/preserved rather than duplicated.

## Constraints and verification
- yt-dlp extractor support changes as provider sites change; the app links to the live supported-sites list, and every source is not guaranteed to work all the time. Some URLs may require permitted access/cookies; no DRM or paywall bypass is added.
- The downloaded clips are applied as Track Fusion's in-app Now Playing wallpaper. This patch does not register a separate Android system live wallpaper service for the device home screen.
- The existing wallpaper preview/search path is based on the app's Media3 playback and local MediaStore URIs.
- Bubbles Orbit uses Compose Canvas gradients in this codebase, not a standalone AGSL shader. This patch improves its lighting and preview lifecycle but does not claim a new shader engine.
- No device GPU/frame profiler was available; test the games on-device.
- A successful Android Gradle build has not yet been verified in this environment. The Gradle wrapper needs its distribution and Maven/Android dependencies; network/DNS access to `services.gradle.org` was unavailable in the previous build attempt. Use the repository's GitHub Actions build before merging.
