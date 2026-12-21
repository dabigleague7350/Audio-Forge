package com.biasnil.audioforge.ui

import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import com.biasnil.audioforge.R
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import com.biasnil.audioforge.playback.SleepTimer
import androidx.compose.ui.platform.LocalContext
import com.biasnil.audioforge.data.HomeSections
import com.biasnil.audioforge.data.Track
import com.biasnil.audioforge.data.TrackGroup
import com.biasnil.audioforge.data.albumArtist
import com.biasnil.audioforge.data.formatTime
import com.biasnil.audioforge.data.homeSections

/** Every album, song and artist cover on Home is this wide, and the text box under an album this high. */
private const val ROW_COVER_DP = 148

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
    val playbackState by container.playback.state.collectAsStateWithLifecycle()
    val cleanScreenButton by remember { container.store.settings.map { it.cleanScreenButton }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = true)
    val glassLook = LocalAeroStyle.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    // Changes only when the shuffle button is tapped, so the random lists stay put while you scroll.
    var seed by rememberSaveable { mutableStateOf(System.nanoTime()) }

    val sections = rememberInBackground(groups.albums, groups.artists, groups.genres, tracks, stats, seed, debounceMs = 400) {
        homeSections(
            groups.albums, tracks, stats, System.currentTimeMillis(), seed,
            artists = groups.artists, genres = groups.genres,
        )
    }

    // The suggestions are reshuffled every time Home is opened (from another tab or from Settings),
    // so there is no refresh button to remember.
    LaunchedEffect(Unit) { seed = System.nanoTime() }

    Column(Modifier.fillMaxSize()) {
        // The Clear button is now a small circle that floats at the bottom left of every page (see CleanScreen.kt).
        TabHeader("Home", icon = AppIcons.Home, centerTitle = true)
        if (tracks.isEmpty() && (groups.ready || sections != null)) {
            LibraryEmptyState(onRequestAudioPermission)
            return@Column
        }
        val data = sections ?: HomeSections()
        // Home is one continuous listening feed; the mascot and player card stay close to the top.
        // Home is one masonry: the wide cards (greeting, player, shortcuts, artists) run the full width,
        // and every album and song in between is its own tile of its own height, so the two columns
        // stagger and each new tile drops into whichever column is shorter.
        val gridState = androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState()
        val full = StaggeredGridItemSpan.FullLine
        Box(Modifier.weight(1f)) {
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(2),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = HOME_EDGE, end = HOME_EDGE, top = 4.dp, bottom = 32.dp),
            verticalItemSpacing = 10.dp,
            horizontalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item(key = "greeting", span = full) { FullBleed { Greeting(songs = tracks.size, albums = groups.albums.size, onShuffleAll = onShuffleAll) } }
            playbackState.current?.let { current ->
                item(key = "continue-listening", span = full) {
                    FullBleed {
                        ContinueListeningCard(
                            track = current,
                            isPlaying = playbackState.isPlaying,
                            onOpen = { onOpenPage(Page.NowPlaying) },
                            onToggle = { container.playback.togglePlayPause() },
                        )
                    }
                }
            }
            item(key = "shortcuts", span = full) { FullBleed { QuickPlays(tracks, groups.albums, data) } }
            if (settings.homeBrowseChips) {
                item(key = "browse", span = full) { FullBleed { BrowseChips(tabs.filter { it != LibraryTab.Settings }, onOpen) } }
            }
            if (settings.homeBeatCard) {
                item(key = "beat", span = full) { FullBleed { GameStudioCard(settings.beatBestScore, settings.beatBestRank, onOpenPage) } }
            }
            albumTiles("recent", "Recently added albums", true, data.recentlyAdded, 8, onOpenPage)
            songTiles("loved", "Loved songs", false, data.lovedSongs, 6, "Loved songs")
            if (data.topArtists.isNotEmpty()) {
                item(key = "artists", span = full) {
                    FullBleed {
                        Column {
                            SectionTitle("Your top artists")
                            ArtistRow(data.topArtists, onOpenPage)
                        }
                    }
                }
            }
            if (data.topGenres.isNotEmpty()) {
                item(key = "genres", span = full) {
                    FullBleed {
                        Column {
                            SectionTitle("Browse by genre", big = false)
                            GenreChips(data.topGenres, onOpenPage)
                        }
                    }
                }
            }
            albumTiles("rediscover", "Rediscover albums", true, data.rediscover, 6, onOpenPage)
            songTiles("never", "Never played", false, data.neverPlayed, 6, "Never played")
            albumTiles("random", "Random albums", false, data.random, 6, onOpenPage)
            albumTiles("mostAlbums", "Most played albums", true, data.mostPlayedAlbums, 8, onOpenPage)
            if (data.mostPlayedSongs.isNotEmpty()) {
                item(key = "mostSongsTitle", span = full) { FullBleed { SectionTitle("Most played songs", big = false) } }
                items(data.mostPlayedSongs.size, key = { "song:" + data.mostPlayedSongs[it].uri }, span = { full }) { index ->
                    FullBleed { MostPlayedSongRow(data.mostPlayedSongs, index) }
                }
            }
        }
        }
    }
}

