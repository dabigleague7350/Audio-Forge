package com.biasnil.audioforge.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.foundation.layout.fillMaxSize

private val MASCOT_REPLIES = listOf("Hehe!", "Again!", "Pop pop!", "That tickles~", "Music time?", "Nice taste!", "Ganbare!")

/**
 * What a figure is doing right now. Read only while drawing, so changing it never recomposes anything.
 */
internal class FigureMotion {
    /** Seconds, always running: drives every cycle. */
    var clock by mutableFloatStateOf(0f)
    /** 0 standing (small idle bob), 1 dancing (a quick bouncy shuffle). */
    var stride by mutableFloatStateOf(0f)
    /** 0..1 while she is in the air after a tap; 0 otherwise. */
    var hop by mutableFloatStateOf(0f)
    /** -1..1 lean into the direction she moves. */
    var lean by mutableFloatStateOf(0f)
    /** 0..1 how much she bounces to the music. */
    var groove by mutableFloatStateOf(0f)
}

// ---------------------------------------------------------------------------------------------
// The cast, drawn rather than pasted
// ---------------------------------------------------------------------------------------------

/**
 * The app's mascots, redrawn from nothing in Round 7. The old artwork was a set of pasted stickers;
 * now every character is drawn with the canvas itself, in one chibi style, with her own hair shape,
 * bow, eye colour and outfit worked out from her [MascotLook]. Because they are drawn, they can
 * blink, breathe, wave, bounce to the beat and squash when they land, and they stay sharp at any
 * size instead of going soft when they are scaled up.
 */
@Composable
internal fun AnimeFigure(look: MascotLook, motion: FigureMotion, modifier: Modifier = Modifier) {
    Canvas(modifier.aspectRatio(0.66f)) {
        drawChibi(look, motion)
    }
}

/** The six hair shapes, picked from the character's own artwork id, so the cast stays distinct. */
private fun styleOf(look: MascotLook): Int = ((look.image and 0x7fffffff) / 7) % 6

private fun eyeColour(look: MascotLook): Color {
    val hash = look.name.hashCode()
    val palette = longArrayOf(0xFF3E7BD6, 0xFFD9455F, 0xFF7A4FD0, 0xFF2FA98A, 0xFFD08A2A, 0xFF3FA0C8, 0xFFE06AB4)
    val i = (if (hash < 0) -hash else hash) % palette.size
    return Color(palette[i])
}

private fun skin(look: MascotLook): Color = Color(0xFFFFE2D2)

