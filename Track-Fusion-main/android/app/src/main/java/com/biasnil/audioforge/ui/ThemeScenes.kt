package com.biasnil.audioforge.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.random.Random

/*
 * Track Fusion colour themes, redone so that every one is its own world instead of the same sky with another tint:
 *
 *   Classic    a quiet record: slow grooves and a turning highlight, nothing else
 *   Aero       glass ribbons flowing over a deep blue, soft bokeh rising
 *   Aqua       under the water: sun shafts, rising bubbles, a sandy floor
 *   Eco        a meadow at golden hour (night: fireflies in a pine forest)
 *   Aurora     northern-lights curtains over a snow ridge
 *   Metro      flat, hard-edged tiles that flip now and then, no gradients
 *   Technozen  a circuit board: traces, pulses and a scan line
 *   Synthwave  (new special theme) a neon sunset, a striped sun and a grid road moving toward you
 *
 * Every scene follows Light / Dark / System, takes a little of the accent ("Tint the sky") without losing its own
 * colours, loops on the shared 60 second clock (whole cycles only, so no jump) and ends with the shared touch layer.
 * The critters (fish, butterflies, tiles...) still come from LivingAccent, and the glass bubbles from BubbleField.
 */

private fun tintMix(base: Color, tint: Color?, amount: Float = 0.22f): Color = if (tint == null) base else lerp(base, tint, amount)

/** A filled strip from a wavy top edge down to [bottom]. [speed] must be a whole number (0 = standing still). */
private fun waveFill(path: Path, w: Float, top: Float, bottom: Float, amp: Float, cycles: Float, t: Float, speed: Float, phase: Float) {
    path.reset()
    val steps = 30
    path.moveTo(0f, bottom)
    for (i in 0..steps) {
        val u = i / steps.toFloat()
        path.lineTo(w * u, top + amp * wv(t, speed, phase + u * cycles))
    }
    path.lineTo(w, bottom)
    path.close()
}

/** A ribbon: the area between a wave and a second wave [thick] lower. */
private fun ribbon(path: Path, w: Float, y: Float, thick: Float, amp: Float, cycles: Float, t: Float, speed: Float, phase: Float) {
    path.reset()
    val steps = 30
    for (i in 0..steps) {
        val u = i / steps.toFloat()
        val yy = y + amp * wv(t, speed, phase + u * cycles)
        if (i == 0) path.moveTo(0f, yy) else path.lineTo(w * u, yy)
    }
    for (i in steps downTo 0) {
        val u = i / steps.toFloat()
        path.lineTo(w * u, y + thick + amp * 0.7f * wv(t, speed, phase + 0.12f + u * cycles))
    }
    path.close()
}

private fun starField(seed: Int, count: Int): List<Mote> {
    val random = Random(seed)
    return List(count) { Mote(random.nextFloat(), random.nextFloat() * 0.62f, 0.5f + random.nextFloat() * 1.3f, 1 + random.nextInt(3), random.nextFloat()) }
}

// ---------------------------------------------------------------------------------------------------------------
// Classic
// ---------------------------------------------------------------------------------------------------------------

