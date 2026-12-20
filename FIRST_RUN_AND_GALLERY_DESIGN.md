# First-run and guest experience

## First-run setup

Fresh installs see a four-page setup before the app's existing animated intro. The flow is intentionally short and only writes settings already understood by the app plus two onboarding fields. Existing installations with a settings JSON that predates onboarding are migrated to `onboardingComplete = true`, so their current experience is not interrupted.

1. **Language:** system default plus every language already supported by `AppLanguage`.
2. **Home:** Minimal, Balanced or Playful; plus the first guest to greet the listener.
3. **Essentials:** include phone music, companion visibility, UI sounds, mirrored layout, and crossfade.
4. **Review:** a summary before entering the existing intro and library.

The guest preference is only the starting point. Tapping the Home companion moves through all four guests. A selected companion has a small breathing/sway animation and context-aware, friendly reactions; active playback increases its groove. The golden-bubble animation continues to use the four compact stickers, separate from the larger gallery art.

## Gallery categories

- **G:** general visual-screening lane; shown by default.
- **S:** reserved for sensitive artwork; requires explicit confirmation, and this build ships no S images because the source rating, age/context suitability, and redistribution permission could not be established.
- **Q/E:** not included.

The source ZIP did not carry rating metadata. App G/S must not be presented as Danbooru's verified ratings. The G collection is visually screened for general presentation, and source post IDs remain linked for review. Future S assets should be age-appropriate and licensed for redistribution.

## Asset size and provenance

The full source archive is intentionally not bundled. Only 106 optimized WebP illustrations, the four compact transparent character stickers, and code are included. No attribution or redistribution license can be inferred from the Danbooru URL. Verify the original artist's terms and permission before shipping a public build.
