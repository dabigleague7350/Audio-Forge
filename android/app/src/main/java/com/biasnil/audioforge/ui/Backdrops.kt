package com.biasnil.audioforge.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.imageResource
import com.biasnil.audioforge.R
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private class Fish(val y: Float, val size: Float, val cycles: Int, val phase: Float, val body: Color, val stripe: Color, val leftToRight: Boolean)
private class Strand(val x: Float, val height: Float, val phase: Float, val color: Color)
private class Riser(val x: Float, val size: Float, val cycles: Int, val phase: Float)
private class Turbine(val x: Float, val ground: Float, val height: Float, val speed: Float, val phase: Float)
private class Leaf(val x: Float, val size: Float, val cycles: Int, val phase: Float, val spin: Float, val green: Color)
private class Jelly(val x: Float, val y: Float, val size: Float, val phase: Float, val colour: Color)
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
    BackdropTouchTimer()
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
        List(14) { Riser(random.nextFloat(), 2f + random.nextFloat() * 5f, 1 + random.nextInt(3), random.nextFloat()) }
    }
    val strands = remember {
        val random = Random(8)
        List(9) {
            Strand(
                x = it / 8f * 0.94f + 0.03f,
                height = 0.08f + random.nextFloat() * 0.09f,
                phase = random.nextFloat(),
                color = if (it % 3 == 0) Color(0xFFFF7FA8) else if (it % 3 == 1) Color(0xFF3FD08A) else Color(0xFF9BE04A),
            )
        }
    }
    val jellies = remember {
        listOf(
            Jelly(0.16f, 0.30f, 20f, 0.10f, Color(0xFFFF9BD2)),
            Jelly(0.62f, 0.46f, 28f, 0.55f, Color(0xFFB8A2FF)),
            Jelly(0.86f, 0.24f, 16f, 0.85f, Color(0xFF9FF0FF)),
        )
    }
    val bubbles = AERO_BUBBLES
    val shaft = remember { Path() }
    val shape = remember { Path() }
    val animated = LocalBackdropAnimated.current
    val infinite = if (animated) rememberInfiniteTransition(label = "aqua") else null
    val clock = infinite?.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(MotionTokens.ambientLoopMs, easing = LinearEasing)),
        label = "aquaClock",
    )
    val bubbleClock = infinite?.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(MotionTokens.bubbleLoopMs, easing = LinearEasing)),
        label = "aquaBubbles",
    )

    // Blend the original, textured Aqua artwork with the newer live rays, marine life and tint.
    val oldBackdrop = ImageBitmap.imageResource(R.drawable.bg_aqua)
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawImage(oldBackdrop, dstSize = androidx.compose.ui.unit.IntSize(w.toInt(), h.toInt()))
        drawRect(
            Brush.verticalGradient(
                0f to Color(0xFF52D6EE).copy(alpha = 0.15f),
                0.30f to Color(0xFF19A0D8).copy(alpha = 0.15f),
                0.70f to Color(0xFF0B64B0).copy(alpha = 0.14f),
                1f to Color(0xFF07407F).copy(alpha = 0.16f),
            ),
        )
        // The surface glows above, where the sun is.
        val sun = Offset(w * 0.32f, -h * 0.06f)
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.80f), Color(0xFFC4F6FF).copy(alpha = 0.28f), Color.Transparent), center = sun, radius = w * 0.95f), radius = w * 0.95f, center = sun)
        // A faint rainbow arching through the water.
        val rc = Offset(w * 0.5f, h * 1.0f)
        listOf(0xFFFF6A6A, 0xFFFFA94D, 0xFFFFE066, 0xFF72E27E, 0xFF5CBBFF, 0xFFA08BFF).forEachIndexed { i, argb ->
            val r = w * (0.86f - i * 0.024f)
            drawArc(Color(argb).copy(alpha = 0.11f), startAngle = 198f, sweepAngle = 144f, useCenter = false, topLeft = Offset(rc.x - r, rc.y - r), size = Size(2f * r, 2f * r), style = Stroke(w * 0.024f))
        }
        // Two sandy dunes, the far one in the blue of the distance, the near one warm.
        val sand = listOf(
            listOf(Color(0xFF6FBFD0), Color(0xFF3F8FB0)),
            listOf(Color(0xFFF3DFA2), Color(0xFFC9A468)),
        )
        for (layer in 0 until 2) {
            val dune = Path()
            val steps = 56
            dune.moveTo(0f, h)
            for (i in 0..steps) {
                val u = i / steps.toFloat()
                dune.lineTo(u * w, aquaDune(layer, u) * h)
            }
            dune.lineTo(w, h)
            dune.close()
            drawPath(dune, Brush.verticalGradient(sand[layer], startY = (aquaDune(layer, 0.5f) - 0.04f) * h, endY = h))
            val crest = Path()
            for (i in 0..steps) {
                val u = i / steps.toFloat()
                if (i == 0) crest.moveTo(0f, aquaDune(layer, 0f) * h) else crest.lineTo(u * w, aquaDune(layer, u) * h)
            }
            drawPath(crest, Color.White.copy(alpha = 0.28f), style = Stroke(2.dp.toPx()))
        }
        // Coral on the far dune: fans of branches in pink, orange and violet, and a few round heads.
        val corals = listOf(
            Triple(0.08f, 0xFFFF7FA8, 26f), Triple(0.22f, 0xFFFFA24D, 20f), Triple(0.37f, 0xFFB98BFF, 30f),
            Triple(0.55f, 0xFFFF6F91, 22f), Triple(0.70f, 0xFFFFB347, 28f), Triple(0.88f, 0xFFC084FF, 24f),
        )
        corals.forEach { (x, argb, sz) ->
            val base = Offset(x * w, aquaDune(0, x) * h + 4.dp.toPx())
            val c = Color(argb)
            val len = sz.dp.toPx()
            for (k in -3..3) {
                val angle = k * 0.30f
                val tip = Offset(base.x + sin(angle) * len * 1.1f, base.y - cos(angle) * len * (1f - abs(k) * 0.07f))
                drawLine(c.copy(alpha = 0.92f), base, tip, strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(lerp(c, Color.White, 0.35f), radius = 3.dp.toPx(), center = tip)
            }
        }
        if (tint != null) drawRect(tint.copy(alpha = 0.22f))
        if (!light) drawRect(Color(0xFF021226).copy(alpha = 0.42f))
    }

    // Layer 2: everything that moves.
    Spacer(
        Modifier.fillMaxSize().drawWithCache {
            val w = size.width
            val h = size.height
            val shaftBrush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.20f), Color.Transparent),
                startY = 0f,
                endY = h * 0.92f,
            )
            onDrawBehind {
                val t = clock?.value ?: 0.3f
                val tb = bubbleClock?.value ?: 0.2f
                // Shafts of sunlight from the surface, swaying very slowly.
                for (k in 0 until 6) {
                    val x0 = w * (0.04f + k * 0.18f) + sin(2.0 * PI * (t + k * 0.17f)).toFloat() * w * 0.03f
                    val width = w * (0.05f + (k % 3) * 0.02f)
                    shaft.reset()
                    shaft.moveTo(x0, 0f)
                    shaft.lineTo(x0 + width, 0f)
                    shaft.lineTo(x0 + width * 3.2f + w * 0.12f, h * 0.92f)
                    shaft.lineTo(x0 + w * 0.02f, h * 0.92f)
                    shaft.close()
                    drawPath(shaft, shaftBrush)
                }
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
        // Tropical fish, with fins that flick as they swim.
        fishes.forEach { fish ->
            val u = (fish.phase + t * fish.cycles) % 1f
            val size = fish.size.dp.toPx() * 1.35f
            val span = w + 4f * size
            val dir = if (fish.leftToRight) 1f else -1f
            val x = if (fish.leftToRight) u * span - 2f * size else w + 2f * size - u * span
            val y = fish.y * h + sin(2.0 * PI * (u * 3 + fish.phase)).toFloat() * h * 0.012f
            val flick = sin(2.0 * PI * (t * 24f * fish.cycles + fish.phase)).toFloat()
            drawFish(Offset(x, y), size, dir, fish.body, fish.stripe, flick, shape)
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
        // Jellyfish pulsing slowly upwards and drifting back down, their tentacles trailing.
        jellies.forEach { j ->
            val pulse = 0.5f + 0.5f * sin(2.0 * PI * (t * 20f + j.phase)).toFloat()
            val c = Offset(w * (j.x + sin(2.0 * PI * (t * 2f + j.phase)).toFloat() * 0.03f), h * (j.y + sin(2.0 * PI * (t * 3f + j.phase)).toFloat() * 0.035f))
            val r = j.size.dp.toPx() * (0.92f + 0.12f * pulse)
            // Tentacles first, so the bell covers where they start.
            for (k in -2..2) {
                val sway = sin(2.0 * PI * (t * 10f + j.phase + k * 0.12f)).toFloat() * r * 0.35f
                shape.reset()
                shape.moveTo(c.x + k * r * 0.35f, c.y)
                shape.quadraticBezierTo(c.x + k * r * 0.35f + sway, c.y + r * 1.1f, c.x + k * r * 0.30f - sway * 0.6f, c.y + r * 2.1f)
                drawPath(shape, j.colour.copy(alpha = 0.55f), style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
            }
            shape.reset()
            shape.moveTo(c.x - r, c.y)
            shape.cubicTo(c.x - r, c.y - r * 1.5f, c.x + r, c.y - r * 1.5f, c.x + r, c.y)
            shape.quadraticBezierTo(c.x, c.y + r * 0.35f * (1f - pulse * 0.5f), c.x - r, c.y)
            shape.close()
            drawPath(shape, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.70f), j.colour.copy(alpha = 0.50f)), startY = c.y - r * 1.2f, endY = c.y + r * 0.3f))
            drawOval(Color.White.copy(alpha = 0.55f), topLeft = Offset(c.x - r * 0.45f, c.y - r * 0.95f), size = Size(r * 0.55f, r * 0.22f))
        }
        // Little patches of light, wobbling on the sand the way sunlight does under water.
        risers.take(8).forEach { b ->
            val wob = sin(2.0 * PI * (t * 6f + b.phase)).toFloat()
            val cx = w * (b.x + wob * 0.01f)
            val cy = h * (0.935f + (b.phase - 0.5f) * 0.04f)
            drawOval(Color.White.copy(alpha = 0.10f + 0.08f * (0.5f + 0.5f * wob)), topLeft = Offset(cx - 16.dp.toPx(), cy), size = Size(32.dp.toPx() * (1f + 0.15f * wob), 6.dp.toPx()))
        }
        drawRect(veil)
                drawBubbleField(bubbles, tb, animated)
                BackdropTouch.version
                drawBackdropTouchEffect()
            }
        },
    )
}

