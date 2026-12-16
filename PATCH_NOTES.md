# AudioForge UI + Gameplay patch

Overlay patch for the `Audio-Forge-main` repository.

## Apply

Extract the ZIP over the repository root, allowing the included files under `android/` to overwrite their existing counterparts. Alternatively, apply `AudioForge-UI-Gameplay.patch` from the repository root with `git apply -p1`.

## Included changes

- Rebuilt Bubbles Crush as a swipe-chain rhythm game with gold targets, combo scoring, hit judgements, pause/restart/quit, and a result card.
- Made Bubbles Beat easier to read and hit: smaller bubbles, slower approach windows, wider judgement windows, and no long-hold tracking.
- Added consistent result/restart/done handling across the rhythm games; partial runs can be reviewed without overwriting personal bests.
- Fixed minigame settings contrast and explicitly styled chips, switches, and menu text.
- Kept gameplay pop/hit SFX audible at a lower level under music, while ducking interface chimes and restoring full SFX level when music stops.
- Changed Song UI art/video stage to edge-to-edge with a separate, size-adjustable frame preserving the source cover aspect ratio.
- Redesigned the Home greeting, quick-play tiles, shuffle hero, and minigame studio; album presentation code was left unchanged.
- Hid generic Clear-mode counters/options during minigames and clears the game overlay when navigating to another library tab such as Settings.
- Changed the app intro bubbles to drift upward continuously as soon as they appear.

## Verification

No Kotlin parser-level syntax diagnostics were reported by the local compiler pass. A full Android/Compose compile was not possible here: the Gradle wrapper requires Gradle 8.14.3, which is not cached, and this environment cannot reach the Gradle distribution host. Run the project GitHub Actions workflow to validate against the configured Android toolchain.

## Files

- `android/app/src/main/java/com/biasnil/audioforge/data/AppStore.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/AeroSounds.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/AudioForgeApp.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/BeatBubbles.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/BeatCascade.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/BeatGameMenu.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/BeatGamePage.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/BubbleCatch.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/BubbleIntro.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/CleanScreen.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/GameStart.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/HomeScreen.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/Navigation.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/NowPlayingScreen.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/SettingsTab.kt`
