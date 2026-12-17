package com.biasnil.audioforge.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.data.Track
import kotlinx.coroutines.delay

private const val KIND_SONG = 0
private const val KIND_VIBE = 1

/** One notification: what it says, and the song whose cover it carries (the vibe one carries a colour orb instead). */
private class StudioNote(val id: Long, val kind: Int, val title: String, val body: String, val track: Track?)

/**
 * Redesign Studio, bubble notifications (both redesigns had them): when a new song starts, a glass
 * bubble drops in from the top, wobbles, stretches into a capsule with the cover and the name, drains
 * a thin line while it waits and pops. With "Vibe follows the album" on, a second one announces the
 * new look and a ring of light spreads over the screen.
 *
 * They stay out of the way: nothing shows on Now Playing, in a minigame, in Clean screen or during the
 * start-up transition, and a song that was only restored when the app opened (not playing) is not announced.
 */
@Composable
fun BubbleNotesHost(onOpenNowPlaying: () -> Unit) {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val playback by container.playback.state.collectAsStateWithLifecycle()
    val track = playback.current
    val notes = remember { mutableStateListOf<StudioNote>() }
    var ringTrigger by remember { mutableIntStateOf(0) }
    val counter = remember { LongArray(1) }
    val lastVibe = remember { arrayOfNulls<StudioLook>(1) }

    // A new song starts.
    val songKey: String? = if (track != null && !track.isRadio) track.uri else null
    LaunchedEffect(songKey) {
        if (songKey == null) return@LaunchedEffect
        // Let the player settle: a song that was only restored at start-up is not playing, and is not announced.
        delay(450)
        val now = playback
        val shown = now.current
        if (shown == null || shown.uri != songKey || !now.isPlaying) return@LaunchedEffect
        val s = settings
        if (!s.bubbleNotes || !s.bubbleNotesSong) return@LaunchedEffect
        if (UiReveal.hidden || UiReveal.fullPage || BeatBubbles.gameMode) return@LaunchedEffect
        counter[0] = counter[0] + 1L
        val body = listOf(shown.artist, shown.album).filter { it.isNotBlank() }.joinToString(" · ")
        notes.removeAll { it.kind == KIND_SONG }
        notes.add(StudioNote(counter[0], KIND_SONG, cleanTrackTitle(shown.title), body, shown))
        while (notes.size > 2) notes.removeAt(0)
    }

    // The album brought another look.
    val vibeLook: StudioLook? = if (settings.vibeFollowsAlbum && track != null && !track.isRadio) studioLookFor(track) else null
    LaunchedEffect(vibeLook) {
        val previous = lastVibe[0]
        lastVibe[0] = vibeLook
        if (vibeLook == null || previous == null || previous == vibeLook) return@LaunchedEffect
        val s = settings
        if (!s.bubbleNotes || !s.bubbleNotesVibe) return@LaunchedEffect
        if (UiReveal.hidden || BeatBubbles.gameMode) return@LaunchedEffect
        val current = playback.current
        // A look picked by hand for this album holds, so the app is not really changing look: say nothing.
        if (current != null && StudioVibe.heldAlbum == studioAlbumKey(current)) return@LaunchedEffect
        ringTrigger += 1
        if (UiReveal.fullPage) return@LaunchedEffect
        val body = if (current == null) "" else listOf(current.artist, current.album).filter { it.isNotBlank() }.joinToString(" · ")
        counter[0] = counter[0] + 1L
        notes.removeAll { it.kind == KIND_VIBE }
        notes.add(StudioNote(counter[0], KIND_VIBE, "Vibe: " + vibeLook.label, body, null))
        while (notes.size > 2) notes.removeAt(0)
    }

    Box(Modifier.fillMaxSize().zIndex(4f)) {
        if (ringTrigger > 0) {
            key(ringTrigger) { VibeRing() }
        }
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            notes.forEach { note ->
                key(note.id) {
                    NoteCapsule(
                        note = note,
                        onClick = { if (note.kind == KIND_SONG) onOpenNowPlaying() },
                        onGone = { notes.remove(note) },
                    )
                }
            }
        }
    }
}

/** The capsule: a bubble that drops in with a bounce, carries its message, and shrinks away with a thin line draining below it. */
@Composable
private fun NoteCapsule(note: StudioNote, onClick: () -> Unit, onGone: () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    val life = if (note.kind == KIND_SONG) 3200L else 3800L
    val tide = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        shown = true
        delay(700)
        tide.animateTo(0f, tween((life - 700L).toInt(), easing = LinearEasing))
        shown = false
        delay(380)
        onGone()
    }
    val drop by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = if (shown) {
            spring<Float>(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow)
        } else {
            tween<Float>(300)
        },
        label = "noteDrop",
    )
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .padding(horizontal = 12.dp)
            .widthIn(max = 420.dp)
            .graphicsLayer {
                val scale = 0.35f + 0.65f * drop
                scaleX = scale
                scaleY = scale
                translationY = -(1f - drop) * 90.dp.toPx()
                alpha = drop.coerceIn(0f, 1f)
            }
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.82f))
            .border(1.dp, Color.White.copy(alpha = 0.28f), shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                onClick()
                onGone()
            },
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 20.dp, top = 6.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val cover = note.track
            if (cover != null) {
                CoverImage(cover, decodeSize = 40.dp, modifier = Modifier.size(40.dp), cornerRadius = 20.dp)
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(Color.White, accent))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AppIcons.Palette, contentDescription = null, tint = Color(0xFF06304A))
                }
            }
            Spacer(Modifier.size(10.dp))
            Column(Modifier.weight(1f, fill = false)) {
                Text(
                    text = note.title,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (note.body.isNotEmpty()) {
                    Text(
                        text = note.body,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        // The thin "tide" line, draining while the capsule waits (a layer of its own so it never widens the capsule).
        Box(Modifier.matchParentSize()) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 24.dp, end = 24.dp, bottom = 3.dp)
                    .fillMaxWidth(tide.value.coerceIn(0f, 1f))
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(accent.copy(alpha = 0.85f)),
            )
        }
    }
}

/** A ring of light that spreads from the bottom of the screen when the look changes with the album. */
@Composable
private fun VibeRing() {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(1100)) }
    val colour = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxSize()) {
        val p = progress.value
        if (p < 1f) {
            drawCircle(
                color = colour.copy(alpha = 0.7f * (1f - p)),
                radius = size.maxDimension * 0.9f * p,
                center = Offset(size.width / 2f, size.height * 0.88f),
                style = Stroke(width = 6.dp.toPx() * (1f - p) + 1f),
            )
        }
    }
}