/** A tropical fish facing [dir] (1 = right, -1 = left), about 2 * [size] long, its tail swinging with [flick] (-1..1). */
private fun DrawScope.drawFish(c: Offset, size: Float, dir: Float, body: Color, stripe: Color, flick: Float, path: Path) {
    fun p(fx: Float, fy: Float) = Offset(c.x + dir * fx * size, c.y + fy * size)
    val light = lerp(body, Color.White, 0.45f)
    val dark = lerp(body, Color.Black, 0.40f)
    // Tail fin, see-through like a real one.
    path.reset()
    path.moveTo(p(-0.70f, 0f).x, p(-0.70f, 0f).y)
    path.cubicTo(p(-1.1f, -0.15f).x, p(-1.1f, -0.15f).y, p(-1.45f, -0.62f + flick * 0.16f).x, p(-1.45f, -0.62f + flick * 0.16f).y, p(-1.65f, -0.70f + flick * 0.20f).x, p(-1.65f, -0.70f + flick * 0.20f).y)
    path.cubicTo(p(-1.45f, -0.25f).x, p(-1.45f, -0.25f).y, p(-1.45f, 0.25f).x, p(-1.45f, 0.25f).y, p(-1.65f, 0.70f + flick * 0.20f).x, p(-1.65f, 0.70f + flick * 0.20f).y)
    path.cubicTo(p(-1.45f, 0.62f + flick * 0.16f).x, p(-1.45f, 0.62f + flick * 0.16f).y, p(-1.1f, 0.15f).x, p(-1.1f, 0.15f).y, p(-0.70f, 0f).x, p(-0.70f, 0f).y)
    path.close()
    drawPath(path, Brush.horizontalGradient(listOf(body.copy(alpha = 0.25f), body.copy(alpha = 0.80f)), startX = p(-1.65f, 0f).x, endX = p(-0.7f, 0f).x))
    // Dorsal and belly fins.
    path.reset()
    path.moveTo(p(0.35f, -0.58f).x, p(0.35f, -0.58f).y)
    path.cubicTo(p(0.25f, -1.05f).x, p(0.25f, -1.05f).y, p(-0.25f, -1.20f).x, p(-0.25f, -1.20f).y, p(-0.75f, -0.55f).x, p(-0.75f, -0.55f).y)
    path.close()
    drawPath(path, dark.copy(alpha = 0.85f))
    path.reset()
    path.moveTo(p(0.10f, 0.58f).x, p(0.10f, 0.58f).y)
    path.cubicTo(p(0.0f, 0.95f).x, p(0.0f, 0.95f).y, p(-0.35f, 1.0f).x, p(-0.35f, 1.0f).y, p(-0.55f, 0.52f).x, p(-0.55f, 0.52f).y)
    path.close()
    drawPath(path, dark.copy(alpha = 0.70f))
    // The body, pointed at the nose, shaded from a bright back to a darker belly.
    path.reset()
    path.moveTo(p(1.05f, 0.05f).x, p(1.05f, 0.05f).y)
    path.cubicTo(p(0.75f, -0.78f).x, p(0.75f, -0.78f).y, p(-0.35f, -0.85f).x, p(-0.35f, -0.85f).y, p(-0.78f, -0.14f).x, p(-0.78f, -0.14f).y)
    path.lineTo(p(-0.78f, 0.14f).x, p(-0.78f, 0.14f).y)
    path.cubicTo(p(-0.35f, 0.82f).x, p(-0.35f, 0.82f).y, p(0.75f, 0.72f).x, p(0.75f, 0.72f).y, p(1.05f, 0.05f).x, p(1.05f, 0.05f).y)
    path.close()
    drawPath(path, Brush.verticalGradient(listOf(light, body, dark), startY = c.y - size * 0.8f, endY = c.y + size * 0.8f))
    clipPath(path) {
        // Two curved bands across the body, like a butterflyfish.
        drawOval(stripe.copy(alpha = 0.80f), topLeft = Offset(c.x + dir * size * 0.12f - size * 0.10f, c.y - size * 0.9f), size = Size(size * 0.20f, size * 1.8f))
        drawOval(stripe.copy(alpha = 0.55f), topLeft = Offset(c.x - dir * size * 0.55f - size * 0.06f, c.y - size * 0.9f), size = Size(size * 0.12f, size * 1.8f))
        // The sheen along the back.
        drawOval(Color.White.copy(alpha = 0.35f), topLeft = Offset(c.x - size * 0.7f, c.y - size * 0.70f), size = Size(size * 1.5f, size * 0.32f))
    }
    // Gill line, eye with a glint.
    drawArc(Color.Black.copy(alpha = 0.25f), startAngle = if (dir > 0f) -60f else 120f, sweepAngle = 120f, useCenter = false, topLeft = Offset(c.x + dir * size * 0.35f - size * 0.3f, c.y - size * 0.4f), size = Size(size * 0.6f, size * 0.8f), style = Stroke(1.dp.toPx()))
    drawCircle(Color.White, radius = size * 0.13f, center = p(0.68f, -0.14f))
    drawCircle(Color(0xFF101820), radius = size * 0.085f, center = p(0.70f, -0.14f))
    drawCircle(Color.White.copy(alpha = 0.9f), radius = size * 0.025f, center = p(0.67f, -0.18f))
}

