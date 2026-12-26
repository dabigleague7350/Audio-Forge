package com.biasnil.audioforge.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Frutiger Aurora, now with a light version. Dark is the night lake (see AuroraBackground, unchanged); light is
 * Aurora Day: a pastel polar dawn. Soft ribbons of mint, teal, lilac and rose hang in a pearl sky above snowy
 * mountains, pines and a still lake that mirrors them, with birds, drifting snow and glints on the water. Touch
 * brightens the ribbons and sends the birds off.
 */
@Composable
fun AuroraScene(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    if (!light) {
        AuroraBackground(modifier, veil = veil, tint = tint)
        return
    }
    BackdropTouchTimer()
    val animated = LocalBackdropAnimated.current
    val (clock, bubbleClock) = rememberSceneClocks("auroraDay")
    val path = remember { Path() }
    val snow = remember {
        val random = Random(23)
        List(46) { Mote(random.nextFloat(), random.nextFloat(), 0.6f + random.nextFloat() * 1.5f, 1 + random.nextInt(3), random.nextFloat()) }
    }
    val ribbons = remember {
        listOf(
            Triple(Color(0xFF7DF2C9), 0.10f, 0.00f),
            Triple(Color(0xFF7FD6FF), 0.17f, 0.30f),
            Triple(Color(0xFFC8A8FF), 0.13f, 0.55f),
            Triple(Color(0xFFFFA8D0), 0.21f, 0.80f),
        )
    }
    val birds = remember {
        val random = Random(4)
        List(5) { Mote(random.nextFloat(), 0.16f + random.nextFloat() * 0.22f, 7f + random.nextFloat() * 5f, 1 + it % 2, random.nextFloat()) }
    }

    val layered = LocalSceneLayered.current
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val horizon = h * 0.74f
        if (!layered) drawRect(Brush.verticalGradient(0f to Color(0xFFB8E4FF), 0.45f to Color(0xFFE7DCFF), 0.74f to Color(0xFFFFE5EE), 1f to Color(0xFFD5ECF7)))
        // The low sun behind the peaks.
        val sun = Offset(w * 0.70f, horizon - h * 0.04f)
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.95f), Color(0xFFFFE9B8).copy(alpha = 0.4f), Color.Transparent), center = sun, radius = w * 0.55f), radius = w * 0.55f, center = sun)
        // Three ranges of snowy mountains, the far one palest.
        for (layer in 0..2) {
            val base = horizon + h * 0.004f
            val peak = h * (0.19f - layer * 0.04f)
            path.reset()
            path.moveTo(0f, base)
            var x = 0f
            while (x <= w + 10f) {
                val u = x / w
                val ridge = abs(sin(u * (3.2 + layer * 1.4) + layer * 1.7)).toFloat() * 0.75f + abs(sin(u * (8.0 + layer * 2) + layer)).toFloat() * 0.25f
                path.lineTo(x, base - ridge * peak)
                x += 10f
            }
            path.lineTo(w, base)
            path.close()
            val rock = mix(Color(0xFFA9BDDC), Color(0xFF6F86AE), layer / 2f)
            drawPath(path, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.95f - layer * 0.1f), rock), startY = base - peak, endY = base))
        }
        // Pines along the shore.
        val random = Random(12)
        for (i in 0 until 26) {
            val px = w * (i / 25f) + random.nextFloat() * 12f
            val ph = h * (0.035f + random.nextFloat() * 0.04f)
            path.reset()
            path.moveTo(px, horizon + 2f)
            path.lineTo(px - ph * 0.28f, horizon + 2f)
            path.lineTo(px, horizon - ph)
            path.lineTo(px + ph * 0.28f, horizon + 2f)
            path.close()
            drawPath(path, Color(0xFF3F7A86).copy(alpha = 0.85f))
        }
        // The lake mirrors the sky.
        drawRect(
            Brush.verticalGradient(0f to Color(0xFFCFE6F6), 0.4f to Color(0xFFE6DBF8), 1f to Color(0xFFA9D6EA), startY = horizon, endY = h),
            topLeft = Offset(0f, horizon),
            size = Size(w, h - horizon),
        )
        if (tint != null) drawRect(tint.copy(alpha = 0.18f))
    }

    Canvas(Modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0.3f
        val tb = if (animated) bubbleClock.value else 0.2f
        val w = size.width
        val h = size.height
        val horizon = h * 0.74f
        val now = sceneNow()
        BackdropTouch.version
        val life = lifeCount(1, 2)
        val fresh = touchFresh(now)

        // The ribbons: soft curtains that sway and brighten a little where you touch.
        ribbons.forEachIndexed { i, (colour, len, phase) ->
            val y0 = h * (0.06f + i * 0.045f)
            val lift = if (fresh > 0f) fresh * 0.18f else 0f
            path.reset()
            var x = -10f
            var first = true
            while (x <= w + 10f) {
                val u = x / w
                val y = y0 + wv(t, 2f, u * 0.9f + phase) * h * 0.035f + wv(t, 3f, u * 2f + phase) * h * 0.012f
                if (first) { path.moveTo(x, y); first = false } else path.lineTo(x, y)
                x += 12f
            }
            var xr = w + 10f
            while (xr >= -10f) {
                val u = xr / w
                val y = y0 + wv(t, 2f, u * 0.9f + phase) * h * 0.035f + wv(t, 3f, u * 2f + phase) * h * 0.012f + h * len * (0.8f + 0.2f * wv(t, 4f, u * 3f + phase))
                path.lineTo(xr, y)
                xr -= 12f
            }
            path.close()
            drawPath(path, Brush.verticalGradient(listOf(Color.Transparent, colour.copy(alpha = 0.50f + lift), Color.Transparent), startY = y0 - h * 0.02f, endY = y0 + h * len * 1.1f))
        }

        // Birds drifting across, scattering from a touch.
        if (life > 0) birds.take(if (life == 1) 3 else 5).forEach { b ->
            val u = fract(t * b.cycles * 0.5f + b.phase)
            val base = Offset(-30f + (w + 60f) * u, h * b.y + wv(t, 4f, b.phase) * h * 0.012f)
            val c = base + shy(base, 24.dp.toPx(), now)
            val s = b.size.dp.toPx()
            val flap = wv(t, 30f, b.phase) * 0.5f
            drawLine(Color(0xFF4C6A8C), Offset(c.x - s, c.y - s * (0.2f + flap * 0.4f)), c, 1.8.dp.toPx(), cap = StrokeCap.Round)
            drawLine(Color(0xFF4C6A8C), c, Offset(c.x + s, c.y - s * (0.2f + flap * 0.4f)), 1.8.dp.toPx(), cap = StrokeCap.Round)
        }

        // The lake: shimmering glints and the ribbons' soft reflection.
        for (k in 0 until 9) {
            val y = horizon + h * (0.02f + k * 0.03f)
            val x = w * (0.1f + fract(k * 0.37f + 0.1f * wv(t, 1f, k * 0.2f)) * 0.8f)
            val len = w * (0.04f + (k % 3) * 0.02f)
            drawLine(Color.White.copy(alpha = 0.35f + 0.25f * wv(t, 5f, k * 0.17f)), Offset(x - len, y), Offset(x + len, y), 1.6.dp.toPx(), cap = StrokeCap.Round)
        }
        ribbons.forEachIndexed { i, (colour, _, phase) ->
            val x = w * (0.2f + i * 0.2f + wv(t, 2f, phase) * 0.03f)
            drawOval(colour.copy(alpha = 0.18f), topLeft = Offset(x - w * 0.12f, horizon + h * 0.05f + i * h * 0.03f), size = Size(w * 0.24f, h * 0.02f))
        }

        // Snow drifting down and twinkles in the sky.
        if (life > 0) snow.take(if (life == 1) 24 else 46).forEach { m ->
            val y = h * fract(m.y + t * m.cycles * 0.4f)
            val x = w * (m.x + wv(t, 3f, m.phase) * 0.02f)
            drawCircle(Color.White.copy(alpha = 0.8f), radius = m.size.dp.toPx() * 0.8f, center = Offset(x, y))
        }
        for (k in 0 until 6) twinkle(Offset(w * (0.12f + k * 0.15f), h * (0.08f + (k % 3) * 0.06f)), 6.dp.toPx(), Color.White, 0.6f + 0.4f * wv(t, 4f, k * 0.2f))

        drawRect(veil)
        drawBubbleField(AERO_BUBBLES, tb, animated)
        drawBackdropTouchEffect()
    }
}

