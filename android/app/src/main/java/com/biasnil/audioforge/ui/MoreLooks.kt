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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * The four extra Frutiger sub-looks, picked in Settings -> Appearance (AppSettings.extraLook):
 * 1 Frutiger Aurora, 2 Metro, 3 Dark Aero, 4 Technozen. Each is drawn here from the reference wallpapers
 * (no pictures): a layer that never changes and a layer that moves with a 60 second clock (the glass
 * bubbles on a 4 minute one), so nothing recomposes while it plays. Every cycle count is a whole number,
 * so the 60 second loop has no jump.
 */

private class LookDot(val x: Float, val y: Float, val size: Float, val cycles: Int, val phase: Float)

@Composable
private fun rememberLookClocks(label: String): Pair<State<Float>, State<Float>> {
    if (!LocalBackdropAnimated.current) {
        val still = remember { mutableFloatStateOf(0f) }
        return still to still
    }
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

private fun bez(a: Offset, b: Offset, c: Offset, d: Offset, s: Float): Offset {
    val u = 1f - s
    val x = u * u * u * a.x + 3f * u * u * s * b.x + 3f * u * s * s * c.x + s * s * s * d.x
    val y = u * u * u * a.y + 3f * u * u * s * b.y + 3f * u * s * s * c.y + s * s * s * d.y
    return Offset(x, y)
}

/**
 * A bundle of [count] thin curves that run across the screen together, twist round each other and fan out
 * in the middle: the silky ribbons of the Vista Aurora and the grey waves of the dark wallpapers.
 */
private fun DrawScope.silk(
    path: Path, t: Float, baseY: Float, amp: Float, spread: Float, count: Int, phase: Float, cycles: Int,
    from: Color, to: Color, alpha: Float, stroke: Float,
) {
    val w = size.width
    val steps = 26
    for (i in 0 until count) {
        val f = i / (count - 1f)
        path.reset()
        for (s in 0..steps) {
            val u = s / steps.toFloat()
            val open = 0.15f + 0.85f * sin(PI * u).toFloat()
            val y = baseY +
                amp * wave(t, cycles.toFloat(), u * 0.9f + phase) +
                (f - 0.5f) * spread * open * (0.75f + 0.25f * wave(t, cycles.toFloat(), f * 0.6f + phase + u * 0.3f))
            if (s == 0) path.moveTo(u * w, y) else path.lineTo(u * w, y)
        }
        val mid = 1f - abs(f - 0.5f) * 2f
        drawPath(path, lerp(from, to, f).copy(alpha = alpha * (0.35f + 0.65f * mid)), style = Stroke(stroke))
    }
}

/** How high the far shore's mountains rise above the horizon (a fraction of the screen's height) at [u]. */
private fun auroraRidge(u: Float, layer: Int): Float = when (layer) {
    0 -> 0.07f + 0.05f * abs(sin(u * 6.5f + 0.6f)) + 0.02f * abs(sin(u * 17f))
    else -> 0.03f + 0.035f * abs(sin(u * 9f + 2f)) + 0.012f * abs(sin(u * 23f + 1f))
}

private fun DrawScope.sparkle(c: Offset, r: Float, colour: Color, a: Float) {
    drawLine(colour.copy(alpha = a * 0.8f), Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round)
    drawLine(colour.copy(alpha = a * 0.8f), Offset(c.x, c.y - r), Offset(c.x, c.y + r), strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round)
    drawCircle(Color.White.copy(alpha = a), radius = r * 0.28f, center = c)
}

// ---------------------------------------------------------------------------------------------------------
// Frutiger Aurora
// ---------------------------------------------------------------------------------------------------------

/**
 * Frutiger Aurora, after the Vista Aurora wallpapers: soft vertical curtains of light falling from the
 * top of a deep blue sky, a bright horizon line with its reflection below, and silky bundles of fine
 * glowing lines that sweep and twist across the screen while the colours slowly drift between green,
 * teal, blue and violet. Stars twinkle and the glass bubbles float in front.
 */
@Composable
fun AuroraBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    // Light and dark are the same scene now (Round 7): the same curtains, ridges, lake, silk and
    // bubbles, only recoloured for daylight. Switching Appearance no longer jumps to a different place.
    BackdropTouchTimer()
    val curtains = remember {
        val random = Random(5)
        val palette = listOf(Color(0xFF3DFFB0), Color(0xFF46C8FF), Color(0xFF7A6BFF), Color(0xFFB6FF5A), Color(0xFF00B3A6), Color(0xFFFF5AD1))
        List(15) { LookDot(random.nextFloat(), 0.15f + random.nextFloat() * 0.45f, 0.5f + random.nextFloat(), it % palette.size, random.nextFloat()) } to palette
    }
    val stars = remember {
        val random = Random(61)
        List(70) { LookDot(random.nextFloat(), random.nextFloat() * 0.75f, 0.6f + random.nextFloat() * 1.4f, 1 + random.nextInt(4), random.nextFloat()) }
    }
    val rays = remember {
        val random = Random(9)
        List(7) { LookDot(0.06f + it * 0.14f + random.nextFloat() * 0.04f, 0f, 0.6f + random.nextFloat() * 0.8f, 1 + it % 2, random.nextFloat()) }
    }
    val path = remember { Path() }
    val animated = LocalBackdropAnimated.current
    val (clock, bubbleClock) = rememberLookClocks("aurora")

    // Layer 1, never redrawn: the sky, the curtains of light, the horizon and its reflection.
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val horizon = h * 0.80f
        drawRect(
            Brush.verticalGradient(
                if (light) listOf(Color(0xFFF5FCFF), Color(0xFFC8F0F2), Color(0xFFD7D8FA), Color(0xFFF8F3FF))
                else listOf(Color(0xFF020A26), Color(0xFF05366A), Color(0xFF0A6C86), Color(0xFF031A4A)),
            ),
        )
        val (dots, palette) = curtains
        dots.forEach { d ->
            val c = palette[d.cycles]
            val bw = w * (0.05f + 0.10f * d.size)
            val x = d.x * w - bw / 2f
            drawRect(
                Brush.verticalGradient(
                    listOf(c.copy(alpha = 0f), c.copy(alpha = 0.10f + 0.12f * d.phase), c.copy(alpha = 0f)),
                    startY = 0f,
                    endY = horizon * (0.55f + d.y),
                ),
                topLeft = Offset(x, 0f),
                size = Size(bw, horizon * (0.55f + d.y)),
            )
        }
        // The glow above the horizon, the line itself and its mirror image.
        drawRect(
            Brush.verticalGradient(
                listOf(Color.Transparent, (if (light) Color(0xFF35A7E0) else Color(0xFF7FE9FF)).copy(alpha = 0.45f)),
                startY = horizon - h * 0.10f,
                endY = horizon,
            ),
            topLeft = Offset(0f, horizon - h * 0.10f),
            size = Size(w, h * 0.10f),
        )
        drawRect(
            Brush.verticalGradient(
                listOf((if (light) Color(0xFFCFEFFF) else Color(0xFF1AA0F0)).copy(alpha = 0.55f), Color.Transparent),
                startY = horizon,
                endY = h,
            ),
            topLeft = Offset(0f, horizon),
            size = Size(w, h - horizon),
        )
        drawRect(Color.White.copy(alpha = 0.85f), topLeft = Offset(0f, horizon - 1.dp.toPx()), size = Size(w, 2.dp.toPx()))
        // Two ridges of dark mountains along the far shore, each with a faint mirror image in the lake.
        for (layer in 0 until 2) {
            val up = Path()
            val down = Path()
            up.moveTo(0f, horizon)
            down.moveTo(0f, horizon)
            val steps = 70
            for (i in 0..steps) {
                val u = i / steps.toFloat()
                val rise = auroraRidge(u, layer) * h
                up.lineTo(u * w, horizon - rise)
                down.lineTo(u * w, horizon + rise * 0.7f)
            }
            up.lineTo(w, horizon)
            up.close()
            down.lineTo(w, horizon)
            down.close()
            drawPath(down, (if (light) Color(0xFF6FA3C8) else Color(0xFF020A1E)).copy(alpha = if (layer == 0) 0.30f else 0.45f))
            drawPath(
                up,
                if (light) (if (layer == 0) Color(0xFF7FB6D9) else Color(0xFF4C7FA8))
                else (if (layer == 0) Color(0xFF05193A) else Color(0xFF020B1E)),
            )
        }
        // A fringe of pines on the shore.
        val pine = Path()
        for (i in 0 until 26) {
            val x = (i + 0.5f) / 26f * w
            val ph = (0.018f + 0.03f * ((i * 37) % 10) / 10f) * h
            pine.reset()
            pine.moveTo(x, horizon - ph)
            pine.lineTo(x + ph * 0.30f, horizon)
            pine.lineTo(x - ph * 0.30f, horizon)
            pine.close()
            drawPath(pine, if (light) Color(0xFF2C5D3E) else Color(0xFF010712))
        }
        if (tint != null) drawRect(tint.copy(alpha = 0.14f))
    }

    // Layer 2: everything that moves.
    Canvas(Modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0.3f
        val tb = if (animated) bubbleClock.value else 0.2f
        val w = size.width
        val h = size.height
        // The whole sky drifts between green-yellow and magenta-violet over the minute.
        val drift = 0.5f + 0.5f * wave(t, 1f, 0f)
        drawRect(
            Brush.verticalGradient(listOf(Color(0xFFB6FF5A).copy(alpha = 0.20f * (1f - drift)), Color.Transparent), endY = h * 0.6f),
            size = Size(w, h * 0.6f),
        )
        drawRect(
            Brush.verticalGradient(listOf(Color(0xFFFF5AD1).copy(alpha = 0.22f * drift), Color.Transparent), endY = h * 0.6f),
            size = Size(w, h * 0.6f),
        )
        // The curtains breathe: a few of them brighten and fade, sliding a little sideways.
        rays.forEach { r ->
            val pulse = 0.5f + 0.5f * wave(t, r.cycles.toFloat(), r.phase)
            val x = w * r.x + wave(t, 1f, r.phase) * w * 0.03f
            val bw = w * 0.10f * r.size
            drawRect(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0f), Color(0xFFBFF8FF).copy(alpha = 0.16f * pulse), Color.Transparent),
                    startY = 0f,
                    endY = h * 0.78f,
                ),
                topLeft = Offset(x - bw / 2f, 0f),
                size = Size(bw, h * 0.78f),
            )
        }
        stars.forEach { s ->
            val tw = 0.5f + 0.5f * wave(t, s.cycles.toFloat() * 3f, s.phase)
            drawCircle(Color.White.copy(alpha = 0.20f + 0.65f * tw), radius = s.size.dp.toPx() * 0.55f, center = Offset(s.x * w, s.y * h))
        }
        // The silky bundles: one low and bright, one across the middle, one high and violet.
        if (light) {
            silk(path, t, h * 0.70f, h * 0.045f, h * 0.10f, 16, 0.00f, 1, Color(0xFF2FA35A), Color(0xFF1E9BE0), 0.50f, 1.dp.toPx())
            silk(path, t, h * 0.56f, h * 0.05f, h * 0.12f, 14, 0.35f, 2, Color(0xFF1B6FA8), Color(0xFF4A63D8), 0.38f, 1.dp.toPx())
            silk(path, t, h * 0.40f, h * 0.045f, h * 0.09f, 12, 0.70f, 1, Color(0xFFB03A9A), Color(0xFF5A48C8), 0.34f, 1.dp.toPx())
        } else {
            silk(path, t, h * 0.70f, h * 0.045f, h * 0.10f, 16, 0.00f, 1, Color(0xFFD8FF5A), Color(0xFF3CF0FF), 0.55f, 1.dp.toPx())
            silk(path, t, h * 0.56f, h * 0.05f, h * 0.12f, 14, 0.35f, 2, Color(0xFFFFFFFF), Color(0xFF8AB4FF), 0.42f, 1.dp.toPx())
            silk(path, t, h * 0.40f, h * 0.045f, h * 0.09f, 12, 0.70f, 1, Color(0xFFFF7BE0), Color(0xFF7A6BFF), 0.40f, 1.dp.toPx())
        }
        // Shooting stars: four a minute, each a short bright streak that fades.
        for (k in 0 until 4) {
            val p = (t * 4f + k * 0.25f) % 1f
            if (p < 0.10f) {
                val q = p / 0.10f
                val sx = w * (0.15f + 0.2f * k) + q * w * 0.35f
                val sy = h * (0.06f + 0.05f * k) + q * h * 0.14f
                val tail = Offset(sx - w * 0.12f, sy - h * 0.04f)
                drawLine(
                    Brush.linearGradient(listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = 0.9f * (1f - q))), start = tail, end = Offset(sx, sy)),
                    tail, Offset(sx, sy), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round,
                )
            }
        }
        // Glints on the lake.
        val shore = h * 0.80f
        for (i in 0 until 12) {
            val gy = shore + h * (0.02f + 0.016f * i)
            val gx = w * ((i * 0.37f) % 1f)
            val len = w * (0.05f + 0.06f * ((i * 7) % 5) / 5f)
            val a = 0.10f + 0.18f * (0.5f + 0.5f * wave(t, 3f, i * 0.13f))
            drawLine(Color.White.copy(alpha = a), Offset(gx, gy), Offset(gx + len, gy), strokeWidth = 1.2.dp.toPx(), cap = StrokeCap.Round)
        }
        // A soft white flare riding the horizon.
        val fx = w * (0.5f + 0.38f * wave(t, 1f, 0.2f))
        drawCircle(
            Brush.radialGradient(listOf(Color.White.copy(alpha = 0.75f), Color(0xFF9FEFFF).copy(alpha = 0.25f), Color.Transparent), center = Offset(fx, h * 0.80f), radius = w * 0.22f),
            radius = w * 0.22f,
            center = Offset(fx, h * 0.80f),
        )
        drawRect(veil)
        drawBubbleField(AERO_BUBBLES, tb, animated)
        BackdropTouch.version
        drawBackdropTouchEffect()
        if (light) drawRect(Color.White.copy(alpha = 0.10f))
    }
}

