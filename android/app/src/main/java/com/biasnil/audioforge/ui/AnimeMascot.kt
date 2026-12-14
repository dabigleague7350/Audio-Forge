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

/** The sticker is 459 x 307; the legs and skirt drawn under it make the whole figure 459 x 592. */
private const val FIG_W = 459f
private const val FIG_H = 592f

/** What a figure is doing right now. Read only while drawing, so changing it never recomposes anything. */
internal class FigureMotion {
    /** Seconds, always running: drives every cycle. */
    var clock by mutableFloatStateOf(0f)
    /** 0 standing (small idle tap), 1 walking. */
    var stride by mutableFloatStateOf(0f)
    /** 0..1 while she is in the air after a tap; 0 otherwise. */
    var hop by mutableFloatStateOf(0f)
    /** -1..1 lean into the direction she walks. */
    var lean by mutableFloatStateOf(0f)
    /** 0..1 how much she bounces to the music. */
    var groove by mutableFloatStateOf(0f)
}

/**
 * A whole character: the sticker (head, shoulders, her hands) with a skirt, legs, socks and shoes drawn
 * under it. The legs swing as she walks, tap on the spot when she stands and tuck up when she jumps; the
 * skirt sways with them; a soft shadow stays on the ground. The picture's shape is fixed, so give it a width
 * or a height.
 */
@Composable
internal fun AnimeFigure(look: MascotLook, motion: FigureMotion, modifier: Modifier = Modifier) {
    val sticker = ImageBitmap.imageResource(look.image)
    val skirtPath = remember { Path() }
    Canvas(modifier.aspectRatio(FIG_W / FIG_H)) {
        drawFigure(sticker, look, motion, skirtPath)
    }
}

