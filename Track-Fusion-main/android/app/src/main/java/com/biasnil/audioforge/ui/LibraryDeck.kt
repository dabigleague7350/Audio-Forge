package com.biasnil.audioforge.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biasnil.audioforge.R
import com.biasnil.audioforge.data.Track
import com.biasnil.audioforge.data.formatTime

/*
 * The "deck" look shared by Songs, Artists and Genres: a hero card with a fan of covers and Play / Shuffle,
 * big accent letters between the groups, and every row a rounded glass card whose playing one lights up in
 * the current colour with a live equaliser. One layout, three tabs.
 */

/** One entry of a deck list: a letter heading, or the item at [index] of the list. */
sealed interface DeckEntry {
    val key: String

    data class Letter(val letter: String, val position: Int) : DeckEntry {
        override val key: String get() = "deck-letter:$position:$letter"
    }

    data class Item(val index: Int, override val key: String) : DeckEntry
}

/** The entries to draw, and for each letter the position of its heading among them (for the A-Z index). */
class DeckEntries(val entries: List<DeckEntry>, val letterPositions: List<Pair<String, Int>>)

/** Puts a heading before the first item of every letter; [letterOf] null means no headings at all. */
fun <T> deckEntries(items: List<T>, keyOf: (T) -> String, letterOf: ((T) -> String)?): DeckEntries {
    val entries = ArrayList<DeckEntry>(items.size + 28)
    val positions = ArrayList<Pair<String, Int>>()
    var last: String? = null
    items.forEachIndexed { index, item ->
        if (letterOf != null) {
            val letter = letterOf(item)
            if (letter != last) {
                positions += letter to entries.size
                entries += DeckEntry.Letter(letter, entries.size)
                last = letter
            }
        }
        entries += DeckEntry.Item(index, "deck-item:" + keyOf(item))
    }
    return DeckEntries(entries, positions)
}

/** The first letter of a name for a heading: A-Z, or "#" for digits and symbols. */
fun deckLetter(name: String): String {
    val first = name.trim().firstOrNull()?.uppercaseChar() ?: return "#"
    return if (first in 'A'..'Z') first.toString() else "#"
}

/**
 * The top card: the tab's name and counts, a fan of up to three covers, and two pills, Play and Shuffle.
 */
@Composable
fun DeckHero(
    title: String,
    subtitle: String,
    covers: List<Track>,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(30.dp)
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.50f), glassColor(0.10f), accent.copy(alpha = 0.16f)),
                ),
            )
            .border(1.dp, Color.White.copy(alpha = 0.22f), shape),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, top = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DeckPill("Play", AppIcons.Play, filled = true, onClick = onPlay)
                    DeckPill("Shuffle", AppIcons.Shuffle, filled = false, onClick = onShuffle)
                }
            }
            // The fan: three covers overlapping, tilted left, upright, right, the upright one in front.
            Box(Modifier.width(124.dp).height(112.dp), contentAlignment = Alignment.Center) {
                val fan = covers.take(3)
                val tilts = listOf(-13f, 12f, 0f)
                val offsets = listOf((-20).dp to 4.dp, 20.dp to 6.dp, 0.dp to 0.dp)
                // Back to front: the last of the list is drawn on top.
                fan.indices.reversed().forEach { slot ->
                    val place = if (fan.size == 1) 2 else slot.coerceAtMost(2)
                    CoverImage(
                        track = fan[slot],
                        decodeSize = 84.dp,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .size(78.dp)
                            .offset(x = offsets[place].first, y = offsets[place].second)
                            .graphicsLayer { rotationZ = tilts[place] }
                            .border(1.5.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(16.dp)),
                    )
                }
            }
        }
    }
}

@Composable
private fun DeckPill(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, filled: Boolean, onClick: () -> Unit) {
    val ink = if (filled) Color(0xFF14202B) else Color.White
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (filled) Color.White.copy(alpha = 0.92f) else Color.Black.copy(alpha = 0.22f))
            .border(1.dp, if (filled) Color.Transparent else Color.White.copy(alpha = 0.30f), RoundedCornerShape(50))
            .clickable { AeroSounds.play(AeroSounds.Kind.Tap); onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = ink, fontSize = 13.sp, fontWeight = FontWeight.Black)
    }
}

/** A big accent letter with a fading line, between the groups of an alphabetical list. */
@Composable
fun DeckLetter(letter: String) {
    Row(
        Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = letter,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(12.dp))
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), Color.Transparent),
                    ),
                ),
        )
    }
}

