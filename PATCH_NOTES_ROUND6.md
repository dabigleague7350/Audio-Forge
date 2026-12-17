# Track Fusion — Round 6 (overhaul)

Everything in this round is in the app already; apply `TrackFusion-Round6.patch` with `git apply -p1`
(or drop `patch.zip` into the repository root and run the **Build APK** workflow, which unpacks it,
commits the result and builds the APK).

## What changed

### Start-up and Clear mode
- **New launch transition, SpongeBob-style** (`BubbleIntro.kt` rewritten): a thick column of cartoon
  glass bubbles with thick white rims, big oval window reflections and the little glint, surging up out
  of the bottom of the screen with a slow boil, five hero bubbles drifting through it, a water haze at
  the floor and a soft ring of foam as the last bubbles clear. The app still rises into the gap they
  leave. The old curtain wipe is gone; the sequence starts with the intro sound, runs once per launch,
  and offscreen bubbles cost nothing.
- **Clear mode is a button, not an option**: "Enter Clear mode now" is gone. The circled button follows
  every page (Home, Songs, a page, Now Playing, Settings) and clears *that* page down to the background,
  with the line in the circle bringing the page back as it was. Its options panel, the "Popped N /
  golden" pill and the in-clear counters are removed, so nothing covers the background there.

### Removed
- **Bahasa Melayu** — the language, its `values-ms` strings, its desktop translation, its Terms/Privacy
  pages and its README mention. `AppLanguage.TAGS` is now English, French and the two Chinese scripts,
  and `ms-MY` is explicitly "unsupported" in `AppLanguageTest`.
- **"Art style follows the song's year"** — setting, search entry and string gone; the years mechanic is
  gone from the characters too (no decade selection, no decade labels in the roster, no `eraOf(year)`).
- **"Speed streams"** — the option is gone from the minigame menu, the settings model and the JSON. Fast
  passages still happen (they are part of the rhythm), but they are now driven by difficulty.
- **Dead settings**: `windows7Look`, `aeroSeven`, `beatMusicGate` and `popShapes` were never read by the
  runtime (the first two were already migrated into the Aero look). They are out of `AppSettings`, its
  loader and its writer; saved values are still read for migration and then ignored.
- **Every option containing "Redesign"**: there are none in this tree — nothing named Redesign exists in
  strings, settings or the UI (`grep -ri redesign` only finds source comments). Nothing to delete.

### Games
- **Bubbles Beat is faster, per difficulty**: the approach rings scale with difficulty (Easy ×1.00,
  Normal ×0.86, Hard ×0.72 on top of the approach setting), hit windows are a little tighter
  (165 / 340 ms), fast passages pack tighter per level and their rings close faster per level
  (×0.88 / ×0.78 / ×0.66). Bubble sizes stay within a few percent so the field is readable, osu!-style.
- **Background bubbles go silent in a minigame over music** (`AeroSounds.silenceBubbles`): they are drawn
  but never popped with a sound, so only the hit feedback is heard under the song.
- Lane and ring games use the same difficulty-driven fast passages (Tiles Beat, Bubble Orbit).

### Sound
- **Redesigned interface SFX** (bubbles untouched): the page/album/Now Playing sounds are now a breath of
  filtered air with soft marimba notes inside it (up when opening, down when closing) instead of glass
  chimes; game hits are rounder marimba-and-glass tones. Cache version bumped, so the new sounds are
  generated on first run.
- **Quicker, quieter ducking**: the instant a song plays, every interface sound is silent (no tail over
  the music); bubble and hit sounds stay, at 34% of their level.

### Characters, Home and icons
- **One permanent, interactive mascot** on Home: an anime girl in the greeting card who stays there,
  breathes, sways, hops now and then, dances to the music, changes with every new song, greets it with a
  speech bubble and replies when tapped. The roaming/wandering Home characters are removed, so nothing
  walks over the lists any more, and the roster on the minigame page no longer walks either.
- **New app icon** (`ic_launcher_fusion_*`): a glass bubble with a play mark, a companion bubble and two
  sound rings on a deep-water background, with a monochrome/themed version; the status-bar icon is the
  same bubble. **In-app icons** (play, pause, skip, home, folder, note, equalizer, fullscreen, chevrons,
  close, add, check, more, radio) are redrawn rounder and softer; every icon now falls back to a plain
  shape instead of crashing if a path ever fails to parse.

### Look and feel
- **Album vibe** (new, on by default, Settings ▸ Appearance): the whole look follows the playing album by
  itself — its colour becomes the accent, the glow and the glass bubbles take a hint of it, and it moves
  on with the next album.
- **Every page gets the same refreshed chrome** through the shared pieces: section headers with an accent
  tick, a glass capsule around a centred title, an accent bar in front of the playing song, category
  icons in rounded accent tiles, and softer rounded setting cards. That covers Home, Songs, Artists,
  Genres, More, Playlists, Folders, Audiobooks, Radio, Equalizer, Effects and the Settings pages.
- **Each look now pops into something of its own**: fish in the lagoon, leaves in the hills, four-point
  sparks in Aurora, petals in Metro, glass shards in Dark Aero, cubes in Technozen, water in Aero.
- **Now Playing sizes itself**: smaller transport on short screens and in landscape, capped waveform and
  art height in portrait (so the picture and the bars both fit), a slightly narrower art column in
  landscape and a wider control column.

### Performance
- Clear mode no longer polls the playback position four times a second (the polling and its HUD are
  gone); it is now two cheap animated buttons.
- The intro culls every offscreen bubble and draws a pre-built list with one brush.
- Hidden pages and the Now Playing sheet are not composed at all in Clear mode, and the mascot has one
  frame clock and no recomposition per frame.

## Still on the list (not in this round)
- A style-by-style visual pass on Bubble Orbit's art and on every Visualizer style (behaviour and styles
  are unchanged here).
- New widget layouts (widgets keep their current layouts and drawables).
- Per-page bespoke layouts for Playlists, Folders, Audiobooks, Radio, Equalizer, Effects and each
  Settings tab beyond the shared chrome above.
- A truly custom media notification layout (media3's provider is used with the new icon only).
