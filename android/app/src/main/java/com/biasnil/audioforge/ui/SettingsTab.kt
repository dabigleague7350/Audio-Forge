package com.biasnil.audioforge.ui

import android.app.Activity
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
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
        SettingsGroup {
            CompositionLocalProvider(LocalSettingFocus provides if (focusLanguage) "language" else null) {
                SettingAnchor("language") { LanguageRow() }
            }
        }
        SettingsGroup {
            SettingsSection.entries.filter { it.available }.forEachIndexed { index, section ->
                if (index > 0) SettingsGroupDivider()
                SettingsCategoryRow(
                    icon = section.icon,
                    title = stringResource(section.title),
                    summary = sectionSummary(section, tracks.size),
                    onClick = { onOpenPage(Page.SettingsSectionPage(section.key)) },
                )
            }
        }
    }
}

@Composable
private fun sectionSummary(section: SettingsSection, songs: Int): String = when (section) {
    SettingsSection.Appearance -> stringResource(R.string.settings_appearance_summary)
    SettingsSection.Playback -> stringResource(R.string.settings_playback_summary)
    SettingsSection.Smart -> stringResource(R.string.settings_smart_summary)
    SettingsSection.Visualizer -> stringResource(R.string.settings_visualizer_summary)
    SettingsSection.Wallpaper -> stringResource(R.string.settings_wallpaper_summary)
    SettingsSection.Lyrics -> stringResource(R.string.settings_lyrics_summary)
    SettingsSection.Library ->
        pluralStringResource(R.plurals.track_count, songs, songs) + " · " + stringResource(R.string.settings_library_summary)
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
    Scaffold(topBar = { DetailTopBar(stringResource(section.title), onBack) }) { innerPadding ->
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
                SettingsSection.Playback -> PlaybackSettings()
                SettingsSection.Smart -> SmartSettings()
                SettingsSection.Visualizer -> VisualizerSettings(onOpenPage)
                SettingsSection.Wallpaper -> WallpaperSettings()
                SettingsSection.Lyrics -> LyricsSettings()
                SettingsSection.Library -> LibrarySettings(onOpenPage)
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

/** Games & extras: Beat Bubbles, Beat Tiles, Anime Characters and the Home layout. */
@Composable
private fun ExtrasSettings(onOpenPage: (Page) -> Unit) {
    val store = LocalAppContainer.current.store
    val settings by store.settings.collectAsStateWithLifecycle()

    OnTab(0) {
    SettingsGroupLabel("Rhythm games")
    SettingAnchor("extras.rhythm_games") {
        SettingsLinkRow("Open Bubbles Beat") { onOpenPage(Page.BeatGame) }
        SettingsLinkRow("Open Tiles Beat") { onOpenPage(Page.BeatTiles) }
        SettingsLinkRow("Open Bubble Orbit") { onOpenPage(Page.BeatCatch) }
    }
    SettingAnchor("extras.anime_era") {
        SettingsSwitchRow(
            label = "Art style follows the song's year",
            info = "Each golden bubble brings an Anime Character, drawn in the style of the year of the song that is playing: the 70s (soft faces, sparkling eyes), the 80s (bold lines, winks), the 90s (sharp hair, big grins), the 2000s (big glossy eyes), the 2010s (clean cel shading) or the 2020s (fine lines, bright eyes). Songs without a year use the 2020s style. Off: each character keeps her own decade.",
            checked = settings.animeEraStyle,
            onCheckedChange = { on -> store.update { it.copy(animeEraStyle = on) } },
        )
    }
    SettingAnchor("extras.anime_mascot") {
        SettingsSwitchRow(
            label = "Anime mascot on Home",
            checked = settings.animeMascot,
            info = "Shows a little anime girl beside the greeting on Home. Tap her and she says something.",
            onCheckedChange = { on -> store.update { it.copy(animeMascot = on) } },
        )
    }
    SettingAnchor("extras.mascot_size") {
        Text(stringResource(R.string.setting_mascot_size), modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        SettingsChoiceChips(
            listOf("0" to stringResource(R.string.setting_small), "1" to stringResource(R.string.setting_medium), "2" to stringResource(R.string.setting_large)),
            settings.mascotSize.toString(),
        ) { value -> store.update { it.copy(mascotSize = value.toInt()) } }
    }
    SettingAnchor("extras.mascot_side") {
        Text(stringResource(R.string.setting_mascot_side), modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        SettingsChoiceChips(
            listOf("left" to stringResource(R.string.setting_left), "right" to stringResource(R.string.setting_right)),
            settings.mascotSide,
        ) { value -> store.update { it.copy(mascotSide = value) } }
    }
    SettingAnchor("extras.no_fail") {
        SettingsSwitchRow(
            label = stringResource(R.string.setting_no_fail),
            info = stringResource(R.string.setting_no_fail_info),
            checked = settings.noFail,
            onCheckedChange = { enabled -> store.update { it.copy(noFail = enabled) } },
        )
    }
    SettingAnchor("extras.hit_sounds") {
        SettingsSwitchRow(
            label = stringResource(R.string.setting_hit_sounds),
            info = stringResource(R.string.setting_hit_sounds_info),
            checked = settings.hitSounds,
            onCheckedChange = { enabled -> store.update { it.copy(hitSounds = enabled) } },
        )
    }
    SettingAnchor("extras.game_audio_offset") {
        Text(stringResource(R.string.setting_game_audio_offset, settings.gameAudioOffsetMs), modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        Slider(
            value = settings.gameAudioOffsetMs.toFloat(),
            onValueChange = { value -> store.update { it.copy(gameAudioOffsetMs = value.roundToInt().coerceIn(-200, 200)) } },
            valueRange = -200f..200f,
            steps = 79,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
    SettingAnchor("extras.rare_girl") {
        SettingsSwitchRow(
            label = stringResource(R.string.extras_rare_girl),
            info = "About 1 golden bubble in ${AeroBubbles.RARE_ONE_IN} brings a rare Anime Character instead of the usual six. You have found ${settings.rareFinds} so far.",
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

    OnTab(1) {
    SettingsGroupLabel("Home")
    SettingAnchor("extras.home_beat") {
        SettingsSwitchRow(
            label = stringResource(R.string.extras_home_beat),
            checked = settings.homeBeatCard,
            onCheckedChange = { on -> store.update { it.copy(homeBeatCard = on) } },
        )
    }
    SettingAnchor("extras.home_browse") {
        SettingsSwitchRow(
            label = stringResource(R.string.extras_home_browse),
            checked = settings.homeBrowseChips,
            onCheckedChange = { on -> store.update { it.copy(homeBrowseChips = on) } },
        )
    }
    SettingAnchor("extras.home_redesign") {
        SettingsSwitchRow(
            label = stringResource(R.string.extras_home_redesign),
            checked = settings.homeRedesign,
            onCheckedChange = { on -> store.update { it.copy(homeRedesign = on) } },
        )
        Text(
            stringResource(R.string.extras_home_redesign_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
    }
    }
}

/** A rounded card holding rows, like the More list. */
@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    Column(
        Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(glassColor())
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 72.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // No coloured disc behind the icon: the artwork stands on the glass by itself.
        Box(
            modifier = Modifier.size(40.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(AppIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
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

    Text(
        text = stringResource(R.string.settings_stats, stats.tracks, stats.albums, stats.artists, stats.genres),
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
    SettingsNote(stringResource(R.string.tags_hint), Modifier.padding(top = 4.dp))
    Row(
        modifier = Modifier.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingAnchor("library.refresh") {
            OutlinedButton(
                onClick = {
                    // Files may have been changed elsewhere: covers are read again too.
                    container.coverArt.clearAll()
                    container.library.refresh()
                },
                enabled = !scanning,
            ) {
                Text(stringResource(R.string.refresh_library))
            }
        }
        Spacer(Modifier.width(12.dp))
        SettingAnchor("library.duplicates") {
            OutlinedButton(onClick = { onOpenPage(Page.Duplicates) }) {
                Text(stringResource(R.string.duplicates_find))
            }
        }
        if (scanning) {
            Spacer(Modifier.width(16.dp))
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        }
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

/** Light / dark, and the home-screen widgets. */
@Composable
private fun AppearanceSettings(onOpenPage: (Page) -> Unit) {
    val store = LocalAppContainer.current.store
    val settings by store.settings.collectAsStateWithLifecycle()

    OnTab(0) {
    SettingsGroupLabel("Track Fusion redesign")
    SettingsSwitchRow(
        label = "Enable redesigned experience",
        checked = settings.redesignEnabled,
        info = "Turns the Track Fusion oceanic palette, redesigned Home panels, mini-player and startup intro on or off together. You can still customize each part below.",
        onCheckedChange = { enabled ->
            store.update { current ->
                current.copy(
                    redesignEnabled = enabled,
                    redesignIntro = enabled,
                    redesignMiniPlayer = enabled,
                    homeRedesign = enabled,
                    pureBlack = !enabled,
                    accentColor = if (enabled) 0xFF45E0D0.toInt() else 0xFF0A84FF.toInt(),
                )
            }
        },
    )
    TextButton(
        onClick = {
            store.update { current ->
                current.copy(
                    redesignEnabled = false,
                    redesignIntro = false,
                    redesignMiniPlayer = false,
                    homeRedesign = false,
                    pureBlack = true,
                    accentColor = 0xFF0A84FF.toInt(),
                )
            }
        },
        modifier = Modifier.padding(horizontal = 8.dp),
    ) { Text("Restore original appearance") }
    SettingsGroupLabel("Customize redesigned parts")
    SettingsSwitchRow(
        label = "Redesigned Home — Songs, Genres and Artists",
        checked = settings.homeRedesign,
        info = "Shows the expandable Songs, Genres and Artists panels on Home instead of the original browse shortcuts.",
        onCheckedChange = { enabled -> store.update { it.copy(homeRedesign = enabled, redesignEnabled = enabled || it.redesignIntro || it.redesignMiniPlayer) } },
    )
    SettingsSwitchRow(
        label = "Redesigned mini-player",
        checked = settings.redesignMiniPlayer,
        info = "Uses the redesigned cyan progress treatment in the floating song bar.",
        onCheckedChange = { enabled -> store.update { it.copy(redesignMiniPlayer = enabled, redesignEnabled = enabled || it.homeRedesign || it.redesignIntro) } },
    )
    SettingsSwitchRow(
        label = "Redesigned startup intro",
        checked = settings.redesignIntro,
        info = "Enables the refreshed ocean-colour bubble transition when the app starts. Turn it off to skip that transition.",
        onCheckedChange = { enabled -> store.update { it.copy(redesignIntro = enabled, redesignEnabled = enabled || it.homeRedesign || it.redesignMiniPlayer) } },
    )
    SettingsLinkRow("Navigation bar and tab order") { onOpenPage(Page.SettingsSectionPage("tabs")) }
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
    SettingAnchor("appearance.waveform") {
        SettingsSwitchRow(
            label = stringResource(R.string.settings_waveform_seekbar),
            checked = settings.waveformSeekBar,
            info = stringResource(R.string.settings_waveform_seekbar_info),
            onCheckedChange = { on -> store.update { it.copy(waveformSeekBar = on) } },
        )
    }
    SettingAnchor("appearance.widgets") {
        SettingsLinkRow(stringResource(R.string.widgets_settings_row)) { onOpenPage(Page.Widgets) }
    }
    }

    OnTab(1) {
    // Look and feel.
    SettingsGroupLabel("Colours")
    val lookIndex = when {
        settings.ecoLook -> 3
        settings.aquaLook -> 2
        settings.frutigerAero -> 1
        else -> 0
    }
    val playbackForLook = LocalAppContainer.current.playback
    SettingAnchor("appearance.look") {
        // The original segmented bar for the four classic looks, and a second one just like it under it for
        // the four Frutiger sub-looks.
        val looks = listOf("Classic", "Aero", "Aqua", "Eco")
        val subLooks = listOf("Aurora", "Metro", "Dark Aero", "Technozen")
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
        ) {
            looks.forEachIndexed { index, label ->
                SegmentedButton(
                    selected = lookIndex == index && settings.extraLook == 0,
                    onClick = {
                        StudioVibe.hold(playbackForLook.state.value.current)
                        store.update {
                            it.copy(
                                extraLook = 0,
                                frutigerAero = index == 1,
                                aquaLook = index == 2,
                                ecoLook = index == 3,
                            )
                        }
                    },
                    shape = SegmentedButtonDefaults.itemShape(index, looks.size),
                ) { Text(label, maxLines = 1) }
            }
        }
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 8.dp),
        ) {
            subLooks.forEachIndexed { index, label ->
                SegmentedButton(
                    selected = settings.extraLook == index + 1,
                    onClick = {
                        // The sub-looks sit on the Aero glass and have their own scenery.
                        StudioVibe.hold(playbackForLook.state.value.current)
                        store.update {
                            it.copy(
                                extraLook = index + 1,
                                frutigerAero = true,
                                aquaLook = false,
                                ecoLook = false,
                            )
                        }
                    },
                    shape = SegmentedButtonDefaults.itemShape(index, subLooks.size),
                ) { Text(label, maxLines = 1) }
            }
        }
        Text(
            text = when (settings.extraLook) {
                1 -> "Frutiger Aurora: a night lake under the Vista Aurora sky. Curtains of light fall over dark mountains and pines that mirror in the water, silky bundles of glowing lines sweep across, shooting stars streak by and the colours drift between green, teal, blue and violet. Touch paints a moving aurora flare and a ripple; set Appearance to Light or Dark for either palette."
                2 -> "Metro: a flat vector garden. A flat sun and hills, drifting clouds, a row of flowers and vines swaying, rings, a halftone patch, stars, birds and butterflies. Pastel by day, black and neon blue at night. Touch grows a flower, and a second touch adds ripples around it. No gloss and no bubbles."
                3 -> "Dark Aero: a black glass hall. Glossy black cubes tumble over grey silk waves, searchlights sweep down onto a mirror floor with a cyan grid, motes drift up and glass bubbles float by. Touch sends a cyan shockwave and a spinning glass diamond; Light and Dark appearance both have tuned palettes."
                4 -> "Technozen: the lime-and-white futuristic room. A curved white wall, a round window with rising bubbles, a glossy floor with a swaying potted plant, a glass globe turning, round lamps, drifting cubes and green butterflies. Touch pops little cubes and sends a soft pulse through the globe. Deep green at night."
                else -> when (lookIndex) {
                    1 -> "Frutiger Aero (with a touch of Windows 7): a glossy blue-to-aqua sky with sun rays and a rising burst of light, drifting clouds, seven big glass bubbles you can pop by tapping the background, twinkling sparkles, glass panels with a diagonal glare and a floating glass tab bar with a glossy Home orb."
                    2 -> "Frutiger Aqua: an underwater world with shafts of sunlight and a faint rainbow, a dolphin and tropical fish swimming by, swaying seaweed, rising bubbles and the seven glass bubbles."
                    3 -> "Frutiger Eco: a bright sky over rolling green hills, wind turbines turning, leaves drifting down, glass dew-drop bubbles and a skyline on the horizon."
                    else -> "Classic: the app's own plain look, with the colours chosen below."
                }
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
        )
        val bubblesAvailable = lookIndex != 0 && settings.extraLook != 2
        SettingAnchor("appearance.bubbles") {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Background bubbles", style = MaterialTheme.typography.bodyMedium)
                listOf("Off", "Calm", "Classic").forEachIndexed { i, label ->
                    FilterChip(
                        selected = settings.bubbleLook == i,
                        enabled = bubblesAvailable,
                        onClick = { store.update { it.copy(bubbleLook = i) } },
                        label = { Text(label, maxLines = 1) },
                    )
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
                info = "A small circled button that follows you at the bottom left of the screen. Tap it and every other button, the lists and the tab bar slide away so only the background is left; the circle then shows a line, and tapping the line brings everything back. With a bubble look the bubbles can be popped too. Clear mode works with every look; the minigames stay separate.",
                onCheckedChange = { on -> store.update { it.copy(cleanScreenButton = on) } },
            )
            // Clear mode can also be started from here, whatever the button switch says: the way back
            // (the line at the bottom left) is always shown while Clear mode is on.
            SettingsLinkRow("Enter Clear mode now") {
                BeatBubbles.gameEnabled = false
                UiReveal.cleanScreen = true
            }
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
    SettingAnchor("appearance.vibe_follows_album") {
        SettingsSwitchRow(
            label = stringResource(R.string.settings_vibe_follows_album),
            checked = settings.vibeFollowsAlbum,
            info = "While a song plays, the whole app takes the look that suits its album: Aqua for ambient and chill, Eco for folk and acoustic, Aurora for classical and jazz, Metro for hip-hop and soul, Dark Aero for rock and metal, Technozen for electronic and Aero for pop. An album with no clear genre always gets the same look. The look you chose above is never changed: it comes back when this is off or nothing is playing, and a look you pick by hand while a song plays stays until the album changes.",
            onCheckedChange = { on -> store.update { it.copy(vibeFollowsAlbum = on) } },
        )
    }
    SettingAnchor("appearance.bubble_notes") {
        SettingsSwitchRow(
            label = stringResource(R.string.settings_bubble_notes),
            checked = settings.bubbleNotes,
            info = "A glass bubble drops in from the top, stretches into a capsule with the cover and the name, and pops when a new song starts. Tap it to open Now Playing. It stays away from Now Playing, the minigames, Clear mode and the start-up transition.",
            onCheckedChange = { on -> store.update { it.copy(bubbleNotes = on) } },
        )
        SettingsSwitchRow(
            label = "Announce new songs",
            checked = settings.bubbleNotesSong,
            enabled = settings.bubbleNotes,
            onCheckedChange = { on -> store.update { it.copy(bubbleNotesSong = on) } },
        )
        SettingsSwitchRow(
            label = "Announce vibe changes",
            checked = settings.bubbleNotesVibe,
            enabled = settings.bubbleNotes && settings.vibeFollowsAlbum,
            info = "When the album brings another look, a second bubble names the new vibe and a ring of light spreads over the screen. Needs \"Vibe follows the album\".",
            onCheckedChange = { on -> store.update { it.copy(bubbleNotesVibe = on) } },
        )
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
        Text(
            text = "Sound effects volume: ${settings.uiSoundsVolume}%",
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Slider(
            value = settings.uiSoundsVolume.toFloat(),
            onValueChange = { value -> store.update { it.copy(uiSoundsVolume = value.roundToInt().coerceIn(0, 100)) } },
            valueRange = 0f..100f,
            enabled = settings.uiSounds,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        SettingsSwitchRow(
            label = "Vibration feedback",
            checked = settings.haptics,
            onCheckedChange = { on -> store.update { it.copy(haptics = on) } },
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
    SettingAnchor("appearance.papyrus") {
        SettingsSwitchRow(
            label = "Papyrus font",
            checked = settings.usePapyrus,
            info = "Uses the Papyrus font throughout the interface. Switch it off to return to the standard font.",
            onCheckedChange = { on -> store.update { it.copy(usePapyrus = on) } },
        )
    }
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
    }
}

/** A small heading that groups the settings under it. */
@Composable
private fun SettingsGroupLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 2.dp),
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

    SettingsCategoryRow(
        icon = AppIcons.Language,
        // Also says "Language" in English, so it can be found in a language you can't read.
        title = stringResource(R.string.settings_language).let { name -> if (name == "Language") name else "$name · Language" },
        summary = current?.let(AppLanguage::nativeName) ?: systemName,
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

/** Small, horizontally scrollable choices used by the ported website settings. */
@Composable
internal fun SettingsChoiceChips(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = selected == value,
                onClick = { onSelect(value) },
                label = { Text(label) },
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

    val locked = !settings.analysisCompleted
    if (locked) {
        Text(
            text = stringResource(R.string.smart_locked),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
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
    SettingAnchor("smart.spread_artists") {
        SettingsSwitchRow(
            label = stringResource(R.string.setting_spread_artists),
            info = stringResource(R.string.setting_spread_artists_info),
            checked = settings.spreadArtists,
            onCheckedChange = { enabled -> store.update { it.copy(spreadArtists = enabled) } },
        )
    }
    Text(
        text = stringResource(R.string.smart_options_footer),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp),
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
    SettingAnchor("wallpaper.fit") {
        Text(stringResource(R.string.setting_wallpaper_fit), modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        SettingsChoiceChips(
            listOf("fill" to stringResource(R.string.setting_fill), "fit" to stringResource(R.string.setting_fit), "zoom" to stringResource(R.string.setting_zoom)),
            settings.wallpaperFit,
        ) { value -> store.update { it.copy(wallpaperFit = value) } }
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

    SettingAnchor("lyrics.size") {
        Text(stringResource(R.string.setting_lyrics_size), modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        SettingsChoiceChips(
            listOf("0" to stringResource(R.string.setting_small), "1" to stringResource(R.string.setting_medium), "2" to stringResource(R.string.setting_large)),
            settings.lyricsSize.toString(),
        ) { value -> store.update { it.copy(lyricsSize = value.toInt()) } }
    }
    SettingAnchor("lyrics.lock_screen") {
        SettingsSwitchRow(
            label = stringResource(R.string.settings_lyrics_lock_screen),
            info = stringResource(R.string.settings_lyrics_lock_screen_explanation),
            checked = settings.lyricsOnNowPlaying,
            onCheckedChange = { on -> store.update { it.copy(lyricsOnNowPlaying = on) } },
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
        Icon(AppIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
        // The label (with its (i) right after it) takes all the room the switch doesn't,
        // so every switch lines up at the end and labels only wrap when they must.
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f, fill = info == null),
            )
            if (info != null) InfoButton(info, title = label)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}