@Composable
fun ClassicVinylBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Transparent,
    tint: Color? = null,
) {
    val animated = LocalBackdropAnimated.current
    val (clock, _) = rememberSceneClocks("classicVinyl")
    val page = MaterialTheme.colorScheme.background
    val accent = tint ?: Color(0xFF6C8CFF)
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val t = if (animated) clock.value else 0.1f
        drawRect(page)
        // a faint wash of the accent from the top corner, so the page is not a flat sheet
        val glow = Offset(w * 0.15f, -h * 0.02f)
        drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = if (light) 0.16f else 0.20f), Color.Transparent), center = glow, radius = w * 1.1f), radius = w * 1.1f, center = glow)
        // grooves: concentric rings around a record that is bigger than the screen
        val c = Offset(w * 0.5f, h * 0.42f)
        val ink = if (light) Color.Black else Color.White
        val gap = 13.dp.toPx()
        var r = w * 0.18f
        var i = 0
        while (r < w * 1.25f) {
            val a = if (i % 6 == 0) 0.07f else 0.035f
            drawCircle(ink.copy(alpha = a), radius = r, center = c, style = Stroke(1.dp.toPx()))
            r += gap
            i += 1
        }
        // the label in the middle: a ring of accent
        drawCircle(accent.copy(alpha = if (light) 0.14f else 0.18f), radius = w * 0.16f, center = c)
        drawCircle(accent.copy(alpha = 0.35f), radius = w * 0.16f, center = c, style = Stroke(2.dp.toPx()))
        // the highlight that turns with the record: two opposite arcs of light
        val spin = t * 360f * 2f
        rotate(spin, c) {
            for (k in 0 until 2) {
                drawArc(
                    Color.White.copy(alpha = if (light) 0.40f else 0.10f),
                    startAngle = 20f + k * 180f, sweepAngle = 34f, useCenter = false,
                    topLeft = Offset(c.x - w * 0.62f, c.y - w * 0.62f), size = Size(w * 1.24f, w * 1.24f),
                    style = Stroke(w * 0.30f),
                )
            }
        }
        // the tone arm, a thin line from the top right
        drawLine(ink.copy(alpha = 0.10f), Offset(w * 1.02f, h * 0.06f), Offset(w * 0.74f, h * 0.30f), strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(ink.copy(alpha = 0.14f), radius = 7.dp.toPx(), center = Offset(w * 0.74f, h * 0.30f))
        drawRect(veil)
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Aero
// ---------------------------------------------------------------------------------------------------------------

@Composable
fun AeroGlassBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    BackdropTouchTimer()
    val animated = LocalBackdropAnimated.current
    val (clock, _) = rememberSceneClocks("aeroGlass")
    val path = remember { Path() }
    val orbs = remember {
        val random = Random(17)
        List(11) { Mote(random.nextFloat(), random.nextFloat(), 12f + random.nextFloat() * 34f, 1 + random.nextInt(2), random.nextFloat()) }
    }
    val layered = LocalSceneLayered.current
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val t = if (animated) clock.value else 0.1f
        val top = tintMix(if (light) Color(0xFF9EDCFF) else Color(0xFF021639), tint, 0.18f)
        val mid = tintMix(if (light) Color(0xFF5BB8F0) else Color(0xFF0A4FA6), tint, 0.18f)
        val bottom = tintMix(if (light) Color(0xFFE6F8FF) else Color(0xFF1F9BD6), tint, 0.14f)
        if (!layered) drawRect(Brush.verticalGradient(0f to top, 0.55f to mid, 1f to bottom))
        // one broad diagonal beam of light, the way Aero's wallpapers have it
        val beam = Path()
        beam.moveTo(w * 0.15f, 0f)
        beam.lineTo(w * 0.62f, 0f)
        beam.lineTo(w * 0.95f, h)
        beam.lineTo(w * 0.30f, h)
        beam.close()
        drawPath(beam, Brush.verticalGradient(listOf(Color.White.copy(alpha = if (light) 0.40f else 0.16f), Color.Transparent)))
        // four glass ribbons, each flowing at its own pace
        val spec = listOf(
            floatArrayOf(0.20f, 0.10f, 26f, 1.1f, 1f, 0.00f, 0.20f),
            floatArrayOf(0.38f, 0.14f, 34f, 1.5f, 2f, 0.30f, 0.16f),
            floatArrayOf(0.58f, 0.09f, 22f, 0.9f, 1f, 0.55f, 0.20f),
            floatArrayOf(0.76f, 0.12f, 30f, 1.3f, 2f, 0.80f, 0.14f),
        )
        spec.forEach { s ->
            ribbon(path, w, h * s[0], h * s[1], s[2].dp.toPx(), s[3], t, s[4], s[5])
            drawPath(path, Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = s[6] * (if (light) 1.5f else 1f)), Color.White.copy(alpha = 0f))))
            drawPath(path, Color.White.copy(alpha = if (light) 0.55f else 0.28f), style = Stroke(1.dp.toPx()))
        }
        // glass bokeh rising slowly
        orbs.forEach { o ->
            val x = o.x * w + 10.dp.toPx() * wv(t, o.cycles * 2f, o.phase)
            val y = h * (1.08f - 1.16f * fract(o.phase + t * o.cycles))
            val r = o.size.dp.toPx()
            drawCircle(Color.White.copy(alpha = 0.07f), radius = r, center = Offset(x, y))
            drawCircle(Color.White.copy(alpha = 0.22f), radius = r, center = Offset(x, y), style = Stroke(1.dp.toPx()))
        }
        drawRect(veil)
        drawBackdropTouchEffect()
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Aqua
// ---------------------------------------------------------------------------------------------------------------

