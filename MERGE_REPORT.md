# Ultimate patch merge report

This report records how the five supplied patch archives were reconciled against Track Fusion `main`. The original merge inspection recorded head `92a026c7a166a89675b15542242f7f89c25fe242` (2026-12-25). The uploaded GitHub Actions log later shows the patch workflow checked out `2e9563f56b7dd2e3b497dd25667ad9b33f1a2b34`, applied this archive, and pushed resulting commit `5276e320e533f5254584c6f867d855777053cb7f`. This corrected archive is intended to be applied on top of that resulting `main` commit.

## Merge result

The ultimate patch uses the performance-focused ambient animation sources from `patch.zip`, the landscape Now Playing layout from `patch (2).zip`, the in-app source-search/data additions from `patch (3).zip`, the doodle texture and filled-icon treatment from `patch (1).zip`, and the standalone tool pages / hybrid theme routing from `Rushed patch.zip.zip`.

The merged overlay contains the following active files:

- `README.md`
- `android/app/src/main/java/com/biasnil/audioforge/data/BandcampSearch.kt`
- `android/app/src/main/java/com/biasnil/audioforge/data/MetadataLookup.kt`
- `android/app/src/main/java/com/biasnil/audioforge/data/MetadataRepository.kt`
- `android/app/src/main/java/com/biasnil/audioforge/data/ShowcaseSearchRepository.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/AudioForgeApp.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/Backdrops.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/CartoonTexture.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/ColourBackdrop.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/AppIcons.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/FrutigerAero.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/LightLooks.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/LivingAccent.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/MiniPlayerBar.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/MoreLooks.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/Navigation.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/NeoLight.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/NowPlayingScreen.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/SceneCommon.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/SourceLinks.kt`
- `android/app/src/main/java/com/biasnil/audioforge/ui/ToolPages.kt`

## Archive-by-archive accounting

### 1. `patch.zip` — ambient animation / rendering performance (11 entries)

All 11 source files were selected: `AudioForgeApp.kt`, `Backdrops.kt`, `ColourBackdrop.kt`, `FrutigerAero.kt`, `LightLooks.kt`, `LivingAccent.kt`, `MiniPlayerBar.kt`, `MoreLooks.kt`, `NeoLight.kt`, `NowPlayingScreen.kt`, and `SceneCommon.kt`.

`NowPlayingScreen.kt` was not used as the final screen because the landscape layout patch is more complete. Its useful video-colour change threshold was restored into the selected landscape file. Its app-background changes were retained but reconciled with the new theme routes and tool pages. `SceneCommon.kt` was strengthened with a lifecycle-aware 30 FPS loop so off-screen / backgrounded animation work stops, while preserving the same clock API used by the selected theme files.

### 2. `patch (1).zip` — doodle texture and related source snapshots (7 entries)

- `CartoonTexture.kt` was included and its `CartoonDoodles()` layer was added to the app backdrop, cover-backed group pages, and Now Playing backdrop. Its shader was corrected to use Compose's `ImageShader` / `TileMode` / `asImageBitmap` types instead of mixing Android's `BitmapShader` with Compose's `ShaderBrush`.
- `AppIcons.kt` was included to carry the patch's stronger filled-icon treatment (`fillAlpha = 0.9f` rather than the baseline `0.5f`).
- `AudioForgeApp.kt` and `NowPlayingScreen.kt` contained alternative versions and were merged rather than copied over the selected versions.
- `Common.kt` and `CleanScreen.kt` match files already present in current `main`, so no replacement was needed.
- `Waveform.kt` was reviewed but not overlaid: the uploaded snapshot is 594 lines, while the current `main` version is 612 lines and retains additional current-branch playback/seek handling. Replacing it wholesale would risk discarding those later changes. Its shared animation work is already handled by the selected Now Playing / motion changes.

### 3. `patch (2).zip` — landscape Now Playing layout (1 entry)

`NowPlayingScreen.kt` was selected as the layout base. It supplies the shared animated title block, landscape `FitHeight` layout, header controls, and the portrait / landscape layout reconciliation. It was merged with the ambient-video colour threshold, the in-app source-search dialog, doodle texture, and direct tool-page long presses. The redundant full-screen cover-colour wash was removed to avoid an extra full-screen rendering pass.

### 4. `patch (3).zip` — in-app source search (13 entries)

- Included: `BandcampSearch.kt`, `MetadataLookup.kt`, `MetadataRepository.kt`, `ShowcaseSearchRepository.kt`, and `SourceLinks.kt`.
- `NowPlayingScreen.kt` was reviewed as an alternate and its source-search / page-accent improvements were reconciled into the selected landscape file instead of replacing it.
- `AeroControls.kt`, `GameStart.kt`, `SettingsControls.kt`, `SettingsPager.kt`, `SettingsSearch.kt`, `SettingsTab.kt`, and `ThemeSettings.kt` match code already present in current `main`; they do not need overlay copies.