/** A dolphin facing right, [len] long, centred on [c] and tilted by [angle] degrees (positive = nose down). */
private fun DrawScope.drawDolphin(c: Offset, len: Float, angle: Float, scratch: Path) {
    fun q(fx: Float, fy: Float) = Offset(c.x + fx * len, c.y + fy * len)
    rotate(angle, pivot = c) {
        val dark = Color(0xFF1F5FB8)
        // Tail flukes.
        scratch.reset()
        scratch.moveTo(q(-0.46f, 0f).x, q(-0.46f, 0f).y)
        scratch.cubicTo(q(-0.55f, -0.05f).x, q(-0.55f, -0.05f).y, q(-0.62f, -0.12f).x, q(-0.62f, -0.12f).y, q(-0.67f, -0.14f).x, q(-0.67f, -0.14f).y)
        scratch.quadraticBezierTo(q(-0.63f, -0.05f).x, q(-0.63f, -0.05f).y, q(-0.59f, 0f).x, q(-0.59f, 0f).y)
        scratch.quadraticBezierTo(q(-0.63f, 0.05f).x, q(-0.63f, 0.05f).y, q(-0.67f, 0.14f).x, q(-0.67f, 0.14f).y)
        scratch.cubicTo(q(-0.62f, 0.12f).x, q(-0.62f, 0.12f).y, q(-0.55f, 0.05f).x, q(-0.55f, 0.05f).y, q(-0.46f, 0f).x, q(-0.46f, 0f).y)
        scratch.close()
        drawPath(scratch, dark)
        // Dorsal fin, swept back.
        scratch.reset()
        scratch.moveTo(q(0.02f, -0.12f).x, q(0.02f, -0.12f).y)
        scratch.cubicTo(q(-0.03f, -0.21f).x, q(-0.03f, -0.21f).y, q(-0.09f, -0.24f).x, q(-0.09f, -0.24f).y, q(-0.16f, -0.25f).x, q(-0.16f, -0.25f).y)
        scratch.cubicTo(q(-0.14f, -0.19f).x, q(-0.14f, -0.19f).y, q(-0.15f, -0.14f).x, q(-0.15f, -0.14f).y, q(-0.18f, -0.10f).x, q(-0.18f, -0.10f).y)
        scratch.close()
        drawPath(scratch, dark)
        // The body: a long curved back, a high forehead, a slim beak and a pale belly.
        scratch.reset()
        scratch.moveTo(q(0.50f, 0.012f).x, q(0.50f, 0.012f).y)
        scratch.cubicTo(q(0.44f, -0.03f).x, q(0.44f, -0.03f).y, q(0.40f, -0.07f).x, q(0.40f, -0.07f).y, q(0.33f, -0.09f).x, q(0.33f, -0.09f).y)
        scratch.cubicTo(q(0.20f, -0.14f).x, q(0.20f, -0.14f).y, q(0.0f, -0.135f).x, q(0.0f, -0.135f).y, q(-0.20f, -0.09f).x, q(-0.20f, -0.09f).y)
        scratch.cubicTo(q(-0.36f, -0.055f).x, q(-0.36f, -0.055f).y, q(-0.44f, -0.02f).x, q(-0.44f, -0.02f).y, q(-0.49f, 0f).x, q(-0.49f, 0f).y)
        scratch.cubicTo(q(-0.44f, 0.03f).x, q(-0.44f, 0.03f).y, q(-0.26f, 0.11f).x, q(-0.26f, 0.11f).y, q(-0.04f, 0.125f).x, q(-0.04f, 0.125f).y)
        scratch.cubicTo(q(0.16f, 0.13f).x, q(0.16f, 0.13f).y, q(0.32f, 0.08f).x, q(0.32f, 0.08f).y, q(0.42f, 0.045f).x, q(0.42f, 0.045f).y)
        scratch.lineTo(q(0.50f, 0.03f).x, q(0.50f, 0.03f).y)
        scratch.close()
        drawPath(
            scratch,
            Brush.verticalGradient(
                0f to Color(0xFF184E9E),
                0.45f to Color(0xFF3F86D8),
                0.72f to Color(0xFFBFDDF7),
                1f to Color(0xFFF2F8FF),
                startY = c.y - len * 0.14f,
                endY = c.y + len * 0.13f,
            ),
        )
        // Flipper.
        scratch.reset()
        scratch.moveTo(q(0.17f, 0.085f).x, q(0.17f, 0.085f).y)
        scratch.quadraticBezierTo(q(0.10f, 0.20f).x, q(0.10f, 0.20f).y, q(0.01f, 0.21f).x, q(0.01f, 0.21f).y)
        scratch.quadraticBezierTo(q(0.07f, 0.13f).x, q(0.07f, 0.13f).y, q(0.09f, 0.10f).x, q(0.09f, 0.10f).y)
        scratch.close()
        drawPath(scratch, Color(0xFF2B6CC4).copy(alpha = 0.95f))
        // Mouth line, eye and the wet shine along the back.
        drawLine(Color(0xFF123A78).copy(alpha = 0.55f), q(0.32f, 0.045f), q(0.49f, 0.028f), strokeWidth = 1.dp.toPx())
        drawCircle(Color.White, radius = len * 0.011f, center = q(0.30f, -0.04f))
        drawCircle(Color(0xFF0B1B33), radius = len * 0.0065f, center = q(0.302f, -0.04f))
        drawOval(Color.White.copy(alpha = 0.38f), topLeft = q(-0.28f, -0.12f), size = Size(len * 0.5f, len * 0.035f))
    }
}

