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
    val infinite = rememberInfiniteTransition(label = label)
    return infinite.animateFloat(0f, 1f, infiniteRepeatable(tween(60_000, easing = LinearEasing)), label = label + "Clock")
}

private fun wv(t: Float, cycles: Int, phase: Float): Float = sin(2.0 * PI * (t * cycles + phase)).toFloat()

/** Aurora by day: a pale pastel sky with soft curtains of mint, sky blue and lilac, a bright horizon and a still lake. */
@Composable
fun AuroraDayBackground(modifier: Modifier = Modifier, veil: Color = Color.White.copy(alpha = 0.08f), tint: Color? = null) {
    val animated = LocalBackdropAnimated.current
    val clock = rememberDayClock("auroraDay")
    val palette = listOf(Color(0xFF9FF0D0), Color(0xFF9ED8FF), Color(0xFFC9B8FF), Color(0xFFFFC6EA))
    val sparkles = androidx.compose.runtime.remember {
        val random = Random(23)
        List(16) { Triple(random.nextFloat(), random.nextFloat() * 0.6f, random.nextInt(3) + 1) }
    }
    val path = androidx.compose.runtime.remember { Path() }
    Canvas(modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0f
        val w = size.width
        val h = size.height
        val hz = h * 0.64f
        fun mix(c: Color): Color = if (tint != null) lerp(c, tint, 0.22f) else c
        drawRect(
            Brush.verticalGradient(
                listOf(mix(Color(0xFFF3FAFF)), mix(Color(0xFFD3F0F5)), mix(Color(0xFFE4E0FB)), mix(Color(0xFFFBF1FA))),
                startY = 0f, endY = hz,
            ),
            size = Size(w, hz),
        )
        // Curtains of light that sway very slowly.
        for (i in 0 until 8) {
            val cx = w * (i + 0.5f) / 8f + wv(t, 1, i * 0.13f) * w * 0.03f
            val cw = w * (0.15f + 0.03f * wv(t, 2, i * 0.21f))
            val col = mix(palette[i % palette.size]).copy(alpha = 0.26f + 0.08f * wv(t, 1, i * 0.3f))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, col, Color.Transparent), startY = 0f, endY = hz), topLeft = Offset(cx - cw / 2f, 0f), size = Size(cw, hz))
        }
        // The sun's glow low on the horizon.
        drawRect(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.0f)), center = Offset(w * 0.5f, hz), radius = w * 0.75f), size = Size(w, hz + 2f))
        // Two soft ranges of hills on the far shore, pale lilac and pale mint.
        for (layer in 0..1) {
            path.reset()
            path.moveTo(0f, hz)
            val steps = 40
            for (s in 0..steps) {
                val u = s / steps.toFloat()
                val rise = if (layer == 0) 0.06f + 0.035f * sin(u * 6.2f + 0.6f) + 0.015f * sin(u * 15f)
                else 0.03f + 0.025f * sin(u * 8.5f + 2f) + 0.01f * sin(u * 21f + 1f)
                path.lineTo(u * w, hz - h * rise.coerceAtLeast(0.005f))
            }
            path.lineTo(w, hz)
            path.close()
            drawPath(path, mix(if (layer == 0) Color(0xFFD9D3F3) else Color(0xFFCDEBDD)).copy(alpha = 0.85f))
        }
        // The lake and the mirror of the curtains.
        drawRect(
            Brush.verticalGradient(listOf(mix(Color(0xFFEAF8F8)), mix(Color(0xFFD2ECF2)), mix(Color(0xFFEFEAFB))), startY = hz, endY = h),
            topLeft = Offset(0f, hz), size = Size(w, h - hz),
        )
        for (i in 0 until 8) {
            val cx = w * (i + 0.5f) / 8f + wv(t, 1, i * 0.13f) * w * 0.03f
            val cw = w * 0.10f
            drawRect(Brush.verticalGradient(listOf(mix(palette[i % palette.size]).copy(alpha = 0.16f), Color.Transparent), startY = hz, endY = h), topLeft = Offset(cx - cw / 2f, hz), size = Size(cw, h - hz))
        }
        drawLine(Color.White.copy(alpha = 0.9f), Offset(0f, hz), Offset(w, hz), strokeWidth = 2.dp.toPx())
        for (i in 0 until 9) {
            val f = (i + 1) / 10f
            val y = hz + (h - hz) * f * f
            val len = w * (0.12f + 0.2f * f)
            val x = (w * ((i * 0.37f + t * (1 + i % 2)) % 1f)) - len / 2f
            drawLine(Color.White.copy(alpha = 0.55f - 0.3f * f), Offset(x, y), Offset(x + len, y), strokeWidth = (1f + 1.5f * f).dp.toPx(), cap = StrokeCap.Round)
        }
        // A few sparkles that twinkle.
        for ((k, sp) in sparkles.withIndex()) {
            val a = (0.5f + 0.5f * wv(t, sp.third, k * 0.17f)) * 0.7f
            val c = Offset(sp.first * w, sp.second * h)
            drawCircle(Color.White.copy(alpha = a), radius = 2.2.dp.toPx(), center = c)
            drawLine(Color.White.copy(alpha = a * 0.7f), Offset(c.x - 6.dp.toPx(), c.y), Offset(c.x + 6.dp.toPx(), c.y), 1.dp.toPx())
            drawLine(Color.White.copy(alpha = a * 0.7f), Offset(c.x, c.y - 6.dp.toPx()), Offset(c.x, c.y + 6.dp.toPx()), 1.dp.toPx())
        }
        drawRect(veil)
    }
}

