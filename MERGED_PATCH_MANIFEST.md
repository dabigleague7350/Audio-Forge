# Audio Forge — Cumulative Vocal-synth Patch

This is the single cumulative overlay for the Audio Forge Android project. It supersedes the earlier mascot-only and gallery-only ZIPs from this conversation; do not stack the older ZIPs on top of this one.

## Included work

- **Mascot integration:** Miku, Teto, Neru, and Gumi compact guest stickers; Home rotation, tap reactions, and playback-aware motion; matching Golden Bubble and minigame guest presentation.
- **Artwork gallery:** a Guests gallery with 102 locally bundled, optimized illustrations, full-size preview, and source-post links.
- **First-run setup:** a four-step welcome wizard for language, Home layout, initial greeter, and essential preferences; saved installs bypass the wizard.
- **Settings and localization resources:** the related settings/search integration and updated Android strings resource.
- **Content filtering:** G is the default locally screened gallery lane. The opt-in S lane is present but intentionally empty because the supplied archive did not include official rating metadata. The labels are not verified Danbooru ratings.
- **Maintenance:** cleanup scripts for the eight named legacy mascot image files, plus the artwork and first-run notes.

## Package contents

- 10 Kotlin source files
- 102 `vocaloid_art_<post-id>.webp` gallery images
- 4 compact guest sticker WebPs
- 1 Android `strings.xml`
- 3 Markdown documentation files plus this manifest
- 2 legacy-resource cleanup scripts

## Apply

1. Extract this ZIP into the root of the same Audio Forge repository revision used for the uploaded source archive. Preserve paths and overwrite matching files.
2. Optionally run `cleanup_legacy_mascots.sh` (Linux/macOS/Git Bash) or `cleanup_legacy_mascots.ps1` (PowerShell) from the repository root to delete the eight obsolete image resources. These scripts are not automatically run by the existing patch-unpack workflow.
3. Build and test the Android GitHub flavor in GitHub Actions. Existing installs should retain their settings and skip first-run setup; fresh installs should see the wizard.

## Audit status

Verified in this preparation environment:

- ZIP CRC/integrity check
- Fresh extraction of the original uploaded source ZIP followed by overlay application
- 102 gallery resource IDs match the artwork catalogue
- All 102 gallery WebPs and all 4 guest sticker WebPs decode
- Android strings XML parses

Not verified:

- Full Gradle/Kotlin compilation. Gradle 8.14.3 could not be downloaded because `services.gradle.org` was not resolvable in this environment.
- Artist permissions or redistribution licenses. The source archive contains image pixels and post IDs, but not permission metadata. Source links are provenance, not redistribution grants.
