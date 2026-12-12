package com.biasnil.audioforge.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Frutiger Aqua's accent: the bright blue-green of sunlit water. */
val AquaAccent = Color(0xFF2CC9EE)

/** Frutiger Eco's accent: fresh leaf green. */
val EcoAccent = Color(0xFF6CD65A)

private class Fish(val y: Float, val size: Float, val cycles: Int, val phase: Float, val body: Color, val stripe: Color, val leftToRight: Boolean)
private class Strand(val x: Float, val height: Float, val phase: Float, val color: Color)
private class Riser(val x: Float, val size: Float, val cycles: Int, val phase: Float)
private class Turbine(val x: Float, val ground: Float, val height: Float, val speed: Float, val phase: Float)
private class Leaf(val x: Float, val size: Float, val cycles: Int, val phase: Float, val spin: Float, val green: Color)
private class Puff(val y: Float, val size: Float, val phase: Float, val alpha: Float)

private fun tintColour(c: Color, tint: Color?): Color = if (tint == null) c else lerp(c, tint, 0.42f)

/**
 * Frutiger Aqua: an underwater world, the way the Aqua wallpapers show it. Bright water with shafts
 * of sunlight and a faint rainbow, a dolphin and tropical fish swimming past, swaying seaweed on a
 * sandy floor, little bubbles rising, and the seven big glass bubbles of the Aero look. The water,
 * shafts and rainbow never change, so they are drawn once; the moving parts read a 60 second clock
 * (and the bubbles a 4 minute one) while drawing, so nothing recomposes.
 */