/** Where the top of an Aqua dune is (0..1 of the screen's height) at [u] (0..1 across); layer 0 is the far one. */
private fun aquaDune(layer: Int, u: Float): Float = when (layer) {
    0 -> 0.83f + 0.025f * sin(u * 4.4f + 0.9f) + 0.010f * sin(u * 11f)
    else -> 0.92f + 0.022f * sin(u * 3.0f + 3.5f) + 0.008f * sin(u * 9f + 1f)
}

private class Blade(val x: Float, val length: Float, val phase: Float, val colour: Color)

/** Where the top of an Eco hill is (0..1 of the screen's height) at [u] (0..1 across); layer 0 is the far one. */
private fun ecoHill(layer: Int, u: Float): Float = when (layer) {
    0 -> 0.70f + 0.030f * sin(u * 5.0f + 0.6f) + 0.014f * sin(u * 11f + 1f)
    1 -> 0.79f + 0.035f * sin(u * 4.0f + 2.2f) + 0.014f * sin(u * 9f)
    else -> 0.89f + 0.028f * sin(u * 3.2f + 4f) + 0.010f * sin(u * 8f + 2f)
}

/**
 * Frutiger Eco, redone: a morning in a green valley, all drawn here (no picture). A sky that warms from
 * blue to pale gold with a sun whose rays turn slowly, drifting clouds, three layers of hills in
 * deepening green with wind turbines on the far one, grass that sways in the wind, big fern leaves in the
 * corners, leaves, pollen and dandelion seeds drifting by, and the seven glass dew-drop bubbles. Every
 * finger that touches it grows a seedling (see [drawBackdropTouchEffect]). The sky and hills never change,
 * so they are drawn once; the moving parts read a 60 second clock while drawing, so nothing recomposes.
 */
