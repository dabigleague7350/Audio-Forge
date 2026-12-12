package com.biasnil.audioforge.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import android.os.SystemClock
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.Path
import kotlin.math.abs
import kotlin.math.floor
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import androidx.compose.ui.unit.dp

/** The Frutiger Aero accent: glossy aqua, the colour of the sky and the water in the background. */
val AeroAccent = Color(0xFF5FD9F0)

/** True while the Frutiger Aero look is on, so panels and tiles can add their glass sheen. */
val LocalAeroStyle = compositionLocalOf { false }

/** True in the Aero 7 mix (set together with LocalAeroStyle and LocalWin7). */
val LocalAeroMix = compositionLocalOf { false }

/**
 * The Aero glass sheen on a tile: a bright gloss over its top half and a thin light rim (in the
 * Windows 7 look also the diagonal glare of Aero Glass). Nothing when Aero is off; [strength]
 * 0..1 turns it down for tiles that hold text.
 */
@Composable
fun Modifier.aeroGloss(corner: Dp, strength: Float = 1f): Modifier {
    if (!LocalAeroStyle.current || strength <= 0f) return this
    val win7 = LocalWin7.current
    return this.drawWithContent {
        drawContent()
        val r = corner.toPx()
        drawRoundRect(
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.30f * strength), Color.White.copy(alpha = 0.02f * strength)),
                startY = 0f,
                endY = size.height * 0.5f,
            ),
            size = Size(size.width, size.height * 0.5f),
            cornerRadius = CornerRadius(r, r),
        )
        if (win7) {
            // A diagonal glare from the top left corner, like the reflection on Aero Glass windows.
            val glare = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width * 0.62f, 0f)
                lineTo(0f, size.height * 0.85f)
                close()
            }
            drawPath(glare, Color.White.copy(alpha = 0.10f * strength))
        }
        drawRoundRect(
            Color.White.copy(alpha = 0.38f * strength),
            cornerRadius = CornerRadius(r, r),
            style = Stroke(1.dp.toPx()),
        )
    }
}

private class Bubble(val size: Float, val xPhase: Float, val yPhase: Float, val xCycles: Int, val yCycles: Int, val wobble: Float)
private class Bokeh(val x: Float, val y: Float, val size: Float, val cycles: Int, val phase: Float)
private class Spark(val x: Float, val y: Float, val size: Float, val cycles: Int, val phase: Float)
private class Ribbon(val y: Float, val thick: Float, val waves: Float, val speed: Int, val phase: Float, val slope: Float, val alpha: Float)
private class Cloud(val y: Float, val size: Float, val phase: Float, val alpha: Float)

/**
 * Frutiger Aero: a glossy sky fading from blue to aqua, a bright sun with light rays and lens
 * flare, slow clouds, glowing green hills, soft bokeh, twinkling sparkles and a few huge glass
 * bubbles that drift very slowly and bounce off the screen edges now and then. The sky, rays and
 * hills never change, so they are drawn once; a 60 second clock drives the moving parts and a 4
 * minute one the bubbles (each repeats a whole number of times, so both loop without a jump).
 * They are read only while drawing, so nothing recomposes.
 */