@Composable
fun AquaBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    val fishes = remember {
        listOf(
            Fish(0.34f, 26f, 1, 0.10f, Color(0xFFFFD23F), Color(0xFF1B1B1B), true),
            Fish(0.44f, 20f, 1, 0.55f, Color(0xFFFF8A2B), Color.White, false),
            Fish(0.55f, 30f, 1, 0.80f, Color(0xFF2E6BFF), Color(0xFFFFD23F), true),
            Fish(0.64f, 18f, 2, 0.30f, Color(0xFFFFC857), Color(0xFF1B1B1B), false),
            Fish(0.72f, 24f, 1, 0.95f, Color(0xFFFF6B8B), Color.White, true),
        )
    }
    val risers = remember {
        val random = Random(31)
        List(26) { Riser(random.nextFloat(), 2f + random.nextFloat() * 5f, 1 + random.nextInt(3), random.nextFloat()) }
    }
    val strands = remember {
        val random = Random(8)
        List(10) {
            Strand(
                x = it / 9f * 0.96f + 0.02f,
                height = 0.07f + random.nextFloat() * 0.07f,
                phase = random.nextFloat(),
                color = if (it % 3 == 0) Color(0xFFFF7FA8) else if (it % 3 == 1) Color(0xFF3FD08A) else Color(0xFF9BE04A),
            )
        }
    }
    val bubbles = AERO_BUBBLES
    val shaft = remember { Path() }
    val shape = remember { Path() }
    val animated = LocalBackdropAnimated.current
    val infinite = rememberInfiniteTransition(label = "aqua")
    val clock = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(60_000, easing = LinearEasing)),
        label = "aquaClock",
    )
    val bubbleClock = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(240_000, easing = LinearEasing)),
        label = "aquaBubbles",
    )

    // Layer 1, never redrawn: the water, the shafts of light, the rainbow and the sand.
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val water = if (light) {
            listOf(Color(0xFF8FE6FF), Color(0xFF35B8F2), Color(0xFF0F7FD0), Color(0xFF0A55A8))
        } else {
            listOf(Color(0xFF0E8CC8), Color(0xFF0A62A8), Color(0xFF084089), Color(0xFF052456))
        }
        drawRect(Brush.verticalGradient(water.map { tintColour(it, tint) }))
        // The bright surface above.
        drawRect(
            Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                center = Offset(w * 0.7f, -h * 0.02f),
                radius = h * 0.7f,
            )
        )
        // A faint rainbow arching over the water.
        listOf(
            Color(0xFFFF6B6B), Color(0xFFFFB04A), Color(0xFFFFE96B), Color(0xFF7BE67B), Color(0xFF6BC8FF), Color(0xFFB08CFF),
        ).forEachIndexed { k, colour ->
            val radius = w * (0.62f - k * 0.022f)
            drawArc(
                colour.copy(alpha = 0.16f),
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(w * 0.5f - radius, h * 0.42f - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(w * 0.02f),
            )
        }
        // Shafts of sunlight fanning down from the surface.
        for (i in 0 until 7) {
            val x0 = w * (0.04f + i * 0.15f)
            shaft.reset()
            shaft.moveTo(x0, 0f)
            shaft.lineTo(x0 + w * 0.09f, 0f)
            shaft.lineTo(x0 + w * 0.09f - w * 0.28f + i * w * 0.02f, h * 0.95f)
            shaft.lineTo(x0 - w * 0.28f + i * w * 0.02f, h * 0.95f)
            shaft.close()
            drawPath(
                shaft,
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = if (i % 2 == 0) 0.20f else 0.12f), Color.Transparent),
                    startY = 0f,
                    endY = h * 0.95f,
                ),
            )
        }
        // The sandy floor.
        drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, Color(0xFFF3E2A8).copy(alpha = 0.40f)), startY = h * 0.90f, endY = h),
            topLeft = Offset(0f, h * 0.90f),
            size = Size(w, h * 0.10f),
        )
    }

    // Layer 2: everything that moves.
    Canvas(Modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0.3f
        val tb = if (animated) bubbleClock.value else 0.2f
        val w = size.width
        val h = size.height
        // Seaweed and coral swaying on the floor.
        strands.forEach { strand ->
            val sway = sin(2.0 * PI * (t * 2 + strand.phase)).toFloat() * w * 0.03f
            val height = strand.height * h
            shape.reset()
            shape.moveTo(strand.x * w, h)
            shape.cubicTo(
                strand.x * w + sway * 0.4f, h - height * 0.35f,
                strand.x * w - sway * 0.8f, h - height * 0.70f,
                strand.x * w + sway, h - height,
            )
            drawPath(shape, strand.color.copy(alpha = 0.85f), style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))
        }
        // The dolphin: crosses the whole screen slowly in a gentle wave.
        run {
            val u = (t + 0.2f) % 1f
            val len = w * 0.34f
            val x = -len + (w + 2f * len) * u
            val waves = 1.5
            val y = h * 0.24f + sin(2.0 * PI * u * waves).toFloat() * h * 0.05f
            val dy = (2.0 * PI * waves * cos(2.0 * PI * u * waves)).toFloat() * h * 0.05f
            val dx = w + 2f * len
            drawDolphin(Offset(x, y), len, Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat(), shape)
        }
        // Tropical fish.
        fishes.forEach { fish ->
            val u = (fish.phase + t * fish.cycles) % 1f
            val size = fish.size.dp.toPx()
            val span = w + 4f * size
            val dir = if (fish.leftToRight) 1f else -1f
            val x = if (fish.leftToRight) u * span - 2f * size else w + 2f * size - u * span
            val y = fish.y * h + sin(2.0 * PI * (u * 3 + fish.phase)).toFloat() * h * 0.01f
            // Tail.
            shape.reset()
            shape.moveTo(x - dir * size * 0.8f, y)
            shape.lineTo(x - dir * size * 1.7f, y - size * 0.6f)
            shape.lineTo(x - dir * size * 1.7f, y + size * 0.6f)
            shape.close()
            drawPath(shape, fish.body.copy(alpha = 0.92f))
            // Body, stripe, gloss and eye.
            drawOval(fish.body.copy(alpha = 0.95f), topLeft = Offset(x - size, y - size * 0.55f), size = Size(size * 2f, size * 1.1f))
            drawRect(fish.stripe.copy(alpha = 0.85f), topLeft = Offset(x + dir * size * 0.15f - size * 0.08f, y - size * 0.5f), size = Size(size * 0.16f, size * 1.0f))
            drawOval(Color.White.copy(alpha = 0.30f), topLeft = Offset(x - size * 0.7f, y - size * 0.5f), size = Size(size * 1.4f, size * 0.4f))
            drawCircle(Color.White, radius = size * 0.14f, center = Offset(x + dir * size * 0.6f, y - size * 0.12f))
            drawCircle(Color.Black, radius = size * 0.07f, center = Offset(x + dir * size * 0.62f, y - size * 0.12f))
        }
        // Little bubbles rising from the floor.
        risers.forEach { b ->
            val rise = 1.05f - ((t * b.cycles + b.phase) % 1f) * 1.15f
            val c = Offset(w * (b.x + sin(2.0 * PI * (t * 3 + b.phase)).toFloat() * 0.015f), h * rise)
            val r = b.size.dp.toPx()
            drawCircle(Color.White.copy(alpha = 0.10f), radius = r, center = c)
            drawCircle(Color.White.copy(alpha = 0.50f), radius = r, center = c, style = Stroke(1.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.75f), radius = r * 0.22f, center = Offset(c.x - r * 0.35f, c.y - r * 0.35f))
        }
        drawRect(veil)
        drawBubbleField(bubbles, tb, animated)
    }
}

