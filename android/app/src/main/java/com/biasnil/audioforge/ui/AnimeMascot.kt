package com.biasnil.audioforge.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.PI
import kotlin.math.sin

/** Motion parameters shared by the Home companion and the minigame roster. */
internal class FigureMotion {
    /** Seconds, always running while the figure is visible. */
    var clock by mutableFloatStateOf(0f)
    /** 0 calm, 1 dancing: playback makes the sway and bounce more pronounced. */
    var groove by mutableFloatStateOf(0f)
    /** 0..1 while it is in the air after a tap; 0 otherwise. */
    var hop by mutableFloatStateOf(0f)
}

/** Draws the selected Vocal-synth guest with the same motion in Home and the roster. */
@Composable
internal fun AnimeFigure(look: MascotLook, motion: FigureMotion, modifier: Modifier = Modifier, motionEnabled: Boolean = true) {
    Box(
        modifier.fillMaxSize().graphicsLayer {
            if (motionEnabled) {
                val breathing = sin(motion.clock * 1.6f)
                val hop = if (motion.hop <= 0f) 0f else sin(motion.hop * PI.toFloat())
                translationY = -(breathing * 0.006f + hop * 0.065f) * size.height
                rotationZ = sin(motion.clock * 1.15f) * motion.groove * 1.3f
                scaleX = 1f + breathing * 0.004f
                scaleY = 1f - breathing * 0.004f
            } else {
                translationY = 0f
                rotationZ = 0f
                scaleX = 1f
                scaleY = 1f
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        val sourceImage = look.image
        if (sourceImage != null) {
            Image(
                painter = painterResource(sourceImage),
                contentDescription = "${look.name}, original supplied Vocal-synth artwork",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // No solo source image was supplied for this guest. Use a designed identity card,
            // not a crop or a reused picture of another character.
            val shape = RoundedCornerShape(20.dp)
            Column(
                Modifier.fillMaxWidth(0.94f)
                    .clip(shape)
                    .background(Brush.verticalGradient(listOf(look.color, look.color.copy(alpha = 0.78f))))
                    .border(1.dp, Color.White.copy(alpha = 0.76f), shape)
                    .padding(horizontal = 5.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Box(
                    Modifier.size(42.dp).clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f))
                        .border(1.5.dp, Color.White.copy(alpha = 0.78f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(look.name.take(1), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
                }
                Text(look.name.uppercase(), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                Text("SOURCE ART NOT INCLUDED", color = Color.White.copy(alpha = 0.92f), fontSize = 6.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Advances the figure's idle motion and one-shot tap hop while it is visible. */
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
 * Home's rotating Vocal-synth guest. The companion changes periodically, dances more while music is
 * playing, shows a short supportive line, and advances immediately when tapped.
 */
@Composable
fun AnimeMascot(modifier: Modifier = Modifier, onSay: (String?) -> Unit = {}) {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    if (!settings.animeMascot) return
    val playing by remember { container.playback.state.map { it.isPlaying }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = false)
    var taps by remember { mutableIntStateOf(0) }
    val lines = if (playing) listOf("This one's warm!", "Turn up the glow.", "Forged for replay.")
        else listOf("Take your time~", "Spark a song?", "I saved your spot.")
    val line = lines[taps % lines.size]
    LaunchedEffect(line, settings.mascotReactions) { onSay(if (settings.mascotReactions) line else null) }
    val beat = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(playing, settings.mascotMotion) {
        beat.snapTo(0f)
        while (settings.mascotMotion) {
            val ms = if (playing) 420 else 1600
            beat.animateTo(1f, androidx.compose.animation.core.tween(ms))
            beat.animateTo(0f, androidx.compose.animation.core.tween(ms))
        }
    }
    androidx.compose.foundation.layout.Column(
        modifier.clickable { taps++ },
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
    ) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(
                if (playing) com.biasnil.audioforge.R.drawable.mascot_ember_happy else com.biasnil.audioforge.R.drawable.mascot_ember,
            ),
            contentDescription = "Ember",
            modifier = androidx.compose.ui.Modifier.weight(1f).graphicsLayer {
                scaleY = 1f + 0.05f * beat.value
                translationY = -4.dp.toPx() * beat.value
            },
        )
        if (settings.mascotReactions) {
            androidx.compose.material3.Text(line, color = androidx.compose.ui.graphics.Color.White, fontSize = 11.sp, maxLines = 1)
        }
    }
}

/** One member of the four-guest roster, bobbing slightly out of step with the others. */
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
                    motion.clock += dt
                    if (motion.hop > 0f) {
                        motion.hop += dt * 1.9f
                        if (motion.hop >= 1f) motion.hop = 0f
                    }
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
