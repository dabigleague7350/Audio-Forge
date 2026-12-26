package com.biasnil.audioforge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.biasnil.audioforge.data.BandcampSearch
import com.biasnil.audioforge.data.BandcampTrack
import com.biasnil.audioforge.data.ShowcaseSearchRepository
import com.biasnil.audioforge.data.ShowcaseVideo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Track Fusion's in-app song search: one button, with the matches listed right here. Nothing opens a
 * website or another app. Matches may include covers or alternate recordings.
 */
@Composable
fun SourceLinkButtons(artist: String, title: String, modifier: Modifier = Modifier, album: String = "", showNote: Boolean = true) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    var results by remember(title, artist) { mutableStateOf<List<com.biasnil.audioforge.data.FoundInfo>?>(null) }
    var loading by remember(title, artist) { mutableStateOf(false) }
    var error by remember(title, artist) { mutableStateOf<String?>(null) }
    var videos by remember(title, artist) { mutableStateOf<List<ShowcaseVideo>>(emptyList()) }
    var bandcamp by remember(title, artist) { mutableStateOf<List<BandcampTrack>>(emptyList()) }
    var listed by remember(title, artist) { mutableStateOf<List<String>>(emptyList()) }
    var checkingListed by remember(title, artist) { mutableStateOf(false) }
    var searchJob by remember(title, artist) { mutableStateOf<Job?>(null) }
    var tab by remember(title, artist) { mutableStateOf(0) } // 0 catalogues, 1 YouTube, 2 Bandcamp

    DisposableEffect(title, artist) {
        onDispose { searchJob?.cancel() }
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        if (showNote) Text(
            text = "Matches from the music catalogues, YouTube and Bandcamp show up here. Some may be covers or other versions.",
            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
        )
        fun searchHere() {
            searchJob?.cancel()
            loading = true
            error = null
            results = null
            videos = emptyList()
            bandcamp = emptyList()
            listed = emptyList()
            checkingListed = false
            searchJob = scope.launch {
                try {
                    coroutineScope {
                        // YouTube and Bandcamp are asked alongside the catalogues; one failing just leaves its tab empty.
                        val query = "$artist $title".trim()
                        val youtube = async { quietly { ShowcaseSearchRepository.searchYoutube(query, 8) } }
                        val camp = async { quietly { BandcampSearch.search(query, 8) } }
                        val catalogues = try {
                            Result.success(container.metadata.searchSongs(title, artist, album))
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Result.failure(e)
                        }
                        videos = youtube.await()
                        bandcamp = camp.await()
                        // Only report a failure when nothing at all came back.
                        if (videos.isEmpty() && bandcamp.isEmpty()) catalogues.getOrThrow()
                        val found = catalogues.getOrDefault(emptyList())
                        tab = when {
                            found.isNotEmpty() -> 0
                            videos.isNotEmpty() -> 1
                            bandcamp.isNotEmpty() -> 2
                            else -> 0
                        }
                        results = found
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = e.message ?: "Music search failed."
                } finally {
                    loading = false
                }
                // Slower (MusicBrainz is rate limited), so it fills in after the results are up.
                if (results != null && artist.isNotBlank()) {
                    checkingListed = true
                    try {
                        listed = quietly { container.metadata.listedOn(title, artist) }
                    } finally {
                        checkingListed = false
                    }
                }
            }
        }

        OutlinedButton(
            enabled = title.isNotBlank() && !loading,
            onClick = { searchHere() },
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(9.dp))
            }
            Text(if (loading) "Searching…" else "Search")
        }

        error?.let {
            Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.error,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
        }
        results?.let { matches ->
            SettingsSegments(
                options = listOf("Catalogues (${matches.size})", "YouTube (${videos.size})", "Bandcamp (${bandcamp.size})"),
                selected = tab,
                onSelect = { tab = it },
            )
            if (checkingListed) Text("Checking streaming services on MusicBrainz…",
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
            else if (listed.isNotEmpty()) Text("MusicBrainz also lists this song on ${listed.joinToString(", ")}.",
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
            if (tab == 1) {
                SimpleResults(
                    videos.map { it.title to listOf(it.channel, it.duration).filter { part -> part.isNotBlank() }.joinToString(" · ") },
                    none = "No YouTube results for this search.",
                )
            } else if (tab == 2) {
                SimpleResults(
                    bandcamp.map { it.title to listOf(it.artist, it.album).filter { part -> part.isNotBlank() }.joinToString(" · ") },
                    none = "No Bandcamp results for this search.",
                )
            } else if (matches.isEmpty()) {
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
                            Text(match.source, color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        }
    }
}

/** A side search: if it fails, only its own part stays empty. */
private suspend fun <T> quietly(block: suspend () -> List<T>): List<T> = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    emptyList()
}

/** A scrolling list of (title, detail) cards. */
@Composable
private fun SimpleResults(items: List<Pair<String, String>>, none: String) {
    val colors = androidx.compose.material3.MaterialTheme.colorScheme
    val type = androidx.compose.material3.MaterialTheme.typography
    if (items.isEmpty()) {
        Text(none, color = colors.onSurfaceVariant, style = type.bodySmall)
        return
    }
    Column(
        Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        items.forEach { (title, detail) ->
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(15.dp))
                    .background(colors.surfaceVariant.copy(alpha = 0.58f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(title, fontWeight = FontWeight.SemiBold, color = colors.onSurface, maxLines = 2)
                if (detail.isNotBlank()) Text(detail, color = colors.onSurfaceVariant, style = type.bodySmall)
            }
        }
    }
}