/** A dolphin facing right, [len] long, centred on [c] and tilted by [angle] degrees (positive = nose down). */
private fun DrawScope.drawDolphin(c: Offset, len: Float, angle: Float, scratch: Path) {
    rotate(angle, pivot = c) {
        val body = Brush.verticalGradient(
            listOf(Color(0xFF2E6FD0), Color(0xFF7FB7F2), Color(0xFFE6F3FF)),
            startY = c.y - len * 0.11f,
            endY = c.y + len * 0.11f,
        )
        // Tail flukes, then the dorsal fin, then the body over them, the snout and the eye.
        scratch.reset()
        scratch.moveTo(c.x - len * 0.46f, c.y)
        scratch.lineTo(c.x - len * 0.62f, c.y - len * 0.11f)
        scratch.lineTo(c.x - len * 0.55f, c.y)
        scratch.lineTo(c.x - len * 0.62f, c.y + len * 0.11f)
        scratch.close()
        drawPath(scratch, Color(0xFF2E6FD0))
        scratch.reset()
        scratch.moveTo(c.x - len * 0.02f, c.y - len * 0.09f)
        scratch.lineTo(c.x - len * 0.14f, c.y - len * 0.20f)
        scratch.lineTo(c.x - len * 0.16f, c.y - len * 0.08f)
        scratch.close()
        drawPath(scratch, Color(0xFF2E6FD0))
        drawOval(body, topLeft = Offset(c.x - len * 0.5f, c.y - len * 0.11f), size = Size(len * 0.92f, len * 0.22f))
        drawOval(Color(0xFF9CC8F4), topLeft = Offset(c.x + len * 0.34f, c.y - len * 0.03f), size = Size(len * 0.16f, len * 0.06f))
        drawCircle(Color.White, radius = len * 0.012f, center = Offset(c.x + len * 0.30f, c.y - len * 0.045f))
        drawCircle(Color.Black, radius = len * 0.006f, center = Offset(c.x + len * 0.302f, c.y - len * 0.045f))
        drawOval(Color.White.copy(alpha = 0.30f), topLeft = Offset(c.x - len * 0.30f, c.y - len * 0.095f), size = Size(len * 0.50f, len * 0.06f))
    }
}

/**
 * Frutiger Eco: a green world, the way the Eco wallpapers show it. A bright sky with a sun and
 * lens flare, a glass skyline on the horizon, wind turbines turning over three rolling hills of
 * grass dotted with daisies, leaves drifting down, pollen glowing in the air and the seven big
 * glass bubbles (dew drops) of the Aero look.
 */