@Composable
fun AquaDeepBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    BackdropTouchTimer()
    val animated = LocalBackdropAnimated.current
    val (clock, _) = rememberSceneClocks("aquaDeep")
    val path = remember { Path() }
    val bubbles = remember {
        val random = Random(29)
        List(26) { Mote(random.nextFloat(), random.nextFloat(), 1.5f + random.nextFloat() * 5f, 1 + random.nextInt(3), random.nextFloat()) }
    }
    val layered = LocalSceneLayered.current
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val t = if (animated) clock.value else 0.1f
        val surface = tintMix(if (light) Color(0xFF7FEBF2) else Color(0xFF0C9DB5), tint, 0.16f)
        val middle = tintMix(if (light) Color(0xFF28B9D0) else Color(0xFF06566E), tint, 0.16f)
        val deep = tintMix(if (light) Color(0xFF0E7C97) else Color(0xFF021C2B), tint, 0.12f)
        if (!layered) drawRect(Brush.verticalGradient(listOf(surface, middle, deep)))
        // the shimmering surface: a bright band at the very top
        drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (light) 0.55f else 0.30f), Color.Transparent), startY = 0f, endY = h * 0.14f), size = Size(w, h * 0.14f))
        // sun shafts sinking from the surface
        for (k in 0 until 5) {
            val x0 = w * (0.02f + 0.22f * k) + 22.dp.toPx() * wv(t, 1f, k * 0.21f)
            val wide = w * (0.10f + 0.03f * (k % 3))
            path.reset()
            path.moveTo(x0, 0f)
            path.lineTo(x0 + wide, 0f)
            path.lineTo(x0 + wide * 2.4f + 30.dp.toPx() * wv(t, 2f, k * 0.13f), h * 0.88f)
            path.lineTo(x0 - wide * 0.2f, h * 0.88f)
            path.close()
            val a = (if (light) 0.26f else 0.16f) * (0.6f + 0.4f * wv(t, 3f, k * 0.31f))
            drawPath(path, Brush.verticalGradient(listOf(Color.White.copy(alpha = a), Color.Transparent), startY = 0f, endY = h * 0.88f))
        }
        // small bubbles rising, swaying a little
        bubbles.forEach { b ->
            val x = b.x * w + 14.dp.toPx() * wv(t, b.cycles * 3f, b.phase)
            val y = h * (1.05f - 1.12f * fract(b.phase + t * b.cycles))
            val r = b.size.dp.toPx()
            drawCircle(Color.White.copy(alpha = 0.10f), radius = r, center = Offset(x, y))
            drawCircle(Color.White.copy(alpha = 0.45f), radius = r, center = Offset(x, y), style = Stroke(0.9.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.7f), radius = r * 0.22f, center = Offset(x - r * 0.35f, y - r * 0.35f))
        }
        // the sandy floor, two dunes
        val sandBack = tintMix(if (light) Color(0xFFF3E0B0) else Color(0xFF3A3A2E), tint, 0.08f)
        val sandFront = tintMix(if (light) Color(0xFFE6C98A) else Color(0xFF2A2A22), tint, 0.08f)
        waveFill(path, w, h * 0.90f, h, 12.dp.toPx(), 0.9f, 0f, 0f, 0.2f)
        drawPath(path, sandBack.copy(alpha = 0.85f))
        waveFill(path, w, h * 0.95f, h, 9.dp.toPx(), 1.4f, 0f, 0f, 0.7f)
        drawPath(path, sandFront)
        drawRect(veil)
        drawBackdropTouchEffect()
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Eco
// ---------------------------------------------------------------------------------------------------------------

