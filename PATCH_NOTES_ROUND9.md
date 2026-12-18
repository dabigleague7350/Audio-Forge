# Track Fusion — Round 9

Round 9 is the "everything on the list" round: the per-theme bubbles, the six new languages and the
mirror switch, the minigame/SFX repair, the mascots redrawn from the seven reference pictures, the
Bubbles Orbit fixes, and a pass over the screens in the five screenshots.

Delivered on `arena/50788e9c-audio-forge`:

* **`TrackFusion-Round9.zip`** — 28 files, **this is the one to apply** (unzip over your fork, let it
  overwrite, push, run *Build APK*). It contains only the files Round 9 touches, so it layers cleanly
  over Round 8.
* **`TrackFusion-Round9.patch`** — the same 28 paths as a `git diff` against `main` (Round 8 merged,
  `44e3040`), so it is the Round 9 delta itself: 2 313 lines, `git apply -p1 --check` verified on a
  clean `main` worktree. Applying either the zip or the patch to a Round 8 checkout gives the same
  files.
* `PATCH_NOTES_ROUND9.md` — this file.

---

## What changed

### 1. Every look has its own bubble texture

`ui/FrutigerAero.kt` — the glass bubble is now skinned. Eight skins, one per look, chosen by the look
that is on:

| id | look | the bubble |
|----|------|------------|
| 0 | Aero | clear glass, existing gloss, the album's colour on the rim |
| 1 | Aurora | mint and violet ribbons drifting inside the glass |
| 2 | Metro | flat and graphic: bold ring, crisp half disc, no gloss |
| 3 | Dark Aero | chrome: cold crescent plus a hard square glint |
| 4 | Technozen | three lime squares riding the rim |
| 5 | Eco | a leaf vein and two side veins |
| 6 | Aqua | two caustic arcs, water refraction |
| 7 | Classic | one thin ring, nothing else |

`ui/AudioForgeApp.kt` sets the skin from the look in one `SideEffect`, so the pop counters, the games
and the intro all agree. **Metro, Technozen and Classic never had poppable bubbles before** — they now
draw the same seven-bubble field as the others (`BubbleField`, new in `FrutigerAero.kt`), so every
look can be popped.

### 2. Mirror layout, and six new languages

* `AppSettings.mirrorLayout` (Settings → Appearance → **Mirror layout**) flips the whole interface with
  `LocalLayoutDirection` *and* the window direction, so the keyboard and system dialogs follow. It is
  language-independent: Arabic reads left to right until you switch it on. The old LTR lock stays,
  because automatic mirroring was what truncated English words on Arabic phones.
* **Arabic, Russian, Spanish, Portuguese, German and Italian** are in the language list
  (`AppLanguage.TAGS`, each named in its own script) with `values-ar / -ru / -es / -pt / -de / -it`.
  The plugin already generates the locale config from the resource folders
  (`generateLocaleConfig`), so the six new languages also appear in the phone's own per-app language
  settings on Android 13+ with nothing to declare by hand.
* The six new files carry the **core interface** — tabs, transport, library strings, settings sections,
  queue, stats, empty states, format strings — 107 keys each, machine-drafted and checked for
  terminology. Anything not in them **falls back to English per string**, so no screen is ever blank.
  This is a translation of the app's *chrome*, not of all 730 strings; the header of each file says so.
  `AppLanguageTest` now covers the six tags and their regions (`pt-BR` → `pt`, `es-419` → `es`, …).

### 3. The minigame / sound bug

Three separate faults, three fixes:

* `AeroSounds.playPop` **returns without a sound** whenever music is playing or a minigame is on. No
  bubble pops under a song at all any more, and inside a run the only sounds are the hit cues. The
  counters and the golden fanfare's animation still happen.
* `AeroSounds.musicPlaying` is now `isPlaying || BeatBubbles.gameMode`. A run plays its own song, so the
  half-second where the player pauses between sections no longer makes the interface chimes jump to
  full volume — and no longer leaves them quiet afterwards with nothing playing.
* Tapping the *background* during a game no longer pops: that pop came from `playPop`, which is now
  silent there.

