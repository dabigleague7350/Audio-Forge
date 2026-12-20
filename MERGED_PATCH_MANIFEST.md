# Rebuilt patch manifest

This archive is the replacement patch for the earlier mascot, gallery and onboarding patches from this conversation.

## Kotlin/source changes

- `android/app/src/main/java/com/biasnil/audioforge/data/AppStore.kt` — persisted onboarding version and companion settings.
- `android/app/src/main/java/com/biasnil/audioforge/ui/AudioForgeApp.kt` — versioned first-run gate and save/flush behavior.
- `android/app/src/main/java/com/biasnil/audioforge/ui/FirstRunSetupWizard.kt` — four-stage language/Home/preferences/review setup.
- `android/app/src/main/java/com/biasnil/audioforge/ui/AnimeMascot.kt` — Home companion motion, reactions, tap switching, and animated roster clock.
- `android/app/src/main/java/com/biasnil/audioforge/ui/GoldenBubble.kt` — guest source-image mapping and roster/fanfare.
- `android/app/src/main/java/com/biasnil/audioforge/ui/HomeScreen.kt` — larger Home companion area.
- `android/app/src/main/java/com/biasnil/audioforge/ui/SettingsTab.kt` and `SettingsSearch.kt` — guest controls and replay setup.
- `android/app/src/main/java/com/biasnil/audioforge/ui/GameStart.kt` — Guests tab and gallery integration.
- `android/app/src/main/java/com/biasnil/audioforge/ui/VocaloidArtGallery.kt` — full-frame gallery, Art/Memes/G/S filters, previews and source links.
- `android/app/src/main/res/values/strings.xml` — settings/search labels.

## Resources

- Three original source compositions: `vocaloid_miku.webp`, `vocaloid_teto.webp`, `vocaloid_ensemble.webp`. Neru/Gumi use designed letter badges where no solo source image was supplied.
- Twenty gallery images: see `VOCALOID_MASCOT_ASSETS.md`.
- All resources are optimized WebP derivatives of images supplied by the user. No generated art and no crop-based mascot quadrants are included.

## Cleanup

`cleanup_legacy_mascots.sh` and `.ps1` remove old generic mascot images, false `vocaloid_gumi.webp` / `vocaloid_neru.webp` slices, and unselected `vocaloid_art_*.webp` files left by earlier 102-image patches. The scripts use an explicit allowlist and do not remove unrelated files.

## Validation status

- ZIP CRC/integrity checked.
- Fresh overlay application simulated against the uploaded project.
- WebP image decoding and XML parsing checked.
- Drawable references audited against packaged resources.
- Full Android Gradle compilation remains unverified because Gradle 8.14.3 could not be downloaded in this environment (`services.gradle.org` DNS resolution failed).
