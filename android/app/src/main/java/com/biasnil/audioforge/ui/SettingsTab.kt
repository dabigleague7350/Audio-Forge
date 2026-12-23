package com.biasnil.audioforge.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import android.app.Activity
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.annotation.StringRes
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.biasnil.audioforge.AppLanguage
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.key as composeKey
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.R
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import com.biasnil.audioforge.data.AppSettings
import com.biasnil.audioforge.data.Appearance
import com.biasnil.audioforge.data.SecretBox
import com.biasnil.audioforge.data.libraryStats
import com.biasnil.audioforge.linkdownload.LinkDownloadFeature
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.rememberSaveable
import kotlin.math.roundToInt

/**
 * Sections that no longer have a row of their own: their content lives inside another page
 * (Smart options inside Playback, Wallpaper and Lyrics inside Now Playing, Downloads inside Library).
 * They stay in the enum so Settings search results and saved routes still open them.
 */
private val ABSORBED = setOf(SettingsSection.Smart, SettingsSection.Wallpaper, SettingsSection.Lyrics, SettingsSection.Downloads)

@Composable
private fun sectionTitle(section: SettingsSection): String = when (section) {
    SettingsSection.Playback -> "Playback & smart options"
    SettingsSection.Visualizer -> "Now Playing"
    SettingsSection.Library -> if (LinkDownloadFeature.AVAILABLE) "Library & downloads" else stringResource(section.title)
    else -> stringResource(section.title)
}

/** Settings' categories, in order; each opens a [SettingsSectionPage] (Language opens its picker). */
enum class SettingsSection(val key: String, @StringRes val title: Int, val icon: ImageVector) {
    Appearance("appearance", R.string.settings_appearance, AppIcons.Palette),
    Playback("playback", R.string.settings_playback, AppIcons.Play),
    Smart("smart", R.string.smart_options, AppIcons.Sparkle),
    Visualizer("visualizer", R.string.settings_visualizer, AppIcons.Waveform),
    Wallpaper("wallpaper", R.string.settings_wallpaper, AppIcons.Movie),
    Lyrics("lyrics", R.string.settings_lyrics, AppIcons.Lyrics),
    Library("library", R.string.settings_library, AppIcons.LibraryMusic),
    /** Download from link's smart title detection (the GitHub version only). */
    Downloads("downloads", R.string.settings_downloads, AppIcons.Download),
    Tabs("tabs", R.string.tabbar_section, AppIcons.Tab),
    /** Near the bottom of the list on purpose: the Anime Characters, Beat Bubbles and the Home layout. */
    Extras("extras", R.string.settings_extras, AppIcons.Sparkle),
    About("about", R.string.settings_about, AppIcons.Info),
    ;

    /** False for a category this version of the app doesn't have. */
    val available: Boolean get() = this != Downloads || LinkDownloadFeature.AVAILABLE
}

/**
 * The Settings tab: Search settings, then a short list of categories, like
 * the phone's own Settings -- an icon, a name and what's inside -- with
 * Language first. Each category opens its own page, so no page is crowded.
 * Typing in the search shows matching settings instead; tapping one opens
 * its category at that setting, and Back comes back to the results.
 */
