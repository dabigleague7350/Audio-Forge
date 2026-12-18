package com.biasnil.audioforge.ui

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import com.biasnil.audioforge.R

/**
 * The iOS app's tabs, in the same order. The bottom bar shows five; with
 * more visible, the fifth is "More", listing the rest. [hideable] ones can
 * be turned off in Settings > Visible tabs.
 */
enum class LibraryTab(@StringRes val title: Int, val icon: ImageVector, val hideable: Boolean = true) {
    Songs(R.string.tab_songs, AppIcons.MusicNote, hideable = false),
    Albums(R.string.tab_albums, AppIcons.Album),
    Artists(R.string.tab_artists, AppIcons.Mic),
    Genres(R.string.tab_genres, AppIcons.Genre),
    Folders(R.string.tab_folders, AppIcons.Folder),
    Playlists(R.string.tab_playlists, AppIcons.QueueMusic),
    Podcasts(R.string.tab_podcasts, AppIcons.Podcast),
    Audiobooks(R.string.tab_audiobooks, AppIcons.Book),
    Radio(R.string.tab_radio, AppIcons.Radio),
    /** Apple's music charts by country (new in 1.4.4, so it starts in More). */
    Charts(R.string.tab_charts, AppIcons.TrendingUp),
    Equalizer(R.string.tab_equalizer, AppIcons.Equalizer),
    Effects(R.string.effects, AppIcons.SurroundSound),
    Wallpapers(R.string.tab_wallpapers, AppIcons.Movie),
    Settings(R.string.tab_settings, AppIcons.Settings, hideable = false),
}

/** The hidden tabs that can be hidden (Songs and Settings always show somewhere). */
fun hiddenTabNames(hiddenTabs: Set<String>): Set<String> =
    LibraryTab.entries.filter { it.hideable && it.name in hiddenTabs }.map { it.name }.toSet()

/** Podcasts and Charts were taken out of the app's menus; the entries stay only so old saved settings still load. */
val RETIRED_TABS: Set<LibraryTab> = setOf(LibraryTab.Podcasts, LibraryTab.Charts)

/**
 * The names of every tab that is still part of the app (what the tab bar and More are built from).
 *
 * Round 9: Genres is no longer one of the four tabs the bar starts with. It is a browsing page, and
 * Home already carries genre chips and Songs can be grouped by genre, so it moved just past Playlists:
 * it is one tap away in More, and the bar opens with Songs, Albums, Artists and Playlists instead.
 */
fun activeTabNames(): List<String> {
    val names = LibraryTab.entries.filter { it !in RETIRED_TABS }.map { it.name }
    if (GENRES !in names) return names
    val without = names.filter { it != GENRES }
    return without.take(4) + GENRES + without.drop(4)
}

/** Genres' enum name, kept in one place for [activeTabNames]. */
private const val GENRES = "Genres"