/** Three little bars that dance while the song plays (zero layout passes, zero ticks when paused). */
@Composable
fun PlayingBars(color: Color, playing: Boolean, modifier: Modifier = Modifier) {
    val transition = if (playing) rememberInfiniteTransition(label = "deckBars") else null
    val a = transition?.animateFloat(
        initialValue = 0.3f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse), label = "a",
    )
    val b = transition?.animateFloat(
        initialValue = 1f, targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(560, easing = LinearEasing), RepeatMode.Reverse), label = "b",
    )
    val c = transition?.animateFloat(
        initialValue = 0.4f, targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse), label = "c",
    )
    val resting = arrayOf(0.5f, 0.8f, 0.4f)
    val animated = arrayOf(a, b, c)
    Row(
        modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        for (i in 0..2) {
            val state = animated[i]
            val rest = resting[i]
            Box(
                Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        scaleY = state?.value ?: rest
                    }
                    .clip(RoundedCornerShape(50))
                    .background(color),
            )
        }
    }
}

/** A rounded glass card; the highlighted one gets an accent wash, a brighter edge and a stripe on its left. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DeckCard(
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(shape)
            .background(
                if (highlighted) Brush.horizontalGradient(listOf(accent.copy(alpha = 0.30f), glassColor(0.08f)))
                else Brush.horizontalGradient(listOf(glassColor(0.09f), glassColor(0.05f))),
            )
            .border(1.dp, if (highlighted) accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.10f), shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .padding(vertical = 14.dp)
                .width(4.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                .background(if (highlighted) accent else Color.Transparent),
        )
        Spacer(Modifier.width(8.dp))
        Row(Modifier.weight(1f).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) { content() }
    }
}

/** A song as a deck card: cover (with the equaliser over it when it is the playing one), title, artist and length. */
@Composable
fun SongDeckRow(
    track: Track,
    isCurrent: Boolean,
    playing: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    selected: Boolean? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val accent = MaterialTheme.colorScheme.primary
    DeckCard(highlighted = isCurrent && selected == null, onClick = onClick, onLongClick = onLongClick) {
        if (selected != null) {
            Icon(
                imageVector = if (selected) AppIcons.CheckCircle else AppIcons.Circle,
                contentDescription = null,
                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(10.dp))
        }
        Box(contentAlignment = Alignment.Center) {
            CoverImage(track, decodeSize = 54.dp, cornerRadius = 15.dp, modifier = Modifier.size(54.dp))
            if (isCurrent && selected == null) {
                Box(
                    Modifier.size(54.dp).clip(RoundedCornerShape(15.dp)).background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) { PlayingBars(Color.White, playing) }
            }
        }
        Spacer(Modifier.width(12.dp))
        val unknownArtist = stringResource(R.string.unknown_artist)
        Column(Modifier.weight(1f)) {
            Text(
                text = cleanTrackTitle(track.title, track.trackNumber),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (isCurrent) accent else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = listOf(track.artist.ifEmpty { unknownArtist }, track.album).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        if (trailing != null) trailing() else DeckChip(formatTime(track.durationMs))
    }
}

/** A small rounded tag, used for song lengths and counts. */
@Composable
fun DeckChip(text: String) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

/**
 * An artist or a genre as a deck card: a round, ringed cover for artists and a colour-tagged rounded one for
 * genres (every genre gets its own hue from its name), the counts, and a round play button on the right.
 */
@Composable
fun GroupDeckRow(
    name: String,
    subtitle: String,
    cover: Track,
    round: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    onPlay: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    DeckCard(highlighted = false, onClick = onClick, onLongClick = onLongClick) {
        if (round) {
            Box(
                Modifier.size(60.dp).border(2.dp, accent.copy(alpha = 0.75f), CircleShape).padding(3.dp),
                contentAlignment = Alignment.Center,
            ) { CoverImage(cover, decodeSize = 54.dp, cornerRadius = 27.dp, modifier = Modifier.size(54.dp)) }
        } else {
            val hue = Color.hsv(((name.hashCode() and 0x7fffffff) % 360).toFloat(), 0.65f, 0.95f)
            Box(Modifier.size(60.dp).clip(RoundedCornerShape(18.dp))) {
                CoverImage(cover, decodeSize = 60.dp, cornerRadius = 18.dp, modifier = Modifier.size(60.dp))
                Box(Modifier.size(60.dp).background(Brush.linearGradient(listOf(hue.copy(alpha = 0.55f), hue.copy(alpha = 0.10f)))))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.28f))
                .border(1.dp, accent.copy(alpha = 0.60f), CircleShape)
                .clickable { AeroSounds.play(AeroSounds.Kind.Tap); onPlay() },
            contentAlignment = Alignment.Center,
        ) { Icon(AppIcons.Play, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp)) }
    }
}