### 4. Slowed / reverb label

Now Playing shows the speed and only the speed (`rateText`). It used to append "· slowed + reverb",
which claimed a reverb the setting does not promise.

### 5. Stronger shock waves

* Bubbles Beat / Tiles Beat: the per-hit ring travels ~2.6× further, with a wide halo and a white edge,
  so a hit reads as a shock wave on a busy screen.
* The combo milestone wave now fills the screen (1.15× the long edge, was 0.8×) with a white ring behind.
* Bubbles Orbit: a hit sends two rings past the orbit, a white bloom and a bright ring flash.

### 6. Bubbles Orbit

* **Renamed** everywhere (Home card, game menu, Now Playing picker, Settings, start screen, comment).
* **Counter fixed**: the score is printed with thousands separators on its own line and is shown
  whether or not the optional HUD is on; the combo is a separate `Nx COMBO` line that appears from 2.
* **The middle is no longer a bubble.** It is a beat core: a four-point star with a gradient body that
  swells on every hit, inside two counter-turning rings, over a radial glow.

### 7. Mascots, from the seven references

`ui/AnimeMascot.kt` — the cast is still *drawn* (so it still breathes, blinks, bounces and squashes),
but the seven references now decide who each one is: the pastel idol (star clips + microphone), the
blonde skater (straw hat, sunnies up on the brim, board over the shoulder), the café brunette (bow band,
apron with straps and a cup), the silver cyberpunk (headset with mic boom, neon choker), the blue kimono
dancer (crossed collar, obi, an ougi opened in her hand), the red-headed biker (open jacket, zip, scarf
that lifts with the beat) and the lavender plush girl (curls all the way down, a stitched star and her
plush rabbit). The style count went 6 → 7 so each reference has its own silhouette, and the short cut got
a proper swoop.

### 8. Screens

**Home** — the greeting is the whole top card now: the separate "Shuffle everything" banner is gone and
the shuffle is a white pill inside the card; one gap size (12 dp) on the whole page; the artist tile is
a portrait with a ring of light and its rank on the picture instead of a flat outline and a badge that
collided with the name; quick tiles carry a bubble of their colour and a play glyph; the mini player is
the same see-through glass as the dock under it (12 % fill, hairline of light) instead of a grey slab;
**Genres left the bottom bar** (it is one tap away in More and on Home), so the bar opens with Songs,
Albums, Artists and Playlists.

**More** — rebuilt: a header card fills the space above the mini player and holds the four things people
go looking for (Listening stats, Widgets, Duplicates, Bubbles Beat), and every page below it is a row
with an icon badge and a chevron instead of a plain two-column box.

**Appearance** — the look pickers are chips that size themselves and scroll, so "Classic" is never cut
to "Classi…"; the Neo light strength slider, Mirror layout and the rest sit in one column; the bare
accent tick that read as a stray dot next to every page title is gone from `TabHeader`.

**Now Playing** — the play/pause button stands in a ring of the accent colour with a soft halo; the
action row is reordered (shuffle and repeat frame it, start-over/−5/+5 grouped in the middle, heart
last).

---

## Not in this round (so you know what to expect)

* The translations are the **core interface only** (107 strings per language). They need a native
  speaker before release; the file headers say so.
* Of the screenshot list, these are **not** done and are queued for Round 10: the Appearance tab
  redesign and the new custom theme, the custom colour swatches, the "Unfinished text"/Neo-strength
  truncation, the "redesign the waveform seek bar" and colour-dot row on Now Playing, the volume/
  brightness slider, and the bottom-bar/toggle alignment grading.
* The mascots are drawn, not painted: they are crisp at any size and animate, but they are chibi
  portraits, not the reference art itself.

## Verification

* Both workflows must be green from the branch ref (run ids are in the PR comment).
* `git apply -p1 --check` on the patch against `main` (`44e3040`) → clean. The branch is re-parented
  straight onto `main`, so the pull request merges with no conflicts.
* XML: all ten `values*/strings.xml` parse.
* `AppLanguageTest` updated for the six new tags.
