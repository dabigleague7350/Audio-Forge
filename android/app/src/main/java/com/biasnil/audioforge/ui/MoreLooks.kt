package com.biasnil.audioforge.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * The five extra Frutiger sub-looks, picked in Settings -> Appearance (see AppSettings.extraLook):
 * 1 Frutiger Aurora, 2 Metro, 3 Dark Aero, 4 DORFic, 5 Technozen. All are drawn here, no pictures, in the
 * same way as the Eco, Aqua and Aero backdrops: a layer that never changes and a layer that moves with a
 * 60 second clock (the glass bubbles on a 4 minute one), so nothing recomposes while they play.
 */

private class Dot(val x: Float, val y: Float, val size: Float, val cycles: Int, val phase: Float)
private class Slab(val col: Int, val row: Int, val cols: Int, val rows: Int, val colour: Color, val cycles: Int, val phase: Float)

@Composable
private fun rememberLookClocks(label: String): Pair<State<Float>, State<Float>> {
    val infinite = rememberInfiniteTransition(label = label)
    val clock = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(60_000, easing = LinearEasing)),
        label = label + "Clock",
    )
    val bubbleClock = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(240_000, easing = LinearEasing)),
        label = label + "Bubbles",
    )
    return clock to bubbleClock
}

private fun wave(t: Float, cycles: Float, phase: Float): Float = sin(2.0 * PI * (t * cycles + phase)).toFloat()

/** Where the top of an Aurora hill is (0..1 of the screen's height) at [u] (0..1 across). */
private fun auroraHill(layer: Int, u: Float): Float = when (layer) {
    0 -> 0.80f + 0.040f * sin(u * 3.6f + 0.8f) + 0.015f * sin(u * 9f + 2f)
    else -> 0.88f + 0.030f * sin(u * 2.8f + 3.1f) + 0.010f * sin(u * 7f)
}

/**
 * Frutiger Aurora: a clear night with the northern lights. Stars twinkle over dark hills and a still lake,
 * and four curtains of green, teal and violet light sway and shimmer across the sky, with the glass bubbles
 * drifting in front.
 */
