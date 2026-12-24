# Track Fusion — Animation Overhaul

This package is a guarded source patch for the `dabigleague7350/Track-Fusion` repository.

## Apply

1. Extract this ZIP into the repository root (the folder containing `android/`).
2. Preview the patch without changing files:

   ```bash
   python3 apply_animation_overhaul.py --check
   ```

3. Apply it:

   ```bash
   python3 apply_animation_overhaul.py
   ```

The script checks every required source anchor before writing anything. If the checked-out source does not match the expected baseline, it aborts without partially modifying the project. Existing files are backed up under `.animation-overhaul-backup/`.

## Included work

- Adds `MotionTokens.kt` as a shared motion language for common UI animation tiers, easing curves, springs and long-running ambient loops.
- Centralizes app page and Now Playing sheet transitions without removing the existing heavy-page preparation delay.
- Improves Now Playing track transitions, swipe motion, continuously animated cover scale/corner radius, transport press feedback and play/pause feedback.
- Fixes stale-cover behavior in the blurred backdrop when the next track has no artwork, with a short grace period for artwork loading.
- Adds a restrained press response, animated track-content swap and play/pause glyph transition to the mini-player while preserving its transport controls, progress line and swipe interaction.
- Applies shared motion specs to Home shortcuts, mascot movement, waveform morph/seek feedback and rhythm-game result reveals.
- Centralizes the long linear timing constants used by Aero/Eco scenery loops.

## Deliberate boundaries

The patch does not retime the core rhythm-game simulation clocks, audio playback clocks, or frame-driven Canvas drawing loops. Those are tied to gameplay or media timing; changing them as if they were decorative transitions could break synchronization. It also does not replace any existing theme artwork, gameplay logic, navigation behavior, or mini-player controls.

## Validation

This package has been source-reviewed, but it has **not** been run through Gradle in this session. After applying it, run from `android/`:

```bash
./gradlew :app:assembleGithubDebug
```

Then review the Android build output and test:
- rapid next/previous track changes,
- cover swipes in both directions,
- track changes where artwork is missing,
- opening and closing Now Playing and nested pages,
- mini-player press, track swap, playback controls and swipe-up,
- waveform seeking,
- mascot motion with music playing/paused,
- Bubbles Beat and Tiles Beat result-card reveals,
- Aero/Eco background motion while navigating away and back.

Do not merge until the build and device checks pass.
