# Track Fusion — More page refresh

This is the implementation companion for the native Jetpack Compose More page.

## What changed

- More destinations are grouped into **Your library**, **Discover**, **Audio tools**, and **Settings**.
- The group order and tile order are explicit and deterministic. They do not depend on translated labels, random shuffling, current list indices, or recomposition order.
- Every destination receives its own fixed accent color from `MorePageLayout.tintFor(key)`. Filtering the list or hiding another destination does not shift its color.
- Search preserves the same destination order and uses the same destination color map.
- Cards use the app's existing glass and Aero gloss surfaces, with a minimum tile height and button semantics.
- The grid remains two columns on phones; odd final rows stay aligned to the leading column.
- The visible page tiles remain tied to the user's current tab-bar setup: a destination already in the main bar is not duplicated in More. The reference image shows all sample destinations to demonstrate the grouping and ordering; live section counts and tile rows adapt to the tabs that are actually in More.
- The existing page destinations, settings routes, and Language picker are retained.

## Files

- `MorePage-Reference.svg` — editable vector reference. It is a long-screen layout reference, not a flattened app screenshot.
- `MorePage-Reference.png` — rendered preview of the SVG.
- `android/app/src/main/java/com/biasnil/audioforge/ui/MorePageLayout.kt` — stable order, grouping, and tint rules.
- `android/app/src/main/java/com/biasnil/audioforge/ui/AudioForgeApp.kt` — grouped grid composition and ordered search.
- `android/app/src/main/java/com/biasnil/audioforge/ui/MoreTiles.kt` — card sizing, colors, and accessibility role.
- `android/app/src/test/java/com/biasnil/audioforge/ui/MorePageLayoutTest.kt` — JVM tests for ordering and grouping invariants.

## Theme behavior

The reference preview uses a dark blue glass presentation so the accent system can be read easily. In the app, tile surfaces still use the active Track Fusion theme (`glassColor`, `aeroGloss`, and Material color scheme); only each tile's accent tint is fixed. This keeps the layout consistent without forcing every theme into a dark palette.