private fun DrawScope.drawFigure(sticker: ImageBitmap, look: MascotLook, m: FigureMotion, skirt: Path) {
    val u = size.width / FIG_W
    val clock = m.clock
    val stride = m.stride
    val groove = m.groove
    val hop = m.hop
    val tau = (2.0 * PI).toFloat()
    // Walking steps about twice a second, dancing a bit slower, standing barely at all.
    val rate = 0.9f + 1.1f * stride + 0.9f * groove
    val phase = clock * rate * tau
    val skin = Color(0xFFFFE3D3)
    val skinShade = Color(0xFFF2C6AE)

    val hipX = 229f * u
    val hipY = 318f * u
    val groundY = 586f * u
    val legLen = groundY - hipY - 16f * u

    // Up in the air (a tap), plus the bounce of every step or beat.
    val air = sin(PI * hop).toFloat() * 70f * u
    val step = abs(sin(phase)) * (9f * stride + 6f * groove) * u
    val lift = air + step
    val squash = if (hop > 0f) 0f else (1f - abs(cos(phase))).let { it * it } * (0.04f * groove + 0.02f * stride)

    // The shadow stays on the ground and shrinks as she rises.
    val shrink = 1f - (lift / (90f * u)).coerceIn(0f, 0.6f)
    drawOval(
        Color.Black.copy(alpha = 0.22f * shrink),
        topLeft = Offset(hipX - 105f * u * shrink, groundY - 8f * u),
        size = Size(210f * u * shrink, 22f * u),
    )

    val lean = m.lean * 5f + sin(clock * 1.3f) * 1.2f
    rotate(lean, pivot = Offset(hipX, groundY)) {
        scale(1f + squash, 1f - squash * 1.6f, pivot = Offset(hipX, groundY)) {
            // --- Legs (behind the skirt). ---
            val swing = (32f * stride + 14f * groove + 3f) * (PI / 180f).toFloat()
            val tuck = hop > 0f
            for (side in 0..1) {
                val dir = if (side == 0) 1f else -1f
                val a = if (tuck) dir * 0.30f * sin(PI * hop).toFloat() else sin(phase) * dir * swing
                // The leg that swings forward lifts its foot off the ground.
                val footLift = if (tuck) 56f * u * sin(PI * hop).toFloat()
                else max(0f, cos(phase) * dir) * (20f * stride + 8f * groove + 2f) * u
                val hip = Offset(hipX - dir * 36f * u, hipY - lift)
                val foot = Offset(hip.x + sin(a) * legLen, hip.y + cos(a) * legLen - footLift)
                // Thigh and calf in skin, the sock over the lower half, then the shoe.
                drawLine(skin, hip, foot, strokeWidth = 30f * u, cap = StrokeCap.Round)
                drawLine(skinShade, Offset(hip.x + 6f * u, hip.y), Offset(foot.x + 6f * u, foot.y), strokeWidth = 8f * u, cap = StrokeCap.Round)
                val knee = Offset(hip.x + (foot.x - hip.x) * 0.45f, hip.y + (foot.y - hip.y) * 0.45f)
                drawLine(Color.White, knee, foot, strokeWidth = 33f * u, cap = StrokeCap.Butt)
                drawLine(look.trim.copy(alpha = 0.9f), knee, Offset(knee.x + (foot.x - knee.x) * 0.12f, knee.y + (foot.y - knee.y) * 0.12f), strokeWidth = 33f * u, cap = StrokeCap.Butt)
                drawOval(look.shoe, topLeft = Offset(foot.x - 26f * u, foot.y - 12f * u), size = Size(64f * u, 34f * u))
                drawOval(Color.White.copy(alpha = 0.35f), topLeft = Offset(foot.x - 10f * u, foot.y - 6f * u), size = Size(26f * u, 9f * u))
            }

            // --- The sticker, lifted with her. ---
            drawImage(
                image = sticker,
                dstOffset = IntOffset(0, (-lift).roundToInt()),
                dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), (307f * u).roundToInt().coerceAtLeast(1)),
            )

            // --- The skirt, over the sticker's cut edge, swaying against the legs. ---
            val sway = sin(phase + 1.2f) * (14f * stride + 7f * groove + 3f) * u
            val top = 268f * u - lift
            val hem = 392f * u - lift * 0.9f
            skirt.reset()
            skirt.moveTo(hipX - 86f * u, top)
            skirt.lineTo(hipX + 86f * u, top)
            skirt.cubicTo(hipX + 120f * u + sway, top + 50f * u, hipX + 130f * u + sway, hem - 30f * u, hipX + 128f * u + sway * 1.4f, hem)
            // A wavy hem.
            skirt.quadraticBezierTo(hipX + 64f * u + sway, hem + 18f * u, hipX + sway * 0.6f, hem + 2f * u)
            skirt.quadraticBezierTo(hipX - 64f * u + sway, hem + 18f * u, hipX - 128f * u + sway * 1.4f, hem)
            skirt.cubicTo(hipX - 130f * u + sway, hem - 30f * u, hipX - 120f * u + sway, top + 50f * u, hipX - 86f * u, top)
            skirt.close()
            drawPath(skirt, look.skirt)
            // Pleats, a hem line and the belt, in the trim colour.
            for (k in -3..3) {
                val x0 = hipX + k * 26f * u
                drawLine(Color.Black.copy(alpha = 0.14f), Offset(x0, top + 14f * u), Offset(x0 + k * 7f * u + sway * 0.9f, hem - 6f * u), strokeWidth = 4f * u, cap = StrokeCap.Round)
            }
            drawLine(look.trim, Offset(hipX - 122f * u + sway * 1.3f, hem - 6f * u), Offset(hipX + 122f * u + sway * 1.3f, hem - 6f * u), strokeWidth = 7f * u, cap = StrokeCap.Round)
            drawLine(look.trim, Offset(hipX - 86f * u, top + 3f * u), Offset(hipX + 86f * u, top + 3f * u), strokeWidth = 11f * u, cap = StrokeCap.Round)

            // --- Little lights drifting up around her while she grooves or walks. ---
            val joy = max(groove, 0.4f * stride)
            if (joy > 0.05f) {
                for (k in 0 until 3) {
                    val t = ((clock * 0.7f) + k / 3f) % 1f
                    val x = hipX + (k - 1) * 150f * u + sin(t * tau + k) * 18f * u
                    val y = 190f * u - t * 160f * u - lift
                    drawCircle(Color.White.copy(alpha = sin(PI * t).toFloat() * 0.8f * joy), radius = (5f + 5f * (1f - t)) * u, center = Offset(x, y))
                }
            }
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

    BoxWithConstraints(modifier.fillMaxWidth().height(138.dp)) {
        val figW = with(density) { 104.dp.toPx() }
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
            AnimeFigure(look, motion, Modifier.width(104.dp))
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
