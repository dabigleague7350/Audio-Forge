package com.biasnil.audioforge.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private val MASCOT_REPLIES = listOf("Hehe!", "Again!", "Pop pop!", "That tickles~", "Music time?", "Nice taste!", "Ganbare!")

/**
 * The UI mascot: the anime character of the song's decade sits on Home, bobbing gently (faster and with
 * more sway while music plays), and hops with a squash when she is tapped, saying her catchphrase or
 * something else through [onSay] (null once she has finished). Replaces the old album-cover stickers.
 */
@Composable
fun AnimeMascot(modifier: Modifier = Modifier, onSay: (String?) -> Unit = {}) {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val year by remember { container.playback.state.map { it.current?.year ?: 0 }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = 0)
    val playing by remember { container.playback.state.map { it.isPlaying }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = false)
    var taps by remember { mutableIntStateOf(0) }
    val look = mascotFor(year, settings.animeEraStyle, taps)
    val scope = rememberCoroutineScope()
    val hop = remember { Animatable(0f) }

    val infinite = rememberInfiniteTransition(label = "mascot")
    val bob by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(if (playing) 520 else 2200, easing = LinearEasing), RepeatMode.Restart),
        label = "mascotBob",
    )

    LaunchedEffect(taps) {
        if (taps > 0) {
            onSay(if (taps % 3 == 1) look.line else MASCOT_REPLIES[taps % MASCOT_REPLIES.size])
            delay(2000)
            onSay(null)
        }
    }

    Image(
        painter = painterResource(look.image),
        contentDescription = "${look.name}, ${look.decade}",
        contentScale = ContentScale.Fit,
        modifier = modifier
            .width(104.dp)
            .aspectRatio(459f / 307f)
            .graphicsLayer {
                val h = hop.value
                val lift = (if (playing) 6.dp else 2.dp).toPx() * abs(sin(PI * bob).toFloat())
                translationY = -lift - 20.dp.toPx() * sin(PI * h).toFloat()
                rotationZ = (if (playing) 3.5f else 1.5f) * sin(2.0 * PI * bob).toFloat() + 10f * sin(2.0 * PI * h).toFloat()
                // Stretches in the air, about her feet.
                scaleY = 1f + 0.10f * sin(PI * h).toFloat()
                scaleX = 1f - 0.05f * sin(PI * h).toFloat()
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                AeroSounds.play(AeroSounds.Kind.Tap)
                taps++
                scope.launch {
                    hop.snapTo(0f)
                    hop.animateTo(1f, tween(520, easing = LinearEasing))
                }
            },
    )
}
