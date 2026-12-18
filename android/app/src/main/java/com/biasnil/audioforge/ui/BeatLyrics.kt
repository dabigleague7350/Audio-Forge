package com.biasnil.audioforge.ui

import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.lyrics.LyricsState
import com.biasnil.audioforge.lyrics.SyncedLyricLine
import com.biasnil.audioforge.lyrics.currentLyricIndex
import kotlinx.coroutines.delay

/**
 * The song's lyrics at the bottom of Clear mode and of the minigames, softly, so the bubbles stay the star. Only songs whose
 * lyrics carry time tags are shown (plain text has no "exact line" to follow); the line being sung is
 * big, the one before and after are smaller, and with word-timed (enhanced .lrc) lyrics the sung words
 * light up. It takes no touches, so it never gets in the way of a bubble.
 */
@Composable
fun BeatLyricsStrip(forceVisible: Boolean = false) {
    val container = LocalAppContainer.current
    val playback = container.playback
    val lyrics by container.lyrics.state.collectAsStateWithLifecycle()
    val stats by container.songData.stats.collectAsStateWithLifecycle()
    val current = playback.state.collectAsStateWithLifecycle().value.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    // Shown in Clear mode and in the minigames alike, unless the lyrics are hidden in Settings or the options.
    val on = (UiReveal.cleanScreen || forceVisible) && settings.cleanLyrics
    val synced = (lyrics as? LyricsState.Synced)?.lines
    if (!on || synced == null || synced.isEmpty() || current == null) return

    val offsetMs = stats[current.uri]?.lyricsOffsetMs ?: 0L
    // Polled quickly while shown, so a line changes right on its time.
    val position by produceState(initialValue = playback.positionMs(), playback) {
        while (true) {
            value = playback.positionMs()
            delay(40)
        }
    }
    val shifted = position - offsetMs
    val index = currentLyricIndex(synced, shifted)
    val previous = synced.getOrNull(index - 1)?.takeIf { index >= 1 && it.text.isNotBlank() }
    val line = synced.getOrNull(index)
    val next = synced.getOrNull(index + 1)

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 72.dp, end = 72.dp, bottom = 30.dp)
                .alpha(0.75f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (previous != null) LyricRow(previous, shifted, big = false, dim = true)
            // Round 10: the line being sung arrives rather than replacing the last one on a frame. It
            // slides up out of the line below, the word being sung gets a glow, and the line holds its
            // brightness for a moment before it dims back -- so Clear mode reads as a performance.
            if (line != null && line.text.isNotBlank()) {
                androidx.compose.animation.AnimatedContent(
                    targetState = line,
                    transitionSpec = {
                        (
                            androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(280)) +
                                androidx.compose.animation.slideInVertically(
                                    animationSpec = androidx.compose.animation.core.tween(320),
                                ) { height -> height / 2 }
                            ).togetherWith(
                            androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160)) +
                                androidx.compose.animation.slideOutVertically(
                                    animationSpec = androidx.compose.animation.core.tween(220),
                                ) { height -> -height / 3 }
                        )
                    },
                    label = "lyricLine",
                ) { shown ->
                    GlowLine(linePosition = shifted) {
                        LyricRow(shown, shifted, big = true, dim = false)
                    }
                }
            }
            if (next != null && next.text.isNotBlank()) LyricRow(next, shifted, big = false, dim = true)
        }
    }
}

/**
 * The soft light behind the line being sung. It breathes for as long as the line lasts and it is drawn
 * behind the text, never over it, so it can never make the words harder to read.
 */
@Composable
private fun GlowLine(linePosition: Long, content: @Composable () -> Unit) {
    val pulse = 0.5f + 0.5f * kotlin.math.sin(linePosition / 260.0).toFloat()
    Box(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.5f to Color.White.copy(alpha = 0.05f + 0.05f * pulse),
                        1f to Color.Transparent,
                    ),
                    cornerRadius = CornerRadius(size.height * 0.16f, size.height * 0.16f),
                )
            },
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun LyricRow(line: SyncedLyricLine, positionMs: Long, big: Boolean, dim: Boolean) {
    val shadow = remember { Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 2f), 6f) }
    val text = if (line.words.isEmpty() || dim) {
        buildAnnotatedString { append(line.text) }
    } else {
        buildAnnotatedString {
            line.words.forEach { word ->
                val sung = word.timeMs <= positionMs
                withStyle(SpanStyle(color = Color.White.copy(alpha = if (sung) 1f else 0.6f))) { append(word.text) }
            }
        }
    }
    Text(
        text = text,
        style = TextStyle(
            color = Color.White.copy(alpha = if (dim) 0.7f else 1f),
            fontSize = if (big) 22.sp else 15.sp,
            fontWeight = if (big) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            shadow = shadow,
        ),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth(),
    )
}
