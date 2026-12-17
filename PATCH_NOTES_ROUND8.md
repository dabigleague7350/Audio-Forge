# Track Fusion · Round 8

Everything here is in `TrackFusion-Round8.zip` (the same files as this branch) and in
`TrackFusion-Round8.patch` (`git apply -p1` on the Round 7 tree). Round 8 is a *fix* round: most of
what you circled came from three things that were wrong underneath everything else.

## The three that were wrong underneath everything

**1. The font.** The app was drawing *every* screen in Papyrus (`assets/fonts/papyrus.ttf`, switched on
by default). That is what "Broken characters" and "Broken text" were: a cracked, hand-made face where
`G`, `e` and `n` genuinely do look broken at phone sizes. The file and the switch are gone; the app now
uses your phone's own font, everywhere. No setting to turn it back on.

**2. The layout was mirrored.** Your phone is set to Arabic, the app's words are English, and Android
was laying the app out right-to-left while the text stayed left-to-right. That is one cause for almost
every "wrong place" note in your screenshots: chips in reverse order (`Eco · Aqua · Aero · Classic`),
`Dark` instead of `Dark Aero`, the lone `C`, the (i) dots on different lines, the switches pushed to the
far edge, and the numbers torn out of the middle of a sentence — `2663 songs · 56 albums` came out as
`songs · 56 albums 2663`, and Bubble Orbit's counter `0 · 3x` as `0x · 0`. The app is now always laid
out left to right (all four of its languages are), so those notes should all be gone at once.

**3. The bubbles really were at ~100%.** The synthesiser normalises each sound to a peak, and the pops
were normalised to 0.90 of full scale — so no playback volume could make them quiet. Pops and hits are
now normalised to 0.30 and played lower still (about a quarter of the old loudness), with the cache
renamed so the old hot files can't be reused. The rare fanfare is untouched, exactly as you asked.

## Neo

Neo is no longer a theme, a look chip or a background. It is what you said it was meant to be: **a
lighting shader**. Three soft volumetric shafts sweep across the screen, a caustic lattice drifts like
sunlight through water, and one wide specular band glides over the glass — added *on top of* whatever
look is on (Aero, Aqua, Eco, Aurora, Metro, Technozen, Classic), never repainting its colours, so text
stays as readable as before. On Android 13+ it is one AGSL shader through the platform's own
`RuntimeShader`; on Android 10–12 the same light is drawn with gradients and arcs. It has its own switch
and strength slider in **Settings → Appearance → Colours**, and it is on at 60 % to start with.

## Removed, as annotated

* **Album signature** (`VibeChip`, "Emerald · Wild", and the Album vibe setting) — gone. In its place
  there is something else and, we think, better: the **cover ribbon**, five colours read straight off
  the artwork in the order they run across it, under the song's name. It cannot be "wrong" and no two
  albums share one unless their covers do.
* **Dark Aero** — deleted from the look chips (your red box). Saved settings that pointed at it fall
  back to Metro; Neo settings fall back to Aurora.
* **The Papyrus switch** and **Live wallpaper in Clear mode** — gone.
* **The cover behind minigames and Clear mode** — gone everywhere (Beat Bubbles stage, Tiles Beat, Bubble
  Orbit and Clear mode all sit on the theme now).

## Redesigns (the ones that were asked for and not delivered)

**Now Playing** was rebuilt, not retinted:

* the artwork is a rounded card with air round it instead of a cover torn off at the screen edges;
* one slim header holds close / the song's place in the queue / up next, out of the way of the picture;
* the title and artist are **centred**, with the cover ribbon under them — no left accent bar, no chip,
  no switches crammed beside the words;
* the transport is a new shape: previous · a big white play/pause · next, centred and spaced, and then
  one quiet row of small round buttons under it for start-over, −5 s, +5 s, shuffle, repeat and love
  (the replay button and the +5 button no longer crowd the main row — "move away" and "remove");
* the four big squares under it are now a slim strip of round buttons, and the dock at the bottom is
  half its old height (smaller icons, smaller labels, one less layer of tint);
* the transport buttons are never drawn on top of the waveform any more.

**Home**: the row of library chips under the quick buttons is now built from the *same* tiles as the
quick buttons ("not similar backgrounds"), so the two rows finally belong together.

**Settings**: every switch row now has a fixed column for its (i), so all labels start on one line and
all switches and dots line up down the page ("not equally listed"); group headings are full width and
can no longer be clipped to one letter ("broken text").

**Bubble Orbit**: the ring is centred on the screen (0.50 instead of 0.47) and a size smaller (0.185 of
the short side instead of 0.235); the shouting "POINT TO STEER THE SHELL" block is gone, leaving one
quiet line of numbers.

**The Clear button** no longer lies on top of anything: it is hidden on Now Playing and in the
minigames ("remove"), and everywhere else it fades away a few seconds after your last touch and comes
straight back when you touch the screen again ("bad position").

## The intro

The bubbles now start **below the bottom edge** and climb from there (they used to start halfway up the
screen, which is why they looked like they came out of the middle). It runs 3.4 s instead of 2 s, with
470 small bubbles, 22 big ones, and each one waits its own depth under the screen so the column keeps
coming instead of arriving all at once.

## Mascots

Same bodies, new faces: taller almond eyes with a two-tone iris and a lighter pool at the bottom, a heavy
lash line with one flick at the outer corner, a lid crease, a big highlight and a small one, thinner and
higher brows, a soft blush with a shine mark, a tiny nose and a small smile.

## Beat Bubbles

The "fast passage" bubbles are gone: every bubble now closes in the same ring time (they closed almost
instantly, which read as unfair). To keep the pace, the next bubble comes about a third sooner, a third
may join while two are still out, and the scatter is wider on every level.

## Searching from another app

Yes — that works now, in the direction Android allows: another app can **send** a search to Track Fusion.

* **Share → Track Fusion** with any text (a song name copied from YouTube Music, a browser, a chat) opens
  the search box with it already in, results underneath.
* **Select text → Process text → Track Fusion** does the same.
* The system search box and the assistant's *"play <song> on Track Fusion"* land there too
  (`ACTION_SEARCH`, `MEDIA_PLAY_FROM_SEARCH`).
* A shared *link* still goes to Download from link, as before.

What an app cannot do on Android is reach *into* another app's catalogue and read its results — no app
may drive another app's search and take its answer. So Track Fusion can receive the words and search its
own library (and its Find feature can look the song up online), but it cannot pull results out of
Spotify or YouTube Music.

## Still open

* The Home "needs slightly upper position" note — I could not tell which dot you meant; the intro and the
  layout changes move that area anyway. Point at it again and it is a two-line fix.
* Beat Bubbles and Tiles Beat are unchanged apart from the points above.
