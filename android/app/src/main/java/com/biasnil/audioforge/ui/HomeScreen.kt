package com.biasnil.audioforge.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.R
import com.biasnil.audioforge.data.HomeSections
import com.biasnil.audioforge.data.Track
import com.biasnil.audioforge.data.TrackGroup
import com.biasnil.audioforge.data.albumArtist
import com.biasnil.audioforge.data.formatTime
import com.biasnil.audioforge.data.homeSections

private const val COLLAGE_CELL_DP = 76
private const val ROW_COVER_DP = 112

/**
 * Home, in the spirit of Symfonium's: what you played last, what to pick up again, quick
 * shortcuts, new / forgotten / random albums, and your most played albums and songs. The
 * lists are worked out on a background thread and only drawn as they scroll into view.
 */
@Composable
fun HomeScreen(
    tabs: List<LibraryTab>,
    onOpen: (LibraryTab) -> Unit,
    onOpenPage: (Page) -> Unit,
    onShuffleAll: () -> Unit,
    onRequestAudioPermission: () -> Unit,
) {
    val container = LocalAppContainer.current
    val tracks by container.library.tracks.collectAsStateWithLifecycle()
    val groups by container.library.groups.collectAsStateWithLifecycle()
    val stats by container.songData.stats.collectAsStateWithLifecycle()
    // Changes only when the shuffle button is tapped, so the random lists stay put while you scroll.
    var seed by rememberSaveable { mutableStateOf(System.nanoTime()) }

    val sections = rememberInBackground(groups.albums, tracks, stats, seed, debounceMs = 400) {
        homeSections(groups.albums, tracks, stats, System.currentTimeMillis(), seed)
    }

    Column(Modifier.fillMaxSize()) {
        TabHeader("Home") {
            IconButton(onClick = { seed = System.nanoTime() }) {
                Icon(AppIcons.Refresh, contentDescription = "Refresh suggestions")
            }
            IconButton(onClick = { onOpen(LibraryTab.Songs) }) {
                Icon(AppIcons.Search, contentDescription = stringResource(LibraryTab.Songs.title))
            }
            IconButton(onClick = { onOpen(LibraryTab.Settings) }) {
                Icon(AppIcons.Settings, contentDescription = stringResource(LibraryTab.Settings.title))
            }
        }
        if (tracks.isEmpty() && (groups.ready || sections != null)) {
            LibraryEmptyState(onRequestAudioPermission)
            return@Column
        }
        val data = sections ?: HomeSections()
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (data.lastPlayed.isNotEmpty()) {
                item(key = "lastPlayed") {
                    Column {
                        SectionTitle("Last played albums")
                        AlbumCollage(data.lastPlayed, onOpenPage)
                    }
                }
            }
            if (data.continueListening.isNotEmpty()) {
                item(key = "continue") {
                    Column {
                        SectionTitle("Continue album listening", big = false)
                        AlbumRow(data.continueListening, onOpenPage, withText = false)
                    }
                }
            }
            item(key = "shortcuts") {
                Shortcuts(tabs, onOpen, onShuffleAll)
            }
            if (data.recentlyAdded.isNotEmpty()) {
                item(key = "recent") {
                    Column {
                        SectionTitle("Recently added albums")
                        AlbumRow(data.recentlyAdded, onOpenPage)
                    }
                }
            }
            if (data.rediscover.isNotEmpty()) {
                item(key = "rediscover") {
                    Column {
                        SectionTitle("Rediscover albums")
                        AlbumRow(data.rediscover, onOpenPage, withText = false)
                    }
                }
            }
            if (data.random.isNotEmpty()) {
                item(key = "random") {
                    Column {
                        SectionTitle("Random albums", big = false)
                        AlbumRow(data.random, onOpenPage, withText = false)
                    }
                }
            }
            if (data.mostPlayedAlbums.isNotEmpty()) {
                item(key = "mostAlbums") {
                    Column {
                        SectionTitle("Most played albums")
                        AlbumCollage(data.mostPlayedAlbums, onOpenPage)
                    }
                }
            }
            if (data.mostPlayedSongs.isNotEmpty()) {
                item(key = "mostSongsTitle") { SectionTitle("Most played songs", big = false) }
                items(data.mostPlayedSongs.size, key = { "song:" + data.mostPlayedSongs[it].uri }) { index ->
                    MostPlayedSongRow(data.mostPlayedSongs, index)
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String, big: Boolean = true) {
    Text(
        text = text,
        style = if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
    )
}

/** Two rows of small covers that scroll sideways (Symfonium's "Last played" grid). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumCollage(albums: List<TrackGroup>, onOpenPage: (Page) -> Unit) {
    val trackActions = LocalTrackActions.current
    LazyHorizontalGrid(
        rows = GridCells.Fixed(2),
        modifier = Modifier
            .fillMaxWidth()
            .height((COLLAGE_CELL_DP * 2 + 8).dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(albums, key = { it.name }) { album ->
            CoverImage(
                track = coverTrackOf(album),
                decodeSize = COLLAGE_CELL_DP.dp,
                cornerRadius = 8.dp,
                modifier = Modifier
                    .size(COLLAGE_CELL_DP.dp)
                    .combinedClickable(
                        onClick = { onOpenPage(Page.AlbumDetail(album.name)) },
                        onLongClick = { trackActions.showGroupMenu(album.name, album.tracks) },
                    ),
            )
        }
    }
}

/** One row of covers that scrolls sideways, with the album and artist under each (optional). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumRow(albums: List<TrackGroup>, onOpenPage: (Page) -> Unit, withText: Boolean = true) {
    val trackActions = LocalTrackActions.current
    val unknownArtist = stringResource(R.string.unknown_artist)
    val variousArtists = stringResource(R.string.various_artists)
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(albums, key = { it.name }) { album ->
            val artist = when (val a = albumArtist(album)) {
                null -> unknownArtist
                "" -> variousArtists
                else -> a
            }
            Column(
                Modifier
                    .width(ROW_COVER_DP.dp)
                    .combinedClickable(
                        onClick = { onOpenPage(Page.AlbumDetail(album.name)) },
                        onLongClick = { trackActions.showGroupMenu(album.name, album.tracks) },
                    ),
            ) {
                CoverImage(
                    track = coverTrackOf(album),
                    decodeSize = ROW_COVER_DP.dp,
                    cornerRadius = 10.dp,
                    modifier = Modifier.size(ROW_COVER_DP.dp),
                )
                if (withText) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = album.name,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = artist,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Rounded shortcut tiles, four across: shuffle everything, then the library's sections. */
@Composable
private fun Shortcuts(tabs: List<LibraryTab>, onOpen: (LibraryTab) -> Unit, onShuffleAll: () -> Unit) {
    val wanted = listOf(
        LibraryTab.Songs, LibraryTab.Albums, LibraryTab.Artists, LibraryTab.Playlists,
        LibraryTab.Genres, LibraryTab.Folders, LibraryTab.Podcasts, LibraryTab.Radio,
    ).filter { it in tabs }.take(7)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val labels = wanted.map { stringResource(it.title) }
        val tiles = buildList<Triple<ImageVector, String, () -> Unit>> {
            add(Triple(AppIcons.Shuffle, "Shuffle", onShuffleAll))
            wanted.forEachIndexed { i, tab -> add(Triple(tab.icon, labels[i], { onOpen(tab) })) }
        }
        tiles.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (icon, label, action) ->
                    ShortcutTile(icon, label, action, Modifier.weight(1f))
                }
                // Keeps the tiles of a short last row the same size as the others.
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ShortcutTile(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .height(72.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A compact song row: cover, title, "artist · year", and the length on the right. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MostPlayedSongRow(songs: List<Track>, index: Int) {
    val playback = LocalAppContainer.current.playback
    val trackActions = LocalTrackActions.current
    val track = songs[index]
    val subtitle = listOf(track.artist, track.year.takeIf { it > 0 }?.toString().orEmpty())
        .filter { it.isNotEmpty() }
        .joinToString(" · ")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { playback.playQueue(songs, index, from = "Most played songs") },
                onLongClick = { trackActions.showMenu(track) },
            )
            .padding(horizontal = 16.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverImage(track, decodeSize = 44.dp, cornerRadius = 6.dp, modifier = Modifier.size(44.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            formatTime(track.durationMs),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Whose cover stands for an album: a song from an added folder with a cover file, else the first song. */
private fun coverTrackOf(album: TrackGroup): Track =
    album.tracks.firstOrNull { it.folderCoverUri != null } ?: album.tracks.first()
