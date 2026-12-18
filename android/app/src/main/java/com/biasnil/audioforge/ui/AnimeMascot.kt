package com.biasnil.audioforge.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.R
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.PI
import kotlin.math.sin

/** Animated anime-style girl mascot shared by Home and the minigame roster. */

/** Motion parameters shared by the mascot drawing and the rhythm-game roster. */
internal class FigureMotion {
    /** Seconds, always running: drives every cycle. */
    var clock by mutableFloatStateOf(0f)
    /** 0 calm, 1 dancing: the faster the song, the bigger the bounce and the mouth. */
    var groove by mutableFloatStateOf(0f)
    /** 0..1 while it is in the air after a tap; 0 otherwise. */
    var hop by mutableFloatStateOf(0f)
}

/**
 * Draws the same recognizable mascot across Home and the minigame roster.
 */
@Composable
internal fun AnimeFigure(look: MascotLook, motion: FigureMotion, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.track_fusion_mascot),
        contentDescription = "Track Fusion anime girl mascot",
        contentScale = ContentScale.Fit,
        modifier = modifier.fillMaxSize().graphicsLayer {
            val breathing = sin(motion.clock * 1.6f)
            val hop = if (motion.hop <= 0f) 0f else sin(motion.hop * PI.toFloat())
            translationY = -(breathing * 0.006f + hop * 0.065f) * size.height
            rotationZ = sin(motion.clock * 1.15f) * motion.groove * 1.3f
            scaleX = 1f + breathing * 0.004f
            scaleY = 1f - breathing * 0.004f
        },
    )
}

/** Advances the mascot's gentle idle motion and one-shot tap hop while it is visible. */
@Composable
private fun RunFigureClock(motion: FigureMotion) {
    LaunchedEffect(motion) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    val dt = ((now - last) / 1_000_000_000.0).toFloat().coerceIn(0f, 0.05f)
                    motion.clock += dt
                    if (motion.hop > 0f) {
                        motion.hop += dt * 1.9f
                        if (motion.hop >= 1f) motion.hop = 0f
                    }
                }
                last = now
            }
        }
    }
}

/**
 * The Home screen's anime girl mascot. She sways with playback and hops when tapped.
 */
@Composable
fun AnimeMascot(modifier: Modifier = Modifier, onSay: (String?) -> Unit = {}) {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    if (!settings.animeMascot) return
    val playing by remember { container.playback.state.map { it.isPlaying }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = false)
    val playingNow by rememberUpdatedState(playing)
    val motion = remember { FigureMotion() }
    RunFigureClock(motion)
    LaunchedEffect(Unit) {
        // One line for as long as it is on screen, so nobody expects a character to speak.
        onSay(null)
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    val dt = ((now - last) / 1_000_000_000.0).toFloat().coerceIn(0f, 0.05f)
                    val target = if (playingNow) 0.85f else 0.22f
                    motion.groove += (target - motion.groove) * (dt * 3.0f).coerceAtMost(1f)
                }
                last = now
            }
        }
    }
    Box(
        modifier
            .fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                AeroSounds.play(AeroSounds.Kind.Tap)
                motion.hop = 0.001f
            },
        contentAlignment = Alignment.Center,
    ) {
        AnimeFigure(mascotFor(0), motion, Modifier.fillMaxSize())
    }
}

/** One mascot on the minigame roster, bobbing slightly out of step with the others. */
@Composable
internal fun RosterFigure(look: MascotLook, index: Int) {
    val motion = remember { FigureMotion() }
    LaunchedEffect(motion) { motion.clock = index * 0.37f }
    LaunchedEffect(motion) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    val dt = ((now - last) / 1_000_000_000.0).toFloat().coerceIn(0f, 0.05f)
                    motion.groove = 0.35f + 0.65f * (0.5f + 0.5f * sin((motion.clock + index) * 0.8f))
                }
                last = now
            }
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                AeroSounds.play(AeroSounds.Kind.Tap)
                motion.hop = 0.001f
            },
        contentAlignment = Alignment.Center,
    ) {
        AnimeFigure(look, motion, Modifier.fillMaxSize())
    }
}
