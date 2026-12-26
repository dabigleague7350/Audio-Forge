package com.biasnil.audioforge.ui

import org.junit.Assert.assertEquals
import androidx.compose.ui.graphics.Color
import org.junit.Test

class MorePageLayoutTest {
    @Test
    fun everyKnownDestinationHasAStableOrderAndNoDuplicatePosition() {
        val keys = listOf(
            "page-Playlists", "page-Folders", "page-Artists", "page-Genres", "page-Albums", "page-Songs",
            "page-Wallpapers", "page-Radio", "page-Audiobooks", "page-Podcasts", "page-Charts",
            "page-Equalizer", "page-Effects", "settings-appearance", "settings-playback",
            "settings-visualizer", "settings-library", "settings-tabs", "settings-extras", "settings-about", "language",
        )
        val positions = keys.map(MorePageLayout::orderIndex)
        assertEquals(keys.size, positions.toSet().size)
        assertEquals(keys.indices.toList(), positions.sorted())
    }

    @Test
    fun knownDestinationsStayInTheirIntendedSection() {
        assertEquals("library", MorePageLayout.sectionKey("page-Playlists"))
        assertEquals("discover", MorePageLayout.sectionKey("page-Wallpapers"))
        assertEquals("tools", MorePageLayout.sectionKey("page-Equalizer"))
        assertEquals("settings", MorePageLayout.sectionKey("settings-appearance"))
        assertEquals("settings", MorePageLayout.sectionKey("language"))
    }

    @Test
    fun destinationColorsAreStableAndUnknownKeysUseTheNeutralFallback() {
        assertEquals(Color(0xFF6D28D9), MorePageLayout.tintFor("page-Playlists"))
        assertEquals(Color(0xFF475569), MorePageLayout.tintFor("page-Folders"))
        assertEquals(Color(0xFF52677F), MorePageLayout.tintFor("page-FutureFeature"))
    }

    @Test
    fun sectionOrderIsExplicitAndUnknownDestinationsStayDeterministic() {
        assertEquals(listOf("library", "discover", "tools", "settings"), MorePageLayout.sectionOrder)
        assertEquals(Int.MAX_VALUE, MorePageLayout.orderIndex("page-FutureFeature"))
        assertEquals("discover", MorePageLayout.sectionKey("page-FutureFeature"))
    }
}
