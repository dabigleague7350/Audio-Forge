package com.biasnil.audioforge.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * The daylight versions of Aurora and Dark Aero, drawn on their own (the dark looks' drawing was reused with
 * lighter colours before, which left dark shapes on a pale sky). Both are calm: pale colour, soft glass, light
 * from above and a slow drift on a 60 second loop with whole cycles, so nothing jumps. A custom colour or the
 * cover's colour ([tint]) leans the whole picture towards it.
 */
@Composable
private fun rememberDayClock(label: String): androidx.compose.runtime.State<Float> {
    if (!LocalBackdropAnimated.current) {
        return androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }
    val infinite = rememberInfiniteTransition(label = label)
    return infinite.animateFloat(0f, 1f, infiniteRepeatable(tween(60_000, easing = LinearEasing)), label = label + "Clock")
}

private fun wv(t: Float, cycles: Int, phase: Float): Float = sin(2.0 * PI * (t * cycles + phase)).toFloat()

/** Aurora by day: a bright sky of cyan, mint, violet and pink, silky bundles of lines and glass bubbles. */
@Composable
fun AuroraDayBackground(modifier: Modifier = Modifier, veil: Color = Color.White.copy(alpha = 0.08f), tint: Color? = null) {
    val animated = LocalBackdropAnimated.current
    val clock = rememberDayClock("auroraDay")
    val path = androidx.compose.runtime.remember { Path() }
    Canvas(modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0f
        val w = size.width
        val h = size.height
        fun mix(c: Color): Color = if (tint != null) lerp(c, tint, 0.22f) else c
        drawRect(Brush.verticalGradient(listOf(mix(Color(0xFF6FCBF7)), mix(Color(0xFFA6F0DA)), mix(Color(0xFFC6B4FF)), mix(Color(0xFFFFB9EC)))))
        // Curtains of light.
        for (i in 0 until 7) {
            val cx = w * (i + 0.5f) / 7f + wv(t, 1, i * 0.13f) * w * 0.05f
            val cw = w * 0.16f
            val colour = if (i % 2 == 0) Color.White else mix(Color(0xFF7CFFC9))
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, colour.copy(alpha = 0.34f), Color.Transparent), startX = cx - cw / 2f, endX = cx + cw / 2f), topLeft = Offset(cx - cw / 2f, 0f), size = Size(cw, h * 0.75f))
        }
        // Silk: three bundles of fine lines that cross the page.
        for (b in 0 until 3) {
            val colour = listOf(Color.White, Color(0xFFF4FFB0), Color.White)[b]
            for (i in 0 until 12) {
                val f = i / 11f - 0.5f
                path.reset()
                for (s in 0..24) {
                    val u = s / 24f
                    val y = h * (0.28f + 0.24f * b) + h * 0.07f * wv(t, 1, u * 0.9f + b * 0.3f) + f * h * 0.11f * wv(t, 1, u * 0.5f + b * 0.2f) - u * h * 0.08f
                    if (s == 0) path.moveTo(u * w, y) else path.lineTo(u * w, y)
                }
                drawPath(path, colour.copy(alpha = 0.55f - kotlin.math.abs(f) * 0.6f), style = Stroke(1.2.dp.toPx()))
            }
        }
        // Glass bubbles drifting.
        for (k in 0 until 8) {
            val r = (16 + (k * 29) % 46).dp.toPx()
            val c = Offset(w * ((k * 0.37f + 0.08f) % 1f) + wv(t, 1, k * 0.21f) * r * 0.5f, h * ((k * 0.23f + 0.1f) % 0.95f) + wv(t, 2, k * 0.17f) * r * 0.4f)
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.05f), Color(0xFF8FE9FF).copy(alpha = 0.30f), Color.White.copy(alpha = 0.75f)), center = c, radius = r), radius = r, center = c)
            drawCircle(Color.White.copy(alpha = 0.9f), radius = r * 0.16f, center = Offset(c.x - r * 0.4f, c.y - r * 0.45f))
        }
        drawRect(veil)
    }
}