@Composable
fun AuroraBackground(
    modifier: Modifier = Modifier,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    BackdropTouchTimer()
    val stars = remember {
        val random = Random(61)
        List(90) { Dot(random.nextFloat(), random.nextFloat() * 0.7f, 0.6f + random.nextFloat() * 1.4f, 1 + random.nextInt(4), random.nextFloat()) }
    }
    val curtains = remember {
        listOf(
            Triple(0.22f, Color(0xFF3DFFB0), 0.0f),
            Triple(0.30f, Color(0xFF37D6FF), 0.3f),
            Triple(0.18f, Color(0xFFA66BFF), 0.6f),
            Triple(0.34f, Color(0xFF58FF8A), 0.85f),
        )
    }
    val shape = remember { Path() }
    val animated = LocalBackdropAnimated.current
    val (clock, bubbleClock) = rememberLookClocks("aurora")

    // Layer 1, never redrawn: the night sky, a glow on the horizon, the hills and the lake.
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            Brush.verticalGradient(
                0f to Color(0xFF020615),
                0.45f to Color(0xFF071D3C),
                0.78f to Color(0xFF0E4A55),
                1f to Color(0xFF0A2A3A),
            ),
        )
        val glow = Offset(w * 0.5f, h * 0.80f)
        drawCircle(Brush.radialGradient(listOf(Color(0xFF3DFFB0).copy(alpha = 0.30f), Color.Transparent), center = glow, radius = w * 0.8f), radius = w * 0.8f, center = glow)
        val colours = listOf(Color(0xFF05121F), Color(0xFF020A12))
        for (layer in 0 until 2) {
            val hill = Path()
            val steps = 56
            hill.moveTo(0f, h)
            for (i in 0..steps) {
                val u = i / steps.toFloat()
                hill.lineTo(u * w, auroraHill(layer, u) * h)
            }
            hill.lineTo(w, h)
            hill.close()
            drawPath(hill, colours[layer])
        }
        // The lake at the bottom, a faint copy of the glow.
        drawRect(
            Brush.verticalGradient(listOf(Color(0xFF3DFFB0).copy(alpha = 0.16f), Color.Transparent), startY = h * 0.93f, endY = h),
            topLeft = Offset(0f, h * 0.93f),
            size = Size(w, h * 0.07f),
        )
        if (tint != null) drawRect(tint.copy(alpha = 0.16f))
    }

    // Layer 2: everything that moves.
    Canvas(Modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0.3f
        val tb = if (animated) bubbleClock.value else 0.2f
        val w = size.width
        val h = size.height
        stars.forEach { s ->
            val tw = 0.5f + 0.5f * wave(t, s.cycles.toFloat() * 3f, s.phase)
            drawCircle(Color.White.copy(alpha = 0.25f + 0.6f * tw), radius = s.size.dp.toPx() * 0.6f, center = Offset(s.x * w, s.y * h))
        }
        // The curtains: a wavy band whose light is brightest in the middle and fades up and down.
        curtains.forEachIndexed { index, (thickness, colour, phase) ->
            val top = h * (0.12f + index * 0.06f)
            val thick = h * thickness
            shape.reset()
            val steps = 30
            for (i in 0..steps) {
                val u = i.toFloat() / steps
                val y = top + wave(t, 2f, u * 1.3f + phase) * h * 0.05f + wave(t, 4f, u * 2.4f + phase) * h * 0.015f
                if (i == 0) shape.moveTo(u * w, y) else shape.lineTo(u * w, y)
            }
            for (i in steps downTo 0) {
                val u = i.toFloat() / steps
                val y = top + thick * (0.65f + 0.35f * wave(t, 2f, u + phase)) + wave(t, 2f, u * 1.3f + phase + 0.06f) * h * 0.05f
                shape.lineTo(u * w, y)
            }
            shape.close()
            drawPath(
                shape,
                Brush.verticalGradient(
                    listOf(Color.Transparent, colour.copy(alpha = 0.42f), colour.copy(alpha = 0.12f), Color.Transparent),
                    startY = top - h * 0.06f,
                    endY = top + thick + h * 0.08f,
                ),
            )
        }
        // Fine vertical rays inside the light, shimmering one after the other.
        for (i in 0 until 40) {
            val x = w * i / 40f + wave(t, 3f, i * 0.07f) * w * 0.01f
            val a = 0.02f + 0.06f * (0.5f + 0.5f * wave(t, 6f, i * 0.11f))
            drawLine(Color(0xFF8CFFD0).copy(alpha = a), Offset(x, h * 0.10f), Offset(x + wave(t, 2f, i * 0.05f) * w * 0.03f, h * 0.58f), strokeWidth = 1.5.dp.toPx())
        }
        drawRect(veil)
        drawBubbleField(AERO_BUBBLES, tb, animated)
        BackdropTouch.version
        drawBackdropTouchEffect()
    }
}

/**
 * Metro: flat, bright and quiet, like the Windows 8 start screen. No gloss, no bubbles: a plain field with
 * big flat tiles of the Metro colours, some of which flip slowly like live tiles.
 */
