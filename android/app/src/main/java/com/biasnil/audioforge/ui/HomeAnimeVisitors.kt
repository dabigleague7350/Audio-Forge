package com.biasnil.audioforge.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * A Home visitor: one of the cast walks in from the right, stays for a few seconds, posing and
 * dancing with her whole body, then leaves. She comes back every 24-38 seconds, and anyway whenever
 * Home is scrolled a few rows. [trigger] is bumped by Home's scroll watcher.
 */
@Composable
internal fun HomeAnimeVisitors(trigger: Int, modifier: Modifier = Modifier) {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val year by remember { container.playback.state.map { it.current?.year ?: 0 }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = 0)
    val playing by remember { container.playback.state.map { it.isPlaying }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = false)
    var token by remember { mutableStateOf(0) }
    var visible by remember { mutableStateOf(false) }
    val motion = remember { FigureMotion() }

    // Scrolling bumps the trigger. Each bump brings the next visitor in at once.
    LaunchedEffect(trigger) { if (trigger > 0) token++ }

    LaunchedEffect(token) {
        if (token == 0) {
            delay(8500)
            token++
            return@LaunchedEffect
        }
        visible = true
        delay(6200)
        visible = false
        // Random gap between visits, so she feels alive rather than metronomic.
        delay(17_000L + Random.nextLong(13_000L))
        token++
    }

    val cast = remember { castLooks() }
    val look = when {
        settings.animeEraStyle && year > 0 -> mascotFor(year, true, token)
        else -> cast[((token * 5) + 1).mod(cast.size.coerceAtLeast(1))]
    }
    val playingNow by rememberUpdatedState(playing)
    RunFigureClock(motion) {
        // A light, continuous dance: the arms alternate raises, the hips answer the shoulders and
        // the hair tails lag behind the head. `hop` only adds a little lift on top of all that.
        motion.groove = (if (playingNow) 0.78f else 0.34f) + 0.10f * sin(motion.clock * 0.8f)
        motion.stride = 0.28f + 0.20f * sin(motion.clock * 1.25f)
        motion.lean = 0.30f * sin(motion.clock * 0.7f)
    }

    AnimatedVisibility(
        visible = visible && settings.animeMascot,
        modifier = modifier,
        enter = slideInHorizontally(tween(460), initialOffsetX = { it }) + fadeIn(tween(300)),
        exit = slideOutHorizontally(tween(380), targetOffsetX = { it }) + fadeOut(tween(260)),
    ) {
        Box(Modifier.clickable(remember { MutableInteractionSource() }, indication = null) { motion.hop = 0.001f }, contentAlignment = Alignment.BottomCenter) {
            Box(Modifier.height(184.dp)) { AnimeFigure(look, motion, Modifier.height(184.dp)) }
            // Her little name tag, fading with the pose rather than shouting over the track list.
            Text(
                text = look.name,
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(look.trim.copy(alpha = 0.92f), look.skirt.copy(alpha = 0.78f))))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

/**
 * Draws the whole character from separate, independently posed pieces. Nothing here rotates a
 * single bitmap: the hips shift, shoulders counter-rotate, both arms have an upper arm and a
 * forearm with their own angles, the torso bends, the head tilts and turns with the eyes blinking,
 * the hair tails swing one beat behind, and every leg has a thigh, calf and foot. The motion is
 * driven by [FigureMotion] (clock, stride, groove, lean and an optional hop), so walking,
 * dancing and a tapped hop all use the same rig.
 */
internal fun DrawScope.drawAnimeBody(look: MascotLook, m: FigureMotion) {
    if (size.height < 8f || size.width < 8f) return
    val u = size.height / 132f
    val cx = size.width / 2f
    val ground = size.height - 4f * u
    val tau = (2.0 * PI).toFloat()
    val stride = m.stride.coerceIn(0f, 1f)
    val groove = m.groove.coerceIn(0f, 1f)
    val hop = m.hop.coerceIn(0f, 1f)
    val air = 4f * hop * (1f - hop)
    val phase = m.clock * (1.15f + 1.35f * groove + 0.55f * stride) * tau
    val breath = sin(m.clock * tau * 0.26f)
    val bounce = abs(sin(phase * 0.5f))
    val lift = (air * 25f + bounce * (1.1f + 3.0f * groove + 2.2f * stride)) * u
    val sway = sin(phase * 0.5f) * (2.2f + 5.0f * groove) + sin(phase * 0.83f) * 1.6f * stride + m.lean * 7f
    val hipShift = sin(phase * 0.5f + 0.35f) * (1.1f + 2.2f * groove + 1.9f * stride) * u
    // Shoulders lean opposite the hips, which is what makes the upper body look like it is dancing
    // rather than sliding left and right as one stiff piece.
    val shoulderDelta = sin(phase * 0.5f + PI.toFloat() + 0.35f) * (1.3f + 2.6f * groove + 2.2f * stride) * u

    fun at(x: Float, y: Float, dx: Float = 0f) = Offset(cx + x * u + hipShift + dx, ground + y * u)
    fun off(x: Float, y: Float) = Offset(x * u, y * u)
    fun Color.lighten(t: Float) = Color(red + (1f - red) * t, green + (1f - green) * t, blue + (1f - blue) * t, 1f)

    val ink = Color(0xFF2B2240)
    val skin = Color(0xFFFFE8D8)
    val skinShade = Color(0xFFF5C9B2)
    val sock = Color(0xFFF7FAFF)
    val blouse = Color(0xFFFBFDFF)
    val blush = Color(0xFFFF94AC)
    val eyeDark = Color(0xFF2B1D45)
    val eyeIris = Color(0xFF5B4590)

    // Ground shadow: it stays put while she lifts, and squeezes smaller as she rises.
    val air01 = air.coerceIn(0f, 1f)
    val lift01 = (lift / (28f * u)).coerceIn(0f, 1f)
    val shadowW = (56f - 18f * max(air01, lift01)) * u
    drawOval(Color.Black.copy(alpha = 0.24f * (1f - 0.45f * max(air01, lift01))), topLeft = Offset(cx - shadowW / 2f, ground - 3.6f * u), size = Size(shadowW, 7.6f * u))

    fun limb(a: Offset, b: Offset, w: Float, fill: Color) {
        drawLine(ink, a, b, strokeWidth = w + 2.6f * u, cap = StrokeCap.Round)
        drawLine(fill, a, b, strokeWidth = w, cap = StrokeCap.Round)
    }

    translate(top = -lift) {
        // --- Legs: two jointed legs, each with its own thigh and calf angles. ---
        fun leg(side: Float, hipX: Float) {
            val swing = sin(phase) * (0.34f * stride + 0.10f * groove) * side
            val thighAngle = side * 0.055f + swing
            val kneeBend = 0.10f + (0.28f * max(0f, sin(phase) * side) * stride) + 0.22f * air + 0.06f * groove
            val hip = at(hipX, -47f)
            val knee = Offset(hip.x + sin(thighAngle) * 20f * u, hip.y + cos(thighAngle) * 20f * u)
            val calfAngle = thighAngle - side * kneeBend
            val ankle = Offset(knee.x + sin(calfAngle) * 21f * u, knee.y + cos(calfAngle) * 21f * u)
            limb(hip, knee, 7.2f * u, sock)
            limb(knee, ankle, 6.2f * u, sock)
            // Sock trim just below the knee.
            drawCircle(look.trim.copy(alpha = 0.92f), radius = 2.2f * u, center = Offset(knee.x, knee.y + 2.2f * u))
            // Shoe: a rounded bubble toe, pointing outwards from the body.
            val toe = side * 2.6f * u
            drawOval(ink, topLeft = Offset(ankle.x - 5.8f * u + toe * 0.2f, ankle.y - 3.6f * u), size = Size(11.8f * u, 6.8f * u))
            drawOval(look.shoe, topLeft = Offset(ankle.x - 5.0f * u + toe * 0.2f, ankle.y - 2.9f * u), size = Size(10.2f * u, 5.3f * u))
            drawCircle(Color.White.copy(alpha = 0.45f), radius = 1.2f * u, center = Offset(ankle.x - 1.8f * u + toe * 0.2f, ankle.y - 1.4f * u))
            // Ribbon on the ankle.
            drawLine(look.trim, Offset(ankle.x - 3.2f * u, ankle.y - 2.2f * u), Offset(ankle.x + 3.0f * u, ankle.y - 1.8f * u), strokeWidth = 1.5f * u, cap = StrokeCap.Round)
        }
        leg(-1f, -7.5f)
        leg(1f, 7.5f)

        // --- Skirt: a flared school skirt; it follows the hips and sways a little behind them. ---
        val skirtSwing = sin(phase * 0.5f - 0.5f) * (1.8f + 2.6f * groove + 1.4f * stride)
        val waistL = at(-10.5f, -62f)
        val waistR = at(10.5f, -62f)
        val hemL = at(-25f - skirtSwing, -39f)
        val hemR = at(26f - skirtSwing, -39f)
        val skirt = Path().apply {
            moveTo(waistL.x, waistL.y)
            lineTo(hemL.x, hemL.y)
            cubicTo(hemL.x + 8f * u, hemL.y + 3.2f * u, hemR.x - 8f * u, hemR.y + 3.2f * u, hemR.x, hemR.y)
            lineTo(waistR.x, waistR.y)
            close()
        }
        drawPath(skirt, Brush.verticalGradient(listOf(look.skirt.lighten(0.14f), look.skirt, look.skirt.lighten(0f)), startY = ground - 63f * u, endY = ground - 34f * u))
        // Hem band in the character's ribbon colour, following the curve of the skirt.
        val band = Path().apply {
            moveTo(at(-23.2f - skirtSwing, -42.2f).x, ground - 42.0f * u)
            cubicTo(hemL.x + 9f * u, ground - 39f * u, hemR.x - 9f * u, ground - 39f * u, at(24.2f - skirtSwing, -42.2f).x, ground - 42.0f * u)
            lineTo(hemR.x - 1f * u, ground - 38.2f * u)
            cubicTo(hemR.x - 10f * u, ground - 35.0f * u, hemL.x + 10f * u, ground - 35.0f * u, hemL.x + 1f * u, ground - 38.2f * u)
            close()
        }
        drawPath(band, look.trim.copy(alpha = 0.92f))
        // Pleat lines.
        for (k in -1..1) {
            val topX = (k * 5.6f) * u
            val bottomX = (k * 12f - skirtSwing) * u
            drawLine(ink.copy(alpha = 0.20f), Offset(waistL.x + 10.5f * u + topX, waistL.y + 1.5f * u), Offset(cx + hipShift + bottomX, ground - 39.5f * u), strokeWidth = 1.1f * u, cap = StrokeCap.Round)
        }
        drawPath(skirt, ink.copy(alpha = 0.72f), style = Stroke(width = 1.9f * u))

        // --- Torso and collar. The shoulders counter-sway and the chest breathes. ---
        val shL = at(-14.5f, -83.5f, shoulderDelta)
        val shR = at(14.5f, -83.5f, shoulderDelta)
        val torsoWl = at(-10.5f, -62f)
        val torsoWr = at(10.5f, -62f)
        val torso = Path().apply {
            moveTo(shL.x, shL.y)
            cubicTo(at(-16f, -78f, shoulderDelta * 0.75f).x, ground - 78f * u, at(-13f, -68f, shoulderDelta * 0.35f).x, ground - 68f * u, torsoWl.x, torsoWl.y)
            lineTo(torsoWr.x, torsoWr.y)
            cubicTo(at(13f, -68f, shoulderDelta * 0.35f).x, ground - 68f * u, at(16f, -78f, shoulderDelta * 0.75f).x, ground - 78f * u, shR.x, shR.y)
            close()
        }
        drawPath(torso, Brush.verticalGradient(listOf(blouse, blouse.lighten(0.0f)), startY = ground - 86f * u, endY = ground - 59f * u))
        drawPath(torso, ink.copy(alpha = 0.70f), style = Stroke(width = 1.9f * u))
        // Sailor collar: a soft V in the ribbon colour, with a white inner stripe.
        val collar = Path().apply {
            moveTo(shL.x + 1.5f * u, shL.y + 1.5f * u)
            lineTo(at(0f, -70f, shoulderDelta * 0.85f).x, ground - 70.5f * u)
            lineTo(shR.x - 1.5f * u, shR.y + 1.5f * u)
            cubicTo(at(8f, -80f, shoulderDelta).x, ground - 80f * u, at(-8f, -80f, shoulderDelta).x, ground - 80f * u, shL.x + 1.5f * u, shL.y + 1.5f * u)
            close()
        }
        drawPath(collar, look.trim.copy(alpha = 0.95f))
        drawPath(collar, ink.copy(alpha = 0.58f), style = Stroke(width = 1.4f * u))
        val stripe = Path().apply {
            moveTo(shL.x + 5.2f * u, shL.y + 4.6f * u)
            lineTo(at(0f, -73.2f, shoulderDelta * 0.89f).x, ground - 73.2f * u)
            lineTo(shR.x - 5.2f * u, shR.y + 4.6f * u)
        }
        drawPath(stripe, Color.White.copy(alpha = 0.86f), style = Stroke(width = 1.35f * u, cap = StrokeCap.Round))
        // Chest ribbon bow.
        val bow = at(0f, -70.5f, shoulderDelta * 0.82f)
        for (side in listOf(-1f, 1f)) {
            val wing = Path().apply {
                moveTo(bow.x, bow.y)
                cubicTo(bow.x + side * 3.2f * u, bow.y - 3.8f * u, bow.x + side * 7.4f * u, bow.y - 2.4f * u, bow.x + side * 6.2f * u, bow.y + 0.6f * u)
                cubicTo(bow.x + side * 4.6f * u, bow.y + 3.4f * u, bow.x + side * 2.2f * u, bow.y + 1.8f * u, bow.x, bow.y)
                close()
            }
            drawPath(wing, look.trim.lighten(0.08f))
            drawPath(wing, ink.copy(alpha = 0.55f), style = Stroke(width = 1.2f * u))
        }
        drawCircle(look.trim.lighten(0.26f), radius = 2.3f * u, center = bow)
        drawCircle(ink.copy(alpha = 0.55f), radius = 2.3f * u, center = bow, style = Stroke(width = 1.1f * u))
        drawCircle(Color.White.copy(alpha = 0.72f), radius = 0.7f * u, center = bow + off(-0.7f, -0.8f))

        // Neck and shadow under the chin, then the head group.
        val neckBase = at(0f, -86.5f, shoulderDelta * 0.92f)
        val headC = at(0f, -103.5f + breath * 0.55f, shoulderDelta * 1.08f)
        drawRoundRect(skinShade, topLeft = Offset(neckBase.x - 4.8f * u, neckBase.y - 5.0f * u), size = Size(9.6f * u, 8.6f * u), cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f * u, 4f * u))
        drawRoundRect(skin, topLeft = Offset(neckBase.x - 4.3f * u, neckBase.y - 7.2f * u), size = Size(8.6f * u, 8.4f * u), cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.6f * u, 3.6f * u))

        val headTilt = sway * 0.55f + sin(phase * 0.25f + 0.4f) * (1.4f + 2.6f * groove)
        rotate(degrees = headTilt, pivot = neckBase) {
            // Back hair and twin tails, tied with the ribbon colour. The tails swing one beat later
            // than the shoulders, with a small delay per side.
            for (side in listOf(-1f, 1f)) {
                val base = Offset(headC.x + side * 16f * u, headC.y - 2f * u)
                val tailSwing = sin(m.clock * 2.2f + side * 0.9f - 0.5f) * (3.0f + 3.4f * groove) * u
                val tail = Path().apply {
                    moveTo(base.x, base.y)
                    cubicTo(base.x + side * 11f * u, base.y + 6f * u, base.x + side * 12f * u + tailSwing, base.y + 15f * u, base.x + side * 7.5f * u + tailSwing * 1.7f, base.y + 25f * u)
                }
                drawPath(tail, ink, style = Stroke(width = 11.4f * u, cap = StrokeCap.Round))
                drawPath(tail, look.hair, style = Stroke(width = 8.2f * u, cap = StrokeCap.Round))
                drawPath(tail, Color.White.copy(alpha = 0.20f), style = Stroke(width = 2.4f * u, cap = StrokeCap.Round))
                drawCircle(look.trim, radius = 2.5f * u, center = base + off(side * 1.6f, 0.6f))
                drawCircle(Color.White.copy(alpha = 0.45f), radius = 0.8f * u, center = base + off(side * 1.0f, 0.0f))
            }
            // Hair behind the face.
            drawOval(ink, topLeft = headC + off(-20.6f, -22.8f), size = Size(41.2f * u, 42.4f * u))
            drawOval(look.hair, topLeft = headC + off(-19.2f, -21.4f), size = Size(38.4f * u, 40.0f * u))
            // Face.
            drawOval(skin, topLeft = headC + off(-13.8f, -11.4f), size = Size(27.6f * u, 27.0f * u))
            drawOval(ink.copy(alpha = 0.62f), topLeft = headC + off(-14.2f, -11.8f), size = Size(28.4f * u, 27.8f * u), style = Stroke(width = 1.6f * u))
            // Blush on both cheeks.
            for (side in listOf(-1f, 1f)) {
                drawOval(blush.copy(alpha = 0.34f), topLeft = headC + off(side * 9.2f - 2.8f, 9.0f), size = Size(5.6f * u, 2.8f * u))
            }
            // Eyes: big irises with two highlights; they close into happy arcs on a hop and
            // blink every few seconds while she is just dancing.
            val blink = ((m.clock * 0.62f + 0.17f) % 1f) > 0.94f
            val happy = air01 > 0.12f
            for (side in listOf(-1f, 1f)) {
                val e = Offset(headC.x + side * 6.3f * u, headC.y + 4.3f * u)
                if (blink || happy) {
                    drawArc(ink, startAngle = 200f, sweepAngle = 140f, useCenter = false, topLeft = e + off(-3.6f, -1.6f), size = Size(7.2f * u, 4.4f * u), style = Stroke(width = 1.9f * u, cap = StrokeCap.Round))
                } else {
                    drawOval(Color.White, topLeft = e + off(-3.5f, -4.7f), size = Size(7.0f * u, 9.6f * u))
                    drawOval(eyeIris, topLeft = e + off(-2.9f, -4.0f), size = Size(5.8f * u, 8.0f * u))
                    drawOval(eyeDark, topLeft = e + off(-1.4f, -2.8f), size = Size(2.8f * u, 5.2f * u))
                    drawCircle(Color.White.copy(alpha = 0.96f), radius = 1.25f * u, center = e + off(-1.2f, -2.1f))
                    drawCircle(Color.White.copy(alpha = 0.70f), radius = 0.62f * u, center = e + off(1.3f, 1.5f))
                    // Upper lash, a little longer on the outside.
                    drawArc(ink, startAngle = 196f + (if (side < 0) 10f else 0f), sweepAngle = 148f, useCenter = false, topLeft = e + off(-3.7f, -4.8f), size = Size(7.4f * u, 9.2f * u), style = Stroke(width = 1.5f * u, cap = StrokeCap.Round))
                    drawLine(ink, e + off(side * 2.8f, -4.6f), e + off(side * 4.6f, -4.0f), strokeWidth = 1.3f * u, cap = StrokeCap.Round)
                }
                // Thin eyebrow, raised a touch while she is dancing.
                drawArc(ink.copy(alpha = 0.65f), startAngle = 205f, sweepAngle = 130f, useCenter = false, topLeft = e + off(-3.0f, -9.4f - groove * 0.8f), size = Size(6.0f * u, 3.4f * u), style = Stroke(width = 1.1f * u, cap = StrokeCap.Round))
            }
            // A small smile.
            drawArc(Color(0xFFB4455A), startAngle = 22f, sweepAngle = 136f, useCenter = false, topLeft = headC + off(-3.2f, 8.8f), size = Size(6.4f * u, 4.6f * u), style = Stroke(width = 1.55f * u, cap = StrokeCap.Round))
            drawCircle(Color.White.copy(alpha = 0.55f), radius = 0.65f * u, center = headC + off(0.6f, 10.7f))
            // Fringe: one smooth cap with three soft scallops over the forehead.
            val fringe = Path().apply {
                moveTo(headC.x - 16.2f * u, headC.y - 4.6f * u)
                cubicTo(headC.x - 18.4f * u, headC.y - 20.6f * u, headC.x - 7.4f * u, headC.y - 23.0f * u, headC.x, headC.y - 22.2f * u)
                cubicTo(headC.x + 8.6f * u, headC.y - 23.2f * u, headC.x + 18.4f * u, headC.y - 20.2f * u, headC.x + 16.2f * u, headC.y - 4.6f * u)
                cubicTo(headC.x + 13.6f * u, headC.y - 9.2f * u, headC.x + 11.6f * u, headC.y - 10.5f * u, headC.x + 8.6f * u, headC.y - 13.6f * u)
                cubicTo(headC.x + 6.4f * u, headC.y - 7.2f * u, headC.x + 2.2f * u, headC.y - 8.8f * u, headC.x + 0.8f * u, headC.y - 14.0f * u)
                cubicTo(headC.x - 2.8f * u, headC.y - 8.0f * u, headC.x - 7.0f * u, headC.y - 9.0f * u, headC.x - 9.0f * u, headC.y - 13.2f * u)
                cubicTo(headC.x - 11.2f * u, headC.y - 8.2f * u, headC.x - 14.2f * u, headC.y - 7.2f * u, headC.x - 16.2f * u, headC.y - 4.6f * u)
                close()
            }
            drawPath(fringe, look.hair)
            drawPath(fringe, ink.copy(alpha = 0.62f), style = Stroke(width = 1.6f * u))
            // Hair shine and side locks, so the head reads as one finished hairstyle.
            drawArc(Color.White.copy(alpha = 0.32f), startAngle = 208f, sweepAngle = 56f, useCenter = false, topLeft = headC + off(-14.6f, -19.0f), size = Size(29.2f * u, 17.6f * u), style = Stroke(width = 2.2f * u, cap = StrokeCap.Round))
            for (side in listOf(-1f, 1f)) {
                val lock = Path().apply {
                    moveTo(headC.x + side * 15.4f * u, headC.y - 8f * u)
                    cubicTo(headC.x + side * 18f * u, headC.y - 1f * u, headC.x + side * 17f * u, headC.y + 8.5f * u, headC.x + side * 12.8f * u, headC.y + 14.2f * u)
                }
                drawPath(lock, ink, style = Stroke(width = 6.6f * u, cap = StrokeCap.Round))
                drawPath(lock, look.hair, style = Stroke(width = 4.4f * u, cap = StrokeCap.Round))
                drawPath(lock, look.hair.lighten(0.20f), style = Stroke(width = 1.1f * u, cap = StrokeCap.Round))
            }
            // A little star hair clip on her left side, in the ribbon colour.
            val clip = headC + off(-11.5f, -10.5f)
            for (k in 0 until 4) {
                val a = k * PI.toFloat() / 2f + 0.4f
                drawLine(look.trim.lighten(0.15f), clip, clip + off(cos(a) * 3.0f, sin(a) * 3.0f), strokeWidth = 1.4f * u, cap = StrokeCap.Round)
            }
            drawCircle(Color.White.copy(alpha = 0.85f), radius = 0.8f * u, center = clip)
        }

        // --- Arms: shoulder, elbow and hand are all posed separately. They swing when she walks,
        // lift alternately overhead when she dances, and the right hand gives a small wave. ---
        fun arm(side: Float) {
            val shoulder = at(side * 14.2f, -82f, shoulderDelta)
            val raisePhase = if (side > 0f) 0.55f else 2.55f
            val raised = max(0f, sin(phase * 0.5f + raisePhase)) * (0.28f + 0.72f * groove)
            val swing = sin(phase) * (0.34f * stride + 0.10f * groove) * side
            val upperAngle = side * (0.30f + 1.88f * raised + swing)
            val elbow = Offset(shoulder.x + sin(upperAngle) * 16f * u, shoulder.y + cos(upperAngle) * 16f * u)
            // The forearm folds in as the arm lifts, like a wave or a dance pose.
            val lowerFold = 0.34f + 0.50f * raised + 0.22f * abs(swing)
            val lowerAngle = upperAngle - side * lowerFold - side * 0.22f * sin(phase * 2f + raisePhase) * groove
            val hand = Offset(elbow.x + sin(lowerAngle) * 15f * u, elbow.y + cos(lowerAngle) * 15f * u)
            limb(shoulder, elbow, 6.5f * u, blouse)
            // A trim cuff at the elbow end of the sleeve.
            drawCircle(look.trim.copy(alpha = 0.88f), radius = 1.75f * u, center = elbow)
            limb(elbow, hand, 5.2f * u, skin)
            drawCircle(ink, radius = 4.15f * u, center = hand)
            drawCircle(skin, radius = 3.25f * u, center = hand)
            // Mitten thumb so the hand has a direction.
            drawCircle(skinShade, radius = 1.6f * u, center = hand + off(side * 1.5f, 1.3f))
            // Wrist ribbon.
            val wrist = Offset(hand.x - sin(lowerAngle) * 4.6f * u, hand.y - cos(lowerAngle) * 4.6f * u)
            drawCircle(look.trim, radius = 1.6f * u, center = wrist)
        }
        arm(-1f)
        arm(1f)

        // A few sparkles in her ribbon colour when she is really moving.
        val sparkle = max(groove * 0.8f, air01)
        if (sparkle > 0.12f) {
            for (i in 0 until 6) {
                val seed = i * 1.618f
                val tw = 0.5f + 0.5f * sin(m.clock * (2.0f + i * 0.31f) * tau * 0.5f + seed * 3.7f)
                val px = cx + cos(seed * 2.1f) * (24f + 9f * (i % 3)) * u
                val py = ground - (34f + i * 13f) * u - lift * 0.35f + sin(m.clock * 0.9f + seed) * 3f * u
                val r = (2.4f + 2.6f * tw) * u * (0.6f + 0.5f * sparkle)
                val c = Color(0xFFFFF4C2).copy(alpha = (0.35f + 0.55f * tw) * sparkle)
                drawLine(c, Offset(px - r, py), Offset(px + r, py), strokeWidth = 1.4f * u, cap = StrokeCap.Round)
                drawLine(c, Offset(px, py - r), Offset(px, py + r), strokeWidth = 1.4f * u, cap = StrokeCap.Round)
                drawCircle(Color.White.copy(alpha = 0.9f * sparkle * tw), radius = 0.7f * u, center = Offset(px, py))
            }
        }
    }
}