// ---------------------------------------------------------------------------------------------------------
// Metro
// ---------------------------------------------------------------------------------------------------------

private fun DrawScope.ringCluster(c: Offset, r: Float, ink: Color, accent: Color, pulse: Float) {
    val radii = listOf(1f, 0.80f, 0.60f, 0.40f)
    radii.forEachIndexed { i, k ->
        val rr = r * k * (1f + 0.03f * pulse * (if (i % 2 == 0) 1f else -1f))
        drawCircle(if (i % 2 == 0) ink else accent, radius = rr, center = c, style = Stroke((if (i % 2 == 0) 5f else 2.5f).dp.toPx()))
    }
    drawCircle(ink, radius = r * 0.20f, center = c)
    drawCircle(Color.White.copy(alpha = 0.9f), radius = r * 0.07f, center = Offset(c.x - r * 0.05f, c.y - r * 0.05f))
}

private fun DrawScope.starOutline(c: Offset, r: Float, deg: Float, colour: Color, width: Float, p: Path) {
    rotate(deg, c) {
        p.reset()
        for (i in 0 until 10) {
            val a = -PI / 2.0 + i * PI / 5.0
            val rr = if (i % 2 == 0) r else r * 0.42f
            val x = c.x + cos(a).toFloat() * rr
            val y = c.y + sin(a).toFloat() * rr
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        drawPath(p, colour, style = Stroke(width, join = StrokeJoin.Round))
    }
}

private fun DrawScope.flower(c: Offset, r: Float, deg: Float, petal: Color, heart: Color) {
    for (k in 0 until 5) {
        val a = (deg + k * 72f) * (PI / 180.0)
        drawCircle(petal, radius = r * 0.44f, center = Offset(c.x + cos(a).toFloat() * r * 0.62f, c.y + sin(a).toFloat() * r * 0.62f))
    }
    drawCircle(heart, radius = r * 0.30f, center = c)
    drawCircle(Color.White.copy(alpha = 0.75f), radius = r * 0.10f, center = Offset(c.x - r * 0.07f, c.y - r * 0.07f))
}

/** A vine: a swirling curve with leaves along it and a flower on its tip. */
private fun DrawScope.vine(
    path: Path, a: Offset, b: Offset, c: Offset, d: Offset, ink: Color, thick: Float, leaf: Color,
    leaves: Int, leafSize: Float, sway: Float,
) {
    path.reset()
    path.moveTo(a.x, a.y)
    path.cubicTo(b.x, b.y, c.x, c.y, d.x, d.y)
    drawPath(path, ink, style = Stroke(thick, cap = StrokeCap.Round))
    for (i in 1..leaves) {
        val s = i / (leaves + 1f)
        val p = bez(a, b, c, d, s)
        val q = bez(a, b, c, d, (s + 0.02f).coerceAtMost(1f))
        val ang = (atan2(q.y - p.y, q.x - p.x) * 180.0 / PI).toFloat()
        val side = if (i % 2 == 0) 1f else -1f
        rotate(ang + side * (50f + sway * 8f), p) {
            drawOval(leaf, topLeft = Offset(p.x, p.y - leafSize * 0.28f), size = Size(leafSize * (1.1f - s * 0.4f), leafSize * 0.56f))
        }
    }
}

private fun DrawScope.butterfly(c: Offset, size: Float, flap: Float, colour: Color, edge: Color) {
    val f = 0.22f + 0.78f * abs(flap)
    scale(scaleX = f, scaleY = 1f, pivot = c) {
        drawOval(colour, topLeft = Offset(c.x - size, c.y - size * 0.85f), size = Size(size, size * 0.95f))
        drawOval(colour, topLeft = Offset(c.x, c.y - size * 0.85f), size = Size(size, size * 0.95f))
        drawOval(colour.copy(alpha = 0.85f), topLeft = Offset(c.x - size * 0.8f, c.y), size = Size(size * 0.8f, size * 0.75f))
        drawOval(colour.copy(alpha = 0.85f), topLeft = Offset(c.x, c.y), size = Size(size * 0.8f, size * 0.75f))
        drawOval(edge, topLeft = Offset(c.x - size, c.y - size * 0.85f), size = Size(size * 2f, size * 1.75f), style = Stroke(1.2.dp.toPx()))
    }
    drawLine(edge, Offset(c.x, c.y - size * 0.6f), Offset(c.x, c.y + size * 0.7f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
}

/**
 * Metro, after the flat vector wallpapers: bold flat colour (a pastel teal-cream-pink by day, black with
 * neon blue at night), clusters of concentric rings, a halftone patch, outlined stars, and swirling vines
 * with leaves and flowers that sway while butterflies flutter across. Flat and graphic: no gloss and no
 * glass bubbles.
 */
@Composable
fun MetroBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    BackdropTouchTimer()
    val animated = LocalBackdropAnimated.current
    val (clock, _) = rememberLookClocks("metro")
    val path = remember { Path() }
    val starPath = remember { Path() }
    val confetti = remember {
        val random = Random(41)
        List(26) { LookDot(random.nextFloat(), random.nextFloat(), 2f + random.nextFloat() * 4f, 1 + random.nextInt(3), random.nextFloat()) }
    }
    val ink = if (light) Color(0xFF17191C) else blueTo(Color(0xFF2FC2FF), tint)
    val pink = if (light) Color(0xFFE8368F) else Color(0xFFFFFFFF)
    val teal = if (light) blueTo(Color(0xFF1FB5C9), tint) else blueTo(Color(0xFF1E7BFF), tint)
    val leafColour = if (light) Color(0xFF17191C) else blueTo(Color(0xFF7FDBFF), tint)

    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (light) {
            drawRect(
                Brush.linearGradient(
                    listOf(Color(0xFFA6E8E0), Color(0xFFFFF4C9), Color(0xFFFFC9E1)),
                    start = Offset(0f, 0f),
                    end = Offset(w, h),
                ),
            )
        } else {
            drawRect(Color(0xFF04060B))
            drawCircle(
                Brush.radialGradient(listOf(blueTo(Color(0xFF0E5FA8), tint).copy(alpha = 0.55f), Color.Transparent), center = Offset(w * 0.2f, h * 0.85f), radius = w * 0.9f),
                radius = w * 0.9f,
                center = Offset(w * 0.2f, h * 0.85f),
            )
        }
        // A flat sun and two flat hills.
        drawCircle(if (light) Color(0xFFFFC93C) else blueTo(Color(0xFF1E7BFF), tint).copy(alpha = 0.55f), radius = w * 0.13f, center = Offset(w * 0.30f, h * 0.13f))
        for (layer in 0 until 2) {
            val hill = Path()
            hill.moveTo(0f, h)
            val steps = 40
            for (i in 0..steps) {
                val u = i / steps.toFloat()
                hill.lineTo(u * w, h * (0.87f + 0.04f * layer) - h * 0.035f * sin(u * 3.4f + layer * 2.2f))
            }
            hill.lineTo(w, h)
            hill.close()
            drawPath(
                hill,
                if (light) (if (layer == 0) Color(0xFF9BE04A) else Color(0xFF63C13B)) else (if (layer == 0) blueTo(Color(0xFF0B2F5A), tint) else blueTo(Color(0xFF061A33), tint)),
            )
        }
        // The halftone patch, its dots shrinking away from the corner.
        val step = 13.dp.toPx()
        var gy = 0
        while (gy < 12) {
            var gx = 0
            while (gx < 12 - gy) {
                val r = step * 0.34f * (1f - (gx + gy) / 13f)
                drawCircle(ink.copy(alpha = if (light) 0.55f else 0.65f), radius = r, center = Offset(step * (gx + 0.7f), h * 0.05f + step * (gy + 0.7f)))
                gx++
            }
            gy++
        }
        if (tint != null) drawRect(tint.copy(alpha = 0.10f))
    }

    Canvas(Modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0.3f
        val w = size.width
        val h = size.height
        val pulse = wave(t, 3f, 0f)
        // Flat clouds drifting slowly across.
        for (i in 0 until 3) {
            val cx = ((t + i * 0.33f) % 1f * 1.5f - 0.25f) * w
            val cy = h * (0.07f + 0.13f * i)
            val cs = w * (0.05f + 0.012f * i)
            val cloud = if (light) Color.White.copy(alpha = 0.85f) else blueTo(Color(0xFF1B4F8F), tint).copy(alpha = 0.55f)
            drawCircle(cloud, radius = cs * 0.8f, center = Offset(cx - cs * 0.9f, cy))
            drawCircle(cloud, radius = cs, center = Offset(cx, cy - cs * 0.35f))
            drawCircle(cloud, radius = cs * 0.8f, center = Offset(cx + cs * 0.9f, cy))
            drawRect(cloud, topLeft = Offset(cx - cs * 0.9f, cy), size = Size(cs * 1.8f, cs * 0.8f))
        }
        ringCluster(Offset(w * 0.84f, h * 0.17f), w * 0.22f, ink, pink, pulse)
        ringCluster(Offset(w * 0.10f, h * 0.60f), w * 0.15f, pink, teal, -pulse)
        ringCluster(Offset(w * 0.62f, h * 0.90f), w * 0.12f, teal, ink, pulse)
        starOutline(Offset(w * 0.40f, h * 0.20f), w * 0.09f, t * 360f, ink, 2.dp.toPx(), starPath)
        starOutline(Offset(w * 0.58f, h * 0.43f), w * 0.05f, -t * 720f, pink, 2.dp.toPx(), starPath)
        starOutline(Offset(w * 0.16f, h * 0.38f), w * 0.04f, t * 360f, teal, 2.dp.toPx(), starPath)

        // Two big vines growing from the bottom corners, swaying, each ending in a flower.
        val sw1 = wave(t, 2f, 0f)
        val sw2 = wave(t, 2f, 0.4f)
        val a1 = Offset(w * 0.02f, h * 1.02f)
        val tip1 = Offset(w * 0.34f + sw1 * w * 0.03f, h * 0.70f)
        vine(path, a1, Offset(w * 0.40f, h * 0.98f), Offset(w * 0.02f + sw1 * w * 0.04f, h * 0.78f), tip1, ink, 4.dp.toPx(), leafColour, 7, 22.dp.toPx(), sw1)
        flower(tip1, 20.dp.toPx(), t * 360f, pink, if (light) Color(0xFFFFE066) else blueTo(Color(0xFF1E7BFF), tint))
        val a2 = Offset(w * 1.02f, h * 1.02f)
        val tip2 = Offset(w * 0.70f + sw2 * w * 0.03f, h * 0.66f)
        vine(path, a2, Offset(w * 0.55f, h * 0.99f), Offset(w * 1.02f + sw2 * w * 0.04f, h * 0.74f), tip2, ink, 4.dp.toPx(), leafColour, 8, 24.dp.toPx(), sw2)
        flower(tip2, 24.dp.toPx(), -t * 360f, teal, if (light) Color(0xFFFFFFFF) else Color(0xFFFF4FA3))
        // A thin curl on the left, swinging gently.
        val sw3 = wave(t, 1f, 0.7f)
        vine(path, Offset(-w * 0.02f, h * 0.30f), Offset(w * 0.20f, h * 0.24f + sw3 * h * 0.01f), Offset(w * 0.30f, h * 0.38f), Offset(w * 0.16f, h * 0.45f + sw3 * h * 0.01f), pink, 2.5.dp.toPx(), pink, 4, 14.dp.toPx(), sw3)

        // A row of flowers growing along the bottom, each swaying on its own beat.
        val petals = if (light) listOf(pink, Color(0xFFFFC93C), teal) else listOf(pink, blueTo(Color(0xFF7FDBFF), tint), blueTo(Color(0xFF1E7BFF), tint))
        for (i in 0 until 8) {
            val bx = (i + 0.5f) / 8f * w
            val by = h * 1.0f
            val len = h * (0.06f + 0.07f * ((i * 5) % 7) / 7f)
            val ang = wave(t, 2f, i * 0.13f) * 0.12f
            val tip = Offset(bx + sin(ang) * len, by - cos(ang) * len)
            drawLine(ink, Offset(bx, by), tip, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            val mid = Offset((bx + tip.x) / 2f, (by + tip.y) / 2f)
            rotate(-35f, mid) { drawOval(leafColour, topLeft = Offset(mid.x, mid.y - 4.dp.toPx()), size = Size(16.dp.toPx(), 8.dp.toPx())) }
            rotate(215f, mid) { drawOval(leafColour, topLeft = Offset(mid.x, mid.y - 4.dp.toPx()), size = Size(16.dp.toPx(), 8.dp.toPx())) }
            flower(tip, (10 + (i % 3) * 4).dp.toPx(), t * 360f * (if (i % 2 == 0) 1f else -1f), petals[i % 3], if (light) Color(0xFFFFFFFF) else Color(0xFF04060B))
        }
        // Birds crossing the sky, flapping.
        for (i in 0 until 3) {
            val bx = ((t * 2f + i * 0.31f) % 1f * 1.4f - 0.2f) * w
            val by = h * (0.25f + 0.06f * i) + wave(t, 3f, i * 0.2f) * 8.dp.toPx()
            val flap = wave(t, 100f, i * 0.1f)
            val sp = 9.dp.toPx()
            drawLine(ink, Offset(bx - sp, by - 6.dp.toPx() * flap), Offset(bx, by), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            drawLine(ink, Offset(bx + sp, by - 6.dp.toPx() * flap), Offset(bx, by), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        }
        // Round confetti, popping in and out.
        confetti.forEachIndexed { i, d ->
            val a = 0.5f + 0.5f * wave(t, d.cycles.toFloat() * 2f, d.phase)
            val c = if (i % 3 == 0) pink else if (i % 3 == 1) teal else ink
            drawCircle(c.copy(alpha = 0.15f + 0.55f * a), radius = d.size.dp.toPx() * (0.6f + 0.5f * a), center = Offset(d.x * w, d.y * h))
        }
        // Butterflies fluttering across, one each way.
        val bx1 = (((t * 1f) % 1f) * 1.3f - 0.15f) * w
        butterfly(Offset(bx1, h * 0.33f + wave(t, 5f, 0f) * 22.dp.toPx()), 14.dp.toPx(), wave(t, 150f, 0f), pink.copy(alpha = 0.92f), ink)
        val bx2 = (1.15f - ((t * 1f + 0.4f) % 1f) * 1.3f) * w
        butterfly(Offset(bx2, h * 0.52f + wave(t, 4f, 0.3f) * 18.dp.toPx()), 11.dp.toPx(), wave(t, 170f, 0.2f), teal.copy(alpha = 0.92f), ink)
        drawRect(veil)
        BackdropTouch.version
        drawBackdropTouchEffect()
    }
}

// ---------------------------------------------------------------------------------------------------------
// Dark Aero
// ---------------------------------------------------------------------------------------------------------

/** A glossy black cube seen corner-on: a bright top, dark sides, a white rim and a sharp highlight. */
private fun DrawScope.glossCube(c: Offset, r: Float, deg: Float, glint: Color?, p: Path) {
    val dx = r * 0.866f
    val dy = r * 0.5f
    rotate(deg, c) {
        // top
        p.reset(); p.moveTo(c.x, c.y - r); p.lineTo(c.x + dx, c.y - dy); p.lineTo(c.x, c.y); p.lineTo(c.x - dx, c.y - dy); p.close()
        drawPath(p, Brush.linearGradient(listOf(Color(0xFF4A4C54), Color(0xFF101114)), start = Offset(c.x - dx, c.y - r), end = Offset(c.x + dx, c.y)))
        drawPath(p, Color.White.copy(alpha = 0.35f), style = Stroke(1.dp.toPx(), join = StrokeJoin.Round))
        // left
        p.reset(); p.moveTo(c.x - dx, c.y - dy); p.lineTo(c.x, c.y); p.lineTo(c.x, c.y + r); p.lineTo(c.x - dx, c.y + dy); p.close()
        drawPath(p, Brush.linearGradient(listOf(Color(0xFF17181C), Color(0xFF050506)), start = Offset(c.x - dx, c.y - dy), end = Offset(c.x, c.y + r)))
        drawPath(p, Color.White.copy(alpha = 0.22f), style = Stroke(1.dp.toPx(), join = StrokeJoin.Round))
        // right
        p.reset(); p.moveTo(c.x, c.y); p.lineTo(c.x + dx, c.y - dy); p.lineTo(c.x + dx, c.y + dy); p.lineTo(c.x, c.y + r); p.close()
        drawPath(p, Brush.linearGradient(listOf(Color(0xFF26272D), Color(0xFF08080A)), start = Offset(c.x + dx, c.y - dy), end = Offset(c.x, c.y + r)))
        drawPath(p, Color.White.copy(alpha = 0.28f), style = Stroke(1.dp.toPx(), join = StrokeJoin.Round))
        // the shine along the upper-left edges, and a soft white spot on the top face
        drawLine(Color.White.copy(alpha = 0.9f), Offset(c.x - dx, c.y - dy), Offset(c.x, c.y - r), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
        drawLine(Color.White.copy(alpha = 0.45f), Offset(c.x - dx, c.y - dy), Offset(c.x - dx, c.y + dy), strokeWidth = 1.4.dp.toPx(), cap = StrokeCap.Round)
        drawOval(Color.White.copy(alpha = 0.22f), topLeft = Offset(c.x - dx * 0.45f, c.y - r * 0.62f), size = Size(dx * 0.7f, r * 0.28f))
        if (glint != null) {
            drawLine(glint.copy(alpha = 0.85f), Offset(c.x + dx, c.y - dy), Offset(c.x, c.y + r), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(Brush.radialGradient(listOf(glint.copy(alpha = 0.55f), Color.Transparent), center = Offset(c.x + dx * 0.5f, c.y + dy * 0.6f), radius = r * 0.7f), radius = r * 0.7f, center = Offset(c.x + dx * 0.5f, c.y + dy * 0.6f))
        }
    }
}

/**
 * Dark Aero, after the black glass wallpapers: pure black, a field of glossy black cubes with white rims
 * that tumble and drift slowly (a few catching cyan and magenta light), long grey silk waves across the
 * middle, soft coloured glows in the corners and the glass bubbles with their bright rims.
 */
@Composable
fun DarkAeroBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    if (light) { PearlAeroBackground(modifier, veil, tint); return }
    BackdropTouchTimer()
    val cubes = remember {
        val random = Random(77)
        List(11) { LookDot(0.04f + random.nextFloat() * 0.92f, 0.04f + random.nextFloat() * 0.70f, 22f + random.nextFloat() * 44f, if (it % 2 == 0) 1 else -1, random.nextFloat()) }
    }
    val sparks = remember {
        val random = Random(17)
        List(24) { LookDot(random.nextFloat(), random.nextFloat(), 2f + random.nextFloat() * 4f, 2 + random.nextInt(4), random.nextFloat()) }
    }
    val path = remember { Path() }
    val animated = LocalBackdropAnimated.current
    val (clock, bubbleClock) = rememberLookClocks("darkAero")

    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(if (light) listOf(Color(0xFFF9FBFF), Color(0xFFDCE7F2), Color(0xFFF1E7F8)) else listOf(Color(0xFF040405), Color(0xFF000000), Color(0xFF05070B))))
        drawCircle(
            Brush.radialGradient(listOf(blueTo(Color(0xFF1FB8FF), tint).copy(alpha = 0.30f), Color.Transparent), center = Offset(0f, h * 0.95f), radius = w * 0.95f),
            radius = w * 0.95f, center = Offset(0f, h * 0.95f),
        )
        drawCircle(
            Brush.radialGradient(listOf(Color(0xFFD13CFF).copy(alpha = 0.24f), Color.Transparent), center = Offset(w, h * 0.05f), radius = w * 0.9f),
            radius = w * 0.9f, center = Offset(w, h * 0.05f),
        )
        // A glossy black floor with a grid running back to the horizon and a cyan edge.
        val hy = h * 0.80f
        drawRect(Brush.verticalGradient(if (light) listOf(Color(0xFFEAF0F7), Color(0xFFC9D5E4)) else listOf(Color(0xFF0B0C10), Color(0xFF000000)), startY = hy, endY = h), topLeft = Offset(0f, hy), size = Size(w, h - hy))
        for (k in -8..8) {
            drawLine(blueTo(Color(0xFF38D6FF), tint).copy(alpha = 0.10f), Offset(w / 2f + k * w * 0.03f, hy), Offset(w / 2f + k * w * 0.30f, h), strokeWidth = 1.dp.toPx())
        }
        for (j in 1..6) {
            val y = hy + (h - hy) * (j / 6f) * (j / 6f)
            drawLine(blueTo(Color(0xFF38D6FF), tint).copy(alpha = 0.10f), Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
        }
        drawLine(blueTo(Color(0xFF38D6FF), tint).copy(alpha = 0.55f), Offset(0f, hy), Offset(w, hy), strokeWidth = 1.5.dp.toPx())
        if (tint != null) drawRect(tint.copy(alpha = 0.12f))
    }

    Canvas(Modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0.3f
        val tb = if (animated) bubbleClock.value else 0.2f
        val w = size.width
        val h = size.height
        // Slow searchlight beams sweeping down from above.
        val floorY = h * 0.80f
        for (k in 0 until 3) {
            val x0 = w * (0.18f + 0.3f * k) + wave(t, 1f, k * 0.3f) * w * 0.05f
            path.reset()
            path.moveTo(x0, 0f)
            path.lineTo(x0 + w * 0.06f, 0f)
            path.lineTo(x0 + w * 0.34f, floorY)
            path.lineTo(x0 + w * 0.12f, floorY)
            path.close()
            drawPath(path, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.09f), Color.Transparent), startY = 0f, endY = floorY))
        }
        // The silk waves sit behind the cubes.
        silk(path, t, h * 0.52f, h * 0.035f, h * 0.07f, 12, 0.00f, 1, Color(0xFFFFFFFF), Color(0xFFB9C4D6), 0.26f, 1.dp.toPx())
        silk(path, t, h * 0.66f, h * 0.03f, h * 0.05f, 9, 0.50f, 2, Color(0xFF9FB4D8), Color(0xFFFFFFFF), 0.20f, 1.dp.toPx())
        cubes.forEachIndexed { i, d ->
            val bob = wave(t, 2f, d.phase) * 10.dp.toPx()
            val deg = d.phase * 360f + t * 360f * d.cycles * (if (i % 3 == 0) 1 else 1)
            val glint = when (i) { 2 -> blueTo(Color(0xFF38D6FF), tint); 6 -> Color(0xFFFF4FD8); 9 -> blueTo(Color(0xFF38D6FF), tint); else -> null }
            glossCube(Offset(d.x * w, d.y * h + bob), d.size.dp.toPx(), deg, glint, path)
        }
        drawRect(veil)
        drawBubbleField(AERO_BUBBLES, tb, animated)
        BackdropTouch.version
        drawBackdropTouchEffect()
        if (light) drawRect(Color.White.copy(alpha = 0.42f))
        sparks.forEach { s ->
            val tw = 0.5f + 0.5f * wave(t, s.cycles.toFloat(), s.phase)
            val my = (((s.y - t * s.cycles) % 1f) + 1f) % 1f // the motes drift slowly upwards
            sparkle(Offset(s.x * w, my * h), s.size.dp.toPx(), Color(0xFFBFE4FF), tw * tw * 0.9f)
        }
    }
}

// ---------------------------------------------------------------------------------------------------------
// Technozen
// ---------------------------------------------------------------------------------------------------------

private fun DrawScope.lamp(x: Float, length: Float, r: Float, deg: Float, light: Boolean) {
    rotate(deg, Offset(x, 0f)) {
        drawLine(Color.White.copy(alpha = 0.7f), Offset(x, 0f), Offset(x, length), strokeWidth = 1.5.dp.toPx())
        val c = Offset(x, length + r)
        drawCircle(
            Brush.radialGradient(
                listOf(Color.White, if (light) Color(0xFFE4F7C8) else Color(0xFFB8E0A8), if (light) Color(0xFFB7E27A) else Color(0xFF6BAA5A)),
                center = Offset(c.x - r * 0.3f, c.y - r * 0.3f), radius = r * 1.5f,
            ),
            radius = r, center = c,
        )
        // the dotted grid on the sphere
        for (gy in -2..2) for (gx in -2..2) {
            val px = c.x + gx * r * 0.36f
            val py = c.y + gy * r * 0.36f
            if ((px - c.x) * (px - c.x) + (py - c.y) * (py - c.y) < r * r * 0.72f) {
                drawCircle(Color.Black.copy(alpha = 0.10f), radius = r * 0.05f, center = Offset(px, py))
            }
        }
    }
}

/**
 * Technozen, after the lime-and-white futuristic rooms: a glowing lime gradient, a big round white-ringed
 * window with bubbles rising in it, a glossy white floor, a glass globe turning slowly with its
 * meridians, white spherical lamps swaying on their cords, small white cubes drifting down and green
 * butterflies fluttering by, with the glass bubbles in front. At night the lime becomes deep green.
 */
@Composable
fun TechnozenBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    BackdropTouchTimer()
    val cubes = remember {
        val random = Random(73)
        List(9) { LookDot(random.nextFloat(), random.nextFloat(), 9f + random.nextFloat() * 16f, 1 + random.nextInt(3), random.nextFloat()) }
    }
    val portalBubbles = remember {
        val random = Random(33)
        List(14) { LookDot(random.nextFloat(), random.nextFloat(), 3f + random.nextFloat() * 9f, 1 + random.nextInt(2), random.nextFloat()) }
    }
    val animated = LocalBackdropAnimated.current
    val (clock, bubbleClock) = rememberLookClocks("technozen")
    val lime = if (light) Color(0xFFB6F23A) else Color(0xFF58C23A)
    val green = Color(0xFF2FD050)

    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            Brush.verticalGradient(
                if (light) listOf(Color(0xFFF6FFDA), Color(0xFFC9F36C), Color(0xFF8BD433))
                else listOf(Color(0xFF05180C), Color(0xFF0C3F1A), Color(0xFF17702A)),
            ),
        )
        drawCircle(
            Brush.radialGradient(listOf(Color.White.copy(alpha = if (light) 0.85f else 0.16f), Color.Transparent), center = Offset(w * 0.5f, -h * 0.04f), radius = w * 0.95f),
            radius = w * 0.95f, center = Offset(w * 0.5f, -h * 0.04f),
        )
        // The round window, ringed in glossy white.
        val pc = Offset(w * 0.86f, h * 0.22f)
        val pr = w * 0.30f
        drawCircle(
            Brush.radialGradient(listOf(Color(0xFFE9FFB0).copy(alpha = if (light) 0.95f else 0.45f), lime.copy(alpha = 0.85f)), center = Offset(pc.x - pr * 0.2f, pc.y - pr * 0.2f), radius = pr * 1.2f),
            radius = pr, center = pc,
        )
        drawCircle(Color.White.copy(alpha = if (light) 0.95f else 0.70f), radius = pr, center = pc, style = Stroke(12.dp.toPx()))
        drawCircle(Color.White.copy(alpha = 0.45f), radius = pr - 18.dp.toPx(), center = pc, style = Stroke(1.5.dp.toPx()))
        // The glossy floor: a swelling white curve with its reflection.
        val floor = Path()
        floor.moveTo(0f, h * 0.88f)
        floor.quadraticBezierTo(w * 0.5f, h * 0.78f, w, h * 0.90f)
        floor.lineTo(w, h)
        floor.lineTo(0f, h)
        floor.close()
        drawPath(floor, Brush.verticalGradient(listOf(Color.White.copy(alpha = if (light) 0.95f else 0.35f), Color(0xFFD9F5A8).copy(alpha = if (light) 0.85f else 0.16f)), startY = h * 0.80f, endY = h))
        val rim = Path()
        rim.moveTo(0f, h * 0.88f)
        rim.quadraticBezierTo(w * 0.5f, h * 0.78f, w, h * 0.90f)
        drawPath(rim, Color.White.copy(alpha = 0.85f), style = Stroke(2.dp.toPx()))
        // a second, lower swell of green glass in front of it
        val front = Path()
        front.moveTo(0f, h * 0.96f)
        front.quadraticBezierTo(w * 0.35f, h * 0.90f, w, h * 0.985f)
        front.lineTo(w, h)
        front.lineTo(0f, h)
        front.close()
        drawPath(front, green.copy(alpha = if (light) 0.45f else 0.35f))
        // The curved white wall of the room, bulging in from the left.
        val wc = Offset(-w * 0.10f, h * 0.46f)
        val wr = w * 0.62f
        drawArc(Color.White.copy(alpha = if (light) 0.85f else 0.45f), startAngle = -70f, sweepAngle = 140f, useCenter = false, topLeft = Offset(wc.x - wr, wc.y - wr), size = Size(2f * wr, 2f * wr), style = Stroke(14.dp.toPx()))
        drawArc(Color(0xFF9BE03A).copy(alpha = 0.55f), startAngle = -70f, sweepAngle = 140f, useCenter = false, topLeft = Offset(wc.x - wr + 18.dp.toPx(), wc.y - wr + 18.dp.toPx()), size = Size(2f * (wr - 18.dp.toPx()), 2f * (wr - 18.dp.toPx())), style = Stroke(2.dp.toPx()))
        if (tint != null) drawRect(tint.copy(alpha = 0.14f))
    }

    Canvas(Modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0.3f
        val tb = if (animated) bubbleClock.value else 0.2f
        val w = size.width
        val h = size.height
        // Bubbles rising in the round window.
        val pc = Offset(w * 0.86f, h * 0.22f)
        val pr = w * 0.30f
        portalBubbles.forEach { d ->
            val rise = 1f - ((t * d.cycles + d.phase) % 1f)
            val bx = pc.x + (d.x - 0.5f) * pr * 1.3f
            val by = pc.y - pr * 0.9f + rise * pr * 1.8f
            if ((bx - pc.x) * (bx - pc.x) + (by - pc.y) * (by - pc.y) < (pr - 10.dp.toPx()) * (pr - 10.dp.toPx())) {
                drawCircle(Color.White.copy(alpha = 0.55f), radius = d.size.dp.toPx() * 0.5f, center = Offset(bx, by), style = Stroke(1.3.dp.toPx()))
                drawCircle(Color.White.copy(alpha = 0.40f), radius = d.size.dp.toPx() * 0.12f, center = Offset(bx - d.size.dp.toPx() * 0.15f, by - d.size.dp.toPx() * 0.15f))
            }
        }
        // The globe: glass, with its meridians turning and three circles of latitude.
        val gc = Offset(w * 0.28f, h * 0.31f)
        val gr = w * 0.20f
        drawCircle(
            Brush.radialGradient(listOf(Color.White.copy(alpha = 0.70f), Color(0xFFB8F26A).copy(alpha = 0.45f), green.copy(alpha = 0.55f)), center = Offset(gc.x - gr * 0.3f, gc.y - gr * 0.3f), radius = gr * 1.5f),
            radius = gr, center = gc,
        )
        for (k in 0 until 6) {
            val a = PI.toFloat() * (k / 6f + t)
            val ew = gr * abs(cos(a))
            drawOval(Color.White.copy(alpha = 0.50f), topLeft = Offset(gc.x - ew, gc.y - gr), size = Size(2f * ew, 2f * gr), style = Stroke(1.2.dp.toPx()))
        }
        for (lat in listOf(-0.55f, 0f, 0.55f)) {
            val rr = gr * sqrt(1f - lat * lat)
            drawOval(Color.White.copy(alpha = 0.50f), topLeft = Offset(gc.x - rr, gc.y + lat * gr - rr * 0.16f), size = Size(2f * rr, rr * 0.32f), style = Stroke(1.2.dp.toPx()))
        }
        drawCircle(Color.White.copy(alpha = 0.85f), radius = gr, center = gc, style = Stroke(2.dp.toPx()))
        drawOval(Color.White.copy(alpha = 0.40f), topLeft = Offset(gc.x - gr * 0.62f, gc.y - gr * 0.80f), size = Size(gr * 0.8f, gr * 0.36f))
        // A little white cube orbiting the globe.
        val oa = 2.0 * PI * (t * 2f)
        val oc = Offset(gc.x + cos(oa).toFloat() * gr * 1.35f, gc.y + sin(oa).toFloat() * gr * 0.45f)
        rotate(t * 720f, oc) {
            drawRoundRect(Color.White.copy(alpha = 0.95f), topLeft = Offset(oc.x - 7.dp.toPx(), oc.y - 7.dp.toPx()), size = Size(14.dp.toPx(), 14.dp.toPx()), cornerRadius = CornerRadius(3.dp.toPx()))
        }
        // A potted plant on the floor, its leaves swaying.
        val pot = Offset(w * 0.16f, h * 0.885f)
        val potW = w * 0.12f
        val potH = h * 0.05f
        for (k in 0 until 7) {
            val ang = -90f + (k - 3) * 24f + wave(t, 2f, k * 0.11f) * 4f
            val len = h * 0.085f * (if (k % 2 == 0) 1f else 0.78f)
            val lw = len * 0.34f
            rotate(ang + 90f, pot) {
                drawOval(if (k % 2 == 0) green else Color(0xFF8FE03A), topLeft = Offset(pot.x - lw / 2f, pot.y - len), size = Size(lw, len))
            }
        }
        drawRoundRect(
            Brush.verticalGradient(listOf(Color.White, Color(0xFFD9ECC0)), startY = pot.y, endY = pot.y + potH),
            topLeft = Offset(pot.x - potW / 2f, pot.y), size = Size(potW, potH), cornerRadius = CornerRadius(potH * 0.45f),
        )
        // The lamps on their cords.
        lamp(w * 0.58f, h * 0.10f, w * 0.055f, wave(t, 2f, 0.0f) * 3f, light)
        lamp(w * 0.70f, h * 0.05f, w * 0.040f, wave(t, 2f, 0.4f) * 3.5f, light)
        lamp(w * 0.07f, h * 0.06f, w * 0.045f, wave(t, 1f, 0.7f) * 3f, light)
        // Cubes drifting down, turning slowly.
        cubes.forEach { d ->
            val fall = ((t * d.cycles + d.phase) % 1f)
            val cx = w * (d.x + wave(t, 2f, d.phase) * 0.02f)
            val cy = (fall * 1.1f - 0.05f) * h
            val s = d.size.dp.toPx()
            rotate(t * 360f * d.cycles + d.phase * 360f, Offset(cx, cy)) {
                drawRoundRect(Color.White.copy(alpha = 0.88f), topLeft = Offset(cx - s / 2f, cy - s / 2f), size = Size(s, s), cornerRadius = CornerRadius(s * 0.2f))
                drawRoundRect(Color(0xFF7FA84A).copy(alpha = 0.35f), topLeft = Offset(cx - s / 2f, cy - s / 2f), size = Size(s, s), cornerRadius = CornerRadius(s * 0.2f), style = Stroke(1.dp.toPx()))
            }
        }
        // Green butterflies fluttering by.
        for (i in 0 until 4) {
            val bx = (((t * (1 + i % 2) + i * 0.27f) % 1f) * 1.3f - 0.15f) * w
            val by = h * (0.45f + i * 0.09f) + wave(t, 3f + i, i * 0.2f) * 20.dp.toPx()
            butterfly(Offset(bx, by), (9f + i * 1.5f).dp.toPx(), wave(t, 140f + i * 10f, i * 0.1f), green.copy(alpha = 0.92f), Color.White)
        }
        drawRect(veil)
        drawBubbleField(AERO_BUBBLES, tb, animated)
        BackdropTouch.version
        drawBackdropTouchEffect()
    }
}


/**
 * Looks that are painted in blue keep their blues from being fixed: with a tint (the cover's colour, a custom or
 * Material You accent) every blue in the scene turns to that colour's hue, lightness and strength unchanged, so
 * the scenery and the app are one colour scheme. Without a tint it returns the blue as it was.
 */
internal fun blueTo(blue: Color, tint: Color?): Color {
    if (tint == null) return blue
    val from = FloatArray(3)
    val to = FloatArray(3)
    android.graphics.Color.colorToHSV(android.graphics.Color.argb((blue.alpha * 255).toInt(), (blue.red * 255).toInt(), (blue.green * 255).toInt(), (blue.blue * 255).toInt()), from)
    android.graphics.Color.colorToHSV(android.graphics.Color.rgb((tint.red * 255).toInt(), (tint.green * 255).toInt(), (tint.blue * 255).toInt()), to)
    val argb = android.graphics.Color.HSVToColor((blue.alpha * 255).toInt(), floatArrayOf(to[0], from[1].coerceAtLeast(to[1] * 0.8f), from[2]))
    return Color(argb)
}