@Composable
fun MetroBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    BackdropTouchTimer()
    val slabs = remember {
        listOf(
            Slab(0, 0, 2, 2, Color(0xFF00A8E8), 2, 0.00f),
            Slab(2, 0, 1, 1, Color(0xFFF0A30A), 3, 0.30f),
            Slab(3, 0, 1, 1, Color(0xFFE51400), 2, 0.55f),
            Slab(2, 1, 2, 1, Color(0xFF60A917), 3, 0.80f),
            Slab(0, 2, 1, 1, Color(0xFFAA00FF), 2, 0.15f),
            Slab(1, 2, 2, 2, Color(0xFFD80073), 3, 0.45f),
            Slab(3, 2, 1, 1, Color(0xFF1BA1E2), 2, 0.70f),
            Slab(0, 3, 1, 1, Color(0xFF008A00), 3, 0.95f),
            Slab(3, 3, 1, 2, Color(0xFFFA6800), 2, 0.25f),
            Slab(0, 4, 2, 1, Color(0xFF647687), 3, 0.60f),
        )
    }
    val animated = LocalBackdropAnimated.current
    val (clock, _) = rememberLookClocks("metro")

    Canvas(modifier.fillMaxSize()) {
        drawRect(if (light) Color(0xFFF1F1F1) else Color(0xFF101010))
        if (tint != null) drawRect(tint.copy(alpha = 0.10f))
    }
    Canvas(Modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0.3f
        val w = size.width
        val h = size.height
        val gap = 6.dp.toPx()
        val cell = (w - gap * 3f) / 4f * 0.92f
        val originX = (w - (cell * 4f + gap * 3f)) / 2f
        val originY = h * 0.10f
        slabs.forEach { s ->
            val sw = cell * s.cols + gap * (s.cols - 1)
            val sh = cell * s.rows + gap * (s.rows - 1)
            val x = originX + s.col * (cell + gap)
            val y = originY + s.row * (cell + gap)
            // A live tile turns over now and then: it thins to a line and comes back.
            val flip = abs(cos(2.0 * PI * (t * s.cycles + s.phase))).toFloat()
            val scaleY = 0.30f + 0.70f * flip.coerceIn(0f, 1f).let { if (it > 0.85f) 1f else it / 0.85f }
            val shownH = sh * scaleY
            drawRect(s.colour.copy(alpha = if (light) 0.38f else 0.30f), topLeft = Offset(x, y + (sh - shownH) / 2f), size = Size(sw, shownH))
        }
        drawRect(veil)
        BackdropTouch.version
        drawBackdropTouchEffect()
    }
}

/**
 * Dark Aero: the Vista / Windows 7 look at night. Glossy black glass over a deep blue sky with a bright
 * glow low on the horizon, neon-blue ribbons of light waving across it, soft light discs, twinkling sparks
 * and the glass bubbles.
 */
