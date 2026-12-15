package com.biasnil.audioforge.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

private val MASCOT_REPLIES = listOf("Hehe!", "Again!", "Pop pop!", "That tickles~", "Music time?", "Nice taste!", "Ganbare!")

/** The sticker is 459 x 307; the picture is a little taller so there is room above her head for the hops. */
private const val FIG_W = 459f
private const val FIG_H = 400f
private const val STICKER_H = 307f

/** What a figure is doing right now. Read only while drawing, so changing it never recomposes anything. */
internal class FigureMotion {
    /** Seconds, always running: drives every cycle. */
    var clock by mutableFloatStateOf(0f)
    /** 0 standing (small idle bob), 1 walking (a quick bouncy shuffle). */
    var stride by mutableFloatStateOf(0f)
    /** 0..1 while she is in the air after a tap; 0 otherwise. */
    var hop by mutableFloatStateOf(0f)
    /** -1..1 lean into the direction she moves. */
    var lean by mutableFloatStateOf(0f)
    /** 0..1 how much she bounces to the music. */
    var groove by mutableFloatStateOf(0f)
}

/**
 * A character: the real sticker artwork, brought to life by moving the picture itself. She breathes, sways
 * and tilts her head, squashes and stretches as she bounces (to the music, when she walks, and in a big
 * jump after a tap), leans into the way she moves, throws a soft shadow on the ground and lets little
 * sparkles of her hair colour twinkle around her when she dances. The picture's shape is fixed, so give it a
 * width or a height.
 */
@Composable
internal fun AnimeFigure(look: MascotLook, motion: FigureMotion, modifier: Modifier = Modifier) {
    val sticker = ImageBitmap.imageResource(look.image)
    Canvas(modifier.aspectRatio(FIG_W / FIG_H)) {
        drawFigure(sticker, look, motion)
    }
}

private fun DrawScope.drawFigure(sticker: ImageBitmap, look: MascotLook, m: FigureMotion) {
    val u = size.width / FIG_W
    val tau = (2.0 * PI).toFloat()
    val groove = m.groove
    val stride = m.stride
    // Bounces: about 2 a second when walking, a calm 1.4 when dancing, a slow breath when standing.
    val rate = 0.45f + 1.5f * stride + 1.0f * groove
    val phase = m.clock * rate * tau
    val bounce = abs(sin(phase * 0.5f)) // 0 on the ground, 1 at the top of the bounce
    val big = max(stride, groove)

    var lift = bounce * (5f + 20f * big) * u
    var squashY = 1f + 0.012f * sin(m.clock * 2.1f * tau * 0.25f) + big * (0.07f * bounce - 0.035f * (1f - bounce))
    var tilt = sin(phase * 0.25f) * (1.6f + 4.5f * groove + 2.5f * stride) + m.lean * 7f

    // The tap: a big hop with a stretch on the way up and a squash on landing.
    val k = m.hop
    if (k > 0f) {
        val air = 4f * k * (1f - k)
        lift += air * 64f * u
        val landing = max(0f, 1f - k / 0.16f) + max(0f, (k - 0.84f) / 0.16f)
        squashY += 0.14f * air - 0.15f * landing
        tilt += sin(k * tau) * 9f
    }
    val squashX = 1f - (squashY - 1f) * 0.7f

    val w = size.width
    val groundY = size.height - 4f * u
    val pivot = Offset(w / 2f, groundY)

    // The shadow stays put and shrinks as she rises.
    val air01 = (lift / (70f * u)).coerceIn(0f, 1f)
    val shadowW = w * 0.62f * (1f - 0.35f * air01)
    drawOval(
        Color.Black.copy(alpha = 0.22f * (1f - 0.6f * air01)),
        topLeft = Offset(w / 2f - shadowW / 2f, groundY - 7f * u),
        size = Size(shadowW, 14f * u),
    )

    translate(left = 0f, top = -lift) {
        rotate(degrees = tilt, pivot = pivot) {
            scale(scaleX = squashX, scaleY = squashY, pivot = pivot) {
                drawImage(
                    image = sticker,
                    dstOffset = IntOffset(0, (size.height - STICKER_H * u - 6f * u).roundToInt()),
                    dstSize = IntSize(w.roundToInt(), (STICKER_H * u).roundToInt()),
                )
            }
        }
    }

    // Sparkles in her hair colour, twinkling around her while she dances or hops.
    val sparkle = max(groove, if (k > 0f) 1f else 0f)
    if (sparkle > 0.05f) {
        for (i in 0 until 5) {
            val seed = i * 1.7f
            val tw = 0.5f + 0.5f * sin(m.clock * (2.2f + i * 0.35f) * tau * 0.5f + seed * 3f)
            val x = w * (0.12f + 0.76f * ((i * 0.37f + 0.1f) % 1f))
            val y = size.height * (0.10f + 0.5f * ((i * 0.53f + 0.2f) % 1f)) - lift * 0.4f
            val r = (4f + 4f * tw) * u * 1.6f
            val c = look.hair.copy(alpha = 0.85f * sparkle * tw)
            drawLine(c, Offset(x - r, y), Offset(x + r, y), strokeWidth = 2f * u * 1.4f, cap = StrokeCap.Round)
            drawLine(c, Offset(x, y - r), Offset(x, y + r), strokeWidth = 2f * u * 1.4f, cap = StrokeCap.Round)
            drawCircle(Color.White.copy(alpha = 0.9f * sparkle * tw), radius = r * 0.28f, center = Offset(x, y))
        }
    }
}