private fun DrawScope.drawChibi(look: MascotLook, m: FigureMotion) {
    if (size.width < 4f || size.height < 4f) return
    // One unit is a hundred-and-fiftieth of the height, so the figure fits whatever box it is given.
    val u = size.height / 150f
    val feet = Offset(size.width / 2f, size.height * 0.97f)
    val clock = m.clock
    val breathe = sin(clock * 2f) * 0.5f + 0.5f
    val dance = m.groove.coerceIn(0f, 1f)
    val hop = m.hop.coerceIn(0f, 1f)
    val hopUp = sin(hop * PI.toFloat()) * 22f * u
    val squash = 1f + 0.06f * sin(hop * PI.toFloat()) - 0.02f * breathe * dance
    val sway = sin(clock * 2.4f) * (2f + 4f * dance)
    val lean = m.lean.coerceIn(-1f, 1f) * 4f

    fun at(x: Float, y: Float) = Offset(feet.x + x * u + sway * (y / -100f), feet.y + y * u)

    // Ground shadow: wider and softer on the way down, small in the air.
    drawOval(
        Color.Black.copy(alpha = 0.20f - 0.10f * hop),
        topLeft = Offset(feet.x - 30f * u * (1f - 0.3f * hop), feet.y - 5f * u),
        size = Size(60f * u * (1f - 0.3f * hop), 11f * u),
    )

    translate(top = -hopUp) {
        scale(1f, squash, pivot = feet) {
            rotate(lean, pivot = feet) {
                // ---- legs and shoes ----
                val legColour = skin(look)
                for (side in intArrayOf(-1, 1)) {
                    drawRoundRect(
                        legColour,
                        topLeft = at(side * 9f - 4.5f, -34f),
                        size = Size(9f * u, 26f * u),
                        cornerRadius = CornerRadius(4f * u, 4f * u),
                    )
                    drawRoundRect(
                        look.shoe,
                        topLeft = at(side * 11f - 9f, -10f),
                        size = Size(18f * u, 9f * u),
                        cornerRadius = CornerRadius(5f * u, 5f * u),
                    )
                }

                // ---- the dress: a sailor top over a flared skirt ----
                val skirt = Path().apply {
                    moveTo(at(-17f, -44f).x, at(-17f, -44f).y)
                    lineTo(at(17f, -44f).x, at(17f, -44f).y)
                    lineTo(at(29f, -19f).x, at(29f, -19f).y)
                    quadraticBezierTo(at(0f, -13f).x, at(0f, -13f).y, at(-29f, -19f).x, at(-29f, -19f).y)
                    close()
                }
                drawPath(skirt, look.skirt)
                // Pleats and the bright hem.
                for (k in -2..2) {
                    if (k == 0) continue
                    drawLine(
                        Color.White.copy(alpha = 0.12f),
                        at(k * 6f, -42f),
                        at(k * 11f, -20f),
                        strokeWidth = 1.1f * u,
                        cap = StrokeCap.Round,
                    )
                }
                drawLine(
                    look.trim.copy(alpha = 0.9f),
                    at(-27f, -21f),
                    at(27f, -21f),
                    strokeWidth = 2.6f * u,
                    cap = StrokeCap.Round,
                )

                // The top.
                drawRoundRect(
                    Color.White.copy(alpha = 0.94f),
                    topLeft = at(-14f, -66f),
                    size = Size(28f * u, 24f * u),
                    cornerRadius = CornerRadius(8f * u, 8f * u),
                )
                // Sailor collar and the chest bow in her ribbon colour.
                val collar = Path().apply {
                    moveTo(at(-14f, -66f).x, at(-14f, -66f).y)
                    lineTo(at(0f, -54f).x, at(0f, -54f).y)
                    lineTo(at(14f, -66f).x, at(14f, -66f).y)
                    close()
                }
                drawPath(collar, look.trim)
                val bow = Path().apply {
                    moveTo(at(0f, -52f).x, at(0f, -52f).y)
                    lineTo(at(-7f, -57f).x, at(-7f, -57f).y)
                    lineTo(at(-7f, -47f).x, at(-7f, -47f).y)
                    close()
                }
                drawPath(bow, look.trim)
                val bowR = Path().apply {
                    moveTo(at(0f, -52f).x, at(0f, -52f).y)
                    lineTo(at(7f, -57f).x, at(7f, -57f).y)
                    lineTo(at(7f, -47f).x, at(7f, -47f).y)
                    close()
                }
                drawPath(bowR, look.trim)
                drawCircle(look.trim, radius = 2.4f * u, center = at(0f, -52f))

                // ---- arms: one down, one waving to the beat ----
                val wave = 22f + 16f * sin(clock * (2.2f + dance * 2.2f))
                drawLine(
                    skin(look),
                    at(-13f, -62f),
                    at(-24f + sway * 0.2f, -44f),
                    strokeWidth = 7f * u,
                    cap = StrokeCap.Round,
                )
                drawCircle(skin(look), radius = 4f * u, center = at(-25f + sway * 0.2f, -43f))
                val shoulder = at(13f, -62f)
                val handAng = (-70f - wave) * PI.toFloat() / 180f
                val hand = Offset(shoulder.x + cos(handAng) * 26f * u, shoulder.y + sin(handAng) * 26f * u)
                drawLine(skin(look), shoulder, hand, strokeWidth = 7f * u, cap = StrokeCap.Round)
                drawCircle(skin(look), radius = 4.4f * u, center = hand)

                // ---- the head ----
                val headC = at(0f, -90f)
                val headR = 26f * u
                drawCircle(skin(look), radius = headR, center = headC)
                // Ears.
                drawCircle(skin(look), radius = 4.5f * u, center = Offset(headC.x - headR + 1f * u, headC.y + 2f * u))
                drawCircle(skin(look), radius = 4.5f * u, center = Offset(headC.x + headR - 1f * u, headC.y + 2f * u))

                // Hair behind the head (and her own style on top of it).
                drawHairBack(look, styleOf(look), headC, headR, clock, dance)

                // Bangs: a soft fringe with a couple of points.
                val fringe = Path().apply {
                    moveTo(headC.x - headR, headC.y - 2f * u)
                    quadraticBezierTo(headC.x - headR * 0.7f, headC.y - headR * 1.15f, headC.x, headC.y - headR * 1.05f)
                    quadraticBezierTo(headC.x + headR * 0.75f, headC.y - headR * 1.15f, headC.x + headR, headC.y - 2f * u)
                    quadraticBezierTo(headC.x + headR * 0.35f, headC.y - headR * 0.55f, headC.x + 2f * u, headC.y - headR * 0.72f)
                    quadraticBezierTo(headC.x - headR * 0.4f, headC.y - headR * 0.5f, headC.x - headR, headC.y - 2f * u)
                    close()
                }
                drawPath(fringe, look.hair)
                // The shine along the fringe.
                drawArc(
                    Color.White.copy(alpha = 0.45f),
                    startAngle = 205f,
                    sweepAngle = 60f,
                    useCenter = false,
                    topLeft = Offset(headC.x - headR * 0.86f, headC.y - headR * 0.96f),
                    size = Size(headR * 1.7f, headR * 1.5f),
                    style = Stroke(2.2f * u, cap = StrokeCap.Round),
                )

                // Eyes (Round 8: taller almonds, a two-tone iris, a heavy lash line and one lash flick),
                // a tiny nose, a soft blush and a small smile. She blinks every few seconds.
                val blink = (clock % 4.4f) < 0.12f
                val irisRim = Color(0xFF2A2030)
                for (side in intArrayOf(-1, 1)) {
                    val eye = Offset(headC.x + side * 9.6f * u, headC.y + 3f * u)
                    if (blink) {
                        // Closed: a soft downward curl, the way a happy eye closes.
                        drawArc(
                            Color(0xFF3B2B33),
                            if (side < 0) 20f else 160f,
                            140f,
                            useCenter = false,
                            topLeft = Offset(eye.x - 5.4f * u, eye.y - 3.4f * u),
                            size = Size(10.8f * u, 7.4f * u),
                            style = Stroke(1.9f * u, cap = StrokeCap.Round),
                        )
                    } else {
                        // The eye white: an almond, taller than it is wide.
                        drawOval(Color(0xFFFFFBFF), Offset(eye.x - 5.8f * u, eye.y - 8f * u), Size(11.6f * u, 15.4f * u))
                        // The iris: a deep outline, the colour inside, and a lighter pool at the bottom.
                        drawOval(irisRim, Offset(eye.x - 4.7f * u, eye.y - 6.4f * u), Size(9.4f * u, 12.6f * u))
                        drawOval(eyeColour(look), Offset(eye.x - 4.2f * u, eye.y - 6.1f * u), Size(8.4f * u, 11.8f * u))
                        drawOval(
                            lerp(eyeColour(look), Color.White, 0.45f),
                            Offset(eye.x - 3.4f * u, eye.y + 1f * u),
                            Size(6.8f * u, 4.4f * u),
                        )
                        // The pupil, and the light in it.
                        drawOval(Color(0xFF1A1420), Offset(eye.x - 2.3f * u, eye.y - 2.4f * u), Size(4.6f * u, 6.8f * u))
                        drawCircle(Color.White, radius = 2.5f * u, center = Offset(eye.x - 1.7f * u, eye.y - 4.2f * u))
                        drawCircle(Color.White.copy(alpha = 0.55f), radius = 1.3f * u, center = Offset(eye.x + 1.9f * u, eye.y + 2.3f * u))
                        // The upper lash line, heavier at the outer corner, with one lash flick.
                        val lash = Path().apply {
                            moveTo(eye.x - side * 5.9f * u, eye.y - 3.2f * u)
                            quadraticBezierTo(eye.x, eye.y - 9.6f * u, eye.x + side * 6.1f * u, eye.y - 2.4f * u)
                        }
                        drawPath(lash, Color(0xFF2A1F27), style = Stroke(2.1f * u, cap = StrokeCap.Round))
                        drawLine(
                            Color(0xFF2A1F27),
                            Offset(eye.x + side * 5.6f * u, eye.y - 2.8f * u),
                            Offset(eye.x + side * 8.2f * u, eye.y - 5.4f * u),
                            strokeWidth = 1.7f * u,
                            cap = StrokeCap.Round,
                        )
                        // The lid crease, a hairline above the lash.
                        drawArc(
                            look.hair.copy(alpha = 0.35f),
                            if (side < 0) 205f else 285f,
                            70f,
                            useCenter = false,
                            topLeft = Offset(eye.x - 6.2f * u, eye.y - 10.4f * u),
                            size = Size(12.4f * u, 9f * u),
                            style = Stroke(1f * u, cap = StrokeCap.Round),
                        )
                    }
                    // Brows: a thin, high arc.
                    drawArc(
                        look.hair.copy(alpha = 0.75f),
                        if (side < 0) 195f else 265f,
                        70f,
                        useCenter = false,
                        topLeft = Offset(eye.x - 5.2f * u, eye.y - 14.6f * u),
                        size = Size(10.4f * u, 5.6f * u),
                        style = Stroke(1.3f * u, cap = StrokeCap.Round),
                    )
                }
                // A soft blush with a little shine, a tiny nose and a small smiling mouth.
                for (side in intArrayOf(-1, 1)) {
                    val cheek = Offset(headC.x + side * 15.5f * u, headC.y + 10.5f * u)
                    drawOval(Color(0xFFFF8FA6).copy(alpha = 0.38f), Offset(cheek.x - 5.4f * u, cheek.y - 3.1f * u), Size(10.8f * u, 6.2f * u))
                    drawLine(
                        Color(0xFFFFC2CE).copy(alpha = 0.7f),
                        Offset(cheek.x - 2.4f * u, cheek.y - 1.4f * u),
                        Offset(cheek.x - 0.6f * u, cheek.y + 1.6f * u),
                        strokeWidth = 0.9f * u,
                        cap = StrokeCap.Round,
                    )
                }
                drawLine(
                    Color(0xFFD79A9A).copy(alpha = 0.55f),
                    Offset(headC.x + 0.6f * u, headC.y + 6.2f * u),
                    Offset(headC.x + 1.6f * u, headC.y + 8.4f * u),
                    strokeWidth = 1f * u,
                    cap = StrokeCap.Round,
                )
                val smile = Path().apply {
                    moveTo(headC.x - 3.2f * u, headC.y + 11.6f * u)
                    quadraticBezierTo(headC.x, headC.y + 15.6f * u, headC.x + 3.2f * u, headC.y + 11.6f * u)
                }
                drawPath(smile, Color(0xFFB4506A), style = Stroke(1.7f * u, cap = StrokeCap.Round))

                // Accessory on the front of the hair, in her ribbon colour.
                when (styleOf(look)) {
                    0, 4 -> { // two little ribbons on the twin tails / buns
                        drawCircle(look.trim, radius = 2.6f * u, center = Offset(headC.x - headR * 0.85f, headC.y - headR * 0.55f))
                        drawCircle(look.trim, radius = 2.6f * u, center = Offset(headC.x + headR * 0.85f, headC.y - headR * 0.55f))
                    }
                    1 -> drawCircle(look.trim, radius = 2.4f * u, center = Offset(headC.x - headR * 0.6f, headC.y - headR * 0.75f))
                    3 -> drawCircle(look.trim, radius = 3f * u, center = Offset(headC.x + headR * 0.55f, headC.y - headR * 0.8f))
                    else -> { }
                }

                // Notes of her colour floating up while she dances.
                if (dance > 0.35f) {
                    for (k in 0 until 3) {
                        val phase = ((clock * 0.5f + k * 0.33f) % 1f)
                        val a = (1f - phase) * 0.8f * dance
                        val nx = headC.x + (if (k % 2 == 0) 1f else -1f) * (30f + 8f * k) * u
                        val ny = headC.y - (6f + 34f * phase) * u
                        drawCircle(look.hair.copy(alpha = a), radius = (2f + 1.4f * (1f - phase)) * u, center = Offset(nx, ny))
                        drawLine(
                            look.hair.copy(alpha = a),
                            Offset(nx, ny),
                            Offset(nx, ny - 7f * u),
                            strokeWidth = 1.4f * u,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }
        }
    }
}

/** The hair that sits behind the head: her own silhouette, swaying a little with the clock. */
private fun DrawScope.drawHairBack(look: MascotLook, style: Int, head: Offset, r: Float, clock: Float, dance: Float) {
    val u = r / 26f
    val sway = sin(clock * 1.6f) * (1.4f + 3.4f * dance) * u
    val hair = look.hair
    when (style) {
        1 -> { // long, straight hair falling down her back
            val path = Path().apply {
                moveTo(head.x - r * 1.02f, head.y - r * 0.15f)
                quadraticBezierTo(head.x - r * 1.25f + sway, head.y + r * 1.4f, head.x - r * 0.9f + sway, head.y + r * 2.1f)
                lineTo(head.x + r * 0.9f + sway, head.y + r * 2.1f)
                quadraticBezierTo(head.x + r * 1.25f + sway, head.y + r * 1.4f, head.x + r * 1.02f, head.y - r * 0.15f)
                close()
            }
            drawPath(path, hair)
        }
        2 -> { // a round bob that stops at her chin
            drawCircle(hair, radius = r * 1.16f, center = Offset(head.x + sway * 0.4f, head.y - r * 0.06f))
            drawRoundRect(
                hair,
                topLeft = Offset(head.x - r * 1.1f + sway * 0.4f, head.y - r * 0.2f),
                size = Size(r * 2.2f, r * 0.95f),
                cornerRadius = CornerRadius(r * 0.5f, r * 0.5f),
            )
        }
        3 -> { // a high ponytail swinging behind her
            drawCircle(hair, radius = r * 1.08f, center = Offset(head.x, head.y - r * 0.1f))
            rotate(-24f + sin(clock * 2.2f) * 6f, pivot = Offset(head.x + r * 0.8f, head.y - r * 0.7f)) {
                drawRoundRect(
                    hair,
                    topLeft = Offset(head.x + r * 0.55f + sway, head.y - r * 0.85f),
                    size = Size(r * 0.75f, r * 2.1f),
                    cornerRadius = CornerRadius(r * 0.4f, r * 0.4f),
                )
            }
        }
        4 -> { // two buns
            drawCircle(hair, radius = r * 1.05f, center = Offset(head.x, head.y - r * 0.06f))
            drawCircle(hair, radius = r * 0.42f, center = Offset(head.x - r * 0.78f, head.y - r * 0.82f))
            drawCircle(hair, radius = r * 0.42f, center = Offset(head.x + r * 0.78f, head.y - r * 0.82f))
        }
        5 -> drawCircle(hair, radius = r * 1.07f, center = Offset(head.x, head.y - r * 0.08f))
        else -> { // twin tails, the liveliest of the lot
            drawCircle(hair, radius = r * 1.06f, center = Offset(head.x, head.y - r * 0.06f))
            for (side in intArrayOf(-1, 1)) {
                rotate(side * (10f + sin(clock * 2.3f + side) * 7f), pivot = Offset(head.x + side * r * 0.85f, head.y - r * 0.45f)) {
                    drawRoundRect(
                        hair,
                        topLeft = Offset(head.x + side * r * 0.95f - (if (side < 0) r * 0.95f else 0f) + sway * side, head.y - r * 0.5f),
                        size = Size(r * 0.85f, r * 1.7f),
                        cornerRadius = CornerRadius(r * 0.42f, r * 0.42f),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Motion clock
// ---------------------------------------------------------------------------------------------

/** One frame clock per figure: calls [onTick] with the seconds since the last frame, and keeps [motion].clock. */
@Composable
private fun RunFigureClock(motion: FigureMotion, onTick: (dt: Float) -> Unit = {}) {
    val tick by rememberUpdatedState(onTick)
    LaunchedEffect(motion) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    val dt = ((now - last) / 1_000_000_000.0).toFloat().coerceIn(0f, 0.05f)
                    motion.clock += dt
                    tick(dt)
                    // The hop falls back to the ground on its own.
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
 * The Home screen's mascot: one of the cast, standing in place (she never wanders across the screen).
 * She breathes, blinks, waves and dances with the music, hops when tapped and says a line about the
 * song that just started. One character per song, so the cast takes turns.
 */
@Composable
fun AnimeMascot(modifier: Modifier = Modifier, onSay: (String?) -> Unit = {}) {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    if (!settings.animeMascot) return
    val playing by remember { container.playback.state.map { it.isPlaying }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = false)
    val songUri by remember { container.playback.state.map { it.current?.uri }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = null)
    val songTitle by remember { container.playback.state.map { it.current?.title }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = null)
    val playingNow by rememberUpdatedState(playing)
    // One character per song, so a new track brings a new face; without a song she stays put.
    val look = remember(songUri) { mascotFor(songUri?.hashCode() ?: 0) }
    val motion = remember { FigureMotion() }
    var taps by remember { mutableIntStateOf(0) }
    var said by remember { mutableStateOf<String?>(null) }

    RunFigureClock(motion) { dt ->
        // In place: no walking, no leaning. She grooves with the music (or hums to herself when quiet).
        val target = if (playingNow) 1f else 0.30f
        motion.groove += (target - motion.groove) * (dt * 3.0f).coerceAtMost(1f)
        motion.stride += (0f - motion.stride) * (dt * 6f).coerceAtMost(1f)
        motion.lean += (0f - motion.lean) * (dt * 6f).coerceAtMost(1f)
        // A small hop every few seconds keeps her alive without any wandering.
        if (motion.hop == 0f && motion.clock % 6.5f < dt) motion.hop = 0.001f
    }
    // A new song: say something about it for a moment.
    LaunchedEffect(songUri) {
        if (songUri != null && songTitle != null) {
            said = "\u266A " + songTitle!!.take(24)
            onSay(said)
            delay(2400)
            if (said?.startsWith("\u266A") == true) { said = null; onSay(null) }
        }
    }
    LaunchedEffect(taps) {
        if (taps > 0) {
            val line = if (taps % 3 == 1) "${look.name}: ${look.line}" else MASCOT_REPLIES[taps % MASCOT_REPLIES.size]
            said = line
            onSay(line)
            delay(2200)
            if (said == line) { said = null; onSay(null) }
        }
    }
    Box(modifier.height(110.dp), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .fillMaxHeight()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    AeroSounds.play(AeroSounds.Kind.Tap)
                    taps++
                    motion.hop = 0.001f
                },
            contentAlignment = Alignment.BottomCenter,
        ) {
            AnimeFigure(look, motion, Modifier.fillMaxHeight())
        }
        said?.let { line ->
            Text(
                line,
                color = Color(0xFF16324F),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.94f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

/**
 * One character of the cast on the minigame's page: she dances in place (each a little out of step
 * with the next) and hops when tapped. No walking: the cast is a gallery, not a crowd.
 */
@Composable
internal fun RosterFigure(look: MascotLook, index: Int) {
    val motion = remember { FigureMotion() }
    LaunchedEffect(motion) { motion.clock = index * 0.37f }
    RunFigureClock(motion) {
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