@Composable
fun EcoBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    val turbines = remember {
        listOf(
            Turbine(0.18f, 0.665f, 0.20f, 1.0f, 0.0f),
            Turbine(0.52f, 0.690f, 0.26f, 1.3f, 0.3f),
            Turbine(0.82f, 0.700f, 0.17f, 0.8f, 0.6f),
        )
    }
    val leaves = remember {
        val random = Random(12)
        List(9) {
            Leaf(
                x = random.nextFloat(),
                size = 9f + random.nextFloat() * 9f,
                cycles = 1 + random.nextInt(2),
                phase = random.nextFloat(),
                spin = 1f + random.nextFloat() * 2f,
                green = if (it % 2 == 0) Color(0xFF6CD65A) else Color(0xFF3FB04A),
            )
        }
    }
    val puffs = remember {
        val random = Random(23)
        List(3) { Puff(0.10f + random.nextFloat() * 0.30f, 70f + random.nextFloat() * 60f, random.nextFloat(), 0.20f + random.nextFloat() * 0.12f) }
    }
    val pollen = remember {
        val random = Random(77)
        List(18) { Riser(random.nextFloat(), 2f + random.nextFloat() * 3f, 1 + random.nextInt(2), random.nextFloat()) }
    }
    val daisies = remember {
        val random = Random(5)
        List(46) { Offset(random.nextFloat(), random.nextFloat()) }
    }
    val bubbles = AERO_BUBBLES
    val unitLeaf = remember {
        Path().apply {
            moveTo(0f, -1f)
            quadraticBezierTo(0.75f, -0.2f, 0f, 1f)
            quadraticBezierTo(-0.75f, -0.2f, 0f, -1f)
            close()
        }
    }
    val rayPath = remember { Path() }
    val hillPath = remember { Path() }
    val shape = remember { Path() }
    val animated = LocalBackdropAnimated.current
    val infinite = rememberInfiniteTransition(label = "eco")
    val clock = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(60_000, easing = LinearEasing)),
        label = "ecoClock",
    )
    val bubbleClock = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(240_000, easing = LinearEasing)),
        label = "ecoBubbles",
    )

    // Layer 1, never redrawn: sky, sun, skyline, hills and daisies.
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val sky = if (light) {
            listOf(Color(0xFF3A9BEF), Color(0xFF7CC6F7), Color(0xFFC5ECFA))
        } else {
            listOf(Color(0xFF0A2F66), Color(0xFF135A9E), Color(0xFF2E88B8))
        }
        drawRect(Brush.verticalGradient(0f to tintColour(sky[0], tint), 0.45f to tintColour(sky[1], tint), 0.70f to tintColour(sky[2], tint), 1f to tintColour(sky[2], tint)))
        // The sun in the top right with rays and a lens flare.
        val sun = Offset(w * 0.82f, h * 0.06f)
        drawRect(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.55f), Color.Transparent), center = sun, radius = w * 1.0f))
        val reach = h * 1.0f
        listOf(95f to 0.09f, 112f to 0.06f, 130f to 0.08f, 148f to 0.05f, 165f to 0.07f).forEach { (deg, alpha) ->
            val a0 = Math.toRadians((deg - 4.0))
            val a1 = Math.toRadians((deg + 4.0))
            rayPath.reset()
            rayPath.moveTo(sun.x, sun.y)
            rayPath.lineTo(sun.x + cos(a0).toFloat() * reach, sun.y + sin(a0).toFloat() * reach)
            rayPath.lineTo(sun.x + cos(a1).toFloat() * reach, sun.y + sin(a1).toFloat() * reach)
            rayPath.close()
            drawPath(rayPath, Brush.radialGradient(listOf(Color.White.copy(alpha = alpha), Color.Transparent), center = sun, radius = reach))
        }
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.95f), Color.Transparent), center = sun, radius = w * 0.18f), radius = w * 0.18f, center = sun)
        val toCentre = Offset(w * 0.5f - sun.x, h * 0.40f - sun.y)
        listOf(0.30f to 0.06f, 0.55f to 0.04f, 0.80f to 0.08f).forEach { (at, radius) ->
            val c = Offset(sun.x + toCentre.x * at, sun.y + toCentre.y * at)
            drawCircle(Color(0xFFD8F8FF).copy(alpha = 0.12f), radius = w * radius, center = c)
            drawCircle(Color.White.copy(alpha = 0.20f), radius = w * radius, center = c, style = Stroke(1.5.dp.toPx()))
        }
        // A glass city on the horizon.
        val buildings = Random(17)
        val horizon = h * 0.67f
        var bx = -w * 0.02f
        while (bx < w) {
            val bw = w * (0.03f + buildings.nextFloat() * 0.045f)
            val bh = h * (0.05f + buildings.nextFloat() * 0.14f)
            drawRect(
                Brush.verticalGradient(
                    listOf(Color(0xFFEAF8FF).copy(alpha = 0.55f), Color(0xFF9FD8F5).copy(alpha = 0.25f)),
                    startY = horizon - bh,
                    endY = horizon,
                ),
                topLeft = Offset(bx, horizon - bh),
                size = Size(bw, bh),
            )
            drawRect(Color.White.copy(alpha = 0.40f), topLeft = Offset(bx, horizon - bh), size = Size(bw * 0.16f, bh))
            bx += bw + w * 0.004f
        }
        // Three rolling hills of grass, far to near.
        listOf(
            Triple(0.66f, Color(0xFF8FDB5E), Color(0xFF58C23E)),
            Triple(0.72f, Color(0xFF5FC83F), Color(0xFF34A133)),
            Triple(0.82f, Color(0xFF3DB43A), Color(0xFF1F7F2C)),
        ).forEachIndexed { index, (top, near, far) ->
            hillPath.reset()
            hillPath.moveTo(0f, h)
            val steps = 28
            for (i in 0..steps) {
                val u = i.toFloat() / steps
                hillPath.lineTo(w * u, h * top + sin(2.0 * PI * (u * 0.9 + index * 0.31)).toFloat() * h * 0.018f)
            }
            hillPath.lineTo(w, h)
            hillPath.close()
            drawPath(hillPath, Brush.verticalGradient(listOf(tintColour(near, tint), tintColour(far, tint)), startY = h * top, endY = h))
        }
        // Daisies in the near grass.
        daisies.forEach { d ->
            val c = Offset(d.x * w, h * (0.84f + d.y * 0.15f))
            drawCircle(Color.White.copy(alpha = 0.85f), radius = 2.5.dp.toPx(), center = c)
            drawCircle(Color(0xFFFFD54F), radius = 1.dp.toPx(), center = c)
        }
    }

    // Layer 2: everything that moves.
    Canvas(Modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0.3f
        val tb = if (animated) bubbleClock.value else 0.2f
        val w = size.width
        val h = size.height
        // Clouds drifting across.
        puffs.forEach { cloud ->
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
        // Wind turbines turning.
        turbines.forEach { turbine ->
            val baseX = turbine.x * w
            val baseY = turbine.ground * h
            val height = turbine.height * h
            val hub = Offset(baseX, baseY - height)
            shape.reset()
            shape.moveTo(baseX - 3.dp.toPx(), baseY)
            shape.lineTo(baseX + 3.dp.toPx(), baseY)
            shape.lineTo(baseX + 1.5.dp.toPx(), hub.y)
            shape.lineTo(baseX - 1.5.dp.toPx(), hub.y)
            shape.close()
            drawPath(shape, Color.White.copy(alpha = 0.95f))
            val blade = height * 0.55f
            for (k in 0 until 3) {
                val angle = 2.0 * PI * (t * 6f * turbine.speed + turbine.phase + k / 3.0)
                drawLine(
                    Color.White.copy(alpha = 0.95f),
                    hub,
                    Offset(hub.x + cos(angle).toFloat() * blade, hub.y + sin(angle).toFloat() * blade),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            drawCircle(Color(0xFFE6F2F7), radius = 4.dp.toPx(), center = hub)
        }
        // Leaves drifting down, turning as they fall.
        leaves.forEach { leaf ->
            val fall = -0.05f + ((t * leaf.cycles + leaf.phase) % 1f) * 1.1f
            val cx = w * (leaf.x + sin(2.0 * PI * (t * 2 + leaf.phase)).toFloat() * 0.05f)
            val cy = h * fall
            val s = leaf.size.dp.toPx()
            translate(cx, cy) {
                rotate(degrees = (t * 360f * leaf.spin + leaf.phase * 360f), pivot = Offset.Zero) {
                    scale(s * 0.5f, s, pivot = Offset.Zero) {
                        drawPath(unitLeaf, leaf.green.copy(alpha = 0.92f))
                    }
                    drawLine(Color(0xFFE9FFD0).copy(alpha = 0.7f), Offset(0f, -s), Offset(0f, s), strokeWidth = 1.dp.toPx())
                }
            }
        }
        // Pollen glowing in the sunlight.
        pollen.forEach { p ->
            val rise = 1f - ((t * p.cycles + p.phase) % 1f)
            val c = Offset(w * (p.x + sin(2.0 * PI * (t * 3 + p.phase)).toFloat() * 0.02f), h * rise)
            val r = p.size.dp.toPx()
            drawCircle(Color(0xFFFFF6B0).copy(alpha = 0.16f), radius = r * 3f, center = c)
            drawCircle(Color.White.copy(alpha = 0.7f), radius = r * 0.7f, center = c)
        }
        drawRect(veil)
        drawBubbleField(bubbles, tb, animated)
    }
}
