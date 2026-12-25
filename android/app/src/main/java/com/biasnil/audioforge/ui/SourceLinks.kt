package com.biasnil.audioforge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Services that can be searched for a song, by name and search address. */
private val SEARCH_SERVICES = listOf(
    "Apple Music" to "https://music.apple.com/search?term=",
    "Spotify" to "https://open.spotify.com/search/",
    "YouTube Music" to "https://music.youtube.com/search?q=",
    "Amazon Music" to "https://music.amazon.com/search/",
    "Deezer" to "https://www.deezer.com/search/",
    "SoundCloud" to "https://soundcloud.com/search?q=",
    "Bandcamp" to "https://bandcamp.com/search?q=",
)

/**
 * Track Fusion's in-app song discovery tool. It displays possible catalogue results here; they may
 * include covers or alternate recordings, so they are suggestions rather than verified matches.
 */
@Composable
fun SourceLinkButtons(artist: String, title: String, modifier: Modifier = Modifier, album: String = "", showNote: Boolean = true) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    var results by remember(title, artist) { mutableStateOf<List<com.biasnil.audioforge.data.FoundInfo>?>(null) }
    var loading by remember(title, artist) { mutableStateOf(false) }
    var error by remember(title, artist) { mutableStateOf<String?>(null) }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        if (showNote) Text(
            text = "Search Apple Music, Deezer and MusicBrainz. Results are suggestions and may include covers or alternate recordings; check the details before opening.",
            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
        )
        fun searchHere() {
            loading = true
            error = null
            results = null
            scope.launch {
                try {
                    results = container.metadata.searchSongs(title, artist, album)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = e.message ?: "Music search failed."
                } finally {
                    loading = false
                }
            }
        }

        // One button for every way of finding the song: matches listed here, or a search on a service itself.
        var menuOpen by remember { mutableStateOf(false) }
        Box(Modifier.fillMaxWidth()) {
            OutlinedButton(
                enabled = title.isNotBlank(),
                onClick = { menuOpen = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (loading) {
                    CircularProgressIndicator(Modifier.width(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(9.dp))
                }
                Text(if (loading) "Searching catalogues…" else "Find this song  ▾")
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Show matches here") },
                    enabled = !loading,
                    onClick = {
                        menuOpen = false
                        searchHere()
                    },
                )
                HorizontalDivider()
                // The same words searched on the service itself: no matching needed, so nothing is missed by it.
                val query = android.net.Uri.encode("$artist $title".trim())
                SEARCH_SERVICES.forEach { (name, address) ->
                    DropdownMenuItem(
                        text = { Text(name) },
                        onClick = {
                            menuOpen = false
                            InAppBrowser.open(address + query)
                        },
                    )
                }
            }
        }

        error?.let {
            Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.error,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
        }
        results?.let { matches ->
            if (matches.isEmpty()) {
                Text("No catalogue matches were found for this title and artist.",
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
            } else {
                fun key(v: String) = v.lowercase().filter { it.isLetterOrDigit() }
                val wanted = key(artist)
                val sameArtist = matches.filter { m ->
                    val found = key(m.artist)
                    wanted.isNotEmpty() && found.isNotEmpty() && (found.contains(wanted) || wanted.contains(found))
                }
                val ordered = sameArtist.sortedByDescending { key(it.title) == key(title) } + (matches - sameArtist.toSet()).sortedBy { if (it.year > 0) it.year else Int.MAX_VALUE }
                Text(
                    if (sameArtist.isEmpty()) "${matches.size} results, none by $artist: these are likely covers or other versions"
                    else "${sameArtist.size} by $artist, ${matches.size - sameArtist.size} covers or other versions",
                    fontWeight = FontWeight.Bold,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface)
                Column(
                    Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    ordered.forEach { match ->
                        Column(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(15.dp))
                                .background(androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(match.title, fontWeight = FontWeight.SemiBold,
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                                maxLines = 2)
                            if (match !in sameArtist) Text("Different artist: likely a cover or another version",
                                color = androidx.compose.material3.MaterialTheme.colorScheme.error,
                                style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
                            Text(match.artist.ifEmpty { "Unknown artist" },
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                                style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                            val details = listOfNotNull(
                                match.album.takeIf { it.isNotBlank() },
                                match.genre.takeIf { it.isNotBlank() },
                                match.year.takeIf { it > 0 }?.toString(),
                            ).joinToString(" · ")
                            if (details.isNotBlank()) Text(details,
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                                style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(match.source, color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(top = 4.dp))
                                if (!match.resourceUrl.isNullOrBlank()) {
                                    OutlinedButton(
                                        onClick = { InAppBrowser.open(match.resourceUrl!!) },
                                    ) { Text("Open result") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
