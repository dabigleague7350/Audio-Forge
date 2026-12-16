# Round 5 patch: Bubble Orbit, bubble-wipe intro, Song UI, speed streams, mascots, themed objects, faster analysis

- **Bubbles Crush removed, Bubble Orbit added** (`BubbleOrbit.kt`; `BubbleCatch.kt` is now an empty stub you can delete). Steer a shell around a ring with one finger; bubbles drift in from the edge and reach the ring on the beat. Same start screen, menu, options, scoring (300/100/50, ranks, best score) and result card as the other two games.
- **Intro**: new bubble wipe (a curtain of bubbles surges up from the bottom, covers the screen in blue water, floats off the top; the app slides in as it leaves).
- **Song UI**: Picture size now really sizes the cover / live wallpaper / visualizer (100% = edge to edge, lower = rounded card) and works with the live wallpaper off; smaller transport and waveform.
- **Bubbles Beat**: osu!-style speed streams (fast passages become a quick line of small gold-rimmed bubbles with shorter rings, played oldest first).
- **Tiles Beat**: speed tiles (x1.5), a close-hit bonus and the lyrics strip, like Bubbles Beat.
- **Shared options** (all three games): difficulty, follow, approach speed, **Speed streams** (new), score display, judgement labels, result card.
- **Sounds**: while a song plays every interface sound is silent; only bubble pops and game hits remain, at about a fifth of their volume.
- **Clear mode**: its setting works with every look, a new "Enter Clear mode now" row starts it from Settings, and the exit line always shows while it is on.
- **Visualizer**: redesigned bars, bubble-column spectrum, neon pills and radial dial with glossy shapes, peak bubbles and smoothed motion.
- **Anime characters** roam over Home (every half minute at random and when you keep scrolling), moving the whole body (sway, twirl, bow, hip swing, walk) rather than just bouncing.
- **Themed objects** (fish, leaves, sparkles and clouds, light ribbons, glass cubes, cubes and butterflies, flat shapes) follow the current colour; see-through tiles and chips take the colour too.
- **Speed**: song analysis is shared between screens, saved to disk (instant the second time, even after a restart) and finishes in the background if you leave the page.