@Composable
fun FrutigerAeroBackground(
    modifier: Modifier = Modifier,
    /** The Aero 7 mix: Windows 7's deep blue desktop and rising burst of light under Aero's bubbles. */
    win7Mix: Boolean = false,
    /** A bright daytime sky instead of the night one (Settings -> Appearance -> Light). */
    light: Boolean = false,
    /** Laid over everything so text stays readable; see [glassVeil]. */
    veil: Color = Color.Black.copy(alpha = 0.12f),
    /** The accent chosen in Settings > Appearance (a custom colour, or the playing cover's); the sky takes some of it. */
    tint: Color? = null,
) {
    // A few huge bubbles, each with its own size, start point and drift. Sizes are in dp (diameter).
    val bubbles = remember {
        listOf(
            Bubble(250f, 0.10f, 0.00f, 1, 1, 0.00f),
            Bubble(190f, 0.55f, 0.35f, 1, 1, 0.30f),
            Bubble(150f, 0.80f, 0.65f, 1, 1, 0.60f),
            Bubble(220f, 0.30f, 0.85f, 1, 1, 0.90f),
            Bubble(120f, 0.65f, 0.20f, 1, 1, 0.15f),
            Bubble(170f, 0.90f, 0.50f, 1, 1, 0.45f),
        )
    }
    val sparks = remember {
        val random = Random(5)
        List(34) { Spark(random.nextFloat(), random.nextFloat(), 3f + random.nextFloat() * 5f, 2 + random.nextInt(5), random.nextFloat()) }
    }
    val bokeh = remember {
        val random = Random(41)
        List(9) { Bokeh(random.nextFloat(), random.nextFloat(), 16f + random.nextFloat() * 30f, 1 + random.nextInt(3), random.nextFloat()) }
    }
    val clouds = remember {
        val random = Random(23)
        List(3) { Cloud(0.05f + random.nextFloat() * 0.6f, 60f + random.nextFloat() * 70f, random.nextFloat(), 0.08f + random.nextFloat() * 0.08f) }
    }
    val ribbons = remember {
        listOf(
            Ribbon(0.18f, 0.10f, 1.3f, 1, 0.0f, 0.10f, 0.20f),
            Ribbon(0.42f, 0.14f, 1.8f, 2, 0.4f, -0.06f, 0.16f),
            Ribbon(0.66f, 0.09f, 1.1f, 1, 0.7f, 0.08f, 0.18f),
        )
    }
    val ribbonPath = remember { Path() }
    val rayPath = remember { Path() }
    val hillPath = remember { Path() }
    val animated = LocalBackdropAnimated.current
    val infinite = rememberInfiniteTransition()
    val clock = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(60_000, easing = LinearEasing)),
    )
    // The bubbles move on a much longer loop, so they drift very slowly and reach an edge only rarely.
    val bubbleClock = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(240_000, easing = LinearEasing)),
    )

    // Layer 1, never redrawn: sky, sun, light rays, lens flare and the glowing green hills.
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        // The sky takes on part of the chosen colour, so the Colours settings are visible in the glass looks too.
        fun tinted(c: Color): Color = if (tint == null) c else androidx.compose.ui.graphics.lerp(c, tint, 0.42f)
        if (win7Mix) {
            drawRect(
                Brush.verticalGradient(
                    (if (light) listOf(Color(0xFF2F7FD8), Color(0xFF5FB3F0), Color(0xFFB4EBFA))
                    else listOf(Color(0xFF031636), Color(0xFF0A4492), Color(0xFF1580B8))).map { tinted(it) }
                )
            )
            val origin = Offset(w * 0.22f, h * 1.04f)
            drawRect(
                Brush.radialGradient(
                    listOf(Color(0xFFB9F4FF).copy(alpha = 0.60f), Color(0xFF3FC6F5).copy(alpha = 0.22f), Color.Transparent),
                    center = origin,
                    radius = h * 0.95f,
                )
            )
            val burst = h * 1.4f
            listOf(-150f to 0.07f, -128f to 0.05f, -108f to 0.09f, -88f to 0.05f, -68f to 0.07f, -48f to 0.05f, -30f to 0.06f).forEach { (deg, alpha) ->
                val a0 = Math.toRadians((deg - 5.0))
                val a1 = Math.toRadians((deg + 5.0))
                rayPath.reset()
                rayPath.moveTo(origin.x, origin.y)
                rayPath.lineTo(origin.x + cos(a0).toFloat() * burst, origin.y + sin(a0).toFloat() * burst)
                rayPath.lineTo(origin.x + cos(a1).toFloat() * burst, origin.y + sin(a1).toFloat() * burst)
                rayPath.close()
                drawPath(rayPath, Brush.radialGradient(listOf(Color.White.copy(alpha = alpha), Color.Transparent), center = origin, radius = burst))
            }
            // The Aero Glass glare across the top, and Aero's sun glowing in the corner.
            rayPath.reset()
            rayPath.moveTo(0f, 0f)
            rayPath.lineTo(w * 0.85f, 0f)
            rayPath.lineTo(0f, h * 0.42f)
            rayPath.close()
            drawPath(rayPath, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.01f)), start = Offset(0f, 0f), end = Offset(w * 0.5f, h * 0.3f)))
            drawCircle(
                Brush.radialGradient(listOf(Color.White.copy(alpha = 0.55f), Color.Transparent), center = Offset(w * 0.9f, h * 0.04f), radius = w * 0.3f),
                radius = w * 0.3f,
                center = Offset(w * 0.9f, h * 0.04f),
            )
            return@Canvas
        }
        val sky = if (light) {
            arrayOf(0f to Color(0xFF3F96E6), 0.4f to Color(0xFF6CC4F4), 0.75f to Color(0xFFA9E7F4), 1f to Color(0xFFB8EBCF))
        } else {
            arrayOf(0f to Color(0xFF071F45), 0.4f to Color(0xFF0B4778), 0.75f to Color(0xFF0B6E80), 1f to Color(0xFF127A78))
        }
        drawRect(Brush.verticalGradient(*sky.map { it.first to tinted(it.second) }.toTypedArray()))
        // Sun glow.
        val sun = Offset(w * 0.2f, h * 0.05f)
        drawRect(
            Brush.radialGradient(
                listOf(Color(0xFF7FD6FF).copy(alpha = 0.34f), Color.Transparent),
                center = sun,
                radius = w * 1.0f,
            )
        )
        // Light rays fanning out from the sun.
        val reach = h * 1.1f
        listOf(12f to 0.07f, 28f to 0.05f, 44f to 0.06f, 60f to 0.04f, 76f to 0.05f).forEach { (deg, alpha) ->
            val a0 = Math.toRadians((deg - 4.0))
            val a1 = Math.toRadians((deg + 4.0))
            rayPath.reset()
            rayPath.moveTo(sun.x, sun.y)
            rayPath.lineTo(sun.x + cos(a0).toFloat() * reach, sun.y + sin(a0).toFloat() * reach)
            rayPath.lineTo(sun.x + cos(a1).toFloat() * reach, sun.y + sin(a1).toFloat() * reach)
            rayPath.close()
            drawPath(
                rayPath,
                Brush.radialGradient(listOf(Color.White.copy(alpha = alpha), Color.Transparent), center = sun, radius = reach),
            )
        }
        // The sun's bright core and a lens flare: soft rings on the line towards the middle of the screen.
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.85f), Color.Transparent), center = sun, radius = w * 0.16f), radius = w * 0.16f, center = sun)
        val toCentre = Offset(w * 0.5f - sun.x, h * 0.45f - sun.y)
        listOf(0.30f to 0.07f, 0.52f to 0.045f, 0.78f to 0.09f).forEach { (at, radius) ->
            val c = Offset(sun.x + toCentre.x * at, sun.y + toCentre.y * at)
            val r = w * radius
            drawCircle(Color(0xFFBDF1FF).copy(alpha = 0.10f), radius = r, center = c)
            drawCircle(Color.White.copy(alpha = 0.18f), radius = r, center = c, style = Stroke(1.5.dp.toPx()))
        }
        // Rolling hills glowing green at the bottom: the grass of the classic Aero wallpapers.
        listOf(
            Triple(0.86f, Color(0xFF38C46B), 0.34f),
            Triple(0.92f, Color(0xFF8AE04C), 0.30f),
        ).forEachIndexed { index, (top, grass, alpha) ->
            hillPath.reset()
            hillPath.moveTo(0f, h)
            val steps = 24
            for (i in 0..steps) {
                val u = i.toFloat() / steps
                val y = h * top + sin(2.0 * PI * (u * 1.1 + index * 0.37)).toFloat() * h * 0.022f
                hillPath.lineTo(w * u, y)
            }
            hillPath.lineTo(w, h)
            hillPath.close()
            drawPath(
                hillPath,
                Brush.verticalGradient(listOf(grass.copy(alpha = alpha), grass.copy(alpha = 0.04f)), startY = h * top - h * 0.03f, endY = h),
            )
        }
    }

    // Layer 2: everything that moves.
    Canvas(Modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0.37f
        val tb = if (animated) bubbleClock.value else 0.2f
        val w = size.width
        val h = size.height
        // Clouds drifting across.
        clouds.forEach { cloud ->
            val r = cloud.size.dp.toPx()
            val x = ((cloud.phase + t) % 1f) * (w + 2f * r) - r
            val y = cloud.y * h
            listOf(Offset(x - r * 0.7f, y + r * 0.1f) to 0.75f, Offset(x, y) to 1f, Offset(x + r * 0.8f, y + r * 0.15f) to 0.7f).forEach { (c, scale) ->
                drawCircle(
                    Brush.radialGradient(listOf(Color.White.copy(alpha = cloud.alpha), Color.Transparent), center = c, radius = r * scale),
                    radius = r * scale,
                    center = c,
                )
            }
        }
        // Windows-Vista style light ribbons, slowly waving.
        ribbons.forEachIndexed { index, ribbon ->
            ribbonPath.reset()
            val steps = 28
            val topY = ribbon.y * h
            val thick = ribbon.thick * h
            for (i in 0..steps) {
                val x = w * i / steps
                val u = i.toFloat() / steps
                val y = topY + sin(2.0 * PI * (u * ribbon.waves + t * ribbon.speed + ribbon.phase)).toFloat() * h * 0.05f + u * h * ribbon.slope
                if (i == 0) ribbonPath.moveTo(x, y) else ribbonPath.lineTo(x, y)
            }
            for (i in steps downTo 0) {
                val x = w * i / steps
                val u = i.toFloat() / steps
                val y = topY + thick * (0.6f + 0.4f * sin(2.0 * PI * (u + index * 0.3f)).toFloat()) +
                    sin(2.0 * PI * (u * ribbon.waves + t * ribbon.speed + ribbon.phase + 0.08)).toFloat() * h * 0.05f + u * h * ribbon.slope
                ribbonPath.lineTo(x, y)
            }
            ribbonPath.close()
            drawPath(
                ribbonPath,
                Brush.verticalGradient(
                    listOf(Color(0xFF9FE3FF).copy(alpha = 0.0f), Color(0xFF9FE3FF).copy(alpha = ribbon.alpha), Color(0xFF9FE3FF).copy(alpha = 0.0f)),
                    startY = topY - h * 0.08f,
                    endY = topY + thick + h * 0.08f,
                ),
            )
        }
        // Soft bokeh discs breathing in and out.
        bokeh.forEach { b ->
            val pulse = 0.5f + 0.5f * sin(2.0 * PI * (t * b.cycles + b.phase)).toFloat()
            val c = Offset(b.x * w, b.y * h)
            val r = b.size.dp.toPx()
            drawCircle(Color(0xFFD8F7FF).copy(alpha = 0.03f + 0.07f * pulse), radius = r, center = c)
            drawCircle(Color.White.copy(alpha = 0.05f + 0.10f * pulse), radius = r, center = c, style = Stroke(1.dp.toPx()))
        }
        // A veil so the text on top stays readable.
        drawRect(veil)
        // Glass bubbles. Each slides in a straight line and turns around at the screen edges.
        // Tap one and it pops; a few seconds later a new one grows back.
        val now = SystemClock.uptimeMillis()
        AeroBubbles.version // read so a pop redraws even when the clocks are standing still
        val seconds = tb * 240f
        bubbles.forEachIndexed { index, b ->
            val r = b.size.dp.toPx() / 2f
            val x = r + bounce(b.xPhase + tb * b.xCycles) * (w - 2f * r).coerceAtLeast(0f)
            val y = r + bounce(b.yPhase + tb * b.yCycles) * (h - 2f * r).coerceAtLeast(0f)
            val c = Offset(x, y)
            val age = now - AeroBubbles.poppedAt[index]
            val popped = AeroBubbles.poppedAt[index] != 0L
            // Only the copy of the background that is really on screen and moving fills these in.
            if (animated) {
                AeroBubbles.xs[index] = x
                AeroBubbles.ys[index] = y
                AeroBubbles.rs[index] = r
                AeroBubbles.lastDrawMs = now
            }
            when {
                !popped || age >= AeroBubbles.POP_MS + AeroBubbles.GONE_MS + AeroBubbles.GROW_MS -> {
                    AeroBubbles.alive[index] = true
                    drawGlassBubble(c, r, seconds, b.wobble)
                }
                age < AeroBubbles.POP_MS -> {
                    AeroBubbles.alive[index] = false
                    drawPop(c, r, age.toFloat() / AeroBubbles.POP_MS)
                }
                age < AeroBubbles.POP_MS + AeroBubbles.GONE_MS -> AeroBubbles.alive[index] = false
                else -> {
                    // Growing back: starts small and settles.
                    val g = (age - AeroBubbles.POP_MS - AeroBubbles.GONE_MS).toFloat() / AeroBubbles.GROW_MS
                    val eased = 1f - (1f - g) * (1f - g)
                    AeroBubbles.alive[index] = g > 0.7f
                    drawGlassBubble(c, r * (0.15f + 0.85f * eased), seconds, b.wobble)
                }
            }
        }
        // The rare pop comes with a little fanfare: a golden ring, confetti and twinkling stars.
        val fanfareAge = now - AeroBubbles.fanfareAt
        if (AeroBubbles.fanfareAt != 0L && fanfareAge < AeroBubbles.FANFARE_MS) {
            drawFanfare(Offset(AeroBubbles.fanfareX, AeroBubbles.fanfareY), fanfareAge.toFloat() / AeroBubbles.FANFARE_MS)
        }
        // Twinkling sparkles.
        sparks.forEach { s ->
            val twinkle = 0.5f + 0.5f * sin(2.0 * PI * (t * s.cycles + s.phase)).toFloat()
            val alpha = twinkle * twinkle * 0.9f
            val r = s.size.dp.toPx()
            val c = Offset(s.x * w, s.y * h)
            drawCircle(Color.White.copy(alpha = alpha), radius = r * 0.45f, center = c)
            drawLine(Color.White.copy(alpha = alpha * 0.8f), Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = 1.dp.toPx())
            drawLine(Color.White.copy(alpha = alpha * 0.8f), Offset(c.x, c.y - r), Offset(c.x, c.y + r), strokeWidth = 1.dp.toPx())
        }
    }
}