@Composable
fun EcoBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    BackdropTouchTimer()
    val turbines = remember {
        listOf(
            Turbine(0.16f, 0f, 0.17f, 1.0f, 0.0f),
            Turbine(0.52f, 0f, 0.22f, 1.3f, 0.3f),
            Turbine(0.85f, 0f, 0.15f, 0.8f, 0.6f),
        )
    }
    val leaves = remember {
        val random = Random(12)
        List(6) {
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
    val clouds = remember {
        val random = Random(23)
        List(4) { Puff(0.08f + random.nextFloat() * 0.34f, 60f + random.nextFloat() * 60f, random.nextFloat(), 0.22f + random.nextFloat() * 0.14f) }
    }
    val pollen = remember {
        val random = Random(77)
        List(14) { Riser(random.nextFloat(), 1.8f + random.nextFloat() * 2.6f, 1 + random.nextInt(2), random.nextFloat()) }
    }
    val seeds = remember {
        val random = Random(9)
        List(7) { Riser(random.nextFloat(), 6f + random.nextFloat() * 6f, 1, random.nextFloat()) }
    }
    val blades = remember {
        val random = Random(5)
        val greens = listOf(Color(0xFF3F9D3A), Color(0xFF55B847), Color(0xFF2E8B3E), Color(0xFF6CCB52))
        List(52) { Blade(random.nextFloat(), 34f + random.nextFloat() * 52f, random.nextFloat(), greens[random.nextInt(greens.size)]) }
    }
    val frond = remember {
        Path().apply {
            moveTo(0f, 0f)
            quadraticBezierTo(0.8f, -0.45f, 0f, -1f)
            quadraticBezierTo(-0.8f, -0.45f, 0f, 0f)
            close()
        }
    }
    val unitLeaf = remember {
        Path().apply {
            moveTo(0f, -1f)
            quadraticBezierTo(0.75f, -0.2f, 0f, 1f)
            quadraticBezierTo(-0.75f, -0.2f, 0f, -1f)
            close()
        }
    }
    val shape = remember { Path() }
    val rayPath = remember { Path() }
    val animated = LocalBackdropAnimated.current
    val infinite = if (animated) rememberInfiniteTransition(label = "eco") else null
    val clock = infinite?.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(MotionTokens.ambientLoopMs, easing = LinearEasing)),
        label = "ecoClock",
    )
    val bubbleClock = infinite?.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(MotionTokens.bubbleLoopMs, easing = LinearEasing)),
        label = "ecoBubbles",
    )

    // The original valley artwork supplies the painterly background; the live hills and theme
    // tint are layered on top to retain the newer look's animation and colour-follow behavior.
    val oldBackdrop = ImageBitmap.imageResource(R.drawable.bg_eco)
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawImage(oldBackdrop, dstSize = androidx.compose.ui.unit.IntSize(w.toInt(), h.toInt()))
        drawRect(
            Brush.verticalGradient(
                0f to Color(0xFF1B93D6).copy(alpha = 0.14f),
                0.45f to Color(0xFF6FD0E6).copy(alpha = 0.14f),
                0.72f to Color(0xFFCFF2C9).copy(alpha = 0.12f),
                1f to Color(0xFFF3F7B8).copy(alpha = 0.14f),
            ),
        )
        val sun = Offset(w * 0.78f, h * 0.17f)
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.95f), Color(0xFFFFF4B0).copy(alpha = 0.55f), Color.Transparent), center = sun, radius = w * 0.55f), radius = w * 0.55f, center = sun)
        drawCircle(Color.White, radius = 26.dp.toPx(), center = sun)
        val hillColours = listOf(
            listOf(Color(0xFF8ED36F), Color(0xFF5DB85A)),
            listOf(Color(0xFF58B94B), Color(0xFF2F9347)),
            listOf(Color(0xFF3AA043), Color(0xFF1C6B34)),
        )
        for (layer in 0 until 3) {
            val hill = Path()
            val steps = 56
            hill.moveTo(0f, h)
            for (i in 0..steps) {
                val u = i / steps.toFloat()
                hill.lineTo(u * w, ecoHill(layer, u) * h)
            }
            hill.lineTo(w, h)
            hill.close()
            drawPath(hill, Brush.verticalGradient(hillColours[layer], startY = (ecoHill(layer, 0.5f) - 0.06f) * h, endY = h))
            // A soft light along the crest of each hill.
            val crest = Path()
            for (i in 0..steps) {
                val u = i / steps.toFloat()
                if (i == 0) crest.moveTo(0f, ecoHill(layer, 0f) * h) else crest.lineTo(u * w, ecoHill(layer, u) * h)
            }
            drawPath(crest, Color.White.copy(alpha = 0.22f), style = Stroke(2.dp.toPx()))
        }
        if (tint != null) drawRect(tint.copy(alpha = 0.22f))
        if (!light) drawRect(Color(0xFF020F1C).copy(alpha = 0.45f))
    }

    // Layer 2: everything that moves.
    Spacer(
        Modifier.fillMaxSize().drawWithCache {
            val w = size.width
            val h = size.height
            val unitCloudBrush = Brush.radialGradient(
                listOf(Color.White, Color.Transparent),
                center = Offset.Zero,
                radius = 1f,
            )
            onDrawBehind {
                val t = clock?.value ?: 0.3f
                val tb = bubbleClock?.value ?: 0.2f
        val sun = Offset(w * 0.78f, h * 0.17f)
        // The sun's rays, turning very slowly.
        rotate(degrees = t * 60f, pivot = sun) {
            for (k in 0 until 9) {
                val a0 = (k * 40f) * (PI / 180f).toFloat()
                val a1 = (k * 40f + 13f) * (PI / 180f).toFloat()
                val reach = h * 1.1f
                rayPath.reset()
                rayPath.moveTo(sun.x, sun.y)
                rayPath.lineTo(sun.x + cos(a0) * reach, sun.y + sin(a0) * reach)
                rayPath.lineTo(sun.x + cos(a1) * reach, sun.y + sin(a1) * reach)
                rayPath.close()
                drawPath(rayPath, Color(0xFFFFF8C8).copy(alpha = 0.10f))
            }
        }
        // Clouds drifting across.
        clouds.forEach { cloud ->
            val r = cloud.size.dp.toPx()
            val x = ((cloud.phase + t) % 1f) * (w + 2f * r) - r
            val y = cloud.y * h
            arrayOf(
                Triple(x - r * 0.7f, y + r * 0.1f, r * 0.75f),
                Triple(x, y, r),
                Triple(x + r * 0.8f, y + r * 0.15f, r * 0.7f),
            ).forEach { (px, py, pr) ->
                translate(px, py) {
                    scale(pr, pr, pivot = Offset.Zero) {
                        drawCircle(unitCloudBrush, radius = 1f, center = Offset.Zero, alpha = cloud.alpha)
                    }
                }
            }
        }
        // Wind turbines turning on the far hill.
        turbines.forEach { turbine ->
            val baseX = turbine.x * w
            val baseY = ecoHill(0, turbine.x) * h + 3.dp.toPx()
            val height = turbine.height * h
            val hub = Offset(baseX, baseY - height)
            shape.reset()
            shape.moveTo(baseX - 3.dp.toPx(), baseY)
            shape.lineTo(baseX + 3.dp.toPx(), baseY)
            shape.lineTo(baseX + 1.5.dp.toPx(), hub.y)
            shape.lineTo(baseX - 1.5.dp.toPx(), hub.y)
            shape.close()
            drawPath(shape, Color.White.copy(alpha = 0.9f))
            val blade = height * 0.55f
            for (k in 0 until 3) {
                val angle = 2.0 * PI * (t * 6f * turbine.speed + turbine.phase + k / 3.0)
                val dx = cos(angle).toFloat()
                val dy = sin(angle).toFloat()
                shape.reset()
                shape.moveTo(hub.x - dy * 3.5.dp.toPx(), hub.y + dx * 3.5.dp.toPx())
                shape.lineTo(hub.x + dx * blade, hub.y + dy * blade)
                shape.lineTo(hub.x + dy * 1.2.dp.toPx(), hub.y - dx * 1.2.dp.toPx())
                shape.close()
                drawPath(shape, Color(0xFFF4FAFF).copy(alpha = 0.95f))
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
                        drawPath(unitLeaf, Brush.verticalGradient(listOf(lerp(leaf.green, Color.White, 0.40f), leaf.green, lerp(leaf.green, Color.Black, 0.35f)), startY = -1f, endY = 1f), alpha = 0.95f)
                    }
                    drawLine(Color(0xFFE9FFD0).copy(alpha = 0.7f), Offset(0f, -s), Offset(0f, s), strokeWidth = 1.dp.toPx())
                }
            }
        }
        // Pollen glowing in the sunlight, and dandelion seeds drifting sideways with their tiny parasols.
        pollen.forEach { p ->
            val rise = 1f - ((t * p.cycles + p.phase) % 1f)
            val c = Offset(w * (p.x + sin(2.0 * PI * (t * 3 + p.phase)).toFloat() * 0.02f), h * rise)
            val r = p.size.dp.toPx()
            drawCircle(Color(0xFFFFF6B0).copy(alpha = 0.16f), radius = r * 3f, center = c)
            drawCircle(Color.White.copy(alpha = 0.7f), radius = r * 0.7f, center = c)
        }
        seeds.forEach { sd ->
            val u = (t * 2f * sd.cycles + sd.phase) % 1f
            val c = Offset(w * (u * 1.2f - 0.1f), h * (0.45f + sd.x * 0.3f) + sin(2.0 * PI * (u * 3 + sd.phase)).toFloat() * 14.dp.toPx())
            val r = sd.size.dp.toPx()
            val a = sin(PI * u).toFloat()
            drawLine(Color.White.copy(alpha = 0.8f * a), c, Offset(c.x - r * 0.4f, c.y + r), strokeWidth = 1.dp.toPx())
            for (k in -2..2) {
                drawLine(Color.White.copy(alpha = 0.75f * a), c, Offset(c.x + k * r * 0.35f, c.y - r * 0.55f), strokeWidth = 0.8.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        // Grass in the foreground, leaning one way and the other in the wind.
        blades.forEach { b ->
            val baseX = b.x * w
            val baseY = ecoHill(2, b.x) * h + 6.dp.toPx()
            val len = b.length.dp.toPx()
            val lean = (0.35f * sin(2.0 * PI * (t * 20f + b.phase)).toFloat() + 0.18f) * len * 0.5f
            drawLine(b.colour, Offset(baseX, baseY), Offset(baseX + lean, baseY - len), strokeWidth = 3.2.dp.toPx(), cap = StrokeCap.Round)
        }
        // Big fern leaves from the two bottom corners, swaying a little.
        for (corner in 0 until 2) {
            val cx = if (corner == 0) -6.dp.toPx() else w + 6.dp.toPx()
            val dir = if (corner == 0) 1f else -1f
            for (k in 0 until 5) {
                val sway = 4f * sin(2.0 * PI * (t * 10f + k * 0.13f + corner * 0.4f)).toFloat()
                val deg = dir * (18f + k * 17f) + sway
                val colour = lerp(Color(0xFF2E8B3E), Color(0xFF6CCB52), k / 5f)
                translate(cx, h + 4.dp.toPx()) {
                    rotate(degrees = deg, pivot = Offset.Zero) {
                        scale(34.dp.toPx() - k * 2.dp.toPx(), (120f + k * 14f).dp.toPx(), pivot = Offset.Zero) {
                            drawPath(frond, colour.copy(alpha = 0.95f))
                        }
                    }
                }
            }
        }
        drawRect(veil)
                drawBubbleField(AERO_BUBBLES, tb, animated)
                BackdropTouch.version
                drawBackdropTouchEffect()
            }
        },
    )
}
