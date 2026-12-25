package com.biasnil.audioforge.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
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

private data class LyricCursor(val index: Int, val sungWords: Int)

/**
 * The song's lyrics at the bottom of Clear mode and of the minigames, softly, so the bubbles stay the star.
 */
@Composable
fun BeatLyricsStrip(forceVisible: Boolean = false) {
    val container = LocalAppContainer.current
    val playback = container.playback
    val lyrics by container.lyrics.state.collectAsStateWithLifecycle()
    val stats by container.songData.stats.collectAsStateWithLifecycle()
    val current = playback.state.collectAsStateWithLifecycle().value.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val on = (UiReveal.cleanScreen || forceVisible) && settings.cleanLyrics
    val synced = (lyrics as? LyricsState.Synced)?.lines
    if (!on || synced == null || synced.isEmpty() || current == null) return

    val offsetMs = stats[current.uri]?.lyricsOffsetMs ?: 0L
    val cursor by produceState(
        initialValue = run {
            val shifted = playback.positionMs() - offsetMs
            val idx = currentLyricIndex(synced, shifted)
            val sung = synced.getOrNull(idx)?.words?.count { it.timeMs <= shifted } ?: 0
            LyricCursor(idx, sung)
        },
        playback,
        synced,
        offsetMs,
    ) {
        while (true) {
            val shifted = playback.positionMs() - offsetMs
            val idx = currentLyricIndex(synced, shifted)
            val words = synced.getOrNull(idx)?.words
            val sung = words?.count { it.timeMs <= shifted } ?: 0
            val next = LyricCursor(idx, sung)
            if (value != next) value = next
            delay(if (words.isNullOrEmpty()) 100L else 45L)
        }
    }

    val index = cursor.index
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
            if (previous != null) LyricRow(previous, sungWords = 0, big = false, dim = true)
            if (line != null && line.text.isNotBlank()) {
                AnimatedContent(
                    targetState = line,
                    transitionSpec = {
                        (
                            fadeIn(tween(280)) +
                                slideInVertically(tween(320)) { height -> height / 2 }
                            ).togetherWith(
                            fadeOut(tween(160)) +
                                slideOutVertically(tween(220)) { height -> -height / 3 },
                        )
                    },
                    label = "lyricLine",
                ) { shown ->
                    val wordsForShown = if (shown == line) cursor.sungWords else 0
                    GlowLine {
                        LyricRow(shown, sungWords = wordsForShown, big = true, dim = false)
                    }
                }
            }
            if (next != null && next.text.isNotBlank()) LyricRow(next, sungWords = 0, big = false, dim = true)
        }
    }
}

@Composable
private fun GlowLine(content: @Composable () -> Unit) {
    val animated = LocalBackdropAnimated.current
    val pulse = if (animated) {
        rememberInfiniteTransition(label = "lyricGlow").animateFloat(
            initialValue = 0.5f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(820, easing = LinearEasing), RepeatMode.Reverse),
            label = "lyricGlowPulse",
        )
    } else {
        null
    }

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Spacer(
            Modifier
                .matchParentSize()
                .graphicsLayer { alpha = pulse?.value ?: 0.75f }
                .drawWithCache {
                    val brush = Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.5f to Color.White.copy(alpha = 0.10f),
                        1f to Color.Transparent,
                    )
                    val radius = CornerRadius(size.height * 0.16f, size.height * 0.16f)
                    onDrawBehind {
                        drawRoundRect(brush = brush, cornerRadius = radius)
                    }
                },
        )
        content()
    }
}

@Composable
private fun LyricRow(line: SyncedLyricLine, sungWords: Int, big: Boolean, dim: Boolean) {
    val shadow = remember { Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 2f), 6f) }
    val text = remember(line, sungWords, dim) {
        if (line.words.isEmpty() || dim) {
            buildAnnotatedString { append(line.text) }
        } else {
            buildAnnotatedString {
                line.words.forEachIndexed { idx, word ->
                    val sung = idx < sungWords
                    withStyle(SpanStyle(color = Color.White.copy(alpha = if (sung) 1f else 0.6f))) {
                        append(word.text)
                    }
                }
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