@Composable
fun EcoMeadowBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    BackdropTouchTimer()
    val animated = LocalBackdropAnimated.current
    val (clock, _) = rememberSceneClocks("ecoMeadow")
    val path = remember { Path() }
    val pine = remember { Path() }
    val specks = remember {
        val random = Random(53)
        List(22) { Mote(random.nextFloat(), 0.35f + random.nextFloat() * 0.55f, 1.2f + random.nextFloat() * 2.2f, 1 + random.nextInt(3), random.nextFloat()) }
    }
    val layered = LocalSceneLayered.current
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val t = if (animated) clock.value else 0.1f
        // golden hour by day, a deep forest night otherwise
        val skyTop = tintMix(if (light) Color(0xFFFFE9A8) else Color(0xFF020E08), tint, 0.10f)
        val skyBottom = tintMix(if (light) Color(0xFFD6EE8A) else Color(0xFF0B3318), tint, 0.12f)
        if (!layered) drawRect(Brush.verticalGradient(listOf(skyTop, skyBottom), startY = 0f, endY = h * 0.7f))
        // the sun, low and warm; at night a pale moon
        val sun = Offset(w * 0.72f, h * 0.20f)
        val sunColour = if (light) Color(0xFFFFF3C4) else Color(0xFFE8F4D8)
        drawCircle(Brush.radialGradient(listOf(sunColour.copy(alpha = if (light) 0.95f else 0.45f), Color.Transparent), center = sun, radius = w * 0.5f), radius = w * 0.5f, center = sun)
        drawCircle(sunColour, radius = w * 0.055f, center = sun)
        // three hills, far to near, the far one carrying a row of pines
        val far = tintMix(if (light) Color(0xFF8FC25A) else Color(0xFF0F4A26), tint, 0.12f)
        val midHill = tintMix(if (light) Color(0xFF5FA83A) else Color(0xFF0B391C), tint, 0.12f)
        val near = tintMix(if (light) Color(0xFF3F8A2B) else Color(0xFF06260F), tint, 0.12f)
        val farTop = h * 0.60f
        waveFill(path, w, farTop, h, 22.dp.toPx(), 0.7f, 0f, 0f, 0.15f)
        drawPath(path, far)
        val pineColour = tintMix(if (light) Color(0xFF2F7A2E) else Color(0xFF031A0B), tint, 0.10f)
        for (i in 0 until 11) {
            val u = (0.03f + 0.092f * i)
            val baseY = farTop + 22.dp.toPx() * wv(0f, 0f, 0.15f + u * 0.7f)
            val ph = (34f + 26f * ((i * 7) % 5) / 4f).dp.toPx()
            val pw = ph * 0.34f
            val x = w * u
            pine.reset()
            pine.moveTo(x, baseY - ph)
            pine.lineTo(x + pw, baseY + 2.dp.toPx())
            pine.lineTo(x - pw, baseY + 2.dp.toPx())
            pine.close()
            drawPath(pine, pineColour)
        }
        waveFill(path, w, h * 0.72f, h, 18.dp.toPx(), 1.1f, 0f, 0f, 0.55f)
        drawPath(path, midHill)
        waveFill(path, w, h * 0.86f, h, 14.dp.toPx(), 0.8f, 0f, 0f, 0.05f)
        drawPath(path, near)
        // pollen drifting up by day, fireflies blinking at night
        specks.forEach { s ->
            val x = s.x * w + 18.dp.toPx() * wv(t, s.cycles * 2f, s.phase)
            val y = if (light) h * (1.0f - fract(s.phase + t * s.cycles) * 0.75f) else s.y * h + 10.dp.toPx() * wv(t, s.cycles * 3f, s.phase)
            val blink = if (light) 0.55f else 0.25f + 0.75f * (0.5f + 0.5f * wv(t, s.cycles * 4f, s.phase))
            val c = if (light) Color(0xFFFFFBD6) else Color(0xFFCFFF6A)
            drawCircle(c.copy(alpha = 0.18f * blink), radius = s.size.dp.toPx() * 3.2f, center = Offset(x, y))
            drawCircle(c.copy(alpha = 0.95f * blink), radius = s.size.dp.toPx() * 0.8f, center = Offset(x, y))
        }
        drawRect(veil)
        drawBackdropTouchEffect()
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Aurora
// ---------------------------------------------------------------------------------------------------------------

