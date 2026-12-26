package com.biasnil.audioforge.ui

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import android.graphics.Canvas as AndroidCanvas

/** A faint hand-drawn wallpaper (stars, notes, bubbles, hearts, squiggles) laid over a background. */
@Composable
fun CartoonDoodles() {
    val tilePx = with(LocalDensity.current) { 260.dp.roundToPx() }
    val scheme = MaterialTheme.colorScheme
    val inkArgb = lerp(scheme.onBackground, scheme.primary, 0.4f).toArgb()
    // Pre-tint the bitmap once per (size, color) so full-screen redraws skip live ColorFilter passes.
    val brush = remember(tilePx, inkArgb) {
        ShaderBrush(ImageShader(doodleTile(tilePx, inkArgb).asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
    }
    Canvas(Modifier.fillMaxSize()) {
        drawRect(brush, alpha = 0.11f)
    }
}

private val tileLock = Any()
private val tileCache = object : LinkedHashMap<Pair<Int, Int>, Bitmap>(4, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<Int, Int>, Bitmap>?): Boolean = size > 2
}

/** One seamless tile: a 4 x 4 scatter, each doodle inside its own cell so nothing is cut at the edges. */
private fun doodleTile(size: Int, inkColor: Int): Bitmap {
    val key = size to inkColor
    synchronized(tileLock) {
        tileCache[key]?.let { return it }
    }
    val tile = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(tile)
    val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkColor
        strokeWidth = size / 120f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val cell = size / 4f
    val random = Random(7)
    for (row in 0 until 4) {
        for (col in 0 until 4) {
            val x = (col + 0.5f) * cell + (random.nextFloat() - 0.5f) * cell * 0.2f
            val y = (row + 0.5f) * cell + (random.nextFloat() - 0.5f) * cell * 0.2f
            val r = cell * (0.2f + random.nextFloat() * 0.07f)
            canvas.save()
            canvas.rotate(random.nextFloat() * 50f - 25f, x, y)
            ink.style = Paint.Style.STROKE
            when ((row * 3 + col + row / 2) % 6) {
                0 -> canvas.drawPath(starPath(x, y, r, r * 0.48f, 5), ink)
                1 -> {
                    // A pair of music notes.
                    canvas.drawLine(x - r * 0.15f, y + r * 0.6f, x - r * 0.15f, y - r * 0.6f, ink)
                    canvas.drawLine(x + r * 0.75f, y + r * 0.4f, x + r * 0.75f, y - r * 0.8f, ink)
                    canvas.drawLine(x - r * 0.15f, y - r * 0.6f, x + r * 0.75f, y - r * 0.8f, ink)
                    ink.style = Paint.Style.FILL
                    canvas.drawOval(x - r * 0.7f, y + r * 0.35f, x - r * 0.1f, y + r * 0.85f, ink)
                    canvas.drawOval(x + r * 0.2f, y + r * 0.15f, x + r * 0.8f, y + r * 0.65f, ink)
                }
                2 -> {
                    // A bubble with its glint.
                    canvas.drawCircle(x, y, r * 0.85f, ink)
                    canvas.drawArc(x - r * 0.55f, y - r * 0.55f, x + r * 0.55f, y + r * 0.55f, 195f, 60f, false, ink)
                }
                3 -> {
                    val heart = Path()
                    heart.moveTo(x, y + r * 0.8f)
                    heart.cubicTo(x - r * 1.3f, y - r * 0.1f, x - r * 0.6f, y - r * 1.1f, x, y - r * 0.35f)
                    heart.cubicTo(x + r * 0.6f, y - r * 1.1f, x + r * 1.3f, y - r * 0.1f, x, y + r * 0.8f)
                    canvas.drawPath(heart, ink)
                }
                4 -> {
                    val squiggle = Path()
                    squiggle.moveTo(x - r, y)
                    squiggle.quadTo(x - r * 0.66f, y - r * 0.6f, x - r * 0.33f, y)
                    squiggle.quadTo(x, y + r * 0.6f, x + r * 0.33f, y)
                    squiggle.quadTo(x + r * 0.66f, y - r * 0.6f, x + r, y)
                    canvas.drawPath(squiggle, ink)
                }
                else -> canvas.drawPath(starPath(x, y, r, r * 0.25f, 4), ink)
            }
            canvas.restore()
            // A comic-book dot between the doodles.
            ink.style = Paint.Style.FILL
            canvas.drawCircle(col * cell + cell * 0.08f, row * cell + cell * 0.08f, size / 160f, ink)
        }
    }
    synchronized(tileLock) {
        tileCache[key] = tile
    }
    return tile
}

private fun starPath(x: Float, y: Float, outer: Float, inner: Float, points: Int): Path {
    val path = Path()
    for (i in 0 until points * 2) {
        val radius = if (i % 2 == 0) outer else inner
        val angle = -PI / 2 + i * PI / points
        val px = x + (radius * cos(angle)).toFloat()
        val py = y + (radius * sin(angle)).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    return path
}