/** Space between the screen edge and the first tile; the full-width cards cancel it out again. */
private val HOME_EDGE = 10.dp
private val TILE_GAP = 6.dp

/** Lets a full-width card ignore the grid's side padding, so it keeps the margins it was designed with. */
@Composable
private fun FullBleed(content: @Composable () -> Unit) {
    Box(
        Modifier.layout { measurable, constraints ->
            val extra = (HOME_EDGE * 2).roundToPx()
            val width = constraints.maxWidth + extra
            val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
            layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
        },
    ) { content() }
}

private fun LazyStaggeredGridScope.albumTiles(
    key: String, title: String, big: Boolean, albums: List<TrackGroup>, limit: Int, onOpenPage: (Page) -> Unit,
) {
    if (albums.isEmpty()) return
    item(key = "$key:title", span = StaggeredGridItemSpan.FullLine) { FullBleed { SectionTitle(title, big) } }
    val shown = albums.take(limit)
    items(shown.size, key = { "$key:" + shown[it].name }) { index ->
        val album = shown[index]
        // Keep album covers square so the two staggered columns stay aligned and don't jump visually.
        val ratio = 1f
        Box(Modifier.padding(horizontal = TILE_GAP)) { AlbumMasonryTile(album, ratio, onOpenPage) }
    }
}

private fun LazyStaggeredGridScope.songTiles(
    key: String, title: String, big: Boolean, songs: List<Track>, limit: Int, from: String,
) {
    if (songs.isEmpty()) return
    item(key = "$key:title", span = StaggeredGridItemSpan.FullLine) { FullBleed { SectionTitle(title, big) } }
    val shown = songs.take(limit)
    items(shown.size, key = { "$key:" + shown[it].uri }) { index ->
        val hash = shown[index].uri.hashCode() and 0x7fffffff
        val ratio = if (index % 4 == 2) 0.8f else 1.0f + (hash % 4) * 0.1f
        Box(Modifier.padding(horizontal = TILE_GAP)) { SongMasonryTile(shown, index, ratio, from) }
    }
}

