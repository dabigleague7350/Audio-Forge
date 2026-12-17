package com.biasnil.audioforge.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.R
import com.biasnil.audioforge.data.Track
import com.biasnil.audioforge.data.TrackGroup
import com.biasnil.audioforge.data.searchTracks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private class SearchResults(
    val albums: List<TrackGroup>,
    val artists: List<TrackGroup>,
    val songs: List<Track>,
)

private const val MAX_GROUP_RESULTS = 8
private const val MAX_SONG_RESULTS = 300

/**
 * Home's search: one box that looks through songs, albums and artists at once (the Songs
 * tab keeps its own search). Opens with the keyboard up.
 */
@Composable
fun SearchPage(onBack: () -> Unit, onOpenPage: (Page) -> Unit) {
    val container = LocalAppContainer.current
    val trackActions = LocalTrackActions.current
    val groups by container.library.groups.collectAsStateWithLifecycle()
    val playback by container.playback.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    // Words handed over by another app (Share, the system search box, the assistant) land in the box.
    LaunchedEffect(ExternalSearch.pending) {
        ExternalSearch.pending?.let { words -> query = words; ExternalSearch.pending = null }
    }

    val results by produceState<SearchResults?>(null, query, groups) {
        val needle = query.trim()
        if (needle.isEmpty()) {
            value = null
            return@produceState
        }
        delay(SEARCH_DELAY_MS)
        value = withContext(Dispatchers.Default) {
            SearchResults(
                albums = groups.albums.filter { it.name.contains(needle, ignoreCase = true) }.take(MAX_GROUP_RESULTS),
                artists = groups.artists.filter { it.name.contains(needle, ignoreCase = true) }.take(MAX_GROUP_RESULTS),
                songs = searchTracks(groups.byTitle, needle).take(MAX_SONG_RESULTS),
            )
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(AppIcons.Back, contentDescription = stringResource(R.string.back))
            }
            SearchField(
                query = query,
                onQueryChange = { query = it },
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focus),
            )
        }
        val shown = results
        when {
            query.isBlank() -> Unit
            shown == null -> Unit // still searching
            shown.albums.isEmpty() && shown.artists.isEmpty() && shown.songs.isEmpty() -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    CenteredText(stringResource(R.string.search_no_results))
                }
            }
            else -> LazyColumn(Modifier.fillMaxSize()) {
                if (shown.artists.isNotEmpty()) {
                    item(key = "h-artists") { SearchHeader("Artists") }
                    items(shown.artists, key = { "artist:" + it.name }) { group ->
                        SearchGroupRow(
                            title = group.name.ifEmpty { stringResource(R.string.unknown_artist) },
                            count = group.tracks.size,
                            onClick = { onOpenPage(Page.ArtistDetail(group.name)) },
                        )
                    }
                }
                if (shown.albums.isNotEmpty()) {
                    item(key = "h-albums") { SearchHeader("Albums") }
                    items(shown.albums, key = { "album:" + it.name }) { group ->
                        SearchGroupRow(
                            title = group.name.ifEmpty { stringResource(R.string.unknown_album) },
                            count = group.tracks.size,
                            onClick = { onOpenPage(Page.AlbumDetail(group.name)) },
                        )
                    }
                }
                if (shown.songs.isNotEmpty()) {
                    item(key = "h-songs") { SearchHeader("Songs") }
                    items(shown.songs.size, key = { "song:" + shown.songs[it].uri }) { index ->
                        val track = shown.songs[index]
                        TrackRow(
                            track = track,
                            isCurrent = track.uri == playback.current?.uri,
                            onClick = { container.playback.playQueue(shown.songs, index, from = "Search") },
                            onLongClick = { trackActions.showMenu(track) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
    )
}

@Composable
private fun SearchGroupRow(title: String, count: Int, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            text = if (count == 1) "1 song" else "$count songs",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