@Composable
fun AuroraCurtainBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    BackdropTouchTimer()
    val animated = LocalBackdropAnimated.current
    val (clock, _) = rememberSceneClocks("auroraCurtain")
    val path = remember { Path() }
    val stars = remember { starField(61, 70) }
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val t = if (animated) clock.value else 0.1f
        drawRect(
            Brush.verticalGradient(
                if (light) listOf(Color(0xFFD9ECFF), Color(0xFFEFF6FF), Color(0xFFFFEFF4))
                else listOf(Color(0xFF02040D), Color(0xFF071228), Color(0xFF0D1B3A)),
            ),
        )
        if (!light) {
            stars.forEach { s ->
                val twinkle = 0.3f + 0.7f * (0.5f + 0.5f * wv(t, s.cycles * 4f, s.phase))
                drawCircle(Color.White.copy(alpha = 0.85f * twinkle), radius = s.size.dp.toPx() * 0.7f, center = Offset(s.x * w, s.y * h))
            }
        }
        // three curtains of light: tall soft columns whose top edge waves and whose strength ripples sideways
        val colours = listOf(Color(0xFF39FFA0), Color(0xFF2FD6FF), Color(0xFF9D6BFF))
        val step = 12.dp.toPx()
        for (k in 0 until 3) {
            val c = tintMix(colours[k], tint, 0.14f)
            val base = h * (0.16f + 0.10f * k)
            var x = 0f
            while (x <= w) {
                val u = x / w
                val y0 = base + h * 0.05f * wv(t, 1f + k, u * 1.3f + k * 0.2f)
                val len = h * (0.20f + 0.10f * (0.5f + 0.5f * wv(t, 2f, u * 2.1f + k * 0.4f)))
                val ripple = 0.35f + 0.65f * (0.5f + 0.5f * wv(t, 3f, u * 3f + k * 0.5f))
                for (s in 0 until 3) {
                    val a0 = y0 + len * s / 3f
                    val a1 = y0 + len * (s + 1) / 3f
                    val alpha = (if (light) 0.20f else 0.34f) * (0.30f + 0.32f * s) * ripple
                    drawLine(c.copy(alpha = alpha), Offset(x, a0), Offset(x, a1), strokeWidth = step)
                }
                x += step
            }
        }
        // a snowy ridge, black against the night and white against the day
        val ridge = if (light) Color(0xFFFFFFFF) else Color(0xFF03060C)
        waveFill(path, w, h * 0.86f, h, 16.dp.toPx(), 1.7f, 0f, 0f, 0.35f)
        drawPath(path, ridge.copy(alpha = 0.96f))
        waveFill(path, w, h * 0.93f, h, 9.dp.toPx(), 2.3f, 0f, 0f, 0.8f)
        drawPath(path, if (light) Color(0xFFE6F0FA) else Color(0xFF070D18))
        drawRect(veil)
        drawBackdropTouchEffect()
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Metro
// ---------------------------------------------------------------------------------------------------------------

