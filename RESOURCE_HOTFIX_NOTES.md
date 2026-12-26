# Android resource build hotfix

This is an overlay-only hotfix for the already-applied Track Fusion combined patch.

## Fixes

- Escapes apostrophes in Android string and plural text where they were unescaped, including the English, French, and Italian resources. AAPT2 requires apostrophes outside quoted string portions to be escaped.
- Marks `effects_width_explanation` and `tone_limiter_explanation` as `formatted="false"` in locale files that contain literal percentage signs rather than printf substitutions.

## Apply

Extract the archive at the repository root, allowing the listed `android/app/src/main/res/.../strings.xml` files to be replaced. Then rerun the same GitHub Actions APK workflow.

This hotfix addresses the app-owned resource errors visible in the supplied failed run. The two diagnostics mapped to transformed Media3 dependency resources should be checked in the next CI log; they may disappear once resource merging is retried with the corrected app strings, but that has not been verified here.