@Composable
fun SettingsTab(onOpenPage: (Page) -> Unit) {
    val container = LocalAppContainer.current
    val tracks by container.library.tracks.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    /** A search result was Language: it's highlighted on this page. */
    var focusLanguage by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp)
    ) {
        SettingsSearchField(query, onQueryChange = {
            query = it
            focusLanguage = false
        })
        if (query.isNotBlank()) {
            SettingsSearchResults(query) { result ->
                if (result.sectionKey.isEmpty()) {
                    query = ""
                    focusLanguage = true
                } else {
                    onOpenPage(Page.SettingsSectionPage(result.sectionKey, result.id))
                }
            }
            return@Column
        }
        SettingsGroupLabel("General")
        Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            CompositionLocalProvider(LocalSettingFocus provides if (focusLanguage) "language" else null) {
                SettingAnchor("language") { LanguageRow() }
            }
        }
        SettingsGroupLabel("All settings")
        SettingsSection.entries.filter { it.available && it !in ABSORBED }.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp)) {
                pair.forEachIndexed { index, section ->
                    if (index > 0) Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        SettingsCategoryRow(
                            icon = section.icon,
                            title = sectionTitle(section),
                            summary = sectionSummary(section, tracks.size),
                            onClick = { onOpenPage(Page.SettingsSectionPage(section.key)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun sectionSummary(section: SettingsSection, songs: Int): String = when (section) {
    SettingsSection.Appearance -> stringResource(R.string.settings_appearance_summary)
    SettingsSection.Playback -> stringResource(R.string.settings_playback_summary) + " · " + stringResource(R.string.settings_smart_summary)
    SettingsSection.Smart -> stringResource(R.string.settings_smart_summary)
    SettingsSection.Visualizer -> "Visualizer, video wallpaper, lyrics"
    SettingsSection.Wallpaper -> stringResource(R.string.settings_wallpaper_summary)
    SettingsSection.Lyrics -> stringResource(R.string.settings_lyrics_summary)
    SettingsSection.Library ->
        pluralStringResource(R.plurals.track_count, songs, songs) + " · " + stringResource(R.string.settings_library_summary) +
            if (LinkDownloadFeature.AVAILABLE) " · downloads" else ""
    SettingsSection.Downloads -> stringResource(R.string.settings_downloads_summary)
    SettingsSection.Tabs -> stringResource(R.string.settings_tabs_summary)
    SettingsSection.Extras -> stringResource(R.string.settings_extras_summary)
    SettingsSection.About -> stringResource(R.string.settings_about_summary)
}

/**
 * One category's settings, under its own title. [focus] is the setting a
 * search result points at (see SettingAnchor); an id that no longer exists
 * just opens the category.
 */
@Composable
fun SettingsSectionPage(key: String, focus: String? = null, onBack: () -> Unit, onOpenPage: (Page) -> Unit) {
    // Resolve once per route key; changing the active colour/theme must not replace the page or its scroll state.
    val section = remember(key) { SettingsSection.entries.firstOrNull { it.key == key && it.available } ?: SettingsSection.Appearance }
    CompositionLocalProvider(LocalSettingFocus provides focus) {
        composeKey(key) { SettingsSectionContent(section, onBack, onOpenPage) }
    }
}

@Composable
private fun SettingsSectionContent(section: SettingsSection, onBack: () -> Unit, onOpenPage: (Page) -> Unit) {
    Scaffold(topBar = { DetailTopBar(sectionTitle(section), onBack) }) { innerPadding ->
        // The tab bar editor is a drag list of its own (it scrolls itself).
        if (section == SettingsSection.Tabs) {
            TabBarSettings(Modifier.padding(innerPadding))
            return@Scaffold
        }
        val tabs = settingsTabs(section)
        val focus = LocalSettingFocus.current
        var tab by rememberSaveable(section.key) { mutableStateOf(if (tabs.isEmpty()) 0 else settingsTabFor(focus)) }
        Column(Modifier.padding(innerPadding).fillMaxSize()) {
            if (tabs.isNotEmpty()) SettingsTabs(tabs, tab) { tab = it }
            composeKey(tab) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 8.dp, bottom = 24.dp)
                ) {
                    CompositionLocalProvider(LocalSettingsTab provides tab) {
            when (section) {
                SettingsSection.Appearance -> AppearanceSettings(onOpenPage)
                SettingsSection.Playback -> {
                    PlaybackSettings()
                    OnTab(2) { SmartSettings() }
                }
                SettingsSection.Smart -> SmartSettings()
                SettingsSection.Visualizer -> {
                    VisualizerSettings(onOpenPage)
                    SectionHeader("Video wallpaper")
                    WallpaperSettings()
                    SectionHeader("Lyrics")
                    LyricsSettings()
                }
                SettingsSection.Wallpaper -> WallpaperSettings()
                SettingsSection.Lyrics -> LyricsSettings()
                SettingsSection.Library -> {
                    LibrarySettings(onOpenPage)
                    if (LinkDownloadFeature.AVAILABLE) {
                        Spacer(Modifier.padding(top = 20.dp))
                        SectionHeader("Download from link")
                        DownloadSettings()
                    }
                }
                SettingsSection.Downloads -> DownloadSettings()
                SettingsSection.Tabs -> Unit // above
                SettingsSection.Extras -> ExtrasSettings(onOpenPage)
                SettingsSection.About -> AboutSection(onOpenPage)
            }
                    }
                }
            }
        }
    }
}

/** Games & extras: rhythm games and the Vocal-synth guest options. */
@Composable
private fun ExtrasSettings(onOpenPage: (Page) -> Unit) {
    val store = LocalAppContainer.current.store
    val settings by store.settings.collectAsStateWithLifecycle()

    SettingsGroupLabel("Rhythm games")
    SettingAnchor("extras.rhythm_games") {
        SettingsLinkRow("Open Bubbles Beat") { onOpenPage(Page.BeatGame) }
        SettingsLinkRow("Open Tiles Beat") { onOpenPage(Page.BeatTiles) }
        SettingsLinkRow("Open Bubbles Orbit") { onOpenPage(Page.BeatCatch) }
        SettingsLinkRow("Open Bubbles Slice") { onOpenPage(Page.BeatSlice) }
    }
    SettingAnchor("extras.anime_mascot") {
        SettingsSwitchRow(
            label = "Vocal-synth guests on Home",
            checked = settings.animeMascot,
            info = "Shows a rotating Miku, Teto, Neru, or Gumi companion. Tap to switch guests; browse the expanded art set in Bubbles Beat → Guests.",
            onCheckedChange = { on -> store.update { it.copy(animeMascot = on) } },
        )
    }
    SettingAnchor("extras.guest_favorite") {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("First greeting guest", style = MaterialTheme.typography.titleSmall)
            Text("Choose who starts on Home. Tap the companion there to rotate through everyone.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Miku", "Teto", "Neru", "Gumi").forEach { guest ->
                    FilterChip(
                        selected = settings.mascotFavorite == guest,
                        onClick = { store.update { it.copy(mascotFavorite = guest) } },
                        label = { Text(guest) },
                    )
                }
            }
        }
    }
    SettingAnchor("extras.guest_rotation") {
        SettingsSwitchRow(
            label = "Rotate the greeting guest",
            info = "Let Miku, Teto, Neru and Gumi take turns on Home. Tap the artwork to switch immediately.",
            checked = settings.mascotAutoRotate,
            onCheckedChange = { on -> store.update { it.copy(mascotAutoRotate = on) } },
        )
    }
    SettingAnchor("extras.guest_motion") {
        SettingsSwitchRow(
            label = "Companion animations",
            info = "Gentle breathing, a playback sway and a small hop when tapped.",
            checked = settings.mascotMotion,
            onCheckedChange = { on -> store.update { it.copy(mascotMotion = on) } },
        )
    }
    SettingAnchor("extras.guest_reactions") {
        SettingsSwitchRow(
            label = "Supportive reactions",
            info = "Short music-themed encouragement beneath the companion artwork.",
            checked = settings.mascotReactions,
            onCheckedChange = { on -> store.update { it.copy(mascotReactions = on) } },
        )
    }
    SettingAnchor("extras.replay_welcome") {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Welcome setup", style = MaterialTheme.typography.titleSmall)
            Text("Replay language, Home layout and companion choices. Your library and playlists stay untouched.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(
                onClick = {
                    store.update { it.copy(onboardingVersion = 0, onboardingComplete = false) }
                    store.flush()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Replay welcome setup") }
        }
    }
    SettingAnchor("extras.rare_girl") {
        SettingsSwitchRow(
            label = stringResource(R.string.extras_rare_girl),
            info = "About 1 golden bubble in ${AeroBubbles.RARE_ONE_IN} reveals a hidden Miku encore cameo. You have found ${settings.rareFinds} so far.",
            checked = settings.rareGirlEnabled,
            onCheckedChange = { on -> store.update { it.copy(rareGirlEnabled = on) } },
        )
    }

    SettingAnchor("extras.beat_hud") {
        SettingsSwitchRow(
            label = stringResource(R.string.extras_beat_hud),
            info = "Your score, combo and accuracy at the top of Clean screen while a song plays.",
            checked = settings.beatShowHud,
            onCheckedChange = { on -> store.update { it.copy(beatShowHud = on) } },
        )
    }
    SettingAnchor("extras.beat_judgement") {
        SettingsSwitchRow(
            label = stringResource(R.string.extras_beat_judgement),
            info = "A 300, 100, 50 or Miss floats up where a bubble was hit or missed.",
            checked = settings.beatShowJudgement,
            onCheckedChange = { on -> store.update { it.copy(beatShowJudgement = on) } },
        )
    }
    SettingAnchor("extras.beat_result") {
        SettingsSwitchRow(
            label = stringResource(R.string.extras_beat_result),
            info = "When a song ends (or you leave Clean screen), a card shows your rank, score and accuracy.",
            checked = settings.beatResultCard,
            onCheckedChange = { on -> store.update { it.copy(beatResultCard = on) } },
        )
    }
    Text(
        text = if (settings.beatBestScore > 0) {
            "Best: %,d \u00B7 %dx combo \u00B7 rank %s".format(settings.beatBestScore, settings.beatBestCombo, settings.beatBestRank.ifEmpty { "-" })
        } else {
            "No score yet. Play the preview from Home."
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
    )
    if (settings.beatBestScore > 0) {
        TextButton(
            onClick = { store.update { it.copy(beatBestScore = 0, beatBestCombo = 0, beatBestRank = "") } },
            modifier = Modifier.padding(horizontal = 8.dp),
        ) { Text("Reset best score") }
    }
}

/** A rounded card holding rows, like the More list. */
@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    Column(
        Modifier
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(glassColor())
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f))
    ) { content() }
}

