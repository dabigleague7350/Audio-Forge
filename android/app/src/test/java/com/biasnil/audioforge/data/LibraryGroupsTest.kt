package com.biasnil.audioforge.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryGroupsTest {

    private fun song(title: String, artist: String, album: String, genre: String = "") =
        Track(uri = "$artist/$album/$title", title = title, artist = artist, album = album, genre = genre)

    @Test
    fun groupsEverythingOnce() {
        val songs = listOf(
            song("b song", "Queen", "Jazz", "Rock"),
            song("A song", "queen", "Jazz", "Rock"),
            song("C song", "ABBA", "Arrival", "Pop"),
            song("d song", "", "", ""),
        )
        val groups = libraryGroups(songs)
        assertTrue(groups.ready)
        assertEquals(listOf("A song", "b song", "C song", "d song"), groups.byTitle.map { it.title })
        // A-Z ignoring case, the unknown ("") group last.
        assertEquals(listOf("Arrival", "Jazz", ""), groups.albums.map { it.name })
        assertEquals(listOf("Pop", "Rock", ""), groups.genres.map { it.name })
        assertEquals(2, groups.albums.first { it.name == "Jazz" }.tracks.size)
    }

    @Test
    fun splitsCollaborativeArtistTagsIntoSeparateGroups() {
        val collaboration = song("Track", "Artist One, Artist Two; Artist Three", "Album")
        val single = song("Solo", "Artist Two", "Second Album")
        val artists = artistGroups(listOf(collaboration, single))
        assertEquals(listOf("Artist One", "Artist Three", "Artist Two"), artists.map { it.name })
        assertEquals(listOf("Track"), tracksByArtist(listOf(collaboration, single), "Artist One").map { it.title })
        assertEquals(listOf("Solo", "Track"), tracksByArtist(listOf(collaboration, single), "Artist Two").map { it.title }.sorted())
        assertEquals(3, libraryStats(listOf(collaboration, single)).artists)
    }

    @Test
    fun notReadyBeforeTheFirstResult() {
        assertFalse(LibraryGroups().ready)
    }
}
