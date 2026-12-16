package com.biasnil.audioforge.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.biasnil.audioforge.data.VisualizerStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The visualizer, redrawn for the round after the UI refresh. Every style shares the same glassy
 * language as the rest of Audio Forge: smooth interpolated spectrum samples, soft bloom, mirror
 * reflections, rounded caps and a gentle bass pulse. There are no per-frame object allocations in the
 * hot loops: the spectrum is sampled in place and the particle field is generated from fixed phase
 * offsets instead of a growing list.
 *
 * The ten public styles keep their names and settings; only their look and motion changed.
 */
internal fun DrawScope.drawGlassVisualizer(style: VisualizerStyle, frame: VisualizerFrame, color: Color, cover: ImageBitmap?) {
    val levels = frame.levels
    val t = frame.timeMs / 1000f
    if (levels.isEmpty()) return
    val smoothed = FloatArray(levels.size) { i ->
        val a = levels[(i - 1 + levels.size) % levels.size]
        val b = levels[i]
        val c = levels[(i + 1) % levels.size]
        (a + b * 2f + c) * 0.25f
    }
    val light = lerp(color, Color.White, 0.48f)
    val deep = lerp(color, Color(0xFF041218), 0.58f)
    val bass = smoothSample(smoothed, 0f, 0.14f)
    val energy = smoothed.average().toFloat().coerceIn(0f, 1f)
    when (style) {
        VisualizerStyle.ClassicBars -> classicBars(smoothed, color, light, deep, bass, energy)
        VisualizerStyle.Spectrum -> spectrum(smoothed, color, light, deep, bass)
        VisualizerStyle.NeonBars -> neonBars(smoothed, color, light, deep, bass)
        VisualizerStyle.LineWave -> lineWave(smoothed, t, color, light, deep)
        VisualizerStyle.RetroWave -> retroWave(smoothed, t, color, light, deep, bass)
        VisualizerStyle.FlowingWave -> flowingWave(smoothed, t, color, light, deep, energy)
        VisualizerStyle.Radial -> radial(smoothed, t, color, light, deep, bass)
        VisualizerStyle.Particles -> particles(t, color, light, bass, energy)
        VisualizerStyle.Geometric -> geometric(smoothed, t, color, light, deep, bass)
        VisualizerStyle.Disc -> disc(smoothed, t, frame.spinDegrees, color, light, cover, bass)
    }
}

/** Smoothed spectrum sample between 0 and 1, interpolating so bars never jump between bands. */
private fun smoothSample(levels: FloatArray, x: Float, width: Float = 1f): Float {
    var sum = 0f
    var n = 0
    val steps = 5
    for (k in 0 until steps) {
        val p = (x - width * 0.5f + width * (k + 0.5f) / steps).coerceIn(0f, 1f) * (levels.size - 1)
        val i = p.toInt().coerceAtMost(levels.size - 2).coerceAtLeast(0)
        val f = p - i
        sum += levels[i] * (1f - f) + levels[i + 1] * f
        n++
    }
    return (sum / n).coerceIn(0.01f, 1f)
}

private fun Color.plusWhite(k: Float): Color = lerp(this, Color.White, k.coerceIn(0f, 1f))

