package com.biasnil.audioforge.ui

import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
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
    // The labels take a readable ink instead of the accent: accent-on-scenery was invisible on Aqua and Aero.
    val ink = readableInk()
    ScrollableTabRow(selectedTabIndex = selected, containerColor = Color.Transparent, contentColor = ink, edgePadding = 12.dp) {
        labels.forEachIndexed { i, label ->
            Tab(
                selected = i == selected,
                onClick = { onSelect(i) },
                selectedContentColor = ink,
                unselectedContentColor = ink.copy(alpha = 0.72f),
                text = { Text(label, maxLines = 1, softWrap = false) },
            )
        }
    }
}
