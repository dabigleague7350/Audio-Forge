package com.biasnil.audioforge.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biasnil.audioforge.data.Track
import com.biasnil.audioforge.data.TrackGroup
import com.biasnil.audioforge.data.formatTime
import com.biasnil.audioforge.playback.PlaybackManager

/*
 * Home redesign (Settings -> Extras -> Home -> "Redesigned Home"): Songs, Genres and Artists as three
 * "blades". One is open at a time and each opens differently:
 *   01 Songs   -> a numbered table of your newest songs
 *   02 Genres  -> heat bars (length = how much of your library's time is in that genre)
 *   03 Artists -> a row of round portraits
 * Everything is read from the real library; tapping a row, bar or portrait plays or opens the real page.
 */

private val BladePaper = Color(0xFFF3F7FC)
private val BladeMist = Color(0xFF9BAFC4)
private val BladeGold = Color(0xFF45E0D0)
private val BladeGlow = Color(0xFF5598FF)
private const val BLADE_EASE = 300

private enum class HomeBlade { Songs, Genres, Artists }

private val SongsAccent = Color(0xFF45E0D0)
private val GenresAccent = Color(0xFFA78BFA)
private val ArtistsAccent = Color(0xFFFF7BB7)

@Composable
fun HomeBlades(
    tracks: List<Track>,
    genres: List<TrackGroup>,
    artists: List<TrackGroup>,
    playback: PlaybackManager,
    onOpenTab: (LibraryTab) -> Unit,
    onOpenPage: (Page) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf<HomeBlade?>(HomeBlade.Songs) }

    // Worked out once per library change, not on every recomposition.
    val newest = remember(tracks) { tracks.sortedByDescending { it.dateAddedMs }.take(4) }
    val topGenres = remember(genres) {
        genres.map { g -> g to g.tracks.sumOf { it.durationMs } }
            .sortedByDescending { it.second }
            .take(4)
    }
    val topArtists = remember(artists) { artists.sortedByDescending { it.tracks.size }.take(12) }

    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BladeShell(
            index = "01",
            title = "Songs",
            caption = "${tracks.size} songs, newest first",
            open = open == HomeBlade.Songs,
            onToggle = { open = if (open == HomeBlade.Songs) null else HomeBlade.Songs },
            onOpenFull = { onOpenTab(LibraryTab.Songs) },
            accent = SongsAccent,
        ) { SongsExpansion(newest, playback) }

        BladeShell(
            index = "02",
            title = "Genres",
            caption = "${genres.size} genres",
            open = open == HomeBlade.Genres,
            onToggle = { open = if (open == HomeBlade.Genres) null else HomeBlade.Genres },
            onOpenFull = { onOpenTab(LibraryTab.Genres) },
            accent = GenresAccent,
        ) { GenresExpansion(topGenres, onOpenPage) }

        BladeShell(
            index = "03",
            title = "Artists",
            caption = "${artists.size} artists",
            open = open == HomeBlade.Artists,
            onToggle = { open = if (open == HomeBlade.Artists) null else HomeBlade.Artists },
            onOpenFull = { onOpenTab(LibraryTab.Artists) },
            accent = ArtistsAccent,
        ) { ArtistsExpansion(topArtists, onOpenPage) }
    }
}

@Composable
private fun BladeShell(
    index: String,
    title: String,
    caption: String,
    open: Boolean,
    onToggle: () -> Unit,
    onOpenFull: () -> Unit,
    accent: Color,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = if (open) 0.07f else 0.03f))
            .border(1.dp, if (open) accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f), shape),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable {
                    AeroSounds.play(AeroSounds.Kind.Tap)
                    onToggle()
                }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                index,
                color = if (open) accent else BladeMist.copy(alpha = 0.6f),
                fontSize = 10.sp,
                letterSpacing = 1.8.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = BladePaper, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(3.dp))
                Text(caption, color = BladeMist, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(12.dp))
            Text(if (open) "\u2014" else "+", color = if (open) accent else BladeMist, fontSize = 16.sp)
        }
        AnimatedVisibility(
            visible = open,
            enter = expandVertically(tween(BLADE_EASE)),
            exit = shrinkVertically(tween(BLADE_EASE)),
        ) {
            Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp, top = 12.dp)) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
                Spacer(Modifier.height(12.dp))
                content()
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(50))
                        .background(BladeGlow.copy(alpha = 0.14f))
                        .clickable {
                            AeroSounds.play(AeroSounds.Kind.Tap)
                            onOpenFull()
                        }
                        .padding(vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "OPEN FULL ${title.uppercase()}  \u203A",
                        color = BladeGlow,
                        fontSize = 10.sp,
                        letterSpacing = 1.6.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun SongsExpansion(songs: List<Track>, playback: PlaybackManager) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        songs.forEachIndexed { i, s ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { playback.playQueue(songs, i, from = "Newest songs") }
                    .padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    (i + 1).toString().padStart(2, '0'),
                    color = BladeMist.copy(alpha = 0.6f),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.width(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                CoverImage(s, decodeSize = 32.dp, cornerRadius = 7.dp, modifier = Modifier.size(32.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        cleanTrackTitle(s.title),
                        color = BladePaper,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(s.artist, color = BladeMist, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    formatTime(s.durationMs),
                    color = BladeMist.copy(alpha = 0.75f),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}

@Composable
private fun GenresExpansion(genres: List<Pair<TrackGroup, Long>>, onOpenPage: (Page) -> Unit) {
    val maxMs = (genres.maxOfOrNull { it.second } ?: 1L).coerceAtLeast(1L)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        genres.forEach { (g, ms) ->
            val heat = ms.toFloat() / maxMs
            val animated by animateFloatAsState(heat, tween(BLADE_EASE), label = "heat")
            // Cold blue for the quiet genres, warm gold for the biggest.
            val hue = lerp(BladeGlow, BladeGold, heat)
            Column(Modifier.clip(RoundedCornerShape(8.dp)).clickable { onOpenPage(Page.GenreDetail(g.name)) }.padding(vertical = 2.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(g.name, color = BladePaper, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${g.tracks.size}", color = BladeMist.copy(alpha = 0.75f), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
                Spacer(Modifier.height(4.dp))
                Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f))) {
                    Box(Modifier.fillMaxWidth(animated.coerceIn(0.03f, 1f)).height(6.dp).clip(RoundedCornerShape(50)).background(hue))
                }
            }
        }
    }
}

@Composable
private fun ArtistsExpansion(artists: List<TrackGroup>, onOpenPage: (Page) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(artists, key = { it.name }) { a ->
            val cover = a.tracks.firstOrNull { it.folderCoverUri != null } ?: a.tracks.first()
            Column(
                Modifier.width(68.dp).clip(RoundedCornerShape(12.dp)).clickable { onOpenPage(Page.ArtistDetail(a.name)) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CoverImage(
                    cover,
                    decodeSize = 64.dp,
                    cornerRadius = 32.dp,
                    modifier = Modifier.size(64.dp).border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(32.dp)),
                )
                Spacer(Modifier.height(6.dp))
                Text(a.name, color = BladeMist, fontSize = 9.5.sp, lineHeight = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
