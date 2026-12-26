package com.biasnil.audioforge.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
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
 * Metro, redesigned: flat paper-cut colour. Pastel by day, ink-blue and neon by night -- no gloss, no glass.
 *
 * A big flat sun turns its rays (a moon and stars at night), three paper hills, capsule clouds drift, chevron
 * birds fly, a row of flowers sways along the bottom and "live tiles" hang in the sky and flip over one after
 * another, like a Start screen. Touch makes the tiles near your finger flip at once, sends the birds off and
 * opens the flowers a little wider.
 */
private class LiveTile(val x: Float, val y: Float, val size: Float, val colour: Color, val glyph: Int, val cycles: Int, val phase: Float)

@Composable
fun MetroScene(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    BackdropTouchTimer()
    val animated = LocalBackdropAnimated.current
    val (clock, _) = rememberSceneClocks("metro2")
    val path = remember { Path() }
    val neon = Color(0xFF2DB7FF)
    val pink = Color(0xFFE8368F)
    val lime = Color(0xFF9BE03A)
    val amber = Color(0xFFFFB02E)
    val tiles = remember {
        listOf(
            LiveTile(0.10f, 0.12f, 56f, Color(0xFFE8368F), 0, 1, 0.00f),
            LiveTile(0.30f, 0.24f, 44f, Color(0xFF2DB7FF), 1, 1, 0.20f),
            LiveTile(0.52f, 0.10f, 64f, Color(0xFF9BE03A), 2, 1, 0.40f),
            LiveTile(0.76f, 0.22f, 50f, Color(0xFFFFB02E), 0, 1, 0.60f),
            LiveTile(0.90f, 0.09f, 40f, Color(0xFF8E5BFF), 1, 1, 0.80f),
            LiveTile(0.64f, 0.36f, 36f, Color(0xFF1FD3A8), 2, 1, 0.10f),
        )
    }
    val clouds = remember {
        val random = Random(6)
        List(4) { Mote(random.nextFloat(), 0.08f + random.nextFloat() * 0.34f, 70f + random.nextFloat() * 70f, 1, random.nextFloat()) }
    }
    val birds = remember {
        val random = Random(14)
        List(5) { Mote(random.nextFloat(), 0.20f + random.nextFloat() * 0.25f, 7f + random.nextFloat() * 5f, 1 + it % 2, random.nextFloat()) }
    }
    val stars = remember {
        val random = Random(44)
        List(34) { Mote(random.nextFloat(), random.nextFloat() * 0.5f, 0.8f + random.nextFloat() * 1.8f, 1 + random.nextInt(4), random.nextFloat()) }
    }
    val flowers = remember {
        val random = Random(9)
        val palette = listOf(pink, amber, neon, lime, Color(0xFF8E5BFF))
        List(11) { Mote(0.03f + it * 0.094f + random.nextFloat() * 0.02f, 0.06f + random.nextFloat() * 0.05f, 9f + random.nextFloat() * 6f, it % palette.size, random.nextFloat()) } to palette
    }

    val layered = LocalSceneLayered.current
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val skyTop = if (light) Color(0xFFBDE7FF) else Color(0xFF0A0E2A)
        val skyBottom = if (light) Color(0xFFFFF1CF) else Color(0xFF241A5A)
        if (!layered) drawRect(Brush.verticalGradient(listOf(skyTop, skyBottom)))
        if (tint != null) drawRect(tint.copy(alpha = 0.16f))
        // Three paper hills, each with a thin darker lip underneath, like cut card stacked up.
        val hillColours = if (light) listOf(Color(0xFFBFE6A0), Color(0xFF8FD08A), Color(0xFF5DB872)) else listOf(Color(0xFF1B2A6B), Color(0xFF14205A), Color(0xFF0C1646))
        for (layer in 0..2) {
            val base = h * (0.70f + layer * 0.075f)
            path.reset()
            path.moveTo(0f, h)
            path.lineTo(0f, base)
            var x = 0f
            while (x <= w + 8f) {
                val u = x / w
                path.lineTo(x, base + sin(u * (3.0 + layer) * PI + layer * 1.3).toFloat() * h * (0.04f - layer * 0.008f))
                x += 8f
            }
            path.lineTo(w, h)
            path.close()
            drawPath(path, hillColours[layer])
            drawPath(path, Color.Black.copy(alpha = 0.10f), style = Stroke(2.dp.toPx()))
        }
    }

    Canvas(Modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0.3f
        val w = size.width
        val h = size.height
        val now = sceneNow()
        BackdropTouch.version
        val life = lifeCount(1, 2)

        // The sun, turning its rays, or the moon and its stars.
        val sun = Offset(w * 0.80f, h * 0.17f)
        if (light) {
            val r = w * 0.09f
            for (k in 0 until 12) {
                val a = 2.0 * PI * (k / 12.0 + t)
                val tip1 = Offset(sun.x + cos(a - 0.09).toFloat() * r * 2.0f, sun.y + sin(a - 0.09).toFloat() * r * 2.0f)
                val tip2 = Offset(sun.x + cos(a + 0.09).toFloat() * r * 2.0f, sun.y + sin(a + 0.09).toFloat() * r * 2.0f)
                path.reset()
                path.moveTo(sun.x + cos(a).toFloat() * r * 1.2f, sun.y + sin(a).toFloat() * r * 1.2f)
                path.lineTo(tip1.x, tip1.y)
                path.lineTo(tip2.x, tip2.y)
                path.close()
                drawPath(path, Color(0xFFFFC93C).copy(alpha = 0.75f))
            }
            drawCircle(Color(0xFFFFB02E), radius = r, center = sun)
            drawCircle(Color(0xFFFFD25E), radius = r * 0.72f, center = sun)
        } else {
            val r = w * 0.075f
            drawCircle(Color(0xFFF4F1D8), radius = r, center = sun)
            drawCircle(Color(0xFF0A0E2A), radius = r * 0.86f, center = Offset(sun.x + r * 0.42f, sun.y - r * 0.12f))
            stars.take(if (life == 0) 12 else 34).forEach { s ->
                val a = 0.35f + 0.65f * (0.5f + 0.5f * wv(t, s.cycles.toFloat() * 2f, s.phase))
                drawCircle(Color.White.copy(alpha = a), radius = s.size.dp.toPx() * 0.8f, center = Offset(w * s.x, h * s.y))
            }
        }

        // Capsule clouds drifting across.
        val cloud = if (light) Color.White.copy(alpha = 0.92f) else Color(0xFF3A3F86).copy(alpha = 0.85f)
        clouds.take(if (life == 2) 4 else if (life == 1) 3 else 2).forEach { c ->
            val u = fract(c.x + t * 0.5f)
            val x = -c.size * 2f + (w + c.size * 4f) * u
            val y = h * c.y
            val s = c.size.dp.toPx()
            drawRoundRect(cloud, topLeft = Offset(x, y), size = Size(s, s * 0.26f), cornerRadius = CornerRadius(s * 0.13f))
            drawRoundRect(cloud, topLeft = Offset(x + s * 0.18f, y - s * 0.13f), size = Size(s * 0.5f, s * 0.26f), cornerRadius = CornerRadius(s * 0.13f))
        }

        // Live tiles: they hang in the sky and flip over one after another; a touch flips the ones nearby at once.
        tiles.take(if (life == 0) 3 else if (life == 1) 4 else 6).forEach { tile ->
            val c = Offset(w * tile.x, h * tile.y + wv(t, 2f, tile.phase) * h * 0.008f)
            val s = tile.size.dp.toPx()
            val near = nearTouch(c, s, now)
            // Flips for a short moment once every loop, a few at a time.
            val k = fract(t * 2f + tile.phase)
            val flip = if (k < 0.10f) k / 0.10f else 0f
            val angle = (flip + near * 2f) * PI.toFloat()
            val scaleX = abs(cos(angle))
            val face = if (cos(angle) >= 0f) tile.colour else mix(tile.colour, Color.White, 0.35f)
            val half = s / 2f * (0.1f + 0.9f * scaleX)
            drawRect(face, topLeft = Offset(c.x - half, c.y - s / 2f), size = Size(half * 2f, s))
            if (scaleX > 0.4f) {
                // A flat glyph on the tile.
                val g = Color.White.copy(alpha = 0.92f)
                when (tile.glyph) {
                    0 -> drawCircle(g, radius = s * 0.22f * scaleX, center = c, style = Stroke(2.2.dp.toPx()))
                    1 -> {
                        path.reset()
                        path.moveTo(c.x, c.y - s * 0.24f)
                        path.lineTo(c.x + s * 0.24f * scaleX, c.y + s * 0.2f)
                        path.lineTo(c.x - s * 0.24f * scaleX, c.y + s * 0.2f)
                        path.close()
                        drawPath(path, g)
                    }
                    else -> drawLine(g, Offset(c.x - s * 0.24f * scaleX, c.y), Offset(c.x + s * 0.24f * scaleX, c.y), 3.dp.toPx(), cap = StrokeCap.Square)
                }
            }
        }

        // Chevron birds.
        if (life > 0) birds.take(if (life == 1) 3 else 5).forEach { b ->
            val u = fract(t * b.cycles * 0.5f + b.phase)
            val base = Offset(-30f + (w + 60f) * u, h * b.y + wv(t, 4f, b.phase) * h * 0.012f)
            val c = base + shy(base, 26.dp.toPx(), now)
            val s = b.size.dp.toPx()
            val flap = wv(t, 30f, b.phase) * 0.5f
            val ink = if (light) Color(0xFF30406B) else Color(0xFFEAF3FF)
            drawLine(ink, Offset(c.x - s, c.y - s * (0.15f + flap * 0.4f)), c, 2.dp.toPx(), cap = StrokeCap.Square)
            drawLine(ink, c, Offset(c.x + s, c.y - s * (0.15f + flap * 0.4f)), 2.dp.toPx(), cap = StrokeCap.Square)
        }

        // The flower row: flat stems and round blooms that sway; they open wider where you touch.
        val (flowerDots, palette) = flowers
        flowerDots.take(if (life == 0) 5 else 11).forEach { f ->
            val x = w * f.x
            val base = h * 0.975f
            val height = h * f.y * 1.6f
            val sway = wv(t, 2f, f.phase) * w * 0.012f
            val head = Offset(x + sway, base - height)
            val bloom = 1f + nearTouch(head, 20.dp.toPx(), now) * 0.8f
            drawLine(if (light) Color(0xFF2E8B57) else Color(0xFF1FA67A), Offset(x, base), head, 2.5.dp.toPx(), cap = StrokeCap.Round)
            val r = f.size.dp.toPx() * bloom
            val colour = palette[f.cycles % palette.size]
            for (k in 0 until 5) {
                val a = 2.0 * PI * k / 5.0 + t * 2.0 * PI
                drawCircle(colour, radius = r * 0.5f, center = Offset(head.x + cos(a).toFloat() * r * 0.62f, head.y + sin(a).toFloat() * r * 0.62f))
            }
            drawCircle(if (light) Color(0xFFFFF1B3) else Color(0xFFFFE27A), radius = r * 0.34f, center = head)
        }

        drawRect(veil)
        drawBackdropTouchEffect()
    }
}

