# Track Fusion — Combined Stages 1–9

Repository: `https://github.com/dabigleague7350/Track-Fusion`  
Verified base: `7ee89e6e3e0b081836035fdcc006e6e90d3ab745` (`Android 10 port`, 2026-12-26)

## Stage coverage

| Stage | What is included | Merge handling |
|---:|---|---|
| 1 | Shared animation-token system and coordinated transitions | `MotionTokens.kt` is included from the original Stage 1 archive and is byte-identical to the current baseline. The original Stage 1 whole-tree script is not replayed over this newer source, because its many older source anchors have since evolved. |
| 2 | Mini-player playback activity bars and shared AeroDock layout metrics | Both updated Kotlin files are included as overlays. `Bars.kt` routes `AppTabBar` through `AeroDock`, and `AudioForgeApp.kt` uses `MiniPlayerBar`. |
| 3 | Initial hybrid rich-theme compositor | Preserved in the lineage of Stage 4; its standalone `MixedScenes.kt` is superseded by Stage 4. The cumulative installer accepts the known Stage 3 state and upgrades it. |
| 4 | Refined hybrid rich-theme compositor | Exact Stage 4 file is embedded in the Stage 6 installer and installed when the base source has the known main/Stage 3 state. |
| 5 | Aero, Aqua and Eco legacy-art + modern-scene composition; duplicate-effect controls | Applied by the guarded Stage 5 script embedded in Stage 6. |
| 6 | Explicit theme IDs and one-pass tint compositing | Applied by the cumulative Stage 6 installer. |
| 7 | Bounded wallpaper and light/dark crossfade | Applied by the cumulative Stage 7 installer. |
| 8 | Pure-black/soft-dark transition state and shared motion timing | Applied by the cumulative Stage 8 installer. |
| 9 | Android system reduced-motion support | Reads `ValueAnimator.areAnimatorsEnabled()` on composition and when the app resumes. Pauses decorative backdrop drift and snaps the theme crossfade when system animations are disabled. Gameplay timing is unchanged. |

## Install

1. Create or use a feature branch based on the verified base commit above.
2. Upload this archive to the repository root renamed as `patch.zip`.
3. Run **Actions → Build APK → Run workflow**, selecting **Release**.
4. Review the resulting source commit and install/test the APK before merging.

The repository workflow extracts `patch.zip`, then calls the root `cleanup_unused.sh` hook. That hook applies Stages 3–8 in dependency order, then Stage 9. Temporary helper scripts are removed only after successful installation. The hook is designed to be safe to run again after a completed install.

## Why some original stage files are not shipped separately

- Stage 1's shared token file is already in the baseline (same SHA-1 Git blob as the original Stage 1 file); replaying the older all-files script would risk replacing newer code.
- Stage 3 is superseded by Stage 4. The Stage 6 installer embeds Stage 4 and handles a known Stage 3 source state.
- Stages 5–8 are cumulative; Stage 8 embeds the guarded Stages 5–7 installers. Applying separate copies would duplicate/conflict with the same source edits.

## Validation and limits

- Stage 1 `MotionTokens.kt` content hash: `98942e97234857d2c6d510b0d7af4fdc49b007ce8b19598acd47ab0ad4156179`; Git blob SHA-1: `0404f1941fb170ae565dba290213ae2dfc8323ea`.
- Stage 2 overlay hashes: `MiniPlayerBar.kt` `d39832e78619088e3b23017a3820c3949724b6b744a0b30f5e96e4a4f478a975`, `AeroDock.kt` `9b6394c6e569ab89716c9bff17b9f85816db499e9dc287275f1f02a160513177`.
- Current main's `MixedScenes.kt` blob SHA-1 is `290edb82a0f86126cf552d88b8d49891f72a3983`, which is an explicitly accepted Stage 6 installer baseline.
- Stage 9 fixture: first application passed; second application correctly reports already applied.
- All eight input archives passed ZIP CRC checks; final archive integrity and manifest hashes are recorded in `PATCH_MANIFEST.md`.
- Shell and Python syntax checks passed for the combined installers.

A full Android Gradle build, emulator run, GPU/frame profiling, and on-device visual QA were not performed here. These remain required checks in GitHub Actions and on a device before merging.
