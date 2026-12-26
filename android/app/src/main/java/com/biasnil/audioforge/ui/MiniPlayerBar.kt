package com.biasnil.audioforge.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.border
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.biasnil.audioforge.R
import com.biasnil.audioforge.playback.PlaybackState

/**
 * The compact floating player: cover, title, a small playback pulse, transport and progress.
 * Tap or swipe up for Now Playing.
 */
@Composable
fun MiniPlayerBar(state: PlaybackState, onOpenNowPlaying: () -> Unit, modifier: Modifier = Modifier) {
    val track = state.current ?: return
    val playback = LocalAppContainer.current.playback
    val positionState = rememberPlaybackPositionMs()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = MotionTokens.pressSpring(),
        label = "miniPlayerPress",
    )

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.12f),
        shape = RoundedCornerShape(50),
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .padding(horizontal = DockMetrics.horizontalInset, vertical = DockMetrics.verticalGap),
    ) {
        Box(
            Modifier
                .clip(RoundedCornerShape(50))
                .aeroGloss(36.dp, strength = 0.55f)
                .border(3.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(50))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(interactionSource = interaction, indication = null, onClick = onOpenNowPlaying)
                    .pointerInput(Unit) {
                        var dragged = 0f
                        detectVerticalDragGestures(
                            onDragStart = { dragged = 0f },
                            onDragEnd = { if (dragged < -30f) onOpenNowPlaying() },
                            onVerticalDrag = { _, amount -> dragged += amount },
                        )
                    }
                    .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedContent(
                    targetState = track,
                    contentKey = { it.uri },
                    transitionSpec = {
                        (fadeIn(MotionTokens.contentTween()) +
                            slideInVertically(MotionTokens.contentTween()) { it / 5 }) togetherWith
                            fadeOut(MotionTokens.quickTween())
                    },
                    modifier = Modifier.weight(1f),
                    label = "miniPlayerTrack",
                ) { shown ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CoverImage(shown, decodeSize = 40.dp, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.width(12.dp))
                        val (title, subtitle) = nowPlayingText(shown, state.liveTitle)
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        MiniPlayerVisualizer(
                            isPlaying = state.isPlaying,
                            modifier = Modifier.width(18.dp).height(20.dp),
                        )
                    }
                }
                // Previous, play/pause, next: always in this order, left to right.
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalLayoutDirection provides LayoutDirection.Ltr
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = playback::previous) {
                            Icon(AppIcons.SkipPrevious, contentDescription = stringResource(R.string.previous))
                        }
                        IconButton(onClick = playback::togglePlayPause) {
                            AnimatedContent(
                                targetState = state.isPlaying,
                                transitionSpec = {
                                    (scaleIn(MotionTokens.pressSpring(), initialScale = 0.82f) +
                                        fadeIn(MotionTokens.quickTween())) togetherWith
                                        (scaleOut(MotionTokens.quickTween(), targetScale = 0.90f) +
                                            fadeOut(MotionTokens.quickTween()))
                                },
                                label = "miniPlayerPlayPause",
                            ) { playing ->
                                Icon(
                                    imageVector = if (playing) AppIcons.Pause else AppIcons.Play,
                                    contentDescription = stringResource(if (playing) R.string.pause else R.string.play),
                                )
                            }
                        }
                        IconButton(onClick = playback::next) {
                            Icon(AppIcons.SkipNext, contentDescription = stringResource(R.string.next))
                        }
                    }
                }
            }
            // Thin progress line, inset from the rounded corners with round ends.
            val lineColour = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
            val fillColour = MaterialTheme.colorScheme.primary
            Canvas(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 30.dp, end = 30.dp, bottom = 6.dp)
                    .fillMaxWidth()
                    .height(3.dp),
            ) {
                val fraction = if (state.durationMs > 0) (positionState.value.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f
                val round = CornerRadius(size.height / 2f)
                drawRoundRect(lineColour, cornerRadius = round)
                val filled = size.width * fraction
                val left = if (layoutDirection == LayoutDirection.Rtl) size.width - filled else 0f
                drawRoundRect(fillColour, topLeft = Offset(left, 0f), size = Size(filled, size.height), cornerRadius = round)
            }
        }
    }
}

/** A playback-activity cue, not an audio spectrum analyser. It settles down when playback is paused. */
@Composable
private fun MiniPlayerVisualizer(isPlaying: Boolean, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    // 1 = dancing, 0 = at rest: the bars ease between the two instead of jumping.
    val life = animateFloatAsState(if (isPlaying) 1f else 0f, MotionTokens.contentTween(), label = "miniPlayerLife")
    val settling by remember(life) { derivedStateOf { life.value > 0.001f } }
    // The endless animations only run while the bars are moving.
    val dance: List<State<Float>>? = if (isPlaying || settling) {
        val transition = rememberInfiniteTransition(label = "miniPlayerVisualizer")
        listOf(
            transition.animateFloat(
                initialValue = 0.22f,
                targetValue = 0.92f,
                animationSpec = infiniteRepeatable(tween(500, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse),
                label = "miniPlayerBar1",
            ),
            transition.animateFloat(
                initialValue = 0.46f,
                targetValue = 0.76f,
                animationSpec = infiniteRepeatable(tween(620, delayMillis = 80, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse),
                label = "miniPlayerBar2",
            ),
            transition.animateFloat(
                initialValue = 0.30f,
                targetValue = 1.00f,
                animationSpec = infiniteRepeatable(tween(540, delayMillis = 150, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse),
                label = "miniPlayerBar3",
            ),
            transition.animateFloat(
                initialValue = 0.40f,
                targetValue = 0.82f,
                animationSpec = infiniteRepeatable(tween(660, delayMillis = 230, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse),
                label = "miniPlayerBar4",
            ),
            transition.animateFloat(
                initialValue = 0.24f,
                targetValue = 0.90f,
                animationSpec = infiniteRepeatable(tween(560, delayMillis = 310, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse),
                label = "miniPlayerBar5",
            ),
        )
    } else {
        null
    }
    // Everything that moves is read while drawing, so the bars don't recompose anything.
    Canvas(modifier) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val alive = life.value
        val color = accent.copy(alpha = accent.alpha * (0.62f + 0.38f * alive))
        val count = MiniPlayerRest.size
        val gap = size.width * 0.14f
        val barWidth = (size.width - gap * (count - 1)) / count
        val minHeight = 2.dp.toPx().coerceAtMost(size.height)
        MiniPlayerRest.forEachIndexed { index, rest ->
            val moving = dance?.get(index)?.value ?: rest
            val barHeight = (size.height * (rest + (moving - rest) * alive)).coerceIn(minHeight, size.height)
            drawRoundRect(
                color = color,
                topLeft = Offset(index * (barWidth + gap), (size.height - barHeight) / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

/** The bar heights while nothing plays. */
private val MiniPlayerRest = floatArrayOf(0.24f, 0.43f, 0.62f, 0.43f, 0.24f)