@Composable
private fun SettingsGroupDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 72.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

/** "[icon]  Playback / ReplayGain, crossfade...  >" */
@Composable
private fun SettingsCategoryRow(icon: ImageVector, title: String, summary: String, onClick: () -> Unit) {
    // Settings now lives on the More page, so its tiles are More's own tile, not a look-alike.
    val tint = listOf(
        Color(0xFF35BFD0), Color(0xFF8B68E8), Color(0xFFE08A43), Color(0xFF4AB68A),
        Color(0xFFE26582), Color(0xFF578FE1),
    )[title.hashCode().ushr(1) % 6]
    MoreTile(icon = icon, title = title, caption = summary, tint = tint, onClick = onClick)
}

/**
 * Settings as a section of the More page: the language entry on a line of its own, then one tile per category,
 * drawn with the same [MoreTile] as every other page on More (and in the same two columns), so the two read as one.
 */
@Composable
internal fun MoreSettingsTiles(onOpenPage: (Page) -> Unit) {
    val container = LocalAppContainer.current
    val tracks by container.library.tracks.collectAsStateWithLifecycle()
    val sections = SettingsSection.entries.filter { it.available && it !in ABSORBED }
    Column(Modifier.fillMaxWidth()) {
        CompositionLocalProvider(LocalSettingFocus provides null) {
            SettingAnchor("language") { LanguageRow() }
        }
        Spacer(Modifier.height(10.dp))
        sections.chunked(2).forEachIndexed { line, pair ->
            if (line > 0) Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                pair.forEachIndexed { column, section ->
                    if (column > 0) Spacer(Modifier.size(10.dp))
                    Box(Modifier.weight(1f)) {
                        SettingsCategoryRow(
                            icon = section.icon,
                            title = sectionTitle(section),
                            summary = sectionSummary(section, tracks.size),
                            onClick = { onOpenPage(Page.SettingsSectionPage(section.key)) },
                        )
                    }
                }
                // An odd tile out keeps the width of the ones above it.
                if (pair.size == 1) {
                    Spacer(Modifier.size(10.dp))
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** An explanation under a setting: readable size, not the smallest text. */
@Composable
internal fun SettingsNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

/** Library numbers (as on the desktop), refresh, duplicates, listening stats. */
@Composable
private fun LibrarySettings(onOpenPage: (Page) -> Unit) {
    val container = LocalAppContainer.current
    val tracks by container.library.tracks.collectAsStateWithLifecycle()
    val scanning by container.library.scanning.collectAsStateWithLifecycle()
    val stats = remember(tracks) { libraryStats(tracks) }

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.46f))
            .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LibraryStat("Songs", stats.tracks.toString(), Modifier.weight(1f))
        LibraryStat("Albums", stats.albums.toString(), Modifier.weight(1f))
        LibraryStat("Artists", stats.artists.toString(), Modifier.weight(1f))
        LibraryStat("Genres", stats.genres.toString(), Modifier.weight(1f))
    }
    SettingsNote(stringResource(R.string.tags_hint), Modifier.padding(top = 4.dp))
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingAnchor("library.refresh", Modifier.weight(1f)) {
            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    // Files may have been changed elsewhere: covers are read again too.
                    container.coverArt.clearAll()
                    container.library.refresh()
                },
                enabled = !scanning,
            ) { Text(if (scanning) "Scanning…" else stringResource(R.string.refresh_library), maxLines = 1) }
        }
        SettingAnchor("library.duplicates", Modifier.weight(1f)) {
            OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { onOpenPage(Page.Duplicates) }) {
                Text(stringResource(R.string.duplicates_find), maxLines = 1)
            }
        }
    }
    if (scanning) {
        LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
    }
    SettingAnchor("library.stats") {
        SettingsLinkRow(stringResource(R.string.listening_stats)) { onOpenPage(Page.ListeningStats) }
    }
    SettingAnchor("library.length") { LengthLimitRows(onOpenPage) }
    SettingAnchor("library.cleanup") {
        SettingsLinkRow(stringResource(R.string.cleanup_title)) { onOpenPage(Page.CleanUpNames) }
    }
    SettingAnchor("library.covers") { FindMissingCoversRow() }
    SettingAnchor("library.services") { MusicServicesSection() }
}

