# Track Fusion redesign patch

Base: Audio-Forge-main.zip uploaded 2026-12-17

## Included
- Deep-navy / cyan colour system for dark mode; updated accent default.
- New-install defaults for the redesigned Songs / Genres / Artists Home panels.
- Distinct cyan, violet and coral identities for Songs, Genres and Artists; each keeps its existing expand/collapse and full-library navigation behavior.
- Refreshed intro-water palette and mini-player progress accent.
- New adaptive launcher foreground + monochrome icon assets for all Android density buckets.
- Updated launcher background and pre-Compose window background.

## Optionality
- The redesigned Home panels remain switchable in Settings -> More/Extras -> Home -> Redesigned Home.
- OLED pure-black mode remains available in Appearance. New installs default to the deep-navy palette; users can switch to pure black.
- Existing saved settings are respected. The new defaults apply only when a preference has not previously been saved.

## Apply
Copy the contents of this patch over the matching paths in the Audio-Forge-main repository, then build using the repository's GitHub Actions workflow or Gradle wrapper.

This is a source patch, not a full APK. The portrait/landscape player, Settings, navigation, mini-player, and intro were also designed as editable Figma concepts; this patch deliberately avoids replacing their working playback/navigation logic.
