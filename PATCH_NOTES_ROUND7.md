# Track Fusion — Round 7

Everything here compounds on Round 6. Apply `TrackFusion-Round7.zip` over the fork (it overlays the
changed files only; rename it to `patch.zip` if you are using the Build APK workflow's overlay step)
or use `TrackFusion-Round7.patch` with `git apply -p1`.

The zip is no longer called `patch.zip` on purpose: `main` deletes that file after the workflow has
applied it, so a branch that carries a new `patch.zip` can never merge cleanly. Keeping the overlay
under its own name removes that conflict for good.

## The intro
* Twice as many bubbles (300 + 12 heroes) packed across the whole width, so the screen fills within a
  few frames instead of drifting up at random.
* Nearly twice as fast: 2.0 s (was 3.0 s), and the app is revealed at 52% rather than 66%.
* New bubble art: a thick white rim, the big crescent window of the show's bubbles, a second glint and
  a band of water at the bottom of the glass, at full opacity instead of a faint haze.

## Clear button, everywhere
* It now knows what is under it: above the mini player and tab bar on the library pages (158 dp),
  above a full page's own controls (96 dp), and down in the corner once the screen is clear. It slides
  between the three positions instead of sitting on top of things.

## Minigames
* Beat Bubbles: the number no longer sits under the speed chevron (the chevron is a small badge at the
  top of the glass, the number stays centred); everything is faster (rings 1180/930/730 ms, life 250 ms,
  quicker streams).
* Both minigames (and the game played in Clear mode) are now portrait-only: the landscape layout is
  what made them hard to read.
* Bubble Orbit: the ring is smaller (0.235 of the screen instead of 0.30) and far more bubbles come
  at it (gaps 205/150/105 ms instead of 300/220/160).

## Sound
* The three bubble pops are new: synthesised glass bloops with a water click and a bright ring, at
  three pitches. The golden bubble's fanfare is untouched.
* Every bubble sound (pops, hits, misses, fanfare) is 14% quieter; the rest of the interface is as it was.

## Art
* A small floating bubble in the corner of the plainer in-app icons (Settings, Search, Moon, Waveform,
  Podcast, Music note), so they carry the app's own mark.
* New launcher icon, drawn around the exact centre of the adaptive-icon mask (bubble at 54,54) with a
  symmetric background, sparkles on both sides and a companion bubble.
* New anime cast: the stickers are gone. All six characters (and Hoshi) are drawn with the canvas in
  one chibi style — their own hair shape, eyes, brows, blush, sailor collar, bow, waving arm — and they
  blink, breathe, dance to the beat, sing notes while they dance and squash when they land.

## Song screen and pages
* The title sits on a glass slab with the cover's colour, a bright bar down its side and the album's
  signature chip under the artist ("Amber · Lively").
* The transport is a deeper glass deck with an accent gradient and a hairline border, and it has a new
  Replay button that starts the track again.
* Every page's title is now an accent-glass crown with a bright tick or its icon.
* Library pages open on a banner of their own: the page's icon in a glass medallion, what is inside
  (songs and minutes, or lists and books) and bubbles drifting behind it — Songs, Playlists and
  Audiobooks all have one.
* Two new visualizer styles: "Bubble rain" (bubbles rising, bigger and faster on the loud bands) and
  "Orbit ring" (a dot per band racing round a ring that breathes with the song) — 12 styles in all.

## Album vibe
* Each album gets a signature worked out from its cover and its name: a hue family, an energy and one
  of six motifs. The accent is nudged round the wheel by the motif (never more than half way), so two
  albums with similar covers no longer look the same, and the signature shows as a chip.

## Themes
* New "Neo" look (Appearance → Look, second row). On Android 13+ the sky is a real AGSL GPU shader:
  three churning pools of the current colour under liquid chrome bands, a violet bloom, grain and a
  vignette. **Android 10, 11 and 12 need nothing special**: the shader code lives in its own
  `NeoGpu` object that talks to the platform's own `android.graphics.RuntimeShader` (through a plain
  `Paint`, so it does not depend on a Compose version either) and is only ever loaded on 13+, and
  every other phone draws the same picture with
  the ordinary canvas (same pools, bands, bloom, grain and vignette, all animated). If a 13+ driver
  rejects the program it falls back to the canvas too, so the look can never blank out. The app still
  builds with `minSdk = 29` (Android 10).
* Aurora's light and dark versions are now the same scene recoloured (same curtains, ridges, pines,
  lake, silk ribbons and bubbles), instead of two different places.
* New "Neo" appearance in Settings → Appearance → Mode: ink-blue paper, raised glass rows and a neon
  lavender accent, with its own window colours. Dark/Light/System are still there.
* Interactive scenery: tapping the background now makes the theme's own objects answer — the touch
  throws out that theme's shape (fish, leaf, petal, spark, shard, cube) plus a ring of light, on top of
  the usual ripple.

## Live wallpaper and the Showcase tool
* Settings → Appearance → "Live wallpaper in Clear mode" (on by default): Clear mode plays the playing
  song's video full screen when it has one, or its cover drifting slowly on its own colour when it has
  not, with the one line still in the corner.
* Wallpapers page → Showcase: start any song of a level (an album) and the tool shows the level, how
  many of its songs already have a live wallpaper, and pins one video as the wallpaper of every song in
  that level at once — "Use the global one" reuses the current global video.
