package com.biasnil.audioforge.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The long settings pages are cut into tabs; only the chosen tab is built. */
internal val LocalSettingsTab = compositionLocalOf { 0 }

@Composable
internal fun OnTab(index: Int, content: @Composable () -> Unit) {
    if (LocalSettingsTab.current == index) content()
}

internal fun settingsTabs(section: SettingsSection): List<String> = when (section) {
    SettingsSection.Appearance -> listOf("Theme", "Special themes", "Text & rows")
    SettingsSection.Playback -> listOf("Playback", "Speed & screen", "Smart options")
    else -> emptyList()
}

/** The tab holding the setting a search result points at. */
internal fun settingsTabFor(focus: String?): Int = when (focus) {
    "appearance.look", "appearance.bubbles", "appearance.clear_mode", "appearance.clean_lyrics",
    "appearance.sky_tint", "appearance.ui_sounds", "appearance.cover_colours", "appearance.colourful_background",
    "playback.slowed_reverb", "playback.keep_screen_on", "extras.home_beat", "extras.home_browse" -> 1
    "appearance.strip_track_numbers", "appearance.track_numbers", "appearance.row_size",
    "appearance.home_beat", "appearance.home_browse" -> 2
    else -> 0
}

@Composable
internal fun SettingsTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    // All tabs in one pill track, on a fill of its own so the scenery can't swallow the words.
    SettingsSegments(labels, selected, onSelect, Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
}
