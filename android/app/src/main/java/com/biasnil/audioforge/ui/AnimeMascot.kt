package com.biasnil.audioforge.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.PI
import kotlin.math.sin

// =============================================================================================
// ROUND 10 -- PLACEHOLDER. TEST ONLY.
//
// The seven drawn characters are gone from the app on purpose, not by accident: they were a lot of
// drawing for something nobody had asked to look at, and they were in the way of everything else.
// What is here now is a smile -- one round face with two eyes and a mouth -- and it is meant to be
// replaced. Nothing depends on how it looks, so everything below can be edited freely or deleted
// again in one go; the only thing the rest of the app calls is `AnimeMascot` (Home) and
// `RosterFigure` (the minigame's roster). `AnimeFigure` is the drawing itself.
//
// Every knob is in this one block. Change the colours, move the eyes, make the mouth wider -- it all
// lives here, and a smile is small enough to read in one screen.
// =============================================================================================

private val PLACEHOLDER = PlaceholderSmile()

/**
 * Everything the placeholder face is made of.
 *
 * @param face the round face
 * @param ink the eyes and the mouth
 * @param blush the two soft cheeks
 * @param halo the ring of light behind the head
 * @param eyeSpacing how far apart the eyes sit, as a fraction of the head's radius
 * @param eyeY where the eyes sit, as a fraction of the radius above the centre (negative is up)
 * @param eyeRadius the eyes' radius, as a fraction of the head's radius
 * @param mouthWidth the mouth's half-width, as a fraction of the head's radius
 * @param mouthDepth how far the smile dips below its corners, as a fraction of the radius
 * @param mouthY where the mouth sits, as a fraction of the radius below the centre
 * @param lineWidth the stroke used for eyes and mouth, as a fraction of the radius
 */
internal class PlaceholderSmile(
    val face: Color = Color(0xFFFFE3BC),
    val ink: Color = Color(0xFF2E2A33),
    val blush: Color = Color(0xFFFF9FB2),
    val halo: Color = Color(0xFFBFE9FF),
    val eyeSpacing: Float = 0.36f,
    val eyeY: Float = 0.14f,
    val eyeRadius: Float = 0.085f,
    val mouthWidth: Float = 0.34f,
    val mouthDepth: Float = 0.20f,
    val mouthY: Float = 0.30f,
    val lineWidth: Float = 0.06f,
)

/** What a face is doing right now. Read only while drawing, so changing it never recomposes anything. */
internal class FigureMotion {
    /** Seconds, always running: drives every cycle. */
    var clock by mutableFloatStateOf(0f)
    /** 0 calm, 1 dancing: the faster the song, the bigger the bounce and the mouth. */
    var groove by mutableFloatStateOf(0f)
    /** 0..1 while it is in the air after a tap; 0 otherwise. */
    var hop by mutableFloatStateOf(0f)
}

/**
 * The face, drawn. [look] is accepted so the call sites did not have to change while the cast is on
 * holiday; nothing of it is used, which is the point -- the placeholder is the same for every song.
 */
@Composable
internal fun AnimeFigure(look: MascotLook, motion: FigureMotion, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        drawPlaceholderSmile(motion)
    }
}

/** Seconds since the last frame, and a steady clock in [motion] for the drawing to read. */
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
 * The placeholder, one frame: a face that breathes, blinks on a four-second cycle, bounces with the
 * song it can hear ([FigureMotion.groove]) and lifts off the ground when tapped ([FigureMotion.hop]).
 */
private fun DrawScope.drawPlaceholderSmile(motion: FigureMotion) {
    val p = PLACEHOLDER
    val clock = motion.clock
    val groove = motion.groove.coerceIn(0f, 1f)
    val breath = 1f + 0.02f * sin(clock * 1.6f)
    val hop = if (motion.hop <= 0f) 0f else sin(motion.hop * PI.toFloat()) * 0.16f
    val dance = sin(clock * (2.2f + 2.4f * groove)) * groove

    val side = minOf(size.width, size.height) * 0.86f
    val radius = side / 2f * breath
    val cx = size.width / 2f + dance * side * 0.02f
    val cy = size.height / 2f - radius * hop

    // Halo behind the head, so the face reads on any backdrop.
    drawCircle(p.halo.copy(alpha = 0.30f), radius * 1.18f, Offset(cx, cy))
    drawCircle(p.halo.copy(alpha = 0.22f), radius * 1.34f, Offset(cx, cy))
    drawCircle(p.face, radius, Offset(cx, cy))

    // Cheeks.
    val blushR = radius * 0.15f
    drawCircle(p.blush.copy(alpha = 0.55f), blushR, Offset(cx - radius * 0.52f, cy + radius * 0.22f))
    drawCircle(p.blush.copy(alpha = 0.55f), blushR, Offset(cx + radius * 0.52f, cy + radius * 0.22f))

    // Eyes: open, and closed for a fifth of a second every four seconds.
    val blinkPhase = (clock % 4f) / 4f
    val blink = if (blinkPhase > 0.94f) 1f else 0f
    val eyeX = radius * p.eyeSpacing
    val eyeY = cy - radius * p.eyeY
    val stroke = Stroke(width = radius * p.lineWidth, cap = StrokeCap.Round)
    for (side2 in intArrayOf(-1, 1)) {
        val x = cx + side2 * eyeX
        if (blink > 0f) {
            drawLine(p.ink, Offset(x - radius * 0.10f, eyeY), Offset(x + radius * 0.10f, eyeY), stroke.width, StrokeCap.Round)
        } else {
            drawCircle(p.ink, radius * p.eyeRadius, Offset(x, eyeY))
            drawCircle(Color.White.copy(alpha = 0.85f), radius * p.eyeRadius * 0.34f,
                Offset(x - radius * 0.03f, eyeY - radius * 0.035f))
        }
    }

    // Mouth: a smile, opening up into a grin (and showing a little tongue) as the song picks up.
    val mouthY = cy + radius * p.mouthY
    val halfWidth = radius * p.mouthWidth * (1f + 0.18f * groove)
    val depth = radius * p.mouthDepth * (1f + 0.9f * groove)
    val mouth = Path().apply {
        moveTo(cx - halfWidth, mouthY)
        quadraticTo(cx, mouthY + depth * 2f, cx + halfWidth, mouthY)
    }
    if (groove > 0.45f) {
        // Open mouth: the same curve filled, closed along the top.
        val open = Path().apply {
            moveTo(cx - halfWidth, mouthY)
            quadraticTo(cx, mouthY + depth * 2.2f, cx + halfWidth, mouthY)
            close()
        }
        drawPath(open, p.ink.copy(alpha = 0.92f))
        drawCircle(p.blush, depth * 0.42f, Offset(cx, mouthY + depth * 1.25f))
    } else {
        drawPath(mouth, p.ink, style = stroke)
    }

    // A shadow on the floor that shrinks as it leaves the ground.
    if (hop > 0f) {
        drawOval(
            Color.Black.copy(alpha = 0.16f * (1f - hop)),
            topLeft = Offset(cx - radius * (1f - hop * 0.5f), size.height - radius * 0.16f),
            size = Size(radius * 2f * (1f - hop * 0.5f), radius * 0.22f),
        )
    }
}

/**
 * The Home screen's mascot. It bounces to the music, hops when tapped and says nothing: the speech
 * bubble is left for whatever replaces the placeholder.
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

/** One face on the minigame's roster: the same placeholder, each bobbing a little out of step. */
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