/**
 * Technozen, redesigned: the lime-and-white zen lab.
 *
 * A curved white wall with a big round window onto lime hills and rising bubbles, a glossy floor with slow zen
 * ripples spreading from the middle, a potted plant that sways, a glass globe with a turning ring floating by,
 * round lamps hanging on thin wires, cubes drifting and green butterflies. Deep green with lime glow at night
 * ([light] = false). Touch sets a ripple off in the floor, scatters the butterflies and makes the cubes tumble.
 */
@Composable
fun TechnozenScene(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    BackdropTouchTimer()
    val animated = LocalBackdropAnimated.current
    val (clock, _) = rememberSceneClocks("technozen2")
    val path = remember { Path() }
    val lime = Color(0xFF9BE03A)
    val cubes = remember {
        val random = Random(73)
        List(8) { Mote(random.nextFloat(), 0.10f + random.nextFloat() * 0.5f, 9f + random.nextFloat() * 14f, 1 + random.nextInt(3), random.nextFloat()) }
    }
    val portal = remember {
        val random = Random(33)
        List(14) { Mote(random.nextFloat(), random.nextFloat(), 3f + random.nextFloat() * 8f, 1 + random.nextInt(2), random.nextFloat()) }
    }
    val flies = remember {
        val random = Random(8)
        List(4) { Mote(random.nextFloat(), 0.25f + random.nextFloat() * 0.4f, 9f + random.nextFloat() * 4f, 1 + it % 2, random.nextFloat()) }
    }

    val layered = LocalSceneLayered.current
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val floorY = h * 0.72f
        val wallTop = if (light) Color(0xFFFFFFFF) else Color(0xFF0D2418)
        val wallBottom = if (light) Color(0xFFE6F6D2) else Color(0xFF06140E)
        if (!layered) drawRect(Brush.verticalGradient(listOf(wallTop, wallBottom), startY = 0f, endY = floorY), size = Size(w, floorY))
        // The round window onto the garden.
        val pc = Offset(w * 0.5f, h * 0.30f)
        val pr = w * 0.30f
        drawCircle(if (light) Color(0xFFD3DEC6) else Color(0xFF1A3A28), radius = pr + 8.dp.toPx(), center = pc)
        drawCircle(Brush.verticalGradient(listOf(if (light) Color(0xFFBFF3FF) else Color(0xFF0E3A3A), if (light) Color(0xFFF2FFC8) else Color(0xFF16603A)), startY = pc.y - pr, endY = pc.y + pr), radius = pr, center = pc)
        // Hills seen through it.
        for (layer in 0..1) {
            path.reset()
            val base = pc.y + pr * (0.25f + layer * 0.30f)
            path.moveTo(pc.x - pr, pc.y + pr)
            path.lineTo(pc.x - pr, base)
            var x = pc.x - pr
            while (x <= pc.x + pr) {
                path.lineTo(x, base + sin((x - pc.x) / pr * 2.4 + layer * 2).toFloat() * pr * 0.10f)
                x += 6f
            }
            path.lineTo(pc.x + pr, pc.y + pr)
            path.close()
            drawPath(path, if (light) (if (layer == 0) Color(0xFFB4E86A) else Color(0xFF86CF45)) else (if (layer == 0) Color(0xFF1F7A45) else Color(0xFF0F5A32)))
        }
        // The window's frame, drawn over the hills' edge.
        drawCircle(if (light) Color(0xFFFFFFFF) else Color(0xFF1F4A33), radius = pr, center = pc, style = Stroke(6.dp.toPx()))
        // The floor: glossy, reflecting the wall.
        if (!layered) drawRect(Brush.verticalGradient(listOf(if (light) Color(0xFFF4FBE9) else Color(0xFF0B2216), if (light) Color(0xFFCFEAA6) else Color(0xFF04100A)), startY = floorY, endY = h), topLeft = Offset(0f, floorY), size = Size(w, h - floorY))
        drawLine(Color.White.copy(alpha = if (light) 0.9f else 0.2f), Offset(0f, floorY), Offset(w, floorY), 2.dp.toPx())
        // The window's reflection in the floor.
        drawOval((if (light) Color(0xFFBFF3FF) else Color(0xFF16603A)).copy(alpha = 0.30f), topLeft = Offset(pc.x - pr * 0.7f, floorY + h * 0.03f), size = Size(pr * 1.4f, h * 0.10f))
        if (tint != null) drawRect(tint.copy(alpha = 0.16f))
    }

    Canvas(Modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0.3f
        val w = size.width
        val h = size.height
        val floorY = h * 0.72f
        val now = sceneNow()
        BackdropTouch.version
        val life = lifeCount(1, 2)
        val pc = Offset(w * 0.5f, h * 0.30f)
        val pr = w * 0.30f
        val ink = if (light) Color(0xFF2E5A1E) else lime

        // Bubbles rising inside the window.
        portal.forEach { m ->
            val y = pc.y + pr * 0.85f - fract(m.y + t * m.cycles) * pr * 1.7f
            val x = pc.x + (m.x - 0.5f) * pr * 1.3f + wv(t, 3f, m.phase) * 6.dp.toPx()
            if (abs(x - pc.x) < pr * 0.82f) {
                val r = m.size.dp.toPx()
                drawCircle(Color.White.copy(alpha = 0.25f), radius = r, center = Offset(x, y))
                drawCircle(Color.White.copy(alpha = 0.75f), radius = r, center = Offset(x, y), style = Stroke(1.2.dp.toPx()))
            }
        }

        // Zen ripples spreading over the floor, and one that a touch sets off.
        for (k in 0 until 3) {
            val f = fract(t * 2f + k / 3f)
            val rw = w * (0.10f + f * 0.45f)
            drawOval(ink.copy(alpha = 0.28f * (1f - f)), topLeft = Offset(w * 0.5f - rw, floorY + h * 0.12f - rw * 0.16f), size = Size(rw * 2f, rw * 0.32f), style = Stroke(1.6.dp.toPx()))
        }

        // Hanging round lamps.
        for (k in 0 until 3) {
            val x = w * (0.14f + k * 0.36f)
            val len = h * (0.10f + (k % 2) * 0.06f)
            val sway = wv(t, 1f, k * 0.3f) * 5.dp.toPx()
            drawLine(ink.copy(alpha = 0.5f), Offset(x, 0f), Offset(x + sway, len), 1.2.dp.toPx())
            val c = Offset(x + sway, len + 14.dp.toPx())
            drawCircle(Brush.radialGradient(listOf(lime.copy(alpha = if (light) 0.45f else 0.6f), Color.Transparent), center = c, radius = 46.dp.toPx()), radius = 46.dp.toPx(), center = c)
            drawCircle(if (light) Color.White else Color(0xFFE9FFC4), radius = 14.dp.toPx(), center = c)
            drawCircle(lime.copy(alpha = 0.8f), radius = 14.dp.toPx(), center = c, style = Stroke(2.dp.toPx()))
        }

        // The potted plant on the right, its leaves swaying.
        run {
            val base = Offset(w * 0.84f, floorY + h * 0.07f)
            val potW = w * 0.11f
            path.reset()
            path.moveTo(base.x - potW / 2f, base.y - h * 0.07f)
            path.lineTo(base.x + potW / 2f, base.y - h * 0.07f)
            path.lineTo(base.x + potW * 0.36f, base.y)
            path.lineTo(base.x - potW * 0.36f, base.y)
            path.close()
            drawPath(path, if (light) Color.White else Color(0xFF16402B))
            drawPath(path, lime.copy(alpha = 0.7f), style = Stroke(2.dp.toPx()))
            for (k in -3..3) {
                val sway = wv(t, 2f, 0.1f * k + 0.2f) * 6.dp.toPx() + shy(Offset(base.x, base.y - h * 0.12f), 40.dp.toPx(), now).x * 0.3f
                val tip = Offset(base.x + k * w * 0.035f + sway, base.y - h * (0.17f + (3 - abs(k)) * 0.025f))
                path.reset()
                path.moveTo(base.x, base.y - h * 0.07f)
                path.quadraticBezierTo(base.x + k * w * 0.02f, base.y - h * 0.13f, tip.x, tip.y)
                drawPath(path, if (light) Color(0xFF5CB82A) else Color(0xFF39C26A), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round))
            }
        }

        // The glass globe with its turning ring, bobbing on the left.
        run {
            val c = Offset(w * 0.17f, h * 0.50f + wv(t, 2f, 0f) * h * 0.012f)
            val r = w * 0.085f
            val near = nearTouch(c, r, now)
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = if (light) 0.95f else 0.5f), lime.copy(alpha = 0.35f), lime.copy(alpha = 0.12f)), center = Offset(c.x - r * 0.3f, c.y - r * 0.3f), radius = r * 1.3f), radius = r, center = c)
            drawCircle(lime.copy(alpha = 0.8f), radius = r, center = c, style = Stroke(1.6.dp.toPx()))
            val tilt = 0.25f + 0.2f * wv(t, 1f, 0f)
            val spin = 360f * (t * 2f + near)
            rotate(degrees = -20f, pivot = c) {
                drawOval(ink.copy(alpha = 0.8f), topLeft = Offset(c.x - r * 1.3f, c.y - r * tilt * 1.3f), size = Size(r * 2.6f, r * tilt * 2.6f), style = Stroke(2.dp.toPx()))
            }
            val dot = Offset(c.x + cos(Math.toRadians(spin.toDouble())).toFloat() * r * 1.3f, c.y + sin(Math.toRadians(spin.toDouble())).toFloat() * r * tilt * 1.3f)
            drawCircle(lime, radius = 3.dp.toPx(), center = dot)
            drawOval(Color.White.copy(alpha = 0.8f), topLeft = Offset(c.x - r * 0.62f, c.y - r * 0.72f), size = Size(r * 0.5f, r * 0.26f))
        }

        // Cubes drifting, tumbling faster when touched.
        if (life > 0) cubes.take(if (life == 1) 4 else 8).forEach { m ->
            val base = Offset(w * (m.x + wv(t, 1f, m.phase) * 0.03f), h * (m.y + wv(t, 2f, m.phase) * 0.03f))
            val near = nearTouch(base, m.size.dp.toPx(), now)
            val s = m.size.dp.toPx()
            rotate(degrees = 360f * (t * m.cycles + m.phase + near * 1.5f), pivot = base) {
                drawRoundRect(if (light) Color.White.copy(alpha = 0.9f) else lime.copy(alpha = 0.25f), topLeft = Offset(base.x - s / 2f, base.y - s / 2f), size = Size(s, s), cornerRadius = CornerRadius(s * 0.18f))
                drawRoundRect(lime.copy(alpha = 0.9f), topLeft = Offset(base.x - s / 2f, base.y - s / 2f), size = Size(s, s), cornerRadius = CornerRadius(s * 0.18f), style = Stroke(1.6.dp.toPx()))
            }
        }

        // Green butterflies.
        if (life > 0) flies.take(if (life == 1) 2 else 4).forEach { b ->
            val u = fract(t * b.cycles * 0.5f + b.phase)
            val base = Offset(w * (0.1f + 0.8f * u) , h * (b.y + wv(t, 3f, b.phase) * 0.05f))
            val c = base + shy(base, 26.dp.toPx(), now)
            butterfly(c, b.size.dp.toPx(), wv(t, 40f, b.phase), if (light) Color(0xFF7ED321) else Color(0xFFB6FF5A))
        }

        drawRect(veil)
        drawBackdropTouchEffect()
    }
}

private fun DrawScope.butterfly(c: Offset, size: Float, flap: Float, colour: Color) {
    val spread = 0.35f + 0.65f * abs(flap)
    for (side in intArrayOf(-1, 1)) {
        drawOval(colour.copy(alpha = 0.9f), topLeft = Offset(if (side < 0) c.x - size * spread else c.x, c.y - size * 0.75f), size = Size(size * spread, size * 0.8f))
        drawOval(colour.copy(alpha = 0.7f), topLeft = Offset(if (side < 0) c.x - size * spread * 0.8f else c.x, c.y - size * 0.05f), size = Size(size * spread * 0.8f, size * 0.6f))
    }
    drawLine(Color(0xFF204010), Offset(c.x, c.y - size * 0.7f), Offset(c.x, c.y + size * 0.55f), 1.6.dp.toPx(), cap = StrokeCap.Round)
}
