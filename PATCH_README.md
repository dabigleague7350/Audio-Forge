# Track Fusion — combined native Android website-port patch

This ZIP is intended for the Track Fusion / AudioForge repository root. It contains Android Kotlin/Jetpack Compose source and Android string resources only. It does not contain either React/Vite website or a separately built website APK.

## Apply with the repository's GitHub Actions workflow

1. Put this file in the repository root and name it `patch.zip` (the workflow expects that exact name).
2. Open **Actions → Build APK → Run workflow**.
3. Choose `release` (normal build) or `debug` (fallback build) and run it.
4. The workflow unpacks `patch.zip` over the repository, commits the changed source, then builds the single GitHub-flavor APK.

The patch archive already contains paths relative to the repository root (for example `android/app/src/main/java/...`). Do not unzip it into a nested `Audio-Forge-main/` folder.

## Scope

The patch keeps the existing native app and its existing games, themes, equalizer, widgets, mascot artwork, and intro. It combines the supplied test-patch work (album-following vibe and bubble notifications) with the additional native settings/behavior described in `PORTING_AUDIT.md`.

## Build correction (17 December 2026)

This refreshed archive also fixes the first GitHub Actions compile errors in `BeatCascade.kt` and `BubbleOrbit.kt`: it adds the missing Compose effect imports and ensures `BeatCascade` declares its `phase` state before using it in `SideEffect`.