@Composable
fun DarkAeroBackground(
    modifier: Modifier = Modifier,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    BackdropTouchTimer()
    val sparks = remember {
        val random = Random(17)
        List(30) { Dot(random.nextFloat(), random.nextFloat(), 2f + random.nextFloat() * 4f, 2 + random.nextInt(4), random.nextFloat()) }
    }
    val discs = remember {
        val random = Random(29)
        List(8) { Dot(random.nextFloat(), random.nextFloat(), 18f + random.nextFloat() * 34f, 1 + random.nextInt(3), random.nextFloat()) }
    }
    val ribbonColours = remember { listOf(Color(0xFF2F8CFF), Color(0xFF22D3FF), Color(0xFF6A7BFF)) }
    val shape = remember { Path() }
    val animated = LocalBackdropAnimated.current
    val (clock, bubbleClock) = rememberLookClocks("darkAero")

    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            Brush.verticalGradient(
                0f to Color(0xFF01040C),
                0.50f to Color(0xFF031637),
                0.85f to Color(0xFF0A3F8C),
                1f to Color(0xFF0C58B8),
            ),
        )
        val orb = Offset(w * 0.5f, h * 1.02f)
        drawCircle(Brush.radialGradient(listOf(Color(0xFF7FD0FF).copy(alpha = 0.70f), Color(0xFF1F7BFF).copy(alpha = 0.25f), Color.Transparent), center = orb, radius = w * 0.95f), radius = w * 0.95f, center = orb)
        // The glossy black glass floor at the bottom with a sharp bright edge.
        drawRect(
            Brush.verticalGradient(listOf(Color(0xFF020611).copy(alpha = 0.0f), Color(0xFF020611).copy(alpha = 0.78f)), startY = h * 0.88f, endY = h),
            topLeft = Offset(0f, h * 0.88f),
            size = Size(w, h * 0.12f),
        )
        drawLine(Color(0xFF8CD2FF).copy(alpha = 0.55f), Offset(0f, h * 0.9f), Offset(w, h * 0.9f), strokeWidth = 1.dp.toPx())
        if (tint != null) drawRect(tint.copy(alpha = 0.18f))
    }

    Canvas(Modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0.3f
        val tb = if (animated) bubbleClock.value else 0.2f
        val w = size.width
        val h = size.height
        // Neon ribbons waving slowly.
        ribbonColours.forEachIndexed { index, colour ->
            val top = h * (0.22f + index * 0.17f)
            val thick = h * (0.05f + index * 0.012f)
            shape.reset()
            val steps = 28
            for (i in 0..steps) {
                val u = i.toFloat() / steps
                val y = top + wave(t, 2f, u * (1.1f + index * 0.4f) + index * 0.3f) * h * 0.05f
                if (i == 0) shape.moveTo(u * w, y) else shape.lineTo(u * w, y)
            }
            for (i in steps downTo 0) {
                val u = i.toFloat() / steps
                val y = top + thick * (0.6f + 0.4f * wave(t, 1f, u + index * 0.3f)) + wave(t, 2f, u * (1.1f + index * 0.4f) + index * 0.3f + 0.07f) * h * 0.05f
                shape.lineTo(u * w, y)
            }
            shape.close()
            drawPath(
                shape,
                Brush.verticalGradient(listOf(Color.Transparent, colour.copy(alpha = 0.30f), Color.Transparent), startY = top - h * 0.06f, endY = top + thick + h * 0.08f),
            )
        }
        // Soft light discs breathing in and out.
        discs.forEach { d ->
            val pulse = 0.5f + 0.5f * wave(t, d.cycles.toFloat(), d.phase)
            val c = Offset(d.x * w, d.y * h)
            val r = d.size.dp.toPx()
            drawCircle(Color(0xFF7FC4FF).copy(alpha = 0.03f + 0.06f * pulse), radius = r, center = c)
            drawCircle(Color(0xFF9FD8FF).copy(alpha = 0.06f + 0.10f * pulse), radius = r, center = c, style = Stroke(1.dp.toPx()))
        }
        drawRect(veil)
        drawBubbleField(AERO_BUBBLES, tb, animated)
        BackdropTouch.version
        drawBackdropTouchEffect()
        sparks.forEach { s ->
            val tw = 0.5f + 0.5f * wave(t, s.cycles.toFloat(), s.phase)
            val a = tw * tw * 0.9f
            val r = s.size.dp.toPx()
            val c = Offset(s.x * w, s.y * h)
            drawCircle(Color(0xFFBFE4FF).copy(alpha = a), radius = r * 0.45f, center = c)
            drawLine(Color(0xFFBFE4FF).copy(alpha = a * 0.8f), Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = 1.dp.toPx())
            drawLine(Color(0xFFBFE4FF).copy(alpha = a * 0.8f), Offset(c.x, c.y - r), Offset(c.x, c.y + r), strokeWidth = 1.dp.toPx())
        }
    }
}

/**
 * DORFic: clean, industrial, bright. Stark white (or charcoal at night), a big orange disc, yellow and grey
 * bars, a fine grid, a slowly turning dial with tick marks, small orange markers circling it and a
 * black-and-yellow warning band along the bottom. No gloss and no bubbles.
 */
