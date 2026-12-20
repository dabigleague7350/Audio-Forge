# Track Fusion — Combined Patch

This is the merged successor to Patch 1 and Patch 2, built as an overlay for the fresh `Audio-Forge-main.zip` uploaded on 18 December 2026. All five source files changed by Patch 1 are also present in Patch 2; Patch 2 versions were retained where they supersede the earlier versions. This ZIP additionally includes a multi-source wallpaper video importer.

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
- Added **Download & assign to album** for video search results in the GitHub build.
- Added **Download a video wallpaper**: paste a video URL from YouTube or another yt-dlp-supported extractor, download in the app, save into `Movies/Track Fusion Wallpapers/`, then apply as the global Track Fusion wallpaper. The same feature can download and assign a search result to the album currently playing.
- This uses the existing GitHub-flavor yt-dlp/FFmpeg third-party stack; it does not require a separate downloader app. Format selection prefers MP4 up to 1080p and accepts supported MKV/WebM/MOV fallback containers.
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

## Follow-up round (18 December 2026)
- Rhythm-game note analysis now starts at the same 7-second mark as BPM/key/genre, so game intros no longer wait on it.
- Now Playing: cover/wallpaper fills the whole stage; transport is -5 s, previous, play/pause, next, +5 s (dark glass discs, white icons, song skips larger than the 5-second jumps).
- Info tab catalogue results list same-artist matches first and label other artists as likely covers.
- Showcase video search falls back to Piped mirrors and sends a consent cookie; the finder now follows the Music services layout with a Connect and test button.
- Appearance: swatches follow the current look's accent; theme packs are one per look (Aero, Aurora, Metro, Dark Aero, Technozen, Aqua, Eco) with that look's own accent; the custom-colour controls sit on a soft panel so scenery doesn't show through.
- Round 3: Showcase finder and Music services share one section title style. The waveform's playhead line is hidden when the transport sits on the waveform. Settings went from 11 rows to 7: Playback now holds Smart options as a third tab, Now Playing holds Visualizer + Video wallpaper + Lyrics, Library holds Download from link (GitHub build). Settings search still opens the old sections.
- Round 4: bubbles on pages pop again (taps the covered library swallowed now count as taps on the sky; still off on album pages, Now Playing and the minigames). Game intro: the test song is pinned to the bottom of the screen. Now Playing: heart sits right after shuffle, the title sits low on the picture, the thin ribbon is gone.

## Round 5 (19 December 2026, on top of the user's patched tree)
- Bubbles Beat: taps reach the game again (the host switched bubble touches off for the whole BeatGame page, even while the game ran).
- Song UI: the cover is shown whole (fitted inside the rounded card over a soft wash of its own colours), the stage no longer sits under the title, the song name and artist have no pill backgrounds, skip buttons jump 3 s, waveform columns are fewer and thicker, the speed bar and the three round buttons are bigger and in a proper panel.
- The scenery behind the Song UI holds still instead of animating where it can't be seen.
- yt-dlp: warnings are no longer shown as the error (the real ERROR line is); an update that failed is retried on the next download.
- TheAudioDB: retried as a browser, and any server answer counts as reached in Connect and test.

## Round 6 (20 December 2026, on top of the user's newest tree)
- Song UI: whole cover in the card with softly faded sides over a wash of its own colours, more room for the card, title lower, shorter waveform with transport buttons at most two thirds of its height, time row without a background, speed and the three round buttons in one tidy glass panel.
- Find this song: loosens the search step by step (cleaned title, album, title alone) when the first search finds nothing; the album is passed in.
- More: two-column tiles with a spring press.
- Metro and Dark Aero: every blue in the scenery follows the accent tint.
- New vector launcher icon (glass bubble with a half-played waveform, aqua-to-blue sky), with a themed monochrome version.
- Minigame bubbles are silent (AeroSounds.GAME_BUBBLES_SILENT).
- Round 7: launcher shortcuts and the notification mark restyled to match the new launcher icon; showcase search needs 60% of the query words in a title and drops toy/reaction/review/unboxing results; the Archive "no MP4" message says what to do.