/**
 * Dark Aero by day, "Pearl Aero": a pearl-white page with big glossy glass cubes that tumble slowly, soft silver
 * silk waves, and a faint cyan and pink glow in the corners, all with soft shadows (nothing black).
 */
@Composable
fun PearlAeroBackground(modifier: Modifier = Modifier, veil: Color = Color.White.copy(alpha = 0.06f), tint: Color? = null) {
    val animated = LocalBackdropAnimated.current
    val clock = rememberDayClock("pearlAero")
    val cubes = androidx.compose.runtime.remember {
        val random = Random(41)
        List(9) { Triple(0.06f + random.nextFloat() * 0.88f, 0.05f + random.nextFloat() * 0.78f, 28f + random.nextFloat() * 46f) }
    }
    val path = androidx.compose.runtime.remember { Path() }
    Canvas(modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0f
        val w = size.width
        val h = size.height
        fun mix(c: Color): Color = if (tint != null) lerp(c, tint, 0.20f) else c
        drawRect(Brush.verticalGradient(listOf(mix(Color(0xFFFAFBFE)), mix(Color(0xFFE6EBF4)), mix(Color(0xFFF3EEF8)))))
        drawCircle(Brush.radialGradient(listOf(mix(Color(0xFF8FE6FF)).copy(alpha = 0.40f), Color.Transparent), center = Offset(w * 0.05f, h * 0.05f), radius = w * 0.8f), radius = w * 0.8f, center = Offset(w * 0.05f, h * 0.05f))
        drawCircle(Brush.radialGradient(listOf(mix(Color(0xFFFFA8E0)).copy(alpha = 0.34f), Color.Transparent), center = Offset(w * 0.98f, h * 0.95f), radius = w * 0.85f), radius = w * 0.85f, center = Offset(w * 0.98f, h * 0.95f))
        // Silver silk: long soft curves across the middle.
        for (b in 0 until 3) {
            for (i in 0 until 7) {
                val f = i / 6f
                path.reset()
                for (s in 0..24) {
                    val u = s / 24f
                    val y = h * (0.40f + 0.12f * b) + h * 0.05f * wv(t, 1 + b, u * 0.8f + b * 0.2f) + (f - 0.5f) * h * 0.05f * sin(PI * u).toFloat()
                    if (s == 0) path.moveTo(u * w, y) else path.lineTo(u * w, y)
                }
                drawPath(path, mix(Color(0xFF9FB1C8)).copy(alpha = 0.10f + 0.10f * (1f - kotlin.math.abs(f - 0.5f) * 2f)), style = Stroke(1.2.dp.toPx()))
            }
        }
        // Glass cubes: a soft shadow, a pearl face, a bright rim and a sharp highlight.
        for ((k, cb) in cubes.withIndex()) {
            val size0 = cb.third.dp.toPx()
            val c = Offset(cb.first * w + wv(t, 1, k * 0.11f) * size0 * 0.5f, cb.second * h + wv(t, 2, k * 0.17f) * size0 * 0.4f)
            val deg = 18f + k * 23f + (if (k % 2 == 0) 1 else -1) * t * 360f * (1 + k % 2)
            rotate(deg, pivot = c) {
                drawRoundRect(Color(0xFF7C8CA6).copy(alpha = 0.14f), topLeft = Offset(c.x - size0 / 2f + 3.dp.toPx(), c.y - size0 / 2f + 6.dp.toPx()), size = Size(size0, size0), cornerRadius = CornerRadius(size0 * 0.18f))
                drawRoundRect(
                    Brush.linearGradient(listOf(Color.White, mix(Color(0xFFDCE6F4)), mix(Color(0xFFF3E8FA))), start = Offset(c.x - size0 / 2f, c.y - size0 / 2f), end = Offset(c.x + size0 / 2f, c.y + size0 / 2f)),
                    topLeft = Offset(c.x - size0 / 2f, c.y - size0 / 2f), size = Size(size0, size0), cornerRadius = CornerRadius(size0 * 0.18f),
                )
                drawRoundRect(Color.White.copy(alpha = 0.95f), topLeft = Offset(c.x - size0 / 2f, c.y - size0 / 2f), size = Size(size0, size0), cornerRadius = CornerRadius(size0 * 0.18f), style = Stroke(1.6.dp.toPx()))
                drawRoundRect(mix(if (k % 3 == 0) Color(0xFF7FDFFF) else Color(0xFFFFA3DC)).copy(alpha = 0.30f), topLeft = Offset(c.x - size0 * 0.36f, c.y - size0 * 0.36f), size = Size(size0 * 0.72f, size0 * 0.72f), cornerRadius = CornerRadius(size0 * 0.12f), style = Stroke(1.dp.toPx()))
                drawLine(Color.White.copy(alpha = 0.9f), Offset(c.x - size0 * 0.34f, c.y - size0 * 0.40f), Offset(c.x + size0 * 0.10f, c.y - size0 * 0.40f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        drawRect(veil)
    }
}