/** Advances [FigureMotion.clock] every frame, runs a hop (after a tap) on top of whatever else she is doing, and calls [onTick]. */
@Composable
private fun RunFigureClock(motion: FigureMotion, onTick: (dt: Float) -> Unit = {}) {
    val tick by rememberUpdatedState(onTick)
    LaunchedEffect(motion) {
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
            last = now
            motion.clock += dt
            if (motion.hop > 0f) {
                motion.hop += dt / 0.6f
                if (motion.hop >= 1f) motion.hop = 0f
            }
            tick(dt)
        }
    }
}

private fun easeOut(t: Float): Float { val u = 1f - t; return 1f - u * u * u }

/**
 * The UI mascot: a whole character of the song's decade who lives on Home. She walks in from the edge of the
 * screen, stays a while (swaying, dancing to the music when it plays, hopping now and then), then walks off
 * the other side; after a short wait the next one walks in. Tapping her makes her jump and say her
 * catchphrase or something else through [onSay] (null once she has finished).
 */
@Composable
fun AnimeMascot(modifier: Modifier = Modifier, onSay: (String?) -> Unit = {}) {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val year by remember { container.playback.state.map { it.current?.year ?: 0 }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = 0)
    val playing by remember { container.playback.state.map { it.isPlaying }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = false)
    var visit by remember { mutableIntStateOf(0) }
    var taps by remember { mutableIntStateOf(0) }
    val look = mascotFor(year, settings.animeEraStyle, visit)
    val motion = remember { FigureMotion() }
    var offsetPx by remember { mutableFloatStateOf(100000f) }
    val density = LocalDensity.current
    val playingNow by rememberUpdatedState(playing)

    LaunchedEffect(taps) {
        if (taps > 0) {
            onSay(if (taps % 3 == 1) look.line else MASCOT_REPLIES[taps % MASCOT_REPLIES.size])
            delay(2000)
            onSay(null)
        }
    }

    BoxWithConstraints(modifier.fillMaxWidth().height(116.dp)) {
        val figW = with(density) { 132.dp.toPx() }
        val stageW = with(density) { maxWidth.toPx() }
        val home = stageW - figW - with(density) { 12.dp.toPx() }

        // The visits: walk in from the right, stay, walk out on the left, wait, and the next one comes.
        var phase by remember { mutableIntStateOf(0) }
        var phaseT by remember { mutableFloatStateOf(0f) }
        var stay by remember { mutableFloatStateOf(14f) }
        var napT by remember { mutableFloatStateOf(0f) }
        RunFigureClock(motion) { dt ->
            phaseT += dt
            // The music makes her dance; it fades in and out.
            val grooveTarget = if (playingNow && phase == 1) 1f else 0f
            motion.groove += (grooveTarget - motion.groove) * (dt * 4f).coerceAtMost(1f)
            when (phase) {
                0 -> { // walking in
                    val k = (phaseT / 2.6f).coerceIn(0f, 1f)
                    offsetPx = stageW + (home - stageW) * easeOut(k)
                    motion.stride = 1f - 0.2f * k
                    motion.lean = -(1f - k)
                    if (k >= 1f) { phase = 1; phaseT = 0f; stay = 12f + (visit % 3) * 3f }
                }
                1 -> { // staying: sways, taps her feet, and hops now and then
                    motion.stride += (0f - motion.stride) * (dt * 5f).coerceAtMost(1f)
                    motion.lean += (0f - motion.lean) * (dt * 5f).coerceAtMost(1f)
                    offsetPx = home + sin(motion.clock * 0.9f) * 6f * (1f + motion.groove)
                    napT += dt
                    if (napT > 3.6f && motion.hop == 0f) { napT = 0f; motion.hop = 0.001f }
                    if (phaseT > stay) { phase = 2; phaseT = 0f }
                }
                2 -> { // walking out on the left
                    val k = (phaseT / 3.6f).coerceIn(0f, 1f)
                    offsetPx = home + (-figW * 1.3f - home) * k
                    motion.stride += (1f - motion.stride) * (dt * 6f).coerceAtMost(1f)
                    motion.lean = 1f
                    if (k >= 1f) { phase = 3; phaseT = 0f }
                }
                else -> { // away from the screen for a while
                    motion.stride = 0f
                    offsetPx = 100000f
                    if (phaseT > 5f) { visit++; phase = 0; phaseT = 0f; napT = 0f }
                }
            }
        }

        Box(
            Modifier
                .graphicsLayer { translationX = offsetPx }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    AeroSounds.play(AeroSounds.Kind.Tap)
                    taps++
                    motion.hop = 0.001f
                },
        ) {
            AnimeFigure(look, motion, Modifier.width(132.dp))
        }
    }
}

/**
 * One character of the roster on the minigame's page: she dances in place (each a little out of step with
 * the next) and hops when tapped.
 */
@Composable
internal fun RosterFigure(look: MascotLook, index: Int) {
    val motion = remember { FigureMotion() }
    LaunchedEffect(motion) { motion.clock = index * 0.37f }
    RunFigureClock(motion) {
        // A slow dance: bounces and steps, with a rest now and then.
        val t = motion.clock + index * 1.1f
        val dance = 0.5f + 0.5f * sin(t * 0.8f)
        motion.groove = 0.35f + 0.65f * dance
        motion.stride = 0.25f * dance
        motion.lean = sin(t * 1.7f) * 0.4f
    }
    Box(
        Modifier
            .fillMaxSize()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                AeroSounds.play(AeroSounds.Kind.Tap)
                motion.hop = 0.001f
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimeFigure(look, motion, Modifier.fillMaxHeight())
    }
}