/** Colours of one version of the Dark Aero hall. */
private class HallPalette(
    val skyTop: Color,
    val skyMid: Color,
    val skyBottom: Color,
    val floorTop: Color,
    val floorBottom: Color,
    val grid: Color,
    val pillar: Color,
    val pillarEdge: Color,
    val beam: Color,
    val glass: Color,
    val glow: Color,
)

private val HallNight = HallPalette(
    skyTop = Color(0xFF03050A), skyMid = Color(0xFF0A1422), skyBottom = Color(0xFF10223A),
    floorTop = Color(0xFF0D1B2C), floorBottom = Color(0xFF02040A),
    grid = Color(0xFF29C8FF), pillar = Color(0xFF111A28), pillarEdge = Color(0xFF6FE3FF),
    beam = Color(0xFF7FE8FF), glass = Color(0xFF8FEBFF), glow = Color(0xFF2AB8FF),
)
private val HallDay = HallPalette(
    skyTop = Color(0xFFF6FAFF), skyMid = Color(0xFFE2ECF8), skyBottom = Color(0xFFC6D8EC),
    floorTop = Color(0xFFE9F1FA), floorBottom = Color(0xFFAFC3DA),
    grid = Color(0xFF3B8BFF), pillar = Color(0xFFFFFFFF), pillarEdge = Color(0xFF7DB4FF),
    beam = Color(0xFFFFFFFF), glass = Color(0xFF9CCBFF), glow = Color(0xFF7DB8FF),
)