/** 0..1..0 as [u] grows: a straight run to one edge, a sharp turn, and a straight run back. */
private fun bounce(u: Float): Float = 1f - abs(2f * (u - floor(u)) - 1f)

private val FILM_COLOURS = listOf(
    Color(0xFF66E5FF), Color(0xFFB59BFF), Color(0xFFFF8AE8), Color(0xFFFFF08A), Color(0xFF8CFFB8), Color(0xFF66E5FF),
)

/**
 * One soap bubble, drawn the way a real one looks: almost clear in the middle and brighter towards
 * the edge, a thin film of shifting rainbow colour that slowly turns, a big window reflection and a
 * small one on the far side, and a body that wobbles a little as it floats. [seconds] drives the
 * film and the wobble, [phase] makes each bubble's wobble different.
 */
private fun DrawScope.drawGlassBubble(c: Offset, r: Float, seconds: Float, phase: Float) {
    val wobble = 0.03f * sin(2.0 * PI * (seconds / 7f + phase)).toFloat()
    scale(1f + wobble, 1f - wobble, pivot = c) {
        // The body: clear in the middle, more and more white towards the rim.
        drawCircle(
            Brush.radialGradient(
                0f to Color.White.copy(alpha = 0.0f),
                0.72f to Color.White.copy(alpha = 0.03f),
                0.92f to Color.White.copy(alpha = 0.13f),
                1f to Color.White.copy(alpha = 0.30f),
                center = c,
                radius = r,
            ),
            radius = r,
            center = c,
        )
        // The thin film: a band of pastel rainbow colour around the edge, turning slowly.
        rotate(degrees = seconds * 9f + phase * 360f, pivot = c) {
            drawCircle(
                Brush.sweepGradient(FILM_COLOURS.map { it.copy(alpha = 0.42f) }, center = c),
                radius = r * 0.93f,
                center = c,
                style = Stroke(r * 0.085f),
            )
        }
        // A faint wash of the same colours inside, strongest on the shadow side.
        val wash = Offset(c.x + r * 0.30f, c.y + r * 0.42f)
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0xFFFF9AE8).copy(alpha = 0.16f), Color(0xFF66E5FF).copy(alpha = 0.12f), Color.Transparent),
                center = wash,
                radius = r * 0.75f,
            ),
            radius = r * 0.75f,
            center = wash,
        )
        // The very thin outline.
        drawCircle(Color.White.copy(alpha = 0.34f), radius = r, center = c, style = Stroke(1.5.dp.toPx()))
        // The big window reflection at the top left, brighter in its middle, and a small round one beside it.
        drawOval(
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.80f), Color.White.copy(alpha = 0.18f)),
                startY = c.y - r * 0.74f,
                endY = c.y - r * 0.46f,
            ),
            topLeft = Offset(c.x - r * 0.64f, c.y - r * 0.74f),
            size = Size(r * 0.56f, r * 0.28f),
        )
        drawCircle(Color.White.copy(alpha = 0.70f), radius = r * 0.045f, center = Offset(c.x - r * 0.30f, c.y - r * 0.60f))
        // The reflection of the room on the far side: a soft bright arc and a small window.
        drawArc(
            Color.White.copy(alpha = 0.30f),
            startAngle = 25f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = Offset(c.x - r * 0.83f, c.y - r * 0.83f),
            size = Size(r * 1.66f, r * 1.66f),
            style = Stroke(r * 0.03f + 1.dp.toPx()),
        )
        drawOval(
            Color.White.copy(alpha = 0.26f),
            topLeft = Offset(c.x + r * 0.34f, c.y + r * 0.50f),
            size = Size(r * 0.26f, r * 0.12f),
        )
    }
}