@Composable
fun DorficBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    BackdropTouchTimer()
    val animated = LocalBackdropAnimated.current
    val (clock, _) = rememberLookClocks("dorfic")
    val orange = Color(0xFFFF7A00)
    val yellow = Color(0xFFFFC400)

    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            Brush.verticalGradient(
                if (light) listOf(Color(0xFFFFFFFF), Color(0xFFE6E9EC)) else listOf(Color(0xFF1A1C1F), Color(0xFF0B0C0E)),
            ),
        )
        // The fine grid.
        val grid = 36.dp.toPx()
        val gridColour = (if (light) Color.Black else Color.White).copy(alpha = 0.06f)
        var gx = 0f
        while (gx < w) { drawLine(gridColour, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1.dp.toPx()); gx += grid }
        var gy = 0f
        while (gy < h) { drawLine(gridColour, Offset(0f, gy), Offset(w, gy), strokeWidth = 1.dp.toPx()); gy += grid }
        // The big orange disc, half off the screen, and two bars.
        val disc = Offset(w * 0.86f, h * 0.20f)
        drawCircle(orange.copy(alpha = if (light) 0.92f else 0.80f), radius = w * 0.42f, center = disc)
        drawRect(yellow.copy(alpha = if (light) 0.85f else 0.70f), topLeft = Offset(0f, h * 0.36f), size = Size(w * 0.36f, 10.dp.toPx()))
        drawRect((if (light) Color(0xFF2B2E33) else Color(0xFFD7DADD)).copy(alpha = 0.85f), topLeft = Offset(0f, h * 0.36f + 16.dp.toPx()), size = Size(w * 0.22f, 4.dp.toPx()))
        drawRect(Color(0xFF8A9096).copy(alpha = 0.55f), topLeft = Offset(w * 0.08f, h * 0.60f), size = Size(w * 0.50f, 3.dp.toPx()))
        if (tint != null) drawRect(tint.copy(alpha = 0.10f))
    }
    Canvas(Modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0.3f
        val w = size.width
        val h = size.height
        val dial = Offset(w * 0.20f, h * 0.76f)
        val rDial = w * 0.17f
        val ink = if (light) Color(0xFF1B1D20) else Color(0xFFE6E8EA)
        drawCircle(ink.copy(alpha = 0.55f), radius = rDial, center = dial, style = Stroke(1.5.dp.toPx()))
        rotate(degrees = t * 360f, pivot = dial) {
            for (k in 0 until 60) {
                val a = k * (2.0 * PI / 60.0)
                val long = k % 5 == 0
                val r0 = rDial * (if (long) 0.84f else 0.91f)
                drawLine(ink.copy(alpha = if (long) 0.70f else 0.38f), Offset(dial.x + cos(a).toFloat() * r0, dial.y + sin(a).toFloat() * r0), Offset(dial.x + cos(a).toFloat() * rDial, dial.y + sin(a).toFloat() * rDial), strokeWidth = (if (long) 2f else 1f).dp.toPx())
            }
        }
        // Orange markers circling the dial, one fast and one slow.
        for (k in 0 until 2) {
            val a = 2.0 * PI * (t * (k + 1) * 2f + k * 0.5f)
            val r = rDial * (0.62f - k * 0.16f)
            drawCircle(orange, radius = 4.dp.toPx(), center = Offset(dial.x + cos(a).toFloat() * r, dial.y + sin(a).toFloat() * r))
        }
        drawLine(orange.copy(alpha = 0.9f), dial, Offset(dial.x + cos(2.0 * PI * t * 3f).toFloat() * rDial * 0.8f, dial.y + sin(2.0 * PI * t * 3f).toFloat() * rDial * 0.8f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        // A scanning bar sweeping down the page.
        val scan = ((t * 3f) % 1f) * h
        drawRect(orange.copy(alpha = 0.10f), topLeft = Offset(0f, scan), size = Size(w, 3.dp.toPx()))
        // The black-and-yellow warning band along the bottom, its stripes sliding.
        val band = 12.dp.toPx()
        val stripe = 18.dp.toPx()
        drawRect(Color(0xFF15171A).copy(alpha = 0.90f), topLeft = Offset(0f, h - band), size = Size(w, band))
        var sx = -stripe * 2f + ((t * 12f) % 1f) * stripe * 2f
        while (sx < w + stripe) {
            val p = Path()
            p.moveTo(sx, h)
            p.lineTo(sx + stripe, h)
            p.lineTo(sx + stripe + band, h - band)
            p.lineTo(sx + band, h - band)
            p.close()
            drawPath(p, yellow.copy(alpha = 0.92f))
            sx += stripe * 2f
        }
        drawRect(veil)
        BackdropTouch.version
        drawBackdropTouchEffect()
    }
}

/**
 * Technozen: the bright, boxy, friendly Japanese-tech look of the mid-2000s, like a game console's channel
 * grid. A soft white-to-sky light, rows of rounded boxes, some filled in electric lime, sky blue, hot pink
 * and neon orange, floating chips that bob about and the glass bubbles. At night the white becomes deep navy.
 */
@Composable
fun TechnozenBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    BackdropTouchTimer()
    val palette = remember { listOf(Color(0xFFB6F23A), Color(0xFF4DB8FF), Color(0xFFFF4FA3), Color(0xFFFF8A1E)) }
    val chips = remember {
        val random = Random(73)
        List(12) { Dot(random.nextFloat(), random.nextFloat(), 8f + random.nextFloat() * 16f, 1 + random.nextInt(3), random.nextFloat()) }
    }
    val animated = LocalBackdropAnimated.current
    val (clock, bubbleClock) = rememberLookClocks("technozen")

    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            Brush.verticalGradient(
                if (light) listOf(Color(0xFFFFFFFF), Color(0xFFEAF6FF), Color(0xFFD3ECFF))
                else listOf(Color(0xFF0E1A36), Color(0xFF12274F), Color(0xFF173568)),
            ),
        )
        // A wide soft light from the top, the diffuse light of a bright room.
        drawCircle(
            Brush.radialGradient(listOf(Color.White.copy(alpha = if (light) 0.85f else 0.16f), Color.Transparent), center = Offset(w * 0.5f, -h * 0.05f), radius = w * 0.9f),
            radius = w * 0.9f,
            center = Offset(w * 0.5f, -h * 0.05f),
        )
        if (tint != null) drawRect(tint.copy(alpha = 0.14f))
    }
    Canvas(Modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0.3f
        val tb = if (animated) bubbleClock.value else 0.2f
        val w = size.width
        val h = size.height
        // The grid of rounded boxes, each bobbing a little on its own beat.
        val cols = 3
        val gap = 10.dp.toPx()
        val boxW = (w - gap * (cols + 1)) / cols
        val boxH = boxW * 0.62f
        val rows = ((h * 0.8f) / (boxH + gap)).toInt().coerceAtLeast(3)
        val corner = CornerRadius(14.dp.toPx(), 14.dp.toPx())
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val i = r * cols + c
                val bob = wave(t, 2f, i * 0.13f) * 3.dp.toPx()
                val x = gap + c * (boxW + gap)
                val y = h * 0.07f + r * (boxH + gap) + bob
                val filled = (i * 7 + r) % 5 == 0
                if (filled) {
                    drawRoundRect(palette[i % palette.size].copy(alpha = if (light) 0.40f else 0.34f), topLeft = Offset(x, y), size = Size(boxW, boxH), cornerRadius = corner)
                } else {
                    drawRoundRect((if (light) Color.White else Color(0xFF9FC4FF)).copy(alpha = if (light) 0.55f else 0.07f), topLeft = Offset(x, y), size = Size(boxW, boxH), cornerRadius = corner)
                }
                drawRoundRect((if (light) Color(0xFF6FA8D8) else Color(0xFF9FC4FF)).copy(alpha = 0.25f), topLeft = Offset(x, y), size = Size(boxW, boxH), cornerRadius = corner, style = Stroke(1.5.dp.toPx()))
            }
        }
        // Little round and square chips floating upwards.
        chips.forEachIndexed { index, d ->
            val rise = 1.05f - ((t * d.cycles + d.phase) % 1f) * 1.15f
            val c = Offset(w * (d.x + wave(t, 3f, d.phase) * 0.02f), h * rise)
            val r = d.size.dp.toPx() * 0.5f
            val colour = palette[index % palette.size].copy(alpha = 0.55f)
            if (index % 2 == 0) drawCircle(colour, radius = r, center = c)
            else drawRoundRect(colour, topLeft = Offset(c.x - r, c.y - r), size = Size(2f * r, 2f * r), cornerRadius = CornerRadius(r * 0.4f, r * 0.4f))
        }
        drawRect(veil)
        drawBubbleField(AERO_BUBBLES, tb, animated)
        BackdropTouch.version
        drawBackdropTouchEffect()
    }
}