private class Pillar(val x: Float, val width: Float, val height: Float)

/**
 * Dark Aero, redesigned, with a light version.
 *
 * Night: a black glass hall. Tall glossy monoliths edged in cyan stand on a mirror floor under a perspective grid
 * that slowly slides toward you, two searchlights sweep across them, glass diamonds hover and turn, motes rise.
 * Day ([light]): the same hall in white and silver, a pale-blue grid and soft white light. Touch spins the
 * diamonds near your finger and sends a shockwave through the floor.
 */
@Composable
fun DarkAeroScene(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    BackdropTouchTimer()
    val animated = LocalBackdropAnimated.current
    val (clock, bubbleClock) = rememberSceneClocks("darkAero2")
    val p = if (light) HallDay else HallNight
    val path = remember { Path() }
    val pillars = remember {
        listOf(
            Pillar(0.07f, 0.075f, 0.30f), Pillar(0.20f, 0.06f, 0.20f), Pillar(0.34f, 0.085f, 0.36f),
            Pillar(0.62f, 0.07f, 0.26f), Pillar(0.76f, 0.09f, 0.38f), Pillar(0.91f, 0.06f, 0.22f),
        )
    }
    val diamonds = remember {
        val random = Random(91)
        List(7) { Mote(0.1f + random.nextFloat() * 0.8f, 0.18f + random.nextFloat() * 0.34f, 12f + random.nextFloat() * 16f, 1 + it % 3, random.nextFloat()) }
    }
    val motes = remember {
        val random = Random(33)
        List(36) { Mote(random.nextFloat(), random.nextFloat(), 0.6f + random.nextFloat() * 1.6f, 1 + random.nextInt(3), random.nextFloat()) }
    }

    val layered = LocalSceneLayered.current
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val horizon = h * 0.62f
        if (!layered) drawRect(Brush.verticalGradient(0f to p.skyTop, 0.5f to p.skyMid, 1f to p.skyBottom, startY = 0f, endY = horizon))
        // A glow along the horizon.
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, p.glow.copy(alpha = if (light) 0.35f else 0.28f)), startY = horizon - h * 0.16f, endY = horizon), topLeft = Offset(0f, horizon - h * 0.16f), size = Size(w, h * 0.16f))
        // The mirror floor.
        if (!layered) drawRect(Brush.verticalGradient(listOf(p.floorTop, p.floorBottom), startY = horizon, endY = h), topLeft = Offset(0f, horizon), size = Size(w, h - horizon))
        // Pillars and their reflections.
        pillars.forEach { pl ->
            val x = pl.x * w
            val pw = pl.width * w
            val ph = pl.height * h
            drawRect(Brush.horizontalGradient(listOf(p.pillar.copy(alpha = 0.98f), mix(p.pillar, p.pillarEdge, 0.22f), p.pillar), startX = x - pw / 2, endX = x + pw / 2), topLeft = Offset(x - pw / 2, horizon - ph), size = Size(pw, ph))
            drawLine(p.pillarEdge.copy(alpha = 0.85f), Offset(x - pw / 2, horizon - ph), Offset(x - pw / 2, horizon), 1.6.dp.toPx())
            drawLine(p.pillarEdge.copy(alpha = 0.35f), Offset(x + pw / 2, horizon - ph), Offset(x + pw / 2, horizon), 1.dp.toPx())
            drawLine(p.pillarEdge.copy(alpha = 0.9f), Offset(x - pw / 2, horizon - ph), Offset(x + pw / 2, horizon - ph), 1.6.dp.toPx())
            // The reflection: the same shape, mirrored and fading.
            drawRect(Brush.verticalGradient(listOf(p.pillarEdge.copy(alpha = if (light) 0.25f else 0.22f), Color.Transparent), startY = horizon, endY = horizon + ph * 0.7f), topLeft = Offset(x - pw / 2, horizon), size = Size(pw, ph * 0.7f))
        }
        drawLine(p.pillarEdge.copy(alpha = 0.7f), Offset(0f, horizon), Offset(w, horizon), 1.4.dp.toPx())
        // Perspective lines running to the vanishing point (the sliding rows are drawn on the moving layer).
        val vp = Offset(w / 2f, horizon)
        for (i in -8..8) {
            val bx = w / 2f + i * w * 0.22f
            drawLine(p.grid.copy(alpha = 0.30f), vp, Offset(bx, h), 1.dp.toPx())
        }
        if (tint != null) drawRect(tint.copy(alpha = 0.16f))
    }

    Canvas(Modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0.3f
        val tb = if (animated) bubbleClock.value else 0.2f
        val w = size.width
        val h = size.height
        val horizon = h * 0.62f
        val now = sceneNow()
        BackdropTouch.version
        val life = lifeCount(1, 2)

        // Floor rows sliding toward you.
        for (k in 0 until 12) {
            val f = (k + fract(t * 3f)) / 12f
            val y = horizon + (h - horizon) * f * f
            drawLine(p.grid.copy(alpha = 0.10f + 0.28f * f), Offset(0f, y), Offset(w, y), 1.dp.toPx())
        }
        // Searchlights sweeping across the hall.
        for (k in 0..1) {
            val sx = if (k == 0) w * 0.04f else w * 0.96f
            val sweep = wv(t, 1f, k * 0.5f) * w * 0.28f
            val tipX = w * 0.5f + sweep * (if (k == 0) 1f else -1f)
            path.reset()
            path.moveTo(sx, -h * 0.02f)
            path.lineTo(tipX - w * 0.09f, horizon + h * 0.05f)
            path.lineTo(tipX + w * 0.09f, horizon + h * 0.05f)
            path.close()
            drawPath(path, Brush.verticalGradient(listOf(p.beam.copy(alpha = if (light) 0.32f else 0.20f), Color.Transparent), startY = 0f, endY = horizon + h * 0.05f))
            drawOval(p.beam.copy(alpha = if (light) 0.30f else 0.20f), topLeft = Offset(tipX - w * 0.11f, horizon + h * 0.04f), size = Size(w * 0.22f, h * 0.016f))
        }
        // Glass diamonds hovering and turning; they spin faster when you touch near them.
        if (life > 0) diamonds.take(if (life == 1) 4 else 7).forEach { d ->
            val base = Offset(w * (d.x + wv(t, 1f, d.phase) * 0.02f), h * (d.y + wv(t, 2f, d.phase) * 0.025f))
            val boost = nearTouch(base, d.size.dp.toPx(), now)
            val spin = cos(2.0 * PI * (t * 3f * d.cycles + d.phase + boost * 3f)).toFloat()
            val r = d.size.dp.toPx() * (1f + boost * 0.4f)
            val half = r * (0.25f + 0.75f * abs(spin))
            path.reset()
            path.moveTo(base.x, base.y - r * 1.25f)
            path.lineTo(base.x + half, base.y)
            path.lineTo(base.x, base.y + r * 1.25f)
            path.lineTo(base.x - half, base.y)
            path.close()
            drawCircle(Brush.radialGradient(listOf(p.glow.copy(alpha = 0.35f + boost * 0.3f), Color.Transparent), center = base, radius = r * 3f), radius = r * 3f, center = base)
            drawPath(path, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.85f), p.glass.copy(alpha = 0.55f), p.glass.copy(alpha = 0.25f)), start = Offset(base.x - half, base.y - r), end = Offset(base.x + half, base.y + r)))
            drawPath(path, p.glass.copy(alpha = 0.9f), style = Stroke(1.4.dp.toPx()))
            drawLine(Color.White.copy(alpha = 0.55f), Offset(base.x, base.y - r * 1.25f), Offset(base.x, base.y + r * 1.25f), 1.dp.toPx())
            // Its reflection in the floor.
            drawOval(p.glass.copy(alpha = 0.12f), topLeft = Offset(base.x - half, horizon + (horizon - base.y) * 0.25f + h * 0.02f), size = Size(half * 2f, r * 0.45f))
        }
        // Motes rising from the floor.
        if (life > 0) motes.take(if (life == 1) 18 else 36).forEach { m ->
            val y = h * (1f - fract(m.y + t * m.cycles * 0.5f) * 0.8f)
            val x = w * (m.x + wv(t, 2f, m.phase) * 0.015f)
            drawCircle(p.beam.copy(alpha = if (light) 0.5f else 0.55f * (0.5f + 0.5f * wv(t, 5f, m.phase))), radius = m.size.dp.toPx() * 0.7f, center = Offset(x, y))
        }

        if (!light) drawRect(Color.Black.copy(alpha = 0.10f))
        drawRect(veil)
        drawBubbleField(AERO_BUBBLES, tb, animated)
        drawBackdropTouchEffect()
    }
}