/** A bubble popping: the film tears into streaks and droplets that fly outwards while a ring spreads. [p] runs 0..1. */
private fun DrawScope.drawPop(c: Offset, r: Float, p: Float) {
    val fade = 1f - p
    drawCircle(Color.White.copy(alpha = 0.45f * fade), radius = r * (1f + 0.30f * p), center = c, style = Stroke(3.dp.toPx() * fade + 0.5f))
    drawCircle(Color.White.copy(alpha = 0.28f * fade), radius = r * (0.7f + 0.9f * p), center = c, style = Stroke(2.dp.toPx() * fade + 0.5f))
    drawCircle(Color(0xFF9FE8FF).copy(alpha = 0.18f * fade), radius = r * (1f + 0.15f * p), center = c)
    // The torn film: short streaks racing away from where the rim was.
    for (k in 0 until 22) {
        val angle = 2.0 * PI * k / 22 + (k % 3) * 0.07
        val from = r * (0.95f + 0.25f * p)
        val to = r * (1.02f + 0.55f * p + (k % 4) * 0.05f)
        val dx = cos(angle).toFloat()
        val dy = sin(angle).toFloat()
        drawLine(
            FILM_COLOURS[k % 5].copy(alpha = 0.75f * fade),
            Offset(c.x + dx * from, c.y + dy * from),
            Offset(c.x + dx * to, c.y + dy * to),
            strokeWidth = 2.dp.toPx() * fade + 0.5f,
        )
    }
    // Droplets.
    for (k in 0 until 14) {
        val angle = 2.0 * PI * k / 14 + (k % 2) * 0.12
        val dist = r * (0.85f + 0.75f * p)
        val dot = Offset(c.x + cos(angle).toFloat() * dist, c.y + sin(angle).toFloat() * dist)
        drawCircle(Color.White.copy(alpha = 0.8f * fade), radius = (3f + (k % 3) * 2f).dp.toPx() * fade, center = dot)
    }
}