private class MetroTile(val col: Int, val rowFrac: Float, val span: Int, val colour: Int, val cycles: Int, val phase: Float)

@Composable
fun MetroTilesBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    BackdropTouchTimer()
    val animated = LocalBackdropAnimated.current
    val (clock, _) = rememberSceneClocks("metroTiles")
    val tiles = remember {
        val random = Random(9)
        List(17) {
            val span = if (random.nextInt(3) == 0) 2 else 1
            MetroTile(random.nextInt(5 - span), random.nextFloat(), span, random.nextInt(6), 1 + random.nextInt(3), random.nextFloat())
        }
    }
    val palette = listOf(Color(0xFFE8368F), Color(0xFF1BA1E2), Color(0xFF60A917), Color(0xFFFA6800), Color(0xFFAA00FF), Color(0xFF00ABA9))
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val t = if (animated) clock.value else 0.1f
        // no gradients here, on purpose: one flat page and flat squares
        drawRect(if (light) Color(0xFFF1F1F1) else Color(0xFF0A0A0B))
        val gap = 4.dp.toPx()
        val cell = w / 4f
        val rows = floor(h / cell).toInt() + 1
        tiles.forEach { tile ->
            val row = floor(tile.rowFrac * rows).toInt()
            val f = fract(t * tile.cycles + tile.phase)
            // every so often a tile flips: it squeezes to a line and opens again
            val squeeze = if (f < 0.10f) abs(cos((f / 0.10f) * PI.toFloat())) else 1f
            val tw = cell * tile.span - gap
            val th = (cell - gap) * squeeze
            val cx = tile.col * cell + gap / 2f
            val cy = row * cell + gap / 2f + (cell - gap) * (1f - squeeze) / 2f
            val colour = tintMix(palette[tile.colour], tint, 0.20f)
            drawRect(colour.copy(alpha = if (light) 0.30f else 0.32f), topLeft = Offset(cx, cy), size = Size(tw, th))
        }
        // one bold bar of the accent along the left edge, as on a Metro page
        drawRect(tintMix(Color(0xFFE8368F), tint, 0.5f).copy(alpha = if (light) 0.85f else 0.7f), topLeft = Offset(0f, 0f), size = Size(6.dp.toPx(), h))
        drawRect(veil)
        drawBackdropTouchEffect()
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Technozen
// ---------------------------------------------------------------------------------------------------------------

private class CircuitTrace(val pts: List<Offset>, val cycles: Int, val phase: Float)