@Composable
private fun LibraryStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Light / dark, and the home-screen widgets. */
@Composable
private fun AppearanceSettings(onOpenPage: (Page) -> Unit) {
    val store = LocalAppContainer.current.store
    val settings by store.settings.collectAsStateWithLifecycle()

    OnTab(0) {
    SettingAnchor("appearance.mode") {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            val options = Appearance.entries
            options.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = settings.appearance == option,
                    onClick = { store.update { it.copy(appearance = option) } },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size),
                ) {
                    Text(
                        stringResource(
                            when (option) {
                                Appearance.System -> R.string.settings_appearance_system
                                Appearance.Light -> R.string.settings_appearance_light
                                Appearance.Dark -> R.string.settings_appearance_dark
                            }
                        )
                    )
                }
            }
        }
    }
    ThemeSettings()
    // Round 10: the row the search results have been pointing at since Round 9. It has to live in this
    // composable (AppearanceSettings), or the anchor resolves to nothing and the setting is invisible.
    SettingAnchor("appearance.mirror_layout") {
        SettingsSwitchRow(
            label = "Mirror layout",
            checked = settings.mirrorLayout,
            info = "Flip the whole interface left to right: tabs, lists, the player, sliders and the reading direction of every screen. It is independent of the language, so Arabic can read left to right or mirrored, whichever you prefer.",
            onCheckedChange = { on -> store.update { it.copy(mirrorLayout = on) } },
        )
    }
    // Round 11: the waveform switch moved to the Visualizer page, where the waveforms are, so that page
    // is not two rows and Appearance is not seventeen.
    SettingAnchor("appearance.widgets") {
        SettingsLinkRow(stringResource(R.string.widgets_settings_row)) { onOpenPage(Page.Widgets) }
    }
    }

    OnTab(1) {
    // Look and feel: the "Special themes" tab (it was called Colours).
    SettingsGroupLabel("Special themes")
    val lookIndex = when {
        settings.ecoLook -> 3
        settings.aquaLook -> 2
        settings.frutigerAero -> 1
        else -> 0
    }
    SettingAnchor("appearance.look") {
        // The original segmented bar for the four classic looks, and a second one just like it under it for
        // the four Frutiger sub-looks.
        val looks = listOf("Classic", "Aero", "Aqua", "Eco")
        // Round 8: Neo and Dark Aero are gone. Neo is a lighting pass now (see below), not a look.
        val subLooks = listOf("Aurora", "Metro", "Dark Aero", "Technozen", "Cosmos", "Synthwave")
        // Cosmos (6) is the same nebula scene as the Cosmos theme pack, now pickable as a colour theme too.
        // Dark Aero (3) is back as a chip: every special theme can be picked here, not only from a pack.
        val subLookValues = listOf(1, 2, 3, 4, 6, 7)
        // Round 9: the four looks were segmented buttons, and on a narrow screen a segmented button
        // clips its own label -- "Classic" came out as "Classi...". Chips size themselves to the word and
        // the row scrolls, so no look's name is ever cut off again.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            looks.forEachIndexed { index, label ->
                FilterChip(
                    selected = lookIndex == index && settings.extraLook == 0,
                    onClick = {
                        store.update {
                            it.copy(
                                extraLook = 0,
                                frutigerAero = index == 1,
                                aquaLook = index == 2,
                                ecoLook = index == 3,
                            )
                        }
                    },
                    label = { Text(label, maxLines = 1, softWrap = false) },
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            subLooks.forEachIndexed { index, label ->
                FilterChip(
                    selected = settings.extraLook == subLookValues[index],
                    // Round 10: picking Aurora, Metro or Technozen while Classic was on changed only the
                    // sub-look number, so the look never appeared ("the theme doesn't apply sometimes").
                    // A sub-look is a Frutiger look: it turns Aero on and Eco/Aqua off.
                    onClick = {
                        store.update {
                            it.copy(
                                extraLook = subLookValues[index],
                                frutigerAero = true,
                                ecoLook = false,
                                aquaLook = false,
                            )
                        }
                    },
                    label = { Text(label, maxLines = 1, softWrap = false) },
                )
            }
        }
        // Ray tracing (the old Neo light, recoded): a lit-scene pass over the look, not a look of its own.
        SettingAnchor("appearance.neo_light") {
            SettingsSwitchRow(
                label = "Ray tracing",
                checked = settings.neoLight,
                info = "A real light source moves through the room (and follows your finger when you touch the glass) and the screen is lit from it the way a ray tracer would light it: volumetric rays through the haze, specular reflections on tiny glass facets that flash exactly when the light lines up with them, a lens flare, coloured bounce light from the edges, the light's reflection on a glass floor and soft corner shadows. It is added on top of whatever look is on and never changes its colours, so text stays readable. Quality sets how many rays, reflections and flare ghosts are traced. Android 13 and newer run it as one shader; Android 10 to 12 draw the same light on the canvas.",
                onCheckedChange = { on -> store.update { it.copy(neoLight = on) } },
            )
        }
        if (settings.neoLight) {
            SettingAnchor("appearance.neo_light_quality") {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Text("Ray quality", style = MaterialTheme.typography.bodyMedium)
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listOf("Low", "Medium", "High", "Ultra").forEachIndexed { i, label ->
                            FilterChip(
                                selected = settings.rayQuality == i,
                                onClick = { store.update { it.copy(rayQuality = i) } },
                                label = { Text(label, maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                    Text(
                        text = when (settings.rayQuality) {
                            0 -> "Fewest rays: the lightest on the battery."
                            1 -> "Rays, reflections and a lens flare: a good balance."
                            2 -> "Adds the glass-floor reflection and more facets."
                            else -> "Every ray, facet and ghost: the most detail, the most work for the phone."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = readableInk().copy(alpha = 0.78f),
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            SettingAnchor("appearance.neo_light_strength") {
                Text(
                    text = "Light strength: ${settings.neoLightPercent}%",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
                Slider(
                    value = settings.neoLightPercent.toFloat(),
                    onValueChange = { value -> store.update { it.copy(neoLightPercent = value.roundToInt().coerceIn(0, 100)) } },
                    valueRange = 0f..100f,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
        val bubblesAvailable = lookIndex != 0 && settings.extraLook != 2
        SettingAnchor("appearance.bubbles") {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Text("Background bubbles", style = MaterialTheme.typography.bodyMedium)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                listOf("Off", "Calm", "Classic").forEachIndexed { i, label ->
                    FilterChip(
                        selected = settings.bubbleLook == i,
                        enabled = bubblesAvailable,
                        onClick = { store.update { it.copy(bubbleLook = i) } },
                        label = { Text(label, maxLines = 1, softWrap = false) },
                    )
                }
                }
            }
        }
        if (bubblesAvailable) {
            Text(
                text = "Bubbles popped: ${AeroBubbles.total}  ·  golden bubbles: ${AeroBubbles.goldenCount} (1 pop in 100)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        SettingAnchor("appearance.clear_mode") {
            SettingsSwitchRow(
                label = "Clear mode button",
                checked = settings.cleanScreenButton,
                info = "A small circled button that follows you at the bottom left of every page. Tap it and every other button, the lists and the tab bar slide away so only the background is left; the circle then shows a line, and tapping the line brings everything back. With a bubble look the bubbles can be popped too. Clear mode works with every look and is never an option of its own: the button clears whatever page you are on.",
                onCheckedChange = { on -> store.update { it.copy(cleanScreenButton = on) } },
            )
        }
        SettingAnchor("appearance.clean_lyrics") {
            SettingsSwitchRow(
                label = "Lyrics in Clear mode and the minigames",
                checked = settings.cleanLyrics,
                info = "Shows time-synced lyrics at the bottom in Clear mode and in Beat Bubbles / Beat Tiles. This setting stays available with every theme; songs without synced lyrics show nothing.",
                onCheckedChange = { on -> store.update { it.copy(cleanLyrics = on) } },
            )
        }
    }
    SettingAnchor("appearance.sky_tint") {
        SettingsSwitchRow(
            label = "Tint the sky with the colours",
            checked = settings.skyTint,
            enabled = lookIndex != 0 && settings.extraLook != 2,
            info = "The sky or desktop of the glass looks takes on part of your accent: the custom colour you picked, Material You, or the cover of the song that is playing (with \"Colours follow the cover\"). Off keeps the plain blue sky. Choose a glass look other than Metro to enable it.",
            onCheckedChange = { on -> store.update { it.copy(skyTint = on) } },
        )
    }
    SettingAnchor("appearance.ui_sounds") {
        SettingsSwitchRow(
            label = "Interface sounds",
            checked = settings.uiSounds,
            info = "Soft glassy chimes when pages, albums and Now Playing open and close, a click on the navigation bar, a bubble intro when the app starts and the pop of a bubble (now and then with a little fanfare). They use the media volume without interrupting music. While a song plays, interface chimes are ducked; gameplay bubble pops and hit sounds stay audible at a quieter level.",
            onCheckedChange = { on -> store.update { it.copy(uiSounds = on) } },
        )
    }
    SettingAnchor("appearance.cover_colours") {
        SettingsSwitchRow(
            label = "Colours follow the cover",
            checked = settings.coverColours,
            info = "Buttons, highlights and tiles take the main colour of the cover of the song that is playing, in every look. Only with the app's own colours (not Material You or a custom accent). Black and white covers keep the app's own colour, and it switches itself off while Beat Bubbles is being played.",
            onCheckedChange = { on -> store.update { it.copy(coverColours = on) } },
        )
    }
    SettingAnchor("appearance.colourful_background") {
        SettingsSwitchRow(
            label = "Colourful background",
            checked = settings.colourfulBackground,
            enabled = settings.coverColours && lookIndex == 0,
            info = "A glow in the cover's colour behind the library screens, so the background stands apart from the rows and bars. Classic look only: the glass looks have their own sky (see \"Tint the sky with the colours\").",
            onCheckedChange = { on -> store.update { it.copy(colourfulBackground = on) } },
        )
    }
    }
    OnTab(2) {
    SettingsGroupLabel("Text")
    SettingAnchor("appearance.strip_track_numbers") {
        SettingsSwitchRow(
            label = "Hide numbers in song names",
            checked = settings.stripTrackNumbers,
            info = "\"01 - Intro\" and \"02. Intro\" are shown as \"Intro\". Names like \"7 Rings\" are kept.",
            onCheckedChange = { on -> store.update { it.copy(stripTrackNumbers = on) } },
        )
    }
    SettingAnchor("appearance.track_numbers") {
        SettingsSwitchRow(
            label = "Track numbers in albums",
            checked = settings.showTrackNumbers,
            info = "Album pages show each song's number in front (an equalizer icon for the song that is playing).",
            onCheckedChange = { on -> store.update { it.copy(showTrackNumbers = on) } },
        )
    }
    SettingsGroupLabel("Song rows")
    SettingAnchor("appearance.row_size") {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            val sizes = listOf("Compact", "Comfortable", "Large")
            sizes.forEachIndexed { index, label ->
                SegmentedButton(
                    selected = settings.rowSize == index,
                    onClick = { store.update { it.copy(rowSize = index) } },
                    shape = SegmentedButtonDefaults.itemShape(index, sizes.size),
                ) { Text(label, maxLines = 1) }
            }
        }
    }
    SettingsGroupLabel("Home")
    SettingAnchor("appearance.home_beat") {
        SettingsSwitchRow(
            label = stringResource(R.string.extras_home_beat),
            checked = settings.homeBeatCard,
            onCheckedChange = { on -> store.update { it.copy(homeBeatCard = on) } },
        )
    }
    SettingAnchor("appearance.home_browse") {
        SettingsSwitchRow(
            label = stringResource(R.string.extras_home_browse),
            checked = settings.homeBrowseChips,
            onCheckedChange = { on -> store.update { it.copy(homeBrowseChips = on) } },
        )
    }
    }
}

/** A small heading that groups the settings under it. */
@Composable
private fun SettingsGroupLabel(text: String) {
    // Round 8: a full-width heading with room above it, so it can never be clipped to its first letter
    // or hidden behind the row under it.
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = readableInk(),
        maxLines = 1,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 4.dp),
    )
}

/**
 * Language: the app's own language, or the phone's. Language names are
 * shown in their own language, so anyone can find theirs.
 */
@Composable
private fun LanguageRow() {
    val context = LocalContext.current
    // Changing it recreates the screen, and so does changing it in the
    // phone's App languages settings, so reading it once here is enough.
    val current = remember { AppLanguage.current(context) }
    var choosing by remember { mutableStateOf(false) }
    val systemName = stringResource(R.string.language_system)

    MoreWideTile(
        icon = AppIcons.Language,
        // Also says "Language" in English, so it can be found in a language you can't read.
        title = stringResource(R.string.settings_language).let { name -> if (name == "Language") name else "$name · Language" },
        caption = current?.let(AppLanguage::nativeName) ?: systemName,
        tint = Color(0xFF3DB2FF),
        onClick = { choosing = true },
    )

    if (choosing) {
        val options = listOf<String?>(null) + AppLanguage.TAGS
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text(stringResource(R.string.settings_language)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    options.forEach { tag ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(selected = tag == current, role = Role.RadioButton) {
                                    choosing = false
                                    if (tag != current) context.findActivity()?.let { AppLanguage.set(it, tag) }
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = tag == current, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Text(tag?.let(AppLanguage::nativeName) ?: systemName)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { choosing = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** ReplayGain and crossfade (the desktop's ReplayGain button and Crossfade settings). */
@Composable
private fun PlaybackSettings() {
    val store = LocalAppContainer.current.store
    val settings by store.settings.collectAsStateWithLifecycle()

    OnTab(0) {
    SettingAnchor("playback.replaygain") {
        SettingsSwitchRow(
            label = stringResource(R.string.settings_replaygain),
            info = stringResource(R.string.settings_replaygain_explanation),
            checked = settings.replayGainEnabled,
            onCheckedChange = { on -> store.update { it.copy(replayGainEnabled = on) } },
        )
    }
    SettingAnchor("playback.autodj") {
        SettingsSwitchRow(
            label = "Auto-DJ (keeps the queue filled with similar songs)",
            checked = settings.autoDj,
            onCheckedChange = { on -> store.update { it.copy(autoDj = on) } },
        )
    }
    SettingAnchor("playback.crossfade") {
        SettingsSwitchRow(
            label = stringResource(R.string.settings_crossfade),
            checked = settings.crossfadeEnabled,
            onCheckedChange = { on -> store.update { it.copy(crossfadeEnabled = on) } },
        )
    }
    val range = AppSettings.CROSSFADE_SECONDS_RANGE
    Text(
        text = stringResource(R.string.settings_crossfade_duration, settings.crossfadeSeconds),
        modifier = Modifier.padding(horizontal = 16.dp),
    )
    Slider(
        value = settings.crossfadeSeconds.toFloat(),
        onValueChange = { value -> store.update { it.copy(crossfadeSeconds = value.roundToInt().coerceIn(range)) } },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        steps = range.last - range.first - 1, // whole seconds
        enabled = settings.crossfadeEnabled,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
    SettingAnchor("playback.sleep_fade") {
        SettingsSwitchRow(
            label = stringResource(R.string.settings_sleep_fade),
            checked = settings.sleepFadeOut,
            onCheckedChange = { on -> store.update { it.copy(sleepFadeOut = on) } },
        )
    }
    SettingAnchor("playback.resume_long") {
        SettingsSwitchRow(
            label = stringResource(R.string.settings_resume_long),
            info = stringResource(R.string.settings_resume_long_explanation),
            checked = settings.rememberLongTrackPosition,
            onCheckedChange = { on -> store.update { it.copy(rememberLongTrackPosition = on) } },
        )
    }
    }
    OnTab(1) {
    SettingsGroupLabel("Speed")
    SettingAnchor("playback.slowed_reverb") {
        SettingsSwitchRow(
            label = "Slowed + reverb",
            checked = settings.slowedReverb,
            info = "When the speed bar goes below 1x, the song slows down like a tape (the pitch drops too) and a reverb fades in, wetter the slower you go. Back at 1x it goes away. Needs no setup.",
            onCheckedChange = { on -> store.update { it.copy(slowedReverb = on) } },
        )
    }
    SettingsGroupLabel("Now Playing")
    SettingAnchor("playback.keep_screen_on") {
        SettingsSwitchRow(
            label = "Keep the screen on",
            checked = settings.keepScreenOn,
            info = "The screen does not turn off while Now Playing is open (lyrics, visualizer).",
            onCheckedChange = { on -> store.update { it.copy(keepScreenOn = on) } },
        )
    }
    }
}

/**
 * "Analyze Your Songs' Key and BPM" and the Smart Options it unlocks
 * (smart transitions, beat-matched crossfades, harmonic shuffle), as in the
 * iOS app's Settings.
 */
@Composable
private fun SmartSettings() {
    val container = LocalAppContainer.current
    val store = container.store
    val settings by store.settings.collectAsStateWithLifecycle()
    val tracks by container.library.tracks.collectAsStateWithLifecycle()
    val analysis by container.analysis.analysis.collectAsStateWithLifecycle()
    val progress by container.analyzer.progress.collectAsStateWithLifecycle()
    val scanning by container.library.scanning.collectAsStateWithLifecycle()
    val analyzed = remember(tracks, analysis) { container.analysis.analyzedCount(tracks) }

    val running = progress
    SettingAnchor("smart.analysis") {
        if (running != null) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.analysis_running, running.done, running.total), modifier = Modifier.weight(1f))
                    InfoButton(stringResource(R.string.analysis_background_note))
                    TextButton(onClick = container.analyzer::cancel) { Text(stringResource(R.string.analysis_stop)) }
                }
                LinearProgressIndicator(
                    progress = { running.done.toFloat() / running.total.coerceAtLeast(1) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable(enabled = tracks.isNotEmpty() && !scanning) { container.analyzer.start(tracks) }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(stringResource(R.string.analysis_start), color = MaterialTheme.colorScheme.primary)
                Text(
                    text = if (analyzed == tracks.size) stringResource(R.string.analysis_all_done, tracks.size)
                    else stringResource(R.string.analysis_some_done, analyzed, tracks.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    SettingAnchor("smart.genres") { GenreDetectionRow() }

    // Round 11: nothing here is locked behind the analysis any more (see AppSettings.smartEnabled). The
    // numbers arrive song by song as they are played, and a song without them simply gets the plain
    // version of each feature, so the page is usable from the first launch and costs nothing to open.
    val locked = false
    SettingAnchor("smart.transitions") {
        SettingsSwitchRow(
            label = stringResource(R.string.smart_transitions),
            checked = settings.smartTransitions,
            enabled = !locked,
            onCheckedChange = { on -> store.update { it.copy(smartTransitions = on) } },
        )
    }
    SettingAnchor("smart.beat_match") {
        SettingsSwitchRow(
            label = stringResource(R.string.smart_beat_matched),
            checked = settings.beatMatchedCrossfade,
            enabled = !locked && settings.crossfadeEnabled,
            onCheckedChange = { on -> store.update { it.copy(beatMatchedCrossfade = on) } },
        )
    }
    if (!locked && !settings.crossfadeEnabled) {
        Text(
            text = "Beat-matched crossfade needs Crossfade turned on (Settings > Playback).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
    SettingAnchor("smart.harmonic") {
        SettingsSwitchRow(
            label = stringResource(R.string.smart_harmonic),
            checked = settings.harmonicShuffle,
            enabled = !locked,
            onCheckedChange = { on -> store.update { it.copy(harmonicShuffle = on) } },
        )
    }
    Text(
        text = stringResource(R.string.smart_options_footer),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
    Text(
        text = "Track Fusion analyses each song after playback begins. Until a track has enough analysis data, " +
            "it uses the normal crossfade and shuffle behaviour. Analysis runs in the background, but it can " +
            "still use some processing time while your library is being measured.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
    )
}

/**
 * "Detect Genres": runs genre detection on the phone (started by hand), with
 * the same progress, Stop button and charging note as the key/BPM analysis.
 * The results show in the tag editor; they don't change the GENRE tags.
 */
@Composable
private fun GenreDetectionRow() {
    val container = LocalAppContainer.current
    val tracks by container.library.tracks.collectAsStateWithLifecycle()
    val genres by container.genres.genres.collectAsStateWithLifecycle()
    val progress by container.genreAnalyzer.progress.collectAsStateWithLifecycle()
    val scanning by container.library.scanning.collectAsStateWithLifecycle()
    val detected = remember(tracks, genres) { container.genres.detectedCount(tracks) }

    val running = progress
    if (running != null) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.genre_running, running.done, running.total), modifier = Modifier.weight(1f))
                InfoButton(stringResource(R.string.analysis_background_note))
                TextButton(onClick = container.genreAnalyzer::cancel) { Text(stringResource(R.string.analysis_stop)) }
            }
            LinearProgressIndicator(
                progress = { running.done.toFloat() / running.total.coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    } else {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = tracks.isNotEmpty() && !scanning) { container.genreAnalyzer.start(tracks) }
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(stringResource(R.string.genre_start), color = MaterialTheme.colorScheme.primary)
            Text(
                text = if (detected == tracks.size) stringResource(R.string.genre_all_done, tracks.size)
                else stringResource(R.string.genre_some_done, detected, tracks.size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The desktop's Video Wallpaper settings: on/off, opacity and (Android) how big the video plays on Now Playing. Videos are chosen in the Wallpapers tab. */
@Composable
private fun WallpaperSettings() {
    val store = LocalAppContainer.current.store
    val settings by store.settings.collectAsStateWithLifecycle()

    SettingAnchor("wallpaper.enabled") {
        SettingsSwitchRow(
            label = stringResource(R.string.settings_wallpaper_enabled),
            checked = settings.videoWallpaperEnabled,
            onCheckedChange = { on -> store.update { it.copy(videoWallpaperEnabled = on) } },
        )
    }
    SettingAnchor("wallpaper.opacity") {
        Text(
            text = stringResource(R.string.settings_wallpaper_opacity, settings.videoWallpaperOpacityPercent),
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Slider(
            value = settings.videoWallpaperOpacityPercent.toFloat(),
            onValueChange = { value -> store.update { it.copy(videoWallpaperOpacityPercent = value.roundToInt().coerceIn(0, 100)) } },
            valueRange = 0f..100f,
            enabled = settings.videoWallpaperEnabled, // dimming a wallpaper that's off is meaningless
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
    SettingAnchor("wallpaper.size") {
        Text(
            text = stringResource(R.string.settings_wallpaper_size, settings.videoWallpaperSizePercent),
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Slider(
            value = settings.videoWallpaperSizePercent.toFloat(),
            onValueChange = { value -> store.update { it.copy(videoWallpaperSizePercent = value.roundToInt().coerceIn(0, 100)) } },
            valueRange = 0f..100f,
            // The size applies to the cover and the visualizer too, so it works with the live wallpaper off as well.
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Text(
            text = "100% fills the top of the song screen edge to edge; less shows the cover, wallpaper or visualizer as a smaller rounded card.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

/**
 * Musixmatch API key. Held only in memory while editing (not in saved UI
 * state), and stored encrypted.
 */
@Composable
private fun LyricsSettings() {
    val store = LocalAppContainer.current.store
    val settings by store.settings.collectAsStateWithLifecycle()
    val savedKey = remember(settings.musixmatchKeyEncrypted) { SecretBox.decrypt(settings.musixmatchKeyEncrypted) }
    var keyText by remember(savedKey) { mutableStateOf(savedKey) }

    SettingAnchor("lyrics.lock_screen") {
        SettingsSwitchRow(
            label = stringResource(R.string.settings_lyrics_lock_screen),
            info = stringResource(R.string.settings_lyrics_lock_screen_explanation),
            checked = settings.lyricsOnNowPlaying,
            onCheckedChange = { on -> store.update { it.copy(lyricsOnNowPlaying = on) } },
        )
    }
    // Round 11: the switch that decides whether Clear mode (and the minigames) show the lyrics at all
    // lived only on the clear-screen menu; the Lyrics page is where anyone would look for it.
    SettingAnchor("lyrics.clean_mode") {
        SettingsSwitchRow(
            label = "Lyrics in Clear mode",
            info = "Show the line being sung at the bottom of Clear mode and of the minigames. Word-timed lyrics light up word by word.",
            checked = settings.cleanLyrics,
            onCheckedChange = { on -> store.update { it.copy(cleanLyrics = on) } },
        )
    }
    SettingAnchor("lyrics.musixmatch") {
        OutlinedTextField(
            value = keyText,
            onValueChange = { keyText = it },
            placeholder = { Text(stringResource(R.string.settings_musixmatch_key_hint)) },
            // Where lyrics come from, and what the key is for.
            trailingIcon = { InfoButton(stringResource(R.string.settings_lyrics_explanation)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Row(Modifier.padding(horizontal = 8.dp)) {
            TextButton(
                enabled = keyText.trim() != savedKey,
                onClick = {
                    val encrypted = SecretBox.encrypt(keyText.trim())
                    store.update { it.copy(musixmatchKeyEncrypted = encrypted) }
                },
            ) { Text(stringResource(R.string.save)) }
            if (savedKey.isNotEmpty()) {
                TextButton(onClick = { store.update { it.copy(musixmatchKeyEncrypted = "") } }) {
                    Text(stringResource(R.string.settings_musixmatch_key_clear))
                }
            }
        }
    }
}

/** A row that opens a page (Listening stats, Widgets). */
@Composable
internal fun SettingsLinkRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Icon(AppIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f), modifier = Modifier.size(20.dp))
    }
}

@Composable
internal fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    /** A longer explanation, behind an (i) next to the label. */
    info: String? = null,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Round 8: the (i) has a column of its own at the start of the row, so every label begins on the
        // same line and every (i) and every switch lines up down the page, whether a label wraps or not.
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            if (info != null) {
                InfoButton(info, title = label)
            } else {
                Spacer(Modifier.width(40.dp))
            }
            Text(
                text = label,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}