/** The fanfare of the rare pop: a golden ring, confetti thrown up that falls back, and twinkling stars. [p] runs 0..1. */
private fun DrawScope.drawFanfare(c: Offset, p: Float) {
    val fade = if (p > 0.7f) (1f - p) / 0.3f else 1f
    drawCircle(Color(0xFFFFE27A).copy(alpha = 0.7f * fade), radius = 40.dp.toPx() + 220.dp.toPx() * p, center = c, style = Stroke(4.dp.toPx() * (1f - p) + 1f))
    val colours = listOf(Color(0xFFFF6B8B), Color(0xFFFFD54F), Color(0xFF6BE4FF), Color(0xFF9CFF8A), Color(0xFFC49BFF))
    for (k in 0 until 36) {
        val angle = 2.0 * PI * k / 36 + (k % 5) * 0.09
        val speed = (110f + (k % 6) * 40f).dp.toPx()
        val x = c.x + cos(angle).toFloat() * speed * p
        val y = c.y + sin(angle).toFloat() * speed * p + 260.dp.toPx() * p * p - 70.dp.toPx() * p
        drawRect(
            colours[k % colours.size].copy(alpha = fade),
            topLeft = Offset(x, y),
            size = Size(5.dp.toPx(), 9.dp.toPx()),
        )
    }
    for (k in 0 until 5) {
        val star = Offset(c.x + (k - 2) * 46.dp.toPx(), c.y - (50f + (k % 2) * 30f).dp.toPx() - 40.dp.toPx() * p)
        val s = (6f + 10f * kotlin.math.abs(sin(2.0 * PI * (p * 3 + k * 0.2)).toFloat())).dp.toPx()
        drawLine(Color(0xFFFFF3B0).copy(alpha = fade), Offset(star.x - s, star.y), Offset(star.x + s, star.y), strokeWidth = 2.dp.toPx())
        drawLine(Color(0xFFFFF3B0).copy(alpha = fade), Offset(star.x, star.y - s), Offset(star.x, star.y + s), strokeWidth = 2.dp.toPx())
        drawCircle(Color.White.copy(alpha = fade), radius = s * 0.3f, center = star)
    }
}

