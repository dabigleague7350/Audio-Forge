package com.biasnil.audioforge.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The cover ribbon: five colours read straight off the artwork, in the order they run across it.
 *
 * This is Round 8's replacement for the old "album signature" chip. Nothing is invented and nothing
 * is named: the ribbon is the album itself, squeezed into one thin band -- a red sleeve starts red, an
 * artwork that fades from teal to orange fades the same way here. Two albums cannot look alike unless
 * their covers do, and it costs one small bitmap scan per song.
 */
@Composable
fun CoverRibbon(cover: Bitmap?, modifier: Modifier = Modifier) {
    val colours = remember(cover) { ribbonOf(cover) }
    if (colours.isEmpty()) return
    Canvas(modifier) {
        val gap = 2.dp.toPx()
        val total = size.width
        val barWidth = ((total - gap * (colours.size - 1)) / colours.size).coerceAtLeast(1f)
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        colours.forEachIndexed { index, colour ->
            drawRoundRect(
                colour,
                topLeft = Offset(index * (barWidth + gap), 0f),
                size = Size(barWidth, size.height),
                cornerRadius = radius,
            )
        }
    }
}

/** The same ribbon at a fixed thickness, for the song plate under the cover. */
@Composable
fun CoverRibbonBar(cover: Bitmap?, modifier: Modifier = Modifier, thicknessDp: Int = 7) {
    CoverRibbon(cover, modifier.height(thicknessDp.dp))
}

/** The five colours of [cover] as it reads left to right; empty when there is no cover. */
private fun ribbonOf(cover: Bitmap?): List<Color> {
    if (cover == null || cover.width < 4 || cover.height < 4) return emptyList()
    val columns = 5
    val samples = 3
    val out = ArrayList<Color>(columns)
    for (c in 0 until columns) {
        // A vertical strip a fifth of the way across: average its few pixels, so one stray dot (a logo,
        // a highlight) cannot speak for the whole strip.
        var r = 0
        var g = 0
        var b = 0
        var n = 0
        for (s in 0 until samples) {
            val x = ((c + 0.5f) / columns * cover.width).toInt().coerceIn(0, cover.width - 1)
            val y = ((s + 0.5f) / samples * cover.height).toInt().coerceIn(0, cover.height - 1)
            val pixel = runCatching { cover.getPixel(x, y) }.getOrNull() ?: continue
            r += (pixel shr 16) and 0xFF
            g += (pixel shr 8) and 0xFF
            b += pixel and 0xFF
            n++
        }
        if (n == 0) continue
        out.add(lift(android.graphics.Color.argb(255, r / n, g / n, b / n)))
    }
    return out
}

/**
 * Pushes a sampled colour just far enough to read as a band on a dark or light page: near-black and
 * washed-out pastels would otherwise disappear into the panel behind them.
 */
private fun lift(argb: Int): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(argb, hsv)
    hsv[1] = (hsv[1] * 1.15f + 0.10f).coerceIn(0f, 1f)
    hsv[2] = (hsv[2] * 0.85f + 0.28f).coerceIn(0f, 1f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}