/** Dark Aero by day: a white studio with grey silk, glossy silver cubes and two blue and violet glass drops. */
@Composable
fun PearlAeroBackground(modifier: Modifier = Modifier, veil: Color = Color.White.copy(alpha = 0.06f), tint: Color? = null) {
    val animated = LocalBackdropAnimated.current
    val clock = rememberDayClock("pearlAero")
    val path = androidx.compose.runtime.remember { Path() }
    Canvas(modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0f
        val w = size.width
        val h = size.height
        fun mix(c: Color): Color = if (tint != null) lerp(c, tint, 0.20f) else c
        drawRect(Brush.verticalGradient(listOf(Color(0xFFFFFFFF), mix(Color(0xFFDCE3EE)), Color(0xFFF4F6FA), mix(Color(0xFFC9D2E0)))))
        // Glass drops in two corners.
        for ((k, drop) in listOf(Offset(w * 0.96f, h * 0.06f) to Color(0xFF1E8CFF), Offset(w * 0.02f, h * 0.90f) to Color(0xFFB04CFF)).withIndex()) {
            val r = w * 0.36f
            val c = drop.first + Offset(0f, wv(t, 1, k * 0.5f) * h * 0.012f)
            drawCircle(Brush.radialGradient(listOf(mix(drop.second).copy(alpha = 0.08f), mix(drop.second).copy(alpha = 0.62f)), center = c + Offset(-r * 0.2f, -r * 0.2f), radius = r * 1.3f), radius = r, center = c)
            drawCircle(Color.White, radius = r, center = c, style = Stroke(2.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.85f), radius = r * 0.12f, center = c + Offset(-r * 0.45f, -r * 0.45f))
        }
        // Silk waves.
        for (i in 0 until 16) {
            val f = i / 15f - 0.5f
            path.reset()
            for (s in 0..24) {
                val u = s / 24f
                val y = h * 0.54f + h * 0.05f * wv(t, 1, u) + f * h * 0.16f * wv(t, 1, u * 0.7f + 0.2f)
                if (s == 0) path.moveTo(u * w, y) else path.lineTo(u * w, y)
            }
            drawPath(path, Color(0xFF66758F).copy(alpha = 0.34f - kotlin.math.abs(f) * 0.4f), style = Stroke(1.dp.toPx()))
        }
        // Glossy cubes, three faces each, gently rocking.
        for (k in 0 until 9) {
            val s = (20 + (k * 17) % 30).dp.toPx()
            val x = w * ((k * 0.39f + 0.10f) % 1f)
            val y = h * ((k * 0.27f + 0.14f) % 0.92f) + wv(t, 2, k * 0.13f) * s * 0.3f
            rotate(k * 31f + wv(t, 1, k * 0.11f) * 18f, pivot = Offset(x, y)) {
                fun face(a: Offset, b: Offset, c: Offset, d: Offset, top: Color, bottom: Color) {
                    path.reset()
                    path.moveTo(x + a.x * s, y + a.y * s)
                    path.lineTo(x + b.x * s, y + b.y * s)
                    path.lineTo(x + c.x * s, y + c.y * s)
                    path.lineTo(x + d.x * s, y + d.y * s)
                    path.close()
                    drawPath(path, Brush.verticalGradient(listOf(top, bottom), startY = y + a.y * s, endY = y + c.y * s))
                    drawPath(path, Color.White, style = Stroke(1.2.dp.toPx()))
                }
                val up = Offset(0f, -1f)
                val ur = Offset(0.87f, -0.5f)
                val lr = Offset(0.87f, 0.5f)
                val down = Offset(0f, 1f)
                val ll = Offset(-0.87f, 0.5f)
                val ul = Offset(-0.87f, -0.5f)
                val mid = Offset(0f, 0f)
                face(up, ur, mid, ul, Color.White, Color(0xFFE3EAF4))
                face(ul, mid, down, ll, Color(0xFFC3CDDD), Color(0xFFF1F4F9))
                face(mid, ur, lr, down, Color(0xFF7F8DA6), mix(if (k % 3 == 0) Color(0xFF7FDFFF) else Color(0xFFB7C2D4)))
            }
        }
        drawRect(veil)
    }
}