The resulting source-search tool queries catalogue metadata, YouTube results, and Bandcamp results concurrently; failures from an individual optional provider do not discard results returned by the other providers.

### 5. `Rushed patch.zip.zip` — tool pages and hybrid theme routing (19 entries)

- Included / merged: `Navigation.kt` (three serializable page entries), `ToolPages.kt`, and the useful `AudioForgeApp.kt` theme / page routing changes.
- The detailed scene files `CosmosScene.kt`, `FlatScenes.kt`, `GlassHallScene.kt`, and `ThemeScenes.kt` already exist in current `main`; the patch reuses their existing `AuroraScene`, `MetroScene`, `DarkAeroScene`, `TechnozenScene`, `AquaDeepBackground`, `EcoMeadowBackground`, and `AeroGlassBackground` implementations rather than overwriting them.
- `VideoWallpaper.kt`, `Visualizers.kt`, `VisualizerSettings.kt`, `WallpaperDrafts.kt`, and `WallpapersTab.kt` already exist in current `main` with the corresponding wallpaper / visualizer / draft workflows, so the older snapshots were not used as replacements.
- `ColourBackdrop.kt`, `FrutigerAero.kt`, `LivingAccent.kt`, `MoreLooks.kt`, `NeoLight.kt`, and `SceneCommon.kt` are alternate older snapshots; the newer performance versions from `patch.zip` were retained.
- `NowPlayingScreen.kt` was an older layout version and was not used as the final screen; its useful long-press routing was moved into the selected landscape version.

## Conflict resolutions

- The landscape Now Playing screen wins over the competing screen snapshots. Other useful changes were manually carried into it.
- The app backdrop respects its inherited motion flag now. The prior `AppBackdrop` wrapper replaced the caller's pause value, so the library's background could continue animating behind a covered page. It now also pauses while Settings / Appearance is selected.
- Shared ambient scenery updates are capped at approximately 30 updates per second and run only while the owning lifecycle is `STARTED` and the backdrop is permitted to move. Ambient phase now advances by active elapsed time, so a covered/backgrounded scene resumes smoothly without jumping forward with system uptime. Playback, waveform seek, and rhythm-game clocks were not retimed.
- Hybrid theme routing reuses scene implementations already present on `main`; bubble ownership and `LivingAccent` are adjusted to avoid duplicate scene particles / critters.
- Tool long presses open the actual Full Lyrics, Wallpapers, Effects, and Visualizers pages instead of jumping to their settings categories.
- The root-level files in `Rushed patch.zip.zip` were repackaged into their correct Android source paths; they must not be extracted as flat files into the repository root.

## Post-merge GitHub Actions failure and correction

The uploaded Actions log is workflow run `51912728310` (run #208). The workflow successfully unpacked the archive and pushed commit `5276e320e533f5254584c6f867d855777053cb7f`, then failed at `:app:compileGithubReleaseKotlin`.

The compiler reported five unresolved `onOpenPage` references in `NowPlayingScreen.kt` (the original lines 1640, 1653, 1665, 1673, and 1683). These are **five occurrences of one underlying error**, not five independent problems: `Extras` is a file-level composable, while `onOpenPage` existed only as a parameter of its caller, `NowPlayingScreen`. The helper therefore had no reference to that callback.

Correction in this archive:

- Add `onOpenPage: (Page) -> Unit` to the `Extras` composable parameters.
- Pass the parent `NowPlayingScreen` callback to the helper at its only call site.
- Keep the five long-press destinations unchanged: Full Lyrics, Visualizers, Wallpapers, Wallpaper settings, and Effects.

The uploaded build log contains no other Kotlin compiler diagnostics. The LiteRT duplicate-namespace message, native-library strip notice, `setup-java` deprecation, and Android SDK license pipe message are warnings / non-fatal output; none caused this failure.

## Validation limits

All five input ZIPs passed archive integrity checks. The corrected archive path layout, manifest hashes, and patch-specific source anchors were rechecked. Kotlin parser validation of the edited `NowPlayingScreen.kt` found no syntax diagnostics and no remaining unresolved `onOpenPage` diagnostic. That isolated parser check cannot type-check Android / Compose APIs because this environment does not include the Android SDK or project dependency classpath. A complete `assembleGithubRelease` run is still required to confirm the corrected patch compiles, followed by device checks for navigation and animation behavior.
