package com.biasnil.audioforge.ui

import androidx.compose.ui.graphics.Color

/**
 * Stable presentation rules for the More page.
 *
 * Destination IDs are deliberately independent of localized labels and current grid positions.
 * This keeps ordering and color assignment predictable across searches, language changes and
 * recompositions. Unknown future destinations sort last and use the neutral fallback tint.
 */
internal object MorePageLayout {
    val sectionOrder: List<String> = listOf("library", "discover", "tools", "settings")

    private val destinationOrder: List<String> = listOf(
        // Your library: personal collections first, then ways to browse the collection.
        "page-Playlists",
        "page-Folders",
        "page-Artists",
        "page-Genres",
        "page-Albums",
        "page-Songs",
        // Discover: sources and longer-form listening.
        "page-Wallpapers",
        "page-Radio",
        "page-Audiobooks",
        "page-Podcasts",
        "page-Charts",
        "page-Games",
        "page-Stats",
        // Sound tools.
        "page-Equalizer",
        "page-Effects",
        // Settings destinations.
        "settings-appearance",
        "settings-playback",
        "settings-visualizer",
        "settings-library",
        "settings-tabs",
        "settings-extras",
        "settings-about",
        "language",
    )

    private val orderIndex = destinationOrder.withIndex().associate { it.value to it.index }

    fun orderIndex(key: String): Int = orderIndex[key] ?: Int.MAX_VALUE

    fun sectionKey(key: String): String = when {
        key == "language" || key.startsWith("settings-") -> "settings"
        key in setOf("page-Equalizer", "page-Effects") -> "tools"
        key in setOf("page-Playlists", "page-Folders", "page-Artists", "page-Genres", "page-Albums", "page-Songs") -> "library"
        else -> "discover"
    }

    fun sectionTitle(key: String): String = when (key) {
        "library" -> "Your library"
        "discover" -> "Discover"
        "tools" -> "Audio tools"
        "settings" -> "Settings"
        else -> "More"
    }

    fun tintFor(key: String): Color = when (key) {
        "page-Wallpapers" -> Color(0xFF0F766E)
        "page-Playlists" -> Color(0xFF6D28D9)
        "page-Radio" -> Color(0xFFB45309)
        "page-Podcasts" -> Color(0xFFBE185D)
        "page-Charts" -> Color(0xFF1D4ED8)
        "page-Audiobooks" -> Color(0xFF0E7490)
        "page-Games" -> Color(0xFFDB2777)
        "page-Stats" -> Color(0xFF15803D)
        "page-Equalizer" -> Color(0xFF4F46E5)
        "page-Effects" -> Color(0xFF9333EA)
        "page-Genres" -> Color(0xFF4D7C0F)
        "page-Artists" -> Color(0xFF9D174D)
        "page-Folders" -> Color(0xFF475569)
        "page-Albums" -> Color(0xFF0369A1)
        "page-Songs" -> Color(0xFFC2410C)
        "settings-appearance" -> Color(0xFF7C3AED)
        "settings-playback" -> Color(0xFF047857)
        "settings-visualizer" -> Color(0xFF0F5E8C)
        "settings-library" -> Color(0xFF334155)
        "settings-tabs" -> Color(0xFFA16207)
        "settings-extras" -> Color(0xFF9F1239)
        "settings-about" -> Color(0xFF64748B)
        "language" -> Color(0xFF1E40AF)
        else -> Color(0xFF52677F)
    }
}