@Composable
fun TechnozenCircuitBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    BackdropTouchTimer()
    val animated = LocalBackdropAnimated.current
    val (clock, _) = rememberSceneClocks("technozenCircuit")
    val traces = remember {
        val random = Random(5)
        List(9) {
            var x = (random.nextInt(9) + 1) / 10f
            var y = random.nextFloat() * 0.9f + 0.05f
            val pts = mutableListOf(Offset(x, y))
            var horizontal = random.nextBoolean()
            repeat(5) {
                if (horizontal) x = (x + (random.nextFloat() - 0.5f) * 0.6f).coerceIn(0.04f, 0.96f)
                else y = (y + (random.nextFloat() - 0.5f) * 0.4f).coerceIn(0.04f, 0.96f)
                pts.add(Offset(x, y))
                horizontal = !horizontal
            }
            CircuitTrace(pts, 1 + random.nextInt(3), random.nextFloat())
        }
    }
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val t = if (animated) clock.value else 0.1f
        val lime = tintMix(if (light) Color(0xFF3E8F1E) else Color(0xFFA6F23A), tint, 0.18f)
        drawRect(
            Brush.verticalGradient(
                if (light) listOf(Color(0xFFF7FBF0), Color(0xFFE3EFD3)) else listOf(Color(0xFF03070A), Color(0xFF07150E)),
            ),
        )
        // the board's grid
        val cellSize = 36.dp.toPx()
        var gx = 0f
        while (gx <= w) {
            drawLine(lime.copy(alpha = 0.06f), Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
            gx += cellSize
        }
        var gy = 0f
        while (gy <= h) {
            drawLine(lime.copy(alpha = 0.06f), Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
            gy += cellSize
        }
        // traces, their solder pads, and a pulse of light running along each
        traces.forEach { trace ->
            val p = trace.pts.map { Offset(it.x * w, it.y * h) }
            for (i in 0 until p.size - 1) {
                drawLine(lime.copy(alpha = 0.30f), p[i], p[i + 1], strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
            }
            p.forEach { drawCircle(lime.copy(alpha = 0.45f), radius = 3.dp.toPx(), center = it, style = Stroke(1.2.dp.toPx())) }
            val lens = FloatArray(p.size - 1) { i -> (p[i + 1] - p[i]).getDistance() }
            val total = lens.sum()
            if (total > 1f) {
                var d = fract(t * trace.cycles + trace.phase) * total
                var seg = 0
                while (seg < lens.size - 1 && d > lens[seg]) {
                    d -= lens[seg]
                    seg += 1
                }
                val f = if (lens[seg] > 0f) (d / lens[seg]).coerceIn(0f, 1f) else 0f
                val head = Offset(p[seg].x + (p[seg + 1].x - p[seg].x) * f, p[seg].y + (p[seg + 1].y - p[seg].y) * f)
                drawCircle(lime.copy(alpha = 0.25f), radius = 9.dp.toPx(), center = head)
                drawCircle(lime.copy(alpha = 0.95f), radius = 3.dp.toPx(), center = head)
            }
        }
        // the scan line: it sweeps down, leaving a soft trail above it
        val sy = h * fract(t * 4f)
        val trail = 120.dp.toPx()
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, lime.copy(alpha = 0.16f)), startY = sy - trail, endY = sy), topLeft = Offset(0f, sy - trail), size = Size(w, trail))
        drawLine(lime.copy(alpha = 0.75f), Offset(0f, sy), Offset(w, sy), strokeWidth = 2.dp.toPx())
        // corner brackets
        val b = 22.dp.toPx()
        val m = 10.dp.toPx()
        val bracket = lime.copy(alpha = 0.55f)
        val sw = 2.dp.toPx()
        drawLine(bracket, Offset(m, m), Offset(m + b, m), sw); drawLine(bracket, Offset(m, m), Offset(m, m + b), sw)
        drawLine(bracket, Offset(w - m, m), Offset(w - m - b, m), sw); drawLine(bracket, Offset(w - m, m), Offset(w - m, m + b), sw)
        drawLine(bracket, Offset(m, h - m), Offset(m + b, h - m), sw); drawLine(bracket, Offset(m, h - m), Offset(m, h - m - b), sw)
        drawLine(bracket, Offset(w - m, h - m), Offset(w - m - b, h - m), sw); drawLine(bracket, Offset(w - m, h - m), Offset(w - m, h - m - b), sw)
        drawRect(veil)
        drawBackdropTouchEffect()
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Synthwave (new special theme)
// ---------------------------------------------------------------------------------------------------------------