/**
 * Where the bubbles are right now and which are popped, so a tap on the background can pop one.
 * The drawing fills in the positions every frame; [tap] reads them.
 */
object AeroBubbles {
    const val COUNT = 6
    const val POP_MS = 460L
    const val GONE_MS = 4500L
    const val GROW_MS = 900L
    const val FANFARE_MS = 1600L

    internal val xs = FloatArray(COUNT)
    internal val ys = FloatArray(COUNT)
    internal val rs = FloatArray(COUNT)
    internal val alive = BooleanArray(COUNT)
    internal val poppedAt = LongArray(COUNT)

    internal var fanfareAt = 0L
    internal var fanfareX = 0f
    internal var fanfareY = 0f
    private var lastX = 0f
    private var lastY = 0f

    /** When the visible, moving background last drew; taps only count while this is recent. */
    @Volatile
    internal var lastDrawMs = 0L

    /** Read while drawing, so changing it redraws the bubbles even if no animation is running. */
    var version by mutableIntStateOf(0)
        private set

    /** Pops the bubble under ([x], [y]) (screen pixels), if any. Returns whether one popped. */
    fun tap(x: Float, y: Float): Boolean {
        if (SystemClock.uptimeMillis() - lastDrawMs > 400L) return false
        for (i in COUNT - 1 downTo 0) {
            if (!alive[i] || rs[i] <= 0f) continue
            val dx = x - xs[i]
            val dy = y - ys[i]
            if (dx * dx + dy * dy <= rs[i] * rs[i]) {
                poppedAt[i] = SystemClock.uptimeMillis()
                alive[i] = false
                lastX = xs[i]
                lastY = ys[i]
                version++
                return true
            }
        }
        return false
    }