/** A song as a masonry tile: its cover (taller or shorter by song) with the title and artist under it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SongMasonryTile(songs: List<Track>, index: Int, heightPerWidth: Float, from: String) {
    val playback = LocalAppContainer.current.playback
    val trackActions = LocalTrackActions.current
    val track = songs[index]
    Column(
        Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { playback.playQueue(songs, index, from = from) },
                onLongClick = { trackActions.showMenu(track) },
            ),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f / heightPerWidth).clip(RoundedCornerShape(20.dp))) {
            CoverImage(track = track, decodeSize = 200.dp, cornerRadius = 20.dp, modifier = Modifier.fillMaxSize())
        }
        Text(
            text = track.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 6.dp),
        )
        Text(
            text = track.artist.ifBlank { "Unknown artist" },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, bottom = 2.dp),
        )
    }
}

/** A compact welcome row: greeting and reply on the left, the animated mascot contained on the right. */
@Composable
private fun Greeting(songs: Int, albums: Int, onShuffleAll: () -> Unit) {
    val hour = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
    val hello = when (hour) {
        in 5..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        in 18..22 -> "Good evening"
        else -> "Still up?"
    }
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(28.dp)
    // Round 9: this card is the whole top of Home now. The separate "Shuffle everything" banner is
    // gone; the way to start everything lives here, where the greeting already is, so the page opens
    // with one card instead of two and the albums below start that much higher.
    Column(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(androidx.compose.ui.graphics.lerp(accent, Color.Black, 0.72f), accent.copy(alpha = 0.90f), androidx.compose.ui.graphics.lerp(accent, Color.Black, 0.45f))))
            .aeroGloss(28.dp, strength = 0.7f)
            .border(1.dp, Color.White.copy(alpha = 0.30f), shape)
            .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 14.dp),
    ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("YOUR LISTENING SPACE", color = Color.White.copy(alpha = 0.72f), fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            Text(hello, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black)
            Text("$songs songs  ·  $albums albums", color = Color.White.copy(alpha = 0.84f), fontSize = 13.sp)
        }
        // The rotating Vocal-synth guest: tap to switch companions, or let the cast rotate on its own.
        Box(
            Modifier
                .width(142.dp)
                .height(138.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White.copy(alpha = 0.10f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center,
        ) {
            AnimeMascot(Modifier.fillMaxWidth().fillMaxSize().padding(horizontal = 4.dp, vertical = 3.dp))
        }
    }
        // One tap to start: the same white pill the cards below use for their play button.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.92f))
                .clickable { AeroSounds.play(AeroSounds.Kind.Tap); onShuffleAll() }
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(AppIcons.Shuffle, contentDescription = null, tint = Color(0xFF1F4C71), modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Shuffle everything", color = Color(0xFF1F4C71), fontSize = 13.sp, fontWeight = FontWeight.Black)
        }
    }
}