@Composable
fun SynthwaveBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    BackdropTouchTimer()
    val animated = LocalBackdropAnimated.current
    val (clock, _) = rememberSceneClocks("synthwave")
    val path = remember { Path() }
    val stars = remember { starField(77, 46) }
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val t = if (animated) clock.value else 0.1f
        val horizon = h * 0.60f
        val neon = tintMix(if (light) Color(0xFFD6188F) else Color(0xFFFF3D9A), tint, 0.18f)
        val cyan = if (light) Color(0xFF2D6BFF) else Color(0xFF3DE3FF)
        // the sky, deep violet to hot pink at the horizon (pastel by day)
        val skyTop = if (light) Color(0xFFFFEAF6) else Color(0xFF0B0021)
        val skyMid = if (light) Color(0xFFFFC7E3) else Color(0xFF38095F)
        val skyLow = if (light) Color(0xFFFFD9A8) else tintMix(Color(0xFFFF3D8B), tint, 0.12f)
        drawRect(Brush.verticalGradient(listOf(skyTop, skyMid, skyLow), startY = 0f, endY = horizon), size = Size(w, horizon))
        drawRect(
            Brush.verticalGradient(
                if (light) listOf(Color(0xFFFFE3F1), Color(0xFFFFF4FA)) else listOf(Color(0xFF1C0038), Color(0xFF0B0021)),
                startY = horizon, endY = h,
            ),
            topLeft = Offset(0f, horizon), size = Size(w, h - horizon),
        )
        if (!light) {
            stars.forEach { s ->
                val twinkle = 0.3f + 0.7f * (0.5f + 0.5f * wv(t, s.cycles * 4f, s.phase))
                drawCircle(Color.White.copy(alpha = 0.8f * twinkle), radius = s.size.dp.toPx() * 0.7f, center = Offset(s.x * w, s.y * h))
            }
        }
        // the sun: yellow to pink, the lower half cut into stripes that thin out toward the bottom
        val r = w * 0.27f
        val cy = horizon - r * 0.30f
        val c = Offset(w * 0.5f, cy)
        val sunBrush = Brush.verticalGradient(
            listOf(Color(0xFFFFE45E), Color(0xFFFF7A59), neon),
            startY = cy - r, endY = cy + r,
        )
        clipRect(0f, cy - r, w, cy) { drawCircle(sunBrush, radius = r, center = c) }
        val sliceH = (horizon - cy) / 6f
        for (k in 0 until 6) {
            val y0 = cy + k * sliceH
            val thick = sliceH * (1f - (k + 1) / 8f)
            clipRect(0f, y0, w, y0 + thick) { drawCircle(sunBrush, radius = r, center = c) }
        }
        // far mountains, flat violet
        path.reset()
        path.moveTo(0f, horizon)
        val peaks = floatArrayOf(0.00f, 0.09f, 0.16f, 0.24f, 0.31f, 0.69f, 0.77f, 0.86f, 0.93f, 1.00f)
        val rises = floatArrayOf(0.00f, 0.05f, 0.02f, 0.07f, 0.00f, 0.00f, 0.06f, 0.025f, 0.05f, 0.00f)
        for (i in peaks.indices) path.lineTo(w * peaks[i], horizon - h * rises[i])
        path.lineTo(w, horizon)
        path.close()
        drawPath(path, if (light) Color(0xFFE9A3CF) else Color(0xFF1E0541))
        // the road: lines run to the vanishing point, and cross lines roll toward the viewer
        drawLine(neon.copy(alpha = 0.9f), Offset(0f, horizon), Offset(w, horizon), strokeWidth = 2.dp.toPx())
        for (i in -10..10) {
            val xh = w * 0.5f + i * w * 0.05f
            val xb = w * 0.5f + i * w * 0.30f
            drawLine(neon.copy(alpha = if (light) 0.40f else 0.55f), Offset(xh, horizon), Offset(xb, h), strokeWidth = 1.2.dp.toPx())
        }
        val rows = 12
        for (j in 0 until rows) {
            val p = fract(j / rows.toFloat() + t)
            val y = horizon + (h - horizon) * p.pow(2.2f)
            drawLine(cyan.copy(alpha = (if (light) 0.55f else 0.70f) * p.coerceIn(0.1f, 1f)), Offset(0f, y), Offset(w, y), strokeWidth = (0.6f + 1.8f * p).dp.toPx())
        }
        // a glow where the road meets the sky
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, neon.copy(alpha = 0.35f), Color.Transparent), startY = horizon - h * 0.05f, endY = horizon + h * 0.06f), topLeft = Offset(0f, horizon - h * 0.05f), size = Size(w, h * 0.11f))
        drawRect(veil)
        drawBackdropTouchEffect()
    }
}
