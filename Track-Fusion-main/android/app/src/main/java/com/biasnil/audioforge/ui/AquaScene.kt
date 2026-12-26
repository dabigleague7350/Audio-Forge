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
 * Frutiger Aqua, redesigned: a reef lagoon.
 *
 * Day ([light] = true): a bright turquoise lagoon, sun-lit sand, caustic light webs rippling across the water.
 * Deep ([light] = false): the same reef further down, deep blue and teal with glowing jellyfish.
 *
 * Far to near: the light from the surface, a manta ray gliding in the haze, a rock arch, three layers of kelp,
 * coral fans and a starfish on the sand, a sea turtle crossing, a school of small fish that swims as one, jellyfish
 * and drifting plankton -- plus the glass bubbles. Touch scatters the school, startles the turtle and makes the
 * jellyfish pulse. The water, sand and coral never change, so they are drawn once.
 */
private class Kelp(val x: Float, val height: Float, val phase: Float, val layer: Int, val colour: Color)
private class Coral(val x: Float, val size: Float, val kind: Int, val colour: Color)
private class Medusa(val x: Float, val y: Float, val size: Float, val phase: Float, val colour: Color)

@Composable
fun AquaScene(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    BackdropTouchTimer()
    val animated = LocalBackdropAnimated.current
    val (clock, bubbleClock) = rememberSceneClocks("aquaScene")
    val kelp = remember(light) {
        val random = Random(17)
        val greens = if (light) listOf(Color(0xFF2FBF71), Color(0xFF7ED957), Color(0xFF16A085)) else listOf(Color(0xFF138A72), Color(0xFF1FA67A), Color(0xFF0E6E6A))
        List(18) {
            val layer = it % 3
            Kelp(random.nextFloat() * 1.06f - 0.03f, 0.16f + random.nextFloat() * 0.16f - layer * 0.025f, random.nextFloat(), layer, greens[random.nextInt(greens.size)])
        }
    }
    val corals = remember {
        val random = Random(5)
        val palette = listOf(Color(0xFFFF7BA9), Color(0xFFFF9B54), Color(0xFFB07CFF), Color(0xFFFFD166), Color(0xFFFF5E7A))
        List(9) { Coral(0.04f + it * 0.115f + random.nextFloat() * 0.04f, 0.5f + random.nextFloat() * 0.7f, it % 3, palette[random.nextInt(palette.size)]) }
    }
    val medusae = remember(light) {
        val glow = if (light) listOf(Color(0xFFFF9BD2), Color(0xFFB8A2FF), Color(0xFF9FF0FF)) else listOf(Color(0xFF7DF9FF), Color(0xFFC08BFF), Color(0xFF6EFFC8))
        listOf(
            Medusa(0.14f, 0.30f, 20f, 0.10f, glow[0]),
            Medusa(0.64f, 0.44f, 28f, 0.55f, glow[1]),
            Medusa(0.88f, 0.22f, 16f, 0.85f, glow[2]),
        )
    }
    val plankton = remember {
        val random = Random(77)
        List(40) { Mote(random.nextFloat(), random.nextFloat(), 0.6f + random.nextFloat() * 1.6f, 1 + random.nextInt(3), random.nextFloat()) }
    }
    val path = remember { Path() }

    // Layer 1, never redrawn: the water, the light from the surface, the arch, the sand and the coral.
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val top: Color
        val mid: Color
        val deep: Color
        if (light) {
            top = Color(0xFF8CF3EA); mid = Color(0xFF33C6DC); deep = Color(0xFF1593C9)
        } else {
            top = Color(0xFF1596BC); mid = Color(0xFF0B5E98); deep = Color(0xFF05234F)
        }
        drawRect(Brush.verticalGradient(0f to top, 0.42f to mid, 1f to deep))
        val sun = Offset(w * 0.30f, -h * 0.05f)
        drawCircle(
            Brush.radialGradient(listOf(Color.White.copy(alpha = if (light) 0.85f else 0.45f), Color(0xFFC4F6FF).copy(alpha = 0.22f), Color.Transparent), center = sun, radius = w * 1.0f),
            radius = w * 1.0f,
            center = sun,
        )
        // A rock arch far away in the haze.
        val haze = mix(mid, Color.White, if (light) 0.35f else 0.10f)
        path.reset()
        path.moveTo(w * 0.52f, h * 0.90f)
        path.lineTo(w * 0.54f, h * 0.62f)
        path.cubicTo(w * 0.60f, h * 0.50f, w * 0.78f, h * 0.50f, w * 0.84f, h * 0.64f)
        path.lineTo(w * 0.88f, h * 0.90f)
        path.lineTo(w * 0.80f, h * 0.90f)
        path.lineTo(w * 0.78f, h * 0.68f)
        path.cubicTo(w * 0.74f, h * 0.60f, w * 0.64f, h * 0.60f, w * 0.60f, h * 0.68f)
        path.lineTo(w * 0.60f, h * 0.90f)
        path.close()
        drawPath(path, haze.copy(alpha = 0.55f))
        // Sand: two dunes, the far one hazy.
        for (layer in 0..1) {
            val base = h * (0.885f + layer * 0.035f)
            path.reset()
            path.moveTo(0f, h)
            path.lineTo(0f, base)
            var x = 0f
            while (x <= w + 8f) {
                val u = x / w
                val y = base + sin(u * 6.0 + layer * 2.0).toFloat() * h * 0.012f + sin(u * 13.0 + layer).toFloat() * h * 0.004f
                path.lineTo(x, y)
                x += 8f
            }
            path.lineTo(w, h)
            path.close()
            val sandTop = if (light) Color(0xFFFFEFC2) else Color(0xFF8C8B72)
            val sandBottom = if (light) Color(0xFFE7C987) else Color(0xFF4F5B55)
            val far = layer == 0
            drawPath(path, Brush.verticalGradient(listOf(if (far) mix(sandTop, mid, 0.35f) else sandTop, if (far) mix(sandBottom, deep, 0.30f) else sandBottom), startY = base, endY = h))
        }
        // Coral fans and brain coral on the sand.
        corals.forEach { c ->
            val cx = c.x * w
            val cy = h * 0.925f
            val r = 22.dp.toPx() * c.size
            when (c.kind) {
                0 -> for (k in -3..3) { // a fan
                    val a = k * 0.30f
                    drawLine(
                        c.colour.copy(alpha = 0.9f),
                        Offset(cx, cy),
                        Offset(cx + sin(a) * r, cy - cos(a) * r),
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawCircle(c.colour, radius = 3.2.dp.toPx(), center = Offset(cx + sin(a) * r, cy - cos(a) * r))
                }
                1 -> { // brain coral
                    drawCircle(c.colour.copy(alpha = 0.95f), radius = r * 0.62f, center = Offset(cx, cy - r * 0.2f))
                    for (k in 0..3) drawCircle(Color.White.copy(alpha = 0.22f), radius = r * (0.52f - k * 0.12f), center = Offset(cx, cy - r * 0.2f), style = Stroke(1.6.dp.toPx()))
                }
                else -> for (k in 0..4) { // tube coral
                    val tx = cx + (k - 2) * r * 0.26f
                    val th = r * (0.7f + (k % 3) * 0.25f)
                    drawRoundRect(c.colour, topLeft = Offset(tx - 3.dp.toPx(), cy - th), size = Size(6.dp.toPx(), th), cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
                    drawCircle(Color.White.copy(alpha = 0.55f), radius = 2.2.dp.toPx(), center = Offset(tx, cy - th))
                }
            }
        }
        // A starfish.
        run {
            val c = Offset(w * 0.40f, h * 0.955f)
            val r = 11.dp.toPx()
            path.reset()
            for (i in 0 until 10) {
                val a = -PI / 2 + i * PI / 5
                val rr = if (i % 2 == 0) r else r * 0.45f
                val px = c.x + cos(a).toFloat() * rr
                val py = c.y + sin(a).toFloat() * rr
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            drawPath(path, Color(0xFFFF8A5B))
            drawCircle(Color.White.copy(alpha = 0.4f), radius = r * 0.18f, center = c)
        }
        if (tint != null) drawRect(tint.copy(alpha = 0.20f))
    }

    // Layer 2: everything that moves.
    Canvas(Modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0.3f
        val tb = if (animated) bubbleClock.value else 0.2f
        val w = size.width
        val h = size.height
        val now = sceneNow()
        BackdropTouch.version
        val life = lifeCount(1, 2)

        // Shafts of light from the surface.
        for (k in 0 until 5) {
            val x0 = w * (0.05f + k * 0.21f) + wv(t, 1f, k * 0.17f) * w * 0.03f
            val width = w * (0.05f + (k % 3) * 0.02f)
            path.reset()
            path.moveTo(x0, 0f)
            path.lineTo(x0 + width, 0f)
            path.lineTo(x0 + width * 3.2f + w * 0.12f, h * 0.9f)
            path.lineTo(x0 + w * 0.02f, h * 0.9f)
            path.close()
            drawPath(path, Brush.verticalGradient(listOf(Color.White.copy(alpha = if (light) 0.26f else 0.16f), Color.Transparent), startY = 0f, endY = h * 0.9f))
        }
        // Caustics: webs of light rippling across the water.
        for (k in 0 until 7) {
            path.reset()
            val y0 = h * (0.06f + k * 0.075f)
            var x = -10f
            var first = true
            while (x <= w + 10f) {
                val y = y0 + wv(t, 2f, x / w * 1.5f + k * 0.13f) * h * 0.012f + wv(t, 3f, x / w * 3f + k * 0.31f) * h * 0.006f
                if (first) { path.moveTo(x, y); first = false } else path.lineTo(x, y)
                x += 14f
            }
            drawPath(path, Color.White.copy(alpha = if (light) 0.16f else 0.08f), style = Stroke(1.6.dp.toPx()))
        }
        // Plankton drifting up.
        if (life > 0) plankton.take(if (life == 1) 22 else 40).forEach { m ->
            val y = h * (1f - fract(m.y + t * m.cycles * 0.5f))
            val x = w * (m.x + wv(t, 2f, m.phase) * 0.02f)
            drawCircle(Color.White.copy(alpha = 0.32f + 0.2f * wv(t, 6f, m.phase)), radius = m.size.dp.toPx() * 0.7f, center = Offset(x, y))
        }

        // A manta ray gliding far off in the haze.
        run {
            val u = (t + 0.15f) % 1f
            val span = w * 0.42f
            val x = -span + (w + 2f * span) * u
            val y = h * 0.34f + wv(u, 1f, 0f) * h * 0.03f
            val flap = wv(t, 8f, 0f) * span * 0.05f
            val body = mix(if (light) Color(0xFF2B7EA8) else Color(0xFF0B3C64), Color.White, 0.12f).copy(alpha = 0.55f)
            path.reset()
            path.moveTo(x + span * 0.5f, y)
            path.cubicTo(x + span * 0.2f, y - span * 0.28f - flap, x - span * 0.15f, y - span * 0.22f - flap, x - span * 0.38f, y - span * 0.04f)
            path.quadraticBezierTo(x - span * 0.1f, y + span * 0.04f, x - span * 0.5f, y + span * 0.05f)
            path.quadraticBezierTo(x - span * 0.05f, y + span * 0.12f, x - span * 0.38f, y + span * 0.26f + flap)
            path.cubicTo(x - span * 0.1f, y + span * 0.2f + flap, x + span * 0.22f, y + span * 0.22f + flap, x + span * 0.5f, y)
            path.close()
            drawPath(path, body)
        }

        // Kelp: far, middle and near layers, swaying out of step.
        for (layer in 0..2) {
            kelp.filter { it.layer == layer }.forEach { k ->
                val base = h * (0.94f - layer * 0.012f)
                val height = k.height * h * (1f + layer * 0.12f)
                val sway = wv(t, 2f, k.phase) * w * 0.028f * (1f + layer * 0.2f) + shy(Offset(k.x * w, base - height * 0.6f), 28.dp.toPx(), now).x * 0.4f
                path.reset()
                path.moveTo(k.x * w, base)
                path.cubicTo(k.x * w + sway * 0.4f, base - height * 0.35f, k.x * w - sway * 0.8f, base - height * 0.7f, k.x * w + sway, base - height)
                val fade = 0.45f + layer * 0.25f
                drawPath(path, k.colour.copy(alpha = fade), style = Stroke((4f + layer * 2f).dp.toPx(), cap = StrokeCap.Round))
            }
        }

        // The school: nine small fish, one swarm sharing a path, each a little out of step.
        if (life > 0) {
            val leaderU = (t * 1f + 0.35f) % 1f
            val span = w * 1.5f
            val count = if (life == 1) 6 else 9
            for (i in 0 until count) {
                val lag = i * 0.012f
                val u = ((leaderU - lag) % 1f + 1f) % 1f
                val base = Offset(-w * 0.25f + span * u + (i % 3) * 14.dp.toPx(), h * 0.56f + wv(u, 3f, 0f) * h * 0.05f + ((i / 3) - 1) * 18.dp.toPx())
                val push = shy(base, 30.dp.toPx(), now)
                val c = base + push
                val fish = if (i % 4 == 0) Color(0xFFFFD23F) else if (i % 4 == 1) Color(0xFFFF8A2B) else Color(0xFF3DA5FF)
                sceneFish(c, 9.dp.toPx(), 1f, fish, fish.copy(alpha = 0.8f), wv(t, 40f, i * 0.1f), path)
            }
        }

        // A sea turtle crossing the other way, unhurried; it paddles harder when startled.
        if (life > 0) run {
            val u = 1f - (t + 0.6f) % 1f
            val len = 54.dp.toPx()
            val base = Offset(-len + (w + 2f * len) * u, h * 0.72f + wv(u, 2f, 0f) * h * 0.02f)
            val c = base + shy(base, len * 0.5f, now)
            val paddle = wv(t, 18f, 0f) * 0.35f * (1f + 1.5f * touchFresh(now))
            val shell = if (light) Color(0xFF3FAE6A) else Color(0xFF2B8F6E)
            // Flippers.
            for (side in intArrayOf(-1, 1)) {
                rotate(degrees = (side * 28f + paddle * 40f * side), pivot = Offset(c.x - len * 0.2f, c.y)) {
                    drawOval(shell.copy(alpha = 0.9f), topLeft = Offset(c.x - len * 0.55f, c.y - 6.dp.toPx() + side * 12.dp.toPx()), size = Size(len * 0.55f, 9.dp.toPx()))
                }
            }
            drawOval(shell, topLeft = Offset(c.x - len * 0.55f, c.y - 17.dp.toPx()), size = Size(len * 1.0f, 34.dp.toPx()))
            drawOval(Color.White.copy(alpha = 0.22f), topLeft = Offset(c.x - len * 0.4f, c.y - 13.dp.toPx()), size = Size(len * 0.7f, 10.dp.toPx()))
            drawCircle(mix(shell, Color(0xFFE8D27A), 0.5f), radius = 8.dp.toPx(), center = Offset(c.x + len * 0.58f, c.y - 2.dp.toPx()))
            drawCircle(Color(0xFF10202E), radius = 1.6.dp.toPx(), center = Offset(c.x + len * 0.62f, c.y - 4.dp.toPx()))
        }

        // Jellyfish pulsing slowly up and drifting back down, tentacles trailing. They pulse faster when touched.
        if (life > 0) medusae.take(if (life == 1) 2 else 3).forEach { j ->
            val base = Offset(w * (j.x + wv(t, 2f, j.phase) * 0.03f), h * (j.y + wv(t, 3f, j.phase) * 0.035f))
            val excite = nearTouch(base, j.size.dp.toPx(), now)
            val pulse = 0.5f + 0.5f * wv(t, 20f + excite * 20f, j.phase)
            val r = j.size.dp.toPx() * (0.92f + 0.14f * pulse)
            for (k in -2..2) {
                val sway = wv(t, 10f, j.phase + k * 0.12f) * r * 0.35f
                path.reset()
                path.moveTo(base.x + k * r * 0.35f, base.y)
                path.quadraticBezierTo(base.x + k * r * 0.35f + sway, base.y + r * 1.1f, base.x + k * r * 0.30f - sway * 0.6f, base.y + r * 2.1f)
                drawPath(path, j.colour.copy(alpha = 0.55f), style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
            }
            drawCircle(Brush.radialGradient(listOf(j.colour.copy(alpha = if (light) 0.25f else 0.45f), Color.Transparent), center = base, radius = r * 2.4f), radius = r * 2.4f, center = base)
            path.reset()
            path.moveTo(base.x - r, base.y)
            path.cubicTo(base.x - r, base.y - r * 1.5f, base.x + r, base.y - r * 1.5f, base.x + r, base.y)
            path.quadraticBezierTo(base.x, base.y + r * 0.35f * (1f - pulse * 0.5f), base.x - r, base.y)
            path.close()
            drawPath(path, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.70f), j.colour.copy(alpha = 0.55f)), startY = base.y - r * 1.2f, endY = base.y + r * 0.3f))
            drawOval(Color.White.copy(alpha = 0.55f), topLeft = Offset(base.x - r * 0.45f, base.y - r * 0.95f), size = Size(r * 0.55f, r * 0.22f))
        }

        // Light on the sand.
        for (k in 0 until 6) {
            val wob = wv(t, 6f, k * 0.17f)
            val cx = w * (0.08f + k * 0.17f + wob * 0.01f)
            drawOval(Color.White.copy(alpha = 0.10f + 0.07f * (0.5f + 0.5f * wob)), topLeft = Offset(cx - 16.dp.toPx(), h * 0.955f), size = Size(32.dp.toPx() * (1f + 0.15f * wob), 6.dp.toPx()))
        }

        if (!light) drawRect(Color(0xFF021226).copy(alpha = 0.30f))
        drawRect(veil)
        drawBubbleField(AERO_BUBBLES, tb, animated)
        drawBackdropTouchEffect()
    }
}
