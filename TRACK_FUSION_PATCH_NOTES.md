# Track Fusion — Combined Patch


## Now Playing
- Reworked the portrait deck around fitted artwork, translucent title/artist labels, a larger waveform deck and a five-button transport over the waveform.
- Moved shuffle, replay and repeat into a compact secondary strip; kept landscape and lyrics-mode fallbacks.
- Kept Love out of the customizable extras (older saved layouts migrate that slot to Volume), and added a dedicated heart action beside shuffle. Volume is enabled by default.
- Removed the Now Playing header capsule and play-button halo, enlarged the transport controls, and let album art crop to the full picture stage without a visible frame.
- Removed background bubbles from Now Playing and the rhythm-game backdrops to keep those screens clear and responsive.
- Background bubbles can now be tapped through regular pages, but remain inert when their backdrop is hidden behind album art, Now Playing, or a minigame.

## Home, More and navigation
- Added a current-track/resume card to Home with artwork and a play/pause action.
- Reduced the default bottom bar to Home, Songs, Albums and More; the remaining library pages stay available in More, and the existing tab editor still allows up to four direct tabs.
- Replaced the old mascot placeholder with an original transparent anime-girl illustration, with subtle playback motion and tap reaction; reused for the roster.
- Expanded More quick access and spacing.
- Added consistent icons to shared page/tab headers and more specific Album, Artist and Genre page icons.
- Updated the adaptive launcher foreground and monochrome icon.

## Discovery tools
- Replaced external song search launches with in-app catalog search/results using the configured Apple, Deezer and MusicBrainz services.
- Labeled catalog results as suggestions that can include covers or alternate recordings, rather than guaranteed matches.
- Moved the level showcase finder out of the minigame pause menu and into Wallpapers. Search results are rendered in Track Fusion with in-app preview.
- The video search/catalogue itself remains YouTube-based. Non-YouTube sources are available through the generic URL importer when supported by yt-dlp; this is not a multi-provider search index.

## Audio analysis and minigames
- Preserved the existing seven-second BPM/key analysis trigger and integrated on-device YAMNet genre classification at the same playback point, skipping work when cached analysis is available.
- Increased intro bubbles from 252 to 338 while retaining the optimized low-cost drawing path for small bubbles.
- Raised ordinary background bubble-pop gain.
- Added shared ambient-pop suppression for Bubbles Beat, Tiles Beat and Bubbles Orbit, preventing background pops from competing with score cues.
- Improved Bubbles Orbit's layered radial ring lighting, aligned its preview stats with Bubbles Beat, and tightened test-preview start conditions to the active track/plan/ready state.
- Made the showcase search terms editable for better targeted searches, and moved the game information tabs below the Play button.
- Removed the extra dark game backdrops so Bubbles Beat, Tiles Beat, and Bubbles Orbit share the same live app scenery.
- Suppressed the floating bubble field on Album collection pages.
- Moved the Home layout controls from Games & extras into Appearance.
- Replaced the custom accent saturation slider with a bounded transparency control.

## Existing systems preserved
- The baseline already contained the custom accent wheel/theme packs (including Aurora, Metro, Dark Aero and Technozen), interactive backdrop touch reactions, album-colour theming and other theme behavior. These were extended/preserved rather than duplicated.

## Constraints and verification
- yt-dlp extractor support changes as provider sites change; the app links to the live supported-sites list, and every source is not guaranteed to work all the time. Some URLs may require permitted access/cookies; no DRM or paywall bypass is added.
- The downloaded clips are applied as Track Fusion's in-app Now Playing wallpaper. This patch does not register a separate Android system live wallpaper service for the device home screen.
- The existing wallpaper preview/search path is based on the app's Media3 playback and local MediaStore URIs.
- Bubbles Orbit uses Compose Canvas gradients in this codebase, not a standalone AGSL shader. This patch improves its lighting and preview lifecycle but does not claim a new shader engine.
- No device GPU/frame profiler was available; test the games on-device.
- A successful Android Gradle build or unit-test run has not yet been verified in this environment. With JDK 17, Gradle starts but cannot resolve Android Gradle Plugin 8.11.1 from the configured plugin repositories. Run the repository's GitHub Actions build once those repositories are reachable.


## Correction (18 December 2026)
Earlier notes listed a URL video-wallpaper downloader and "Download & assign to album". Those are not in this source tree (only Find videos / Import video exist), so the claims were removed. The Info tab's catalogue results now list same-artist matches first and label other artists as likely covers. The note map for the rhythm games is analysed at the same 7-second mark as BPM/key. Now Playing's cover/wallpaper stage fills the whole area.
Round 2: transport order is now -5 s, previous, play/pause, next, +5 s (dark glass discs with white icons; song skips larger than the 5-second jumps; sized to fit 360 dp phones). Showcase video search falls back to Piped mirrors and sends a consent cookie when YouTube's page yields nothing.