/** A compact, always-current listening card that gives Home a clear route back to the player. */
@Composable
private fun ContinueListeningCard(
    track: Track,
    isPlaying: Boolean,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.28f), glassColor(0.12f), accent.copy(alpha = 0.10f))))
            .aeroGloss(22.dp, strength = 0.62f)
            .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(22.dp))
            .clickable(onClick = onOpen)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CoverImage(track, decodeSize = 64.dp, cornerRadius = 14.dp, modifier = Modifier.size(64.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                if (isPlaying) "NOW PLAYING" else "READY TO RESUME",
                color = accent,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.3.sp,
            )
            Text(track.title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist.ifBlank { "Unknown artist" }, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = { AeroSounds.play(AeroSounds.Kind.Tap); onToggle() }) {
            Icon(
                if (isPlaying) AppIcons.Pause else AppIcons.Play,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

/** A row of song covers with the title and artist under each; tapping plays from that song. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SongCoverRow(songs: List<Track>, from: String) {
    val playback = LocalAppContainer.current.playback
    val trackActions = LocalTrackActions.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(songs.size, key = { songs[it].uri }) { index ->
            val track = songs[index]
            Column(
                Modifier
                    .width(ROW_COVER_DP.dp)
                    .combinedClickable(
                        onClick = { playback.playQueue(songs, index, from = from) },
                        onLongClick = { trackActions.showMenu(track) },
                    ),
            ) {
                CoverImage(
                    track = track,
                    decodeSize = ROW_COVER_DP.dp,
                    cornerRadius = 14.dp,
                    modifier = Modifier.size(ROW_COVER_DP.dp),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Your top artists: the first one is a wide featured card (round cover with a ring, "#1", the name, how many
 * songs, and a play button), the others follow in a row of ranked round covers with a number badge.
 */
@Composable
private fun ArtistRow(artists: List<TrackGroup>, onOpenPage: (Page) -> Unit) {
    if (artists.isEmpty()) return
    val playback = LocalAppContainer.current.playback
    val accent = MaterialTheme.colorScheme.primary
    val top = artists.first()
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // --- #1: the featured card. ---
        Box(
            Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.34f), glassColor(0.06f), accent.copy(alpha = 0.12f))))
                .aeroGloss(28.dp)
                .clickable { onOpenPage(Page.ArtistDetail(top.name)) },
        ) {
            Row(
                Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Round 9: the artist tile is a portrait, not a list row. The cover wears a ring of
                // light that fades into the card, and the rank sits on the picture instead of beside it.
                Box {
                    CoverImage(
                        track = coverTrackOf(top),
                        decodeSize = 104.dp,
                        cornerRadius = 52.dp,
                        modifier = Modifier
                            .size(104.dp)
                            .border(
                                3.dp,
                                Brush.sweepGradient(listOf(accent, Color.White.copy(alpha = 0.85f), accent.copy(alpha = 0.35f), accent)),
                                RoundedCornerShape(52.dp),
                            ),
                    )
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF10202F).copy(alpha = 0.86f))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text("#1", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "#1 ON REPEAT",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        letterSpacing = 1.2.sp,
                    )
                    Text(
                        top.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        if (top.tracks.size == 1) "1 song" else "${top.tracks.size} songs",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // Play the artist from the first song.
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(accent)
                        .clickable { playback.playQueue(top.tracks, 0, from = "Top artists") },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AppIcons.Play, contentDescription = "Play ${top.name}", tint = Color.White)
                }
            }
        }

        // --- The rest, ranked. ---
        if (artists.size > 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                itemsIndexed(artists.drop(1), key = { _, it -> it.name }) { index, artist ->
                    Column(
                        Modifier
                            .width(92.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenPage(Page.ArtistDetail(artist.name)) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box {
                            CoverImage(
                                track = coverTrackOf(artist),
                                decodeSize = 86.dp,
                                cornerRadius = 43.dp,
                                modifier = Modifier
                                    .size(86.dp)
                                    .border(
                                        2.dp,
                                        Brush.sweepGradient(listOf(accent.copy(alpha = 0.75f), Color.White.copy(alpha = 0.55f), accent.copy(alpha = 0.25f), accent.copy(alpha = 0.75f))),
                                        RoundedCornerShape(43.dp),
                                    ),
                            )
                            // The rank as a quiet pill on the picture, so the name underneath keeps its line.
                            Box(
                                Modifier
                                    .align(Alignment.TopStart)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFF10202F).copy(alpha = 0.80f))
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                            ) {
                                Text("${index + 2}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            artist.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            if (artist.tracks.size == 1) "1 song" else "${artist.tracks.size} songs",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** The biggest genres as rounded chips that open the genre page. */
@Composable
private fun GenreChips(genres: List<TrackGroup>, onOpenPage: (Page) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(genres, key = { it.name }) { genre ->
            Text(
                text = genre.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(glassColor())
                    .aeroGloss(25.dp)
                    .clickable { onOpenPage(Page.GenreDetail(genre.name)) }
                    .padding(horizontal = 22.dp, vertical = 14.dp),
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String, big: Boolean = true) {
    // One consistent heading for every Home section: a short accent bar, then the title. The old mix of
    // headlineMedium and titleLarge headings made the feed's hierarchy jump from section to section.
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = if (big) 18.dp else 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(4.dp)
                .height(if (big) 22.dp else 18.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.primary),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = if (big) FontWeight.Black else FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * One tile of the album grid, the way Google Images shows its results: a tall or short rounded picture
 * (its height depends on the album, so the two columns stagger) with the album's name and artist written
 * under it. Tapping opens the album; long-pressing opens its menu.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumMasonryTile(album: TrackGroup, heightPerWidth: Float, onOpenPage: (Page) -> Unit) {
    val trackActions = LocalTrackActions.current
    val unknownArtist = stringResource(R.string.unknown_artist)
    val variousArtists = stringResource(R.string.various_artists)
    val artist = when (val value = albumArtist(album)) {
        null -> unknownArtist
        "" -> variousArtists
        else -> value
    }
    Column(
        Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { onOpenPage(Page.AlbumDetail(album.name)) },
                onLongClick = { trackActions.showGroupMenu(album.name, album.tracks) },
            ),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f / heightPerWidth)
                .clip(RoundedCornerShape(20.dp)),
        ) {
            CoverImage(
                track = coverTrackOf(album),
                decodeSize = 200.dp,
                cornerRadius = 20.dp,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text(
            text = album.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 6.dp),
        )
        Text(
            text = artist,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, bottom = 2.dp),
        )
    }
}

/**
 * Albums as two staggered columns of rounded pictures with captions, like the results page of Google
 * Images: each picture gets its own height and the next one always goes into the shorter column, so the
 * two columns stay about level. It is not scrollable by itself (Home scrolls), so only [limit] albums show.
 */
@Composable
private fun AlbumMasonry(albums: List<TrackGroup>, onOpenPage: (Page) -> Unit, limit: Int) {
    val shown = albums.take(limit)
    val columns = remember(shown) {
        val left = ArrayList<Pair<TrackGroup, Float>>()
        val right = ArrayList<Pair<TrackGroup, Float>>()
        var leftHeight = 0f
        var rightHeight = 0f
        shown.forEachIndexed { index, album ->
            val hash = album.name.hashCode() and 0x7fffffff
            // From a squarish 1.0 up to a tall 1.5 (height / width), and now and then a short wide one.
            val ratio = if (index % 5 == 3) 0.78f else 1.0f + (hash % 6) * 0.1f
            if (leftHeight <= rightHeight) { left += album to ratio; leftHeight += ratio + 0.28f }
            else { right += album to ratio; rightHeight += ratio + 0.28f }
        }
        left to right
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            columns.first.forEach { (album, ratio) -> AlbumMasonryTile(album, ratio, onOpenPage) }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            columns.second.forEach { (album, ratio) -> AlbumMasonryTile(album, ratio, onOpenPage) }
        }
    }
}

@Composable
private fun AlbumCollage(albums: List<TrackGroup>, onOpenPage: (Page) -> Unit) =
    AlbumMasonry(albums, onOpenPage, limit = 8)

@Composable
private fun AlbumRow(albums: List<TrackGroup>, onOpenPage: (Page) -> Unit, withText: Boolean = true) =
    AlbumMasonry(albums, onOpenPage, limit = if (withText) 8 else 6)

/** The library's tabs as a scrolling row of glass chips (Albums, Artists, Genres, Folders, ...). */
@Composable
private fun BrowseChips(tabs: List<LibraryTab>, onOpen: (LibraryTab) -> Unit) {
    // Round 8: the same tiles as the quick buttons above them, so the two rows read as one family instead
    // of a row of plain pills under a row of coloured tiles.
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items(tabs, key = { it.name }) { tab ->
            OrbTile(
                icon = tab.icon,
                label = stringResource(tab.title),
                onClick = {
                    AeroSounds.play(AeroSounds.Kind.Tap)
                    onOpen(tab)
                },
                modifier = Modifier.width(79.dp),
            )
        }
    }
}

/** A compact game studio: shared visual language, three distinct ways to play. Album rows below stay untouched. */
@Composable
private fun GameStudioCard(bestScore: Int, bestRank: String, onOpenPage: (Page) -> Unit) {
    data class GameTile(val title: String, val tag: String, val description: String, val icon: ImageVector, val colours: List<Color>, val page: Page)
    val games = listOf(
        GameTile("Bubbles Beat", "TIMING", "Pop each beat", AppIcons.SurroundSound, listOf(Color(0xFF075B77), Color(0xFF163D78)), Page.BeatGame),
        GameTile("Tiles Beat", "LANES", "Catch the falling line", AppIcons.LibraryMusic, listOf(Color(0xFF65428F), Color(0xFF25366F)), Page.BeatTiles),
        GameTile("Bubbles Orbit", "STEER", "Catch the beat on the ring", AppIcons.Shuffle, listOf(Color(0xFF8A4B34), Color(0xFF6C286E)), Page.BeatCatch),
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("GAME STUDIO", color = MaterialTheme.colorScheme.primary, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text("Play the music", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
            }
            if (bestScore > 0) {
                Text("BEST  ${bestRank.ifEmpty { "–" }}  ·  %,d".format(bestScore), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(games, key = { it.title }) { game ->
                val shape = RoundedCornerShape(22.dp)
                Column(
                    Modifier.width(205.dp).height(142.dp).clip(shape)
                        .background(Brush.linearGradient(game.colours))
                        .aeroGloss(22.dp, strength = 0.5f)
                        .border(1.dp, Color.White.copy(alpha = 0.26f), shape)
                        .clickable { AeroSounds.play(AeroSounds.Kind.Tap); onOpenPage(game.page) }
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(game.tag, color = Color.White.copy(alpha = 0.70f), fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                        Icon(game.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(game.title, color = Color.White, fontWeight = FontWeight.Black, fontSize = 19.sp, maxLines = 1)
                        Text(game.description, color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

private class QuickPlay(val icon: ImageVector, val label: String, val action: () -> Unit)

/** A mix waiting to be looked over before it plays: where it comes from, all its songs, and the 40 picked. */
private class MixPreview(val from: String, val source: List<Track>, val picked: List<Track>)

/**
 * Glossy glass orbs, four across, one-tap ways to start music that the tab list doesn't have
 * (the tabs themselves are all in the bar and in More). Mixes only use real songs, so audiobooks,
 * long recordings and radio stay out. Decades and the sleep timer open a small glass picker.
 */
@Composable
private fun QuickPlays(tracks: List<Track>, albums: List<TrackGroup>, data: HomeSections) {
    val playback = LocalAppContainer.current.playback
    val context = LocalContext.current
    val sleep by remember { playback.state.map { it.sleepTimer }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = SleepTimer.Off)
    val songs = remember(tracks) { tracks.filter { !it.isRadio && it.durationMs in 30_000L..20L * 60_000L } }
    var preview by remember { mutableStateOf<MixPreview?>(null) }
    /** "decades" or "sleep": the small glass pickers that are also on Now Playing. */
    var picker by remember { mutableStateOf<String?>(null) }

    fun nothing() {
        android.widget.Toast.makeText(context, "Nothing here yet", android.widget.Toast.LENGTH_SHORT).show()
    }

    fun mix(list: List<Track>, from: String) {
        AeroSounds.play(AeroSounds.Kind.Tap)
        // Look the mix over first; it only plays when you press Play.
        if (list.isEmpty()) nothing() else preview = MixPreview(from, list, list.shuffled().take(40))
    }

    val orbs = listOf(
        QuickPlay(AppIcons.Sparkle, "Quick mix") { mix(songs, "Quick mix") },
        QuickPlay(AppIcons.Album, "Surprise me") {
            AeroSounds.play(AeroSounds.Kind.Tap)
            val pick = albums.filter { it.tracks.size >= 3 }.ifEmpty { albums }.randomOrNull()
            if (pick == null) nothing() else playback.playQueue(pick.tracks, 0, from = pick.name)
        },
        QuickPlay(AppIcons.Heart, "Loved") { mix(data.lovedSongs, "Loved mix") },
        QuickPlay(AppIcons.Flame, "Fresh finds") { mix(songs.sortedByDescending { it.dateAddedMs }.take(60), "Fresh finds") },
        QuickPlay(AppIcons.History, "Hidden gems") { mix(data.neverPlayed, "Hidden gems") },
        QuickPlay(AppIcons.Replay, "Decades") {
            AeroSounds.play(AeroSounds.Kind.Tap)
            picker = "decades"
        },
        QuickPlay(
            AppIcons.Moon,
            when (val timer = sleep) {
                SleepTimer.Off -> "Sleep timer"
                is SleepTimer.Minutes -> "Sleep \u00B7 ${timer.minutes} min"
                SleepTimer.EndOfTrack -> "Sleep \u00B7 song end"
            },
        ) {
            AeroSounds.play(AeroSounds.Kind.Tap)
            picker = "sleep"
        },
        QuickPlay(AppIcons.MusicNote, "Genre roulette") {
            AeroSounds.play(AeroSounds.Kind.Tap)
            val genres = songs.filter { it.genre.isNotBlank() }.groupBy { it.genre }.filterValues { it.size >= 5 }
            val pick = genres.entries.randomOrNull()
            if (pick == null) {
                nothing()
            } else {
                preview = MixPreview(pick.key, pick.value, pick.value.shuffled().take(40))
            }
        },
    )
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        orbs.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { orb -> OrbTile(orb.icon, orb.label, orb.action, Modifier.weight(1f)) }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }

    when (picker) {
        "decades" -> DecadesDialog { picker = null }
        "sleep" -> SleepTimerDialog { picker = null }
    }

    preview?.let { current ->
        MixPreviewDialog(
            preview = current,
            onPlay = {
                playback.playQueue(current.picked, 0, from = current.from)
                preview = null
            },
            onAgain = { preview = MixPreview(current.from, current.source, current.source.shuffled().take(40)) },
            onDismiss = { preview = null },
            onPick = { track ->
                playback.playQueue(current.picked, current.picked.indexOf(track).coerceAtLeast(0), from = current.from)
                preview = null
            },
        )
    }
}

/** The songs of a mix in a glass panel, with "Shuffle again" and "Play". Nothing plays until Play is pressed. */
@Composable
private fun MixPreviewDialog(preview: MixPreview, onPlay: () -> Unit, onAgain: () -> Unit, onDismiss: () -> Unit, onPick: (Track) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(28.dp)
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            androidx.compose.ui.graphics.lerp(accent, Color.Black, 0.30f).copy(alpha = 0.94f),
                            androidx.compose.ui.graphics.lerp(accent, Color.Black, 0.62f).copy(alpha = 0.96f),
                        )
                    )
                )
                .aeroGloss(28.dp)
                .border(1.dp, Color.White.copy(alpha = 0.55f), shape)
                .padding(top = 18.dp),
        ) {
            Text(
                preview.from,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 22.dp),
            )
            Text(
                "${preview.picked.size} songs. Look them over, then play.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 2.dp),
            )
            LazyColumn(Modifier.heightIn(max = 380.dp).padding(top = 8.dp)) {
                items(preview.picked, key = { it.uri }) { track ->
                    Row(
                        Modifier.clickable { onPick(track) }.fillMaxWidth().padding(horizontal = 18.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CoverImage(track = track, decodeSize = 40.dp, cornerRadius = 8.dp, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(track.title, style = MaterialTheme.typography.bodyMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artist, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Shuffle again",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.18f))
                        .clickable {
                            AeroSounds.play(AeroSounds.Kind.Tap)
                            onAgain()
                        }
                        .padding(vertical = 12.dp),
                )
                Text(
                    "Play",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0B2A44),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.92f))
                        .clickable {
                            AeroSounds.play(AeroSounds.Kind.Tap)
                            onPlay()
                        }
                        .padding(vertical = 12.dp),
                )
            }
        }
    }
}

/** A glass picker: a few options in a glossy panel. Picking one runs it and closes the panel. */
@Composable
internal fun PickerDialog(
    title: String,
    options: List<Pair<String, () -> Unit>>,
    highlighted: Int?,
    onDismiss: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(28.dp)
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            androidx.compose.ui.graphics.lerp(accent, Color.Black, 0.30f).copy(alpha = 0.94f),
                            androidx.compose.ui.graphics.lerp(accent, Color.Black, 0.62f).copy(alpha = 0.96f),
                        )
                    )
                )
                .aeroGloss(28.dp)
                .border(1.dp, Color.White.copy(alpha = 0.55f), shape)
                .padding(vertical = 18.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp),
            )
            Spacer(Modifier.height(6.dp))
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEachIndexed { index, (label, action) ->
                    val chosen = index == highlighted
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (chosen) Color.White.copy(alpha = 0.22f) else Color.Transparent)
                            .clickable {
                                AeroSounds.play(AeroSounds.Kind.Tap)
                                action()
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
}

/** One glossy orb with its label underneath; it squishes a little when pressed. */
@Composable
private fun OrbTile(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val tint = when (label.substringBefore(" ·")) {
        "Quick mix" -> Color(0xFF3B83B8)
        "Surprise me" -> Color(0xFF8A65B6)
        "Loved" -> Color(0xFFC45D73)
        "Fresh finds" -> Color(0xFF3D947B)
        "Hidden gems" -> Color(0xFF5D70B3)
        "Decades" -> Color(0xFFB17B45)
        "Genre roulette" -> Color(0xFF4A91A4)
        else -> accent
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "quickTilePress",
    )
    Column(
        modifier = modifier.clip(RoundedCornerShape(18.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            Modifier.size(66.dp).graphicsLayer { scaleX = scale; scaleY = scale }
                .clip(RoundedCornerShape(21.dp))
                .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.90f), tint.copy(alpha = 0.38f))))
                .border(1.dp, Color.White.copy(alpha = 0.42f), RoundedCornerShape(21.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.fillMaxSize().drawBehind {
                drawOval(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.36f), Color.Transparent)), topLeft = Offset(size.width * 0.12f, size.height * 0.02f), size = Size(size.width * 0.76f, size.height * 0.50f))
                drawCircle(Color.White.copy(alpha = 0.12f), radius = size.minDimension * 0.42f, center = Offset(size.width * 0.5f, size.height * 0.5f), style = Stroke(1.dp.toPx()))
            })
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
            // Round 9: each quick tile carries a little bubble of its own colour, rising on the glass,
            // and a play glyph in the corner so the row reads as "start this" rather than "go here".
            Box(
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val bub = size.minDimension * 0.15f
                        val cx = size.width * 0.76f
                        val cy = size.height * 0.24f
                        drawCircle(tint.copy(alpha = 0.45f), radius = bub, center = Offset(cx, cy))
                        drawCircle(Color.White.copy(alpha = 0.55f), radius = bub * 0.55f, center = Offset(cx, cy), style = Stroke(1.dp.toPx()))
                        drawCircle(Color.White.copy(alpha = 0.85f), radius = bub * 0.16f, center = Offset(cx - bub * 0.3f, cy - bub * 0.34f))
                    },
            )
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .size(16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(AppIcons.Play, contentDescription = null, tint = tint, modifier = Modifier.size(11.dp))
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(shadow = Shadow(Color.Black.copy(alpha = 0.42f), Offset(0f, 1.2f), 3f)),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.padding(horizontal = 1.dp),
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
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverImage(track, decodeSize = 68.dp, cornerRadius = 10.dp, modifier = Modifier.size(68.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            formatTime(track.durationMs),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Whose cover stands for an album: a song from an added folder with a cover file, else the first song. */
private fun coverTrackOf(album: TrackGroup): Track =
    album.tracks.firstOrNull { it.folderCoverUri != null } ?: album.tracks.first()


