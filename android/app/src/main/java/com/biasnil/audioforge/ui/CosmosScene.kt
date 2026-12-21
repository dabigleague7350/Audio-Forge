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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Cosmos, the special theme: a slow walk through a nebula. Three soft clouds of colour drift past a field of
 * twinkling stars that scroll sideways at different speeds (so there is depth), a ringed planet turns its
 * tilt on the right, and now and then a comet crosses the sky. By day (Light mode) the same scene becomes a
 * lilac-and-peach dawn with pale sparkles instead of stars.
 *
 * Everything is drawn from one 60 second clock with whole-number cycles, so it loops without a jump, and
 * nothing recomposes while it plays. It reuses the app's own colour: with "Tint the sky" or a custom accent
 * the clouds and the planet take that colour.
 */
@Composable
fun CosmosBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) {
    BackdropTouchTimer()
    val animated = LocalBackdropAnimated.current
    val (clock, _) = rememberSceneClocks("cosmos")
    val stars = remember {
        val random = Random(61)
        List(78) { Mote(random.nextFloat(), random.nextFloat(), 0.5f + random.nextFloat() * 1.6f, 1 + random.nextInt(3), random.nextFloat()) }
    }
    val base = tint ?: Color(0xFFB07CFF)
    val cloudA = base
    val cloudB = lerp(base, Color(0xFF3FD0FF), 0.65f)
    val cloudC = lerp(base, Color(0xFFFF6FB5), 0.65f)

    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val t = if (animated) clock.value else 0.12f
        // The sky.
        drawRect(
            Brush.verticalGradient(
                if (light) listOf(Color(0xFFF4EEFF), Color(0xFFE4D8FF), Color(0xFFFFE3D2))
                else listOf(Color(0xFF05040F), Color(0xFF0E0B2A), Color(0xFF1B1245)),
            ),
        )
        // Three clouds of nebula, each wandering on its own slow loop.
        val clouds = listOf(cloudA, cloudB, cloudC)
        for (k in 0 until 3) {
            val cx = w * (0.22f + 0.28f * k + 0.10f * wv(t, 1f, k * 0.31f))
            val cy = h * (0.20f + 0.26f * k + 0.06f * wv(t, 2f, k * 0.17f))
            val r = w * (0.62f + 0.06f * wv(t, 3f, k * 0.5f))
            drawCircle(
                Brush.radialGradient(listOf(clouds[k].copy(alpha = if (light) 0.32f else 0.34f), Color.Transparent), center = Offset(cx, cy), radius = r),
                radius = r, center = Offset(cx, cy),
            )
        }
        // The stars: each layer scrolls sideways at its own speed, and twinkles.
        val starColour = if (light) Color.White else Color(0xFFEFF3FF)
        stars.forEach { s ->
            val x = fract(s.x - t * s.cycles) * w
            val y = s.y * h
            val twinkle = 0.35f + 0.65f * (0.5f + 0.5f * wv(t, s.cycles * 5f, s.phase))
            val radius = s.size.dp.toPx()
            drawCircle(starColour.copy(alpha = (if (light) 0.95f else 0.9f) * twinkle), radius = radius, center = Offset(x, y))
            if (s.size > 1.7f) {
                // the bigger ones get a little cross of light
                val arm = radius * 3.2f
                drawLine(starColour.copy(alpha = 0.45f * twinkle), Offset(x - arm, y), Offset(x + arm, y), strokeWidth = 0.8.dp.toPx(), cap = StrokeCap.Round)
                drawLine(starColour.copy(alpha = 0.45f * twinkle), Offset(x, y - arm), Offset(x, y + arm), strokeWidth = 0.8.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        // The ringed planet, tilted, with its shadow side turned away from the light.
        val pc = Offset(w * 0.80f, h * 0.17f + h * 0.012f * wv(t, 1f, 0f))
        val pr = w * 0.10f
        val planetLight = if (light) lerp(cloudB, Color.White, 0.55f) else lerp(cloudB, Color.White, 0.25f)
        val planetDark = if (light) lerp(cloudA, Color(0xFF5A3FA0), 0.45f) else lerp(cloudA, Color.Black, 0.6f)
        rotate(-18f, pc) {
            // the back half of the ring
            drawOval(Color.White.copy(alpha = 0.22f), topLeft = Offset(pc.x - pr * 2.1f, pc.y - pr * 0.55f), size = Size(pr * 4.2f, pr * 1.1f), style = Stroke(pr * 0.20f))
        }
        drawCircle(
            Brush.radialGradient(listOf(planetLight, planetDark), center = Offset(pc.x - pr * 0.4f, pc.y - pr * 0.4f), radius = pr * 1.7f),
            radius = pr, center = pc,
        )
        rotate(-18f, pc) {
            // the front half of the ring: a thin bright arc across the planet
            drawArc(
                Color.White.copy(alpha = 0.7f), startAngle = 0f, sweepAngle = 180f, useCenter = false,
                topLeft = Offset(pc.x - pr * 2.1f, pc.y - pr * 0.55f), size = Size(pr * 4.2f, pr * 1.1f), style = Stroke(pr * 0.09f),
            )
        }
        // Glass ribbons, as in Aero: two soft aurora bands flowing across the lower sky.
        for (k in 0 until 2) {
            val y = h * (0.66f + 0.13f * k)
            val sway = h * 0.05f * wv(t, 2f, k * 0.4f)
            val ribbon = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, y)
                cubicTo(w * 0.3f, y - h * 0.11f - sway, w * 0.65f, y + h * 0.09f + sway, w, y - h * 0.05f)
            }
            drawPath(ribbon, clouds[k].copy(alpha = 0.20f), style = Stroke(34.dp.toPx(), cap = StrokeCap.Round))
            drawPath(ribbon, Color.White.copy(alpha = 0.35f), style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round))
        }
        // Glass bubbles, as in Aqua: each rises slowly, with a rim and a highlight.
        for (k in 0 until 9) {
            val rise = fract(k * 0.137f - t * (1 + k % 2))
            val c = Offset(w * fract(k * 0.618f) + 10.dp.toPx() * wv(t, 4f, k * 0.11f), h * (rise * 1.2f - 0.1f))
            val r = (7 + (k * 5) % 19).dp.toPx()
            drawCircle(Brush.radialGradient(listOf(Color.Transparent, clouds[k % 3].copy(alpha = 0.30f)), center = c, radius = r), r, c)
            drawCircle(Color.White.copy(alpha = 0.38f), r, c, style = Stroke(1.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.75f), r * 0.17f, Offset(c.x - r * 0.42f, c.y - r * 0.42f))
        }
        // A comet, three times a minute: a bright head and a tail that fades.
        val pass = fract(t * 3f)
        if (pass < 0.30f) {
            val p = pass / 0.30f
            val head = Offset(w * (1.10f - 1.30f * p), h * (0.08f + 0.34f * p))
            val tail = Offset(head.x + w * 0.22f, head.y - h * 0.075f)
            val fade = sin(p * 3.1416f)
            drawLine(
                Brush.linearGradient(listOf(Color.White.copy(alpha = 0.9f * fade), Color.Transparent), start = head, end = tail),
                head, tail, strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round,
            )
            drawCircle(Color.White.copy(alpha = fade), radius = 3.dp.toPx(), center = head)
        }
        // A last glow where the page ends, so the bottom bar sits on light and not on a flat edge.
        drawCircle(
            Brush.radialGradient(listOf(cloudA.copy(alpha = if (light) 0.40f else 0.30f), Color.Transparent), center = Offset(w * 0.5f, h * 1.02f), radius = w * 0.9f),
            radius = w * 0.9f, center = Offset(w * 0.5f, h * 1.02f),
        )
        drawRect(veil)
        // Light gesture of the touch: handled by the shared reaction layer.
        drawBackdropTouchEffect()
    }
}
