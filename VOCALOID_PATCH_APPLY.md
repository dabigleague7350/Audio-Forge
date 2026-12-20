# Audio Forge — rebuilt Vocal-synth patch

This is a source overlay for the Android project. It replaces the earlier mascot/setup patches; do not apply those older ZIPs afterward.

## Apply

1. Make a Git branch or backup of the repository.
2. Extract this ZIP at the repository root, preserving the `android/...` paths and overwriting matching files.
3. Run `cleanup_legacy_mascots.sh` (Linux/macOS/Git Bash) or `cleanup_legacy_mascots.ps1` (PowerShell) from the repository root. These scripts remove only obsolete mascot files and superseded `vocaloid_art_*.webp` assets from earlier patch versions. They do not touch music, playlists, user data, or unrelated Android resources.
4. Review the diff, then build with `cd android && ./gradlew :app:assembleDebug`.

## What the rebuild changes

- The welcome setup is now gated by `onboardingVersion` (current value 4), not the old `onboardingComplete` boolean. This intentionally prompts existing installs that used the previous patch, whose JSON decoder defaulted that legacy boolean to `true`.
- The welcome setup appears before the existing animated intro. It asks for language, Home density, first guest, and key preferences. Completing setup writes those choices to the existing settings store. A Settings action can replay the setup at any time.
- Home's guest card is larger. The user can tap to rotate the cast; auto-rotation, animation, and reactions each have their own setting.
- Roster animation now advances its frame clock, so the idle bounce actually moves.
- The gallery is reduced to 20 selected full-frame source images, including the archive's original Miku reaction meme. It has Art/Memes/All and rating filters, full-size previews, and links to the original post/source.
- Guests without individual source portraits use clearly labeled color-and-initial identity badges; the original ensemble art is shown only as one complete gallery image, never as repeated or divided portraits.
- Old sliced mascot quadrants and the old 102-image gallery bundle are explicitly removed by the cleanup scripts.

## Build verification

The patch was source- and resource-checked. A full Gradle build could not be completed in the preparation environment because the Gradle 8.14.3 distribution host (`services.gradle.org`) was not resolvable there. Run the build locally or in GitHub Actions before merging.