    /** Starts the fanfare where the last bubble popped. */
    fun startFanfare() {
        fanfareAt = SystemClock.uptimeMillis()
        fanfareX = lastX
        fanfareY = lastY
        version++
    }
}

/**
 * Tapping a bubble pops it, wherever it is on the screen, even behind a tile or a list row: the
 * touch is only watched (after the screen's own buttons and lists have had it), never taken, so
 * the button still works too. A touch that moves (scrolling, dragging a slider) pops nothing.
 */
fun Modifier.bubbleTaps(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        var downAt: Offset? = null
        var downTime = 0L
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Final)
            val change = event.changes.firstOrNull() ?: continue
            if (event.changes.size > 1) {
                downAt = null
                continue
            }
            if (change.pressed && !change.previousPressed) {
                downAt = change.position
                downTime = change.uptimeMillis
            } else if (change.pressed) {
                val start = downAt
                if (start != null && (change.position - start).getDistance() > 28f) downAt = null
            } else if (change.previousPressed) {
                val start = downAt
                downAt = null
                if (start != null && change.uptimeMillis - downTime < 350L) {
                    if (AeroBubbles.tap(start.x, start.y)) {
                        if (AeroSounds.playPop()) AeroBubbles.startFanfare()
                    }
                }
            }
        }
    }
}

/**
 * The veil over a glass background: a little black on the night sky (Pure black on), a little
 * white on the softer dark sky (Pure black off) and on the daytime sky.
 */
fun glassVeil(light: Boolean, pureBlack: Boolean): Color = when {
    light -> Color.White.copy(alpha = 0.08f)
    pureBlack -> Color.Black.copy(alpha = 0.12f)
    else -> Color.White.copy(alpha = 0.05f)
}