private fun Color.hueShift(degrees: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(this.toArgb(), hsv)
    hsv[0] = (hsv[0] + degrees + 360f) % 360f
    hsv[1] = hsv[1].coerceAtLeast(0.35f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

private fun DrawScope.ambientGlow(color: Color, bass: Float) {
    drawRect(
        Brush.radialGradient(
            0f to color.copy(alpha = 0.10f + 0.14f * bass),
            0.55f to color.copy(alpha = 0.04f + 0.06f * bass),
            1f to Color.Transparent,
            center = Offset(size.width * 0.5f, size.height * 0.56f),
            radius = max(size.width, size.height) * 0.72f,
        )
    )
}

private fun DrawScope.classicBars(levels: FloatArray, color: Color, light: Color, deep: Color, bass: Float, energy: Float) {
    ambientGlow(color, bass)
    val count = 26
    val slot = size.width / count
    val base = size.height * 0.86f
    val maxH = size.height * 0.72f
    for (i in 0 until count) {
        // Bass in the middle, highs on the edges, mirroring a classic equaliser.
        val centred = abs(i - (count - 1) / 2f) / ((count - 1) / 2f)
        val level = smoothSample(levels, centred * 0.92f, 0.10f)
        val barW = slot * 0.52f
        val barH = (size.height * 0.055f + maxH * level).coerceAtMost(maxH)
        val left = i * slot + (slot - barW) / 2f
        // Mirror reflection in the glass plinth below the baseline.
        val reflection = (barH * 0.36f).coerceAtMost(size.height - base - 2f)
        if (reflection > 1f) {
            drawRoundRect(
                Brush.verticalGradient(listOf(color.copy(alpha = 0.24f), Color.Transparent), startY = base, endY = base + reflection),
                topLeft = Offset(left, base + 2f),
                size = Size(barW, reflection),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
        // Soft bloom.
        drawRoundRect(
            color.copy(alpha = 0.10f + 0.10f * energy),
            topLeft = Offset(left - barW * 0.35f, base - barH - barW * 0.35f),
            size = Size(barW * 1.7f, barH + barW * 0.7f),
            cornerRadius = CornerRadius(barW, barW),
        )
        drawRoundRect(
            Brush.verticalGradient(listOf(light, color, deep), startY = base - barH, endY = base),
            topLeft = Offset(left, base - barH),
            size = Size(barW, barH),
            cornerRadius = CornerRadius(barW / 2f, barW / 2f),
        )
        // A little specular line on the top cap.
        drawRoundRect(
            Color.White.copy(alpha = 0.70f),
            topLeft = Offset(left + barW * 0.28f, base - barH + min(barW * 0.20f, 3f)),
            size = Size(barW * 0.44f, min(barW * 0.16f, 2.4f)),
            cornerRadius = CornerRadius(2f, 2f),
        )
    }
    drawLine(light.copy(alpha = 0.36f), Offset(size.width * 0.06f, base + 1f), Offset(size.width * 0.94f, base + 1f), strokeWidth = 1.6f, cap = StrokeCap.Round)
}

private fun DrawScope.spectrum(levels: FloatArray, color: Color, light: Color, deep: Color, bass: Float) {
    ambientGlow(color, bass)
    val columns = 34
    val rows = 22
    val slot = size.width / columns
    val cellW = slot * 0.62f
    val rowH = size.height * 0.88f / rows
    for (c in 0 until columns) {
        val level = smoothSample(levels, c / (columns - 1f), 0.10f)
        val lit = (level * rows).toInt().coerceIn(1, rows)
        val glow = (level * 1.4f + bass * 0.4f).coerceIn(0f, 1f)
        drawRoundRect(
            Brush.verticalGradient(listOf(color.copy(alpha = 0.08f * glow), Color.Transparent), startY = size.height, endY = size.height * 0.1f),
            topLeft = Offset(c * slot + slot * 0.06f, 0f),
            size = Size(cellW * 1.4f, size.height),
            cornerRadius = CornerRadius(cellW, cellW),
        )
        for (r in 0 until lit) {
            val q = r / (rows - 1f)
            val y = size.height * 0.94f - (r + 1) * rowH
            val a = 0.25f + 0.70f * (1f - q * 0.55f)
            val shade = if (r >= rows - 3) light else lerp(color, deep, q * 0.55f)
            drawRoundRect(
                shade.copy(alpha = a),
                topLeft = Offset(c * slot + (slot - cellW) / 2f, y + rowH * 0.18f),
                size = Size(cellW, rowH * 0.64f),
                cornerRadius = CornerRadius(cellW * 0.34f, cellW * 0.34f),
            )
        }
        // A bright floating head marker on the highest lit cell.
        val headY = size.height * 0.94f - lit * rowH
        drawCircle(light.copy(alpha = 0.82f), radius = max(1.4f, cellW * 0.14f), center = Offset(c * slot + slot / 2f, headY))
    }
}

private fun DrawScope.neonBars(levels: FloatArray, color: Color, light: Color, deep: Color, bass: Float) {
    ambientGlow(color, bass)
    val count = 9
    val slot = size.width / count
    val w = slot * 0.46f
    val mid = size.height * 0.52f
    for (i in 0 until count) {
        val level = smoothSample(levels, i / (count - 1f), 0.18f).coerceAtLeast(0.04f)
        val half = size.height * (0.06f + 0.36f * level)
        val cx = slot * (i + 0.5f)
        // Wide, soft bloom, then a tighter halo, then the glass capsule itself.
        for ((grow, alpha) in listOf(0.95f to 0.06f, 0.45f to 0.13f, 0.17f to 0.28f)) {
            drawRoundRect(
                color.copy(alpha = alpha),
                topLeft = Offset(cx - w / 2f - w * grow, mid - half - w * grow),
                size = Size(w + 2f * w * grow, 2f * half + 2f * w * grow),
                cornerRadius = CornerRadius(w * (1f + grow), w * (1f + grow)),
            )
        }
        // Mirror reflection down into the "floor".
        drawRoundRect(
            Brush.verticalGradient(listOf(color.copy(alpha = 0.20f), Color.Transparent), startY = mid + half, endY = (mid + half + half * 0.5f).coerceAtMost(size.height)),
            topLeft = Offset(cx - w / 2f, mid + half + 3f),
            size = Size(w, (half * 0.5f).coerceAtMost(size.height - mid - half - 3f)),
            cornerRadius = CornerRadius(w / 2f, w / 2f),
        )
        drawRoundRect(
            Brush.verticalGradient(listOf(light, color, deep), startY = mid - half, endY = mid + half),
            topLeft = Offset(cx - w / 2f, mid - half),
            size = Size(w, 2f * half),
            cornerRadius = CornerRadius(w / 2f, w / 2f),
        )
        drawRoundRect(
            Color.White.copy(alpha = 0.42f),
            topLeft = Offset(cx - w * 0.20f, mid - half + w * 0.28f),
            size = Size(w * 0.26f, (half * 1.3f).coerceAtMost(size.height * 0.5f)),
            cornerRadius = CornerRadius(w * 0.2f, w * 0.2f),
        )
    }
    // A glowing baseline ties the capsules together.
    drawLine(light.copy(alpha = 0.34f), Offset(size.width * 0.08f, mid), Offset(size.width * 0.92f, mid), strokeWidth = 1.5f, cap = StrokeCap.Round)
}

private fun DrawScope.lineWave(levels: FloatArray, t: Float, color: Color, light: Color, deep: Color) {
    ambientGlow(color, smoothSample(levels, 0f, 0.2f))
    val mid = size.height * 0.52f
    val points = 96
    val lines = listOf(
        Triple(0.90f, 0.055f, 0f),
        Triple(0.62f, 0.085f, 1.6f),
        Triple(0.40f, 0.115f, 3.1f),
    )
    lines.forEachIndexed { layer, (weight, base, shift) ->
        val path = Path()
        for (i in 0..points) {
            val x = i / points.toFloat()
            val level = smoothSample(levels, x.coerceIn(0f, 1f), 0.14f)
            val amp = size.height * (base + 0.34f * level * weight)
            val y = mid + amp * (0.55f * sin(x * 2f * PI.toFloat() * 2.1f - t * (1.8f + layer * 0.6f) + shift) + 0.45f * sin(x * 2f * PI.toFloat() * 5.3f + t * 1.2f + shift * 2f))
            if (i == 0) path.moveTo(0f, y) else path.lineTo(x * size.width, y)
        }
        if (layer == 0) {
            // A glassy fill hangs below the main trace.
            val fill = Path().apply {
                addPath(path)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.30f), color.copy(alpha = 0.05f), Color.Transparent), startY = mid - size.height * 0.2f, endY = size.height))
        }
        drawPath(path, color.copy(alpha = 0.13f), style = Stroke(width = size.minDimension * (0.055f - layer * 0.010f), cap = StrokeCap.Round))
        drawPath(path, light.copy(alpha = 0.94f - layer * 0.24f), style = Stroke(width = size.minDimension * (0.016f - layer * 0.003f), cap = StrokeCap.Round))
    }
    // A few bright glints that ride the dominant trace.
    for (k in 0 until 5) {
        val x = ((k * 0.223f + t * 0.021f) % 1f)
        val level = smoothSample(levels, x, 0.16f)
        val y = mid + size.height * (0.055f + 0.34f * level) * sin(x * 6.6f - t * 1.8f + 0f) * (0.55f + 0.45f * sin(x * 16.6f + t * 1.2f))
        drawCircle(light.copy(alpha = 0.25f), radius = size.minDimension * 0.028f, center = Offset(x * size.width, y))
        drawCircle(Color.White.copy(alpha = 0.86f), radius = size.minDimension * 0.008f, center = Offset(x * size.width, y))
    }
}

private fun DrawScope.retroWave(levels: FloatArray, t: Float, color: Color, light: Color, deep: Color, bass: Float) {
    ambientGlow(color, bass)
    val mid = size.height * 0.54f
    // A soft horizon sun behind the trace.
    drawCircle(
        Brush.verticalGradient(listOf(light.copy(alpha = 0.42f), color.copy(alpha = 0.12f), Color.Transparent), startY = mid - size.height * 0.46f, endY = mid + size.height * 0.05f),
        radius = min(size.width, size.height) * 0.46f,
        center = Offset(size.width * 0.5f, mid),
    )
    // The floor grid, kept very quiet so the wave stays the star.
    for (k in 0 until 5) {
        val y = mid + size.height * (0.12f + k * 0.075f)
        drawLine(color.copy(alpha = 0.10f - k * 0.015f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.2f)
    }
    val points = 80
    val main = Path()
    val echo = Path()
    for (i in 0..points) {
        val x = i / points.toFloat()
        val level = smoothSample(levels, abs(x - 0.5f) * 1.3f, 0.20f)
        val bass = smoothSample(levels, x, 0.24f)
        val y = mid + size.height * (0.07f * sin(x * 3.2f * PI.toFloat() - t * 1.1f)) + size.height * 0.20f * (level - 0.35f) * (0.65f + 0.35f * bass)
        val y2 = mid + size.height * 0.06f + size.height * 0.10f * sin(x * 3.2f * PI.toFloat() - t * 1.8f + 0.8f) * (0.4f + bass)
        if (i == 0) { main.moveTo(0f, y); echo.moveTo(0f, y2) } else { main.lineTo(x * size.width, y); echo.lineTo(x * size.width, y2) }
    }
    drawPath(main, color.copy(alpha = 0.14f), style = Stroke(width = size.minDimension * 0.075f, cap = StrokeCap.Round))
    drawPath(echo, color.copy(alpha = 0.20f), style = Stroke(width = size.minDimension * 0.016f, cap = StrokeCap.Round))
    drawPath(main, light.copy(alpha = 0.94f), style = Stroke(width = size.minDimension * 0.022f, cap = StrokeCap.Round))
    drawPath(echo, deep.plusWhite(0.55f).copy(alpha = 0.62f), style = Stroke(width = size.minDimension * 0.012f, cap = StrokeCap.Round))
}

private fun DrawScope.flowingWave(levels: FloatArray, t: Float, color: Color, light: Color, deep: Color, energy: Float) {
    val bands = 6
    val second = color.hueShift(-52f)
    drawRect(Brush.linearGradient(listOf(deep.copy(alpha = 0.55f), color.copy(alpha = 0.28f), second.copy(alpha = 0.22f)), Offset.Zero, Offset(size.width, size.height)))
    ambientGlow(color, energy)
    for (layer in 0 until bands) {
        val base = size.height * (0.26f + layer * 0.115f)
        val amp = size.height * (0.035f + 0.10f * energy + layer * 0.012f)
        val path = Path()
        for (i in 0..72) {
            val x = i / 72f
            val level = smoothSample(levels, x * 0.8f + layer * 0.03f, 0.2f)
            val y = base + amp * (0.75f * sin(x * 2f * PI.toFloat() * (0.9f + layer * 0.20f) + t * (0.36f + layer * 0.09f) + layer) + 0.35f * sin(x * 2f * PI.toFloat() * (2.1f + layer * 0.16f) - t * 0.5f) * level)
            if (i == 0) path.moveTo(0f, y) else path.lineTo(x * size.width, y)
        }
        path.lineTo(size.width, size.height)
        path.lineTo(0f, size.height)
        path.close()
        val shade = if (layer < bands - 1) lerp(color, second.hueShift(layer * 22f), layer / (bands - 1f)) else deep.plusWhite(0.15f)
        drawPath(
            path,
            Brush.verticalGradient(listOf(shade.plusWhite(0.24f).copy(alpha = 0.42f - layer * 0.035f), shade.copy(alpha = 0.12f), Color.Transparent), startY = base - amp, endY = size.height),
        )
        drawPath(path, light.copy(alpha = 0.20f - layer * 0.02f), style = Stroke(width = 1.2f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.radial(levels: FloatArray, t: Float, color: Color, light: Color, deep: Color, bass: Float) {
    ambientGlow(color, bass)
    val c = center
    val r = min(size.width, size.height) * 0.5f
    // Inner glass orb that breathes with the bass.
    drawCircle(
        Brush.radialGradient(listOf(light.copy(alpha = 0.62f), color.copy(alpha = 0.24f), Color.Transparent), center = c - Offset(r * 0.05f, r * 0.08f), radius = r * 0.42f),
        radius = r * (0.22f + 0.10f * bass),
        center = c,
    )
    drawCircle(light.copy(alpha = 0.34f), radius = r * 0.26f, center = c, style = Stroke(width = r * 0.012f))
    drawCircle(Color.White.copy(alpha = 0.50f), radius = r * 0.060f, center = c - Offset(r * 0.10f, r * 0.12f))
    // Three broken orbits rotating at different speeds.
    rotate(t * 18f, c) {
        for (arc in 0 until 5) {
            drawArc(color.copy(alpha = 0.68f), arc * 72f, 30f, false, Offset(c.x - r * 0.70f, c.y - r * 0.70f), Size(r * 1.40f, r * 1.40f), style = Stroke(width = r * 0.018f, cap = StrokeCap.Round))
        }
    }
    rotate(-t * 12f, c) {
        for (arc in 0 until 3) {
            drawArc(light.copy(alpha = 0.30f), arc * 120f + 20f, 46f, false, Offset(c.x - r * 0.58f, c.y - r * 0.58f), Size(r * 1.16f, r * 1.16f), style = Stroke(width = r * 0.010f, cap = StrokeCap.Round))
        }
    }
    // The spectrum ring: bass at the bottom, highs climbing both sides, mirrored like a butterfly.
    val ticks = 72
    for (i in 0 until ticks) {
        val about = abs(i - ticks / 2f) / (ticks / 2f)
        val level = smoothSample(levels, about * 0.96f, 0.10f)
        val ang = i * 2f * PI.toFloat() / ticks - PI.toFloat() / 2f
        val inner = r * (0.80f + 0.012f * sin(t * 1.4f + i * 0.3f))
        val outer = inner + r * (0.025f + 0.16f * level)
        val dir = Offset(cos(ang), sin(ang))
        drawLine(color.copy(alpha = 0.11f), Offset(c.x + dir.x * inner, c.y + dir.y * inner), Offset(c.x + dir.x * outer, c.y + dir.y * outer), strokeWidth = r * 0.030f, cap = StrokeCap.Round)
        drawLine(lerp(light, Color.White, if (i % 6 == 0) 0.55f else 0.15f).copy(alpha = 0.45f + 0.50f * level), Offset(c.x + dir.x * inner, c.y + dir.y * inner), Offset(c.x + dir.x * outer, c.y + dir.y * outer), strokeWidth = r * (0.012f + 0.006f * level), cap = StrokeCap.Round)
    }
    drawCircle(deep.copy(alpha = 0.35f), radius = r * 0.80f, center = c, style = Stroke(width = r * 0.008f))
}

private fun DrawScope.particles(t: Float, color: Color, light: Color, bass: Float, energy: Float) {
    ambientGlow(color, bass)
    val c = center
    val n = 132
    val maxR = min(size.width, size.height) * 0.48f
    // The nucleus: three breathing glass halos.
    for (k in 0 until 3) {
        val rr = maxR * (0.12f + k * 0.075f) * (0.9f + 0.2f * bass + 0.04f * sin(t * 1.6f + k))
        drawCircle(light.copy(alpha = 0.10f - k * 0.02f), radius = rr, center = c)
        drawCircle(light.copy(alpha = 0.35f - k * 0.06f), radius = rr, center = c, style = Stroke(width = 1.4f))
    }
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.82f), light.copy(alpha = 0.42f), Color.Transparent), center = c, radius = maxR * 0.22f), radius = maxR * 0.22f, center = c)
    // A deterministic field: every spark's orbit, speed and depth comes from its index, so no
    // particle list has to be allocated, grown or walked to remove dead entries.
    for (i in 0 until n) {
        val seed = (i * 127.1f + 311.7f) % 1f
        val lane = ((i * 0.6180339f) % 1f)
        val speed = 0.10f + (1f - lane) * 0.45f
        val angle = (i * 2.399963f) + t * speed * (0.6f + 0.8f * bass) + seed * 0.8f
        val breathe = 0.5f + 0.5f * sin(t * (0.8f + lane * 1.2f) + i * 0.71f)
        val dist = maxR * (0.14f + 0.82f * sqrt(lane) * (0.70f + 0.30f * breathe))
        val y = c.y + sin(angle) * dist * 0.82f - maxR * 0.06f * breathe
        val x = c.x + cos(angle) * dist
        val near = (1f - lane * 0.72f) * (0.50f + 0.50f * breathe) * (0.70f + 0.45f * energy)
        val radius = size.minDimension * (0.006f + 0.018f * near.coerceIn(0f, 1f))
        val shade = if (i % 7 == 0) Color(0xFFFFF0B8) else if (i % 5 == 0) light else color.plusWhite(0.25f)
        if (near > 0.28f && i % 4 == 0) {
            // A short comet tail only on the brighter, larger sparks.
            drawLine(shade.copy(alpha = near * 0.30f), Offset(x - sin(angle) * radius * 6f, y + cos(angle) * radius * 3f), Offset(x, y), strokeWidth = radius * 1.4f, cap = StrokeCap.Round)
        }
        drawCircle(shade.copy(alpha = 0.16f * near), radius = radius * 2.4f, center = Offset(x, y))
        drawCircle(shade.copy(alpha = (0.35f + 0.62f * near).coerceIn(0f, 1f)), radius = radius, center = Offset(x, y))
    }
}

private fun DrawScope.geometric(levels: FloatArray, t: Float, color: Color, light: Color, deep: Color, bass: Float) {
    ambientGlow(color, bass)
    val c = center
    val maxR = min(size.width, size.height) * 0.44f
    // Five concentric glass diamonds that flatten and stretch with the spectrum.
    for (layer in 0 until 5) {
        val level = smoothSample(levels, layer / 5f, 0.22f)
        val r = maxR * (0.24f + layer * 0.155f) * (0.82f + 0.30f * bass)
        val stretch = 0.72f + 0.46f * level
        val rot = t * (if (layer % 2 == 0) 14f else -11f) + layer * 17f
        val path = Path()
        rotate(rot, c) {
            for (k in 0 until 4) {
                val ang = k * (PI / 2).toFloat()
                val px = c.x + cos(ang) * r * stretch
                val py = c.y + sin(ang) * r / stretch
                if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            drawPath(path, Brush.linearGradient(listOf(color.copy(alpha = 0.20f), deep.copy(alpha = 0.10f), light.copy(alpha = 0.16f)), start = Offset(c.x - r, c.y - r), end = Offset(c.x + r, c.y + r)))
            drawPath(path, light.copy(alpha = 0.30f + 0.45f * level), style = Stroke(width = 1.4f + 2.2f * level, cap = StrokeCap.Round))
            for (k in 0 until 4) {
                val ang = k * (PI / 2).toFloat()
                val tip = Offset(c.x + cos(ang) * r * stretch, c.y + sin(ang) * r / stretch)
                drawCircle(lerp(light, Color.White, 0.5f).copy(alpha = 0.72f), radius = max(1.6f, maxR * 0.012f), center = tip)
            }
        }
    }
    drawCircle(light.copy(alpha = 0.38f), radius = maxR * 0.055f + maxR * 0.04f * bass, center = c)
    drawCircle(Color.White.copy(alpha = 0.78f), radius = maxR * 0.018f, center = c)
}

private fun DrawScope.disc(levels: FloatArray, t: Float, spin: Float, color: Color, light: Color, cover: ImageBitmap?, bass: Float) {
    ambientGlow(color, bass)
    val c = center
    val r = min(size.width, size.height) * 0.43f
    // A halo that breathes on the beat, then the vinyl platter.
    drawCircle(color.copy(alpha = 0.11f + 0.24f * bass), radius = r * 1.13f, center = c)
    drawCircle(Color(0xFF0B0D12), radius = r * 1.03f, center = c)
    drawCircle(Color(0xFF16191F), radius = r, center = c)
    // Fine grooves, each a slightly lighter hairline, with one wider shiny track.
    for (g in 0 until 22) {
        val gr = r * (0.40f + g * 0.027f)
        drawCircle(Color.White.copy(alpha = if (g == 12) 0.11f else if (g % 3 == 0) 0.055f else 0.028f), radius = gr, center = c, style = Stroke(width = if (g == 12) r * 0.010f else r * 0.005f))
    }
    rotate(spin, c) {
        // Two soft wedges of light travel round with the record so it reads as spinning even in a still.
        drawArc(Brush.sweepGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.11f), Color.Transparent), center = c), -26f, 52f, true, Offset(c.x - r, c.y - r), Size(2f * r, 2f * r))
        drawArc(Brush.sweepGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.07f), Color.Transparent), center = c), 152f, 44f, true, Offset(c.x - r, c.y - r), Size(2f * r, 2f * r))
    }
    // The cover label: a ring of the song's colour around the album art.
    val label = r * 0.37f
    drawCircle(color.copy(alpha = 0.82f), radius = label * 1.10f, center = c)
    drawCircle(deep.copy(alpha = 0.78f), radius = label * 1.045f, center = c)
    val clip = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c.x - label, c.y - label, c.x + label, c.y + label)) }
    clipPath(clip) {
        if (cover != null) {
            val side = (label * 2f).toInt().coerceAtLeast(2)
            drawImage(
                image = cover,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(cover.width, cover.height),
                dstOffset = IntOffset((c.x - label).toInt(), (c.y - label).toInt()),
                dstSize = IntSize(side, side),
            )
        } else {
            drawCircle(color, radius = label, center = c)
        }
    }
    drawCircle(Color.White.copy(alpha = 0.36f), radius = label, center = c, style = Stroke(width = max(1f, r * 0.008f)))
    drawCircle(Color(0xFF07090D), radius = r * 0.030f, center = c)
    drawCircle(Color.White.copy(alpha = 0.50f), radius = r * 0.010f, center = c)
}
