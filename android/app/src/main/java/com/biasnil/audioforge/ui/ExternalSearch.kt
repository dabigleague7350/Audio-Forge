package com.biasnil.audioforge.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * A search another app hands to Track Fusion.
 *
 * Android apps can send text to each other: the Share sheet (Share -> Track Fusion), the system
 * search box, the "select text -> Process text" menu, and the assistant's
 * `MEDIA_PLAY_FROM_SEARCH` ("play Bohemian Rhapsody on Track Fusion"). Each of those arrives as an
 * Intent; MainActivity puts the words here, the app opens Search and the box is already filled in
 * with them, with the library's matches underneath.
 */
object ExternalSearch {
    /** Set when a file from another app starts playing: the app then opens Now Playing. */
    var showNowPlaying by mutableStateOf(false)

    /** The words to search for, waiting to be picked up by the Search page (null when nothing waits). */
    var pending by mutableStateOf<String?>(null)

    /**
     * Hands a query over: the first line that has anything in it (a share is often "Title" and then a
     * link or a paragraph), trimmed and capped, so a shared document can't flood the box.
     */
    fun hand(query: String?) {
        val line = query?.lineSequence()?.map { it.trim() }?.firstOrNull { it.isNotEmpty() } ?: return
        pending = line.take(120)
    }
}
