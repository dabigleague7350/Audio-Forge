# Audio Forge patch summary

## Themes (two rows, eight looks)
- Settings -> Colours: the original segmented bar (Classic, Aero, Aqua, Eco) with a second one just like it under it (Aurora, Metro, Dark Aero, Technozen).
- Like Eco, each sub-look is a full scene with its own touch reaction: Aurora (mountains, pines and a mirror lake, shooting stars, aurora pillar), Metro (flat sun, hills, clouds, flower row, birds, flower on touch), Dark Aero (mirror floor with cyan grid, searchlights, rising motes, glass diamond on touch), Technozen (curved white wall, potted plant, popping cubes on touch). DORFic is removed (a saved DORFic choice falls back to Aero).
- Aurora, Metro, Dark Aero and Technozen are drawn in code (ui/MoreLooks.kt) from the supplied reference wallpapers instead of showing them as photos:
  - Aurora: Vista-style light curtains, bright horizon with reflection, silky glowing line bundles, colours drifting green/teal/blue/violet. Always dark.
  - Metro: flat vector art with rings, halftone, outlined stars, swaying vines with flowers, butterflies. Pastel by day, black and neon blue at night. No bubbles or gloss.
  - Dark Aero: black glass: glossy black cubes with white rims tumbling over grey silk waves, glass bubbles. Always dark.
  - Technozen: lime-and-white futuristic room: round window with rising bubbles, glossy floor, turning glass globe, swaying lamps, drifting cubes, green butterflies. Deep green at night.
- Each look has its own accent colour.
- ReferenceLookBackgrounds.kt is now an empty stub and the 40 theme_*.jpg wallpapers are replaced by tiny placeholders (they are no longer used). Delete them by hand if you like.

## Characters
- The drawn bodies are gone. The real sticker art is animated instead: breathing, swaying, tilting, squash-and-stretch bouncing to the music, a big hop with a soft shadow when tapped, and sparkles in her hair colour while she dances. The Home mascot walks in from the edge of her box, stays, and leaves again. The minigame roster uses the same animation.

## Home
- Album sections are a two-column staggered grid like Google Images: rounded pictures of different heights with the album name and artist underneath. Tap opens the album, long-press opens its menu.

## Earlier changes (unchanged): Track Fusion note analysis, faster rings, never-silenced music, minigame animation, Home clean-up.

Nothing here was compiled; run the GitHub Actions workflow.
