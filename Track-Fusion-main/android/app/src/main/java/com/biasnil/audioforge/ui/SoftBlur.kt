package com.biasnil.audioforge.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.max

/**
 * A clean, smooth blur for the Now Playing backdrop that works on every Android
 * version (Compose's blur() only exists on Android 12+). It runs on a very small
 * copy of the picture, a few thousand pixels, so it costs almost nothing: three
 * box-blur passes in each direction come out very close to a Gaussian blur, which
 * is the soft frosted-glass look. The small result is scaled up when drawn.
 */
object SoftBlur {

    /** Longest side of the small copy that gets blurred. */
    const val SIDE = 96

    /** Blur radius in pixels of the small copy (about 1/20 of the screen's width). */
    private const val RADIUS = 5

    /** Blurs [pixels] (ARGB, [w] x [h]) in place; [scratch] must be the same size. */
    fun blur(pixels: IntArray, scratch: IntArray, w: Int, h: Int, radius: Int = RADIUS, passes: Int = 3) {
        if (radius < 1 || w < 2 || h < 2) return
        val r = minOf(radius, w - 1, h - 1)
        repeat(passes) {
            horizontal(pixels, scratch, w, h, r)
            vertical(scratch, pixels, w, h, r)
        }
    }

    private fun horizontal(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = 2 * r + 1
        for (y in 0 until h) {
            val row = y * w
            var sr = 0
            var sg = 0
            var sb = 0
            for (i in -r..r) {
                val p = src[row + i.coerceIn(0, w - 1)]
                sr += (p shr 16) and 255
                sg += (p shr 8) and 255
                sb += p and 255
            }
            for (x in 0 until w) {
                dst[row + x] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val add = src[row + (x + r + 1).coerceAtMost(w - 1)]
                val sub = src[row + (x - r).coerceAtLeast(0)]
                sr += ((add shr 16) and 255) - ((sub shr 16) and 255)
                sg += ((add shr 8) and 255) - ((sub shr 8) and 255)
                sb += (add and 255) - (sub and 255)
            }
        }
    }

    private fun vertical(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = 2 * r + 1
        for (x in 0 until w) {
            var sr = 0
            var sg = 0
            var sb = 0
            for (i in -r..r) {
                val p = src[i.coerceIn(0, h - 1) * w + x]
                sr += (p shr 16) and 255
                sg += (p shr 8) and 255
                sb += p and 255
            }
            for (y in 0 until h) {
                dst[y * w + x] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val add = src[(y + r + 1).coerceAtMost(h - 1) * w + x]
                val sub = src[(y - r).coerceAtLeast(0) * w + x]
                sr += ((add shr 16) and 255) - ((sub shr 16) and 255)
                sg += ((add shr 8) and 255) - ((sub shr 8) and 255)
                sb += (add and 255) - (sub and 255)
            }
        }
    }

    /** The small size for a picture of this shape: longest side [SIDE], same proportions. */
    fun smallSize(width: Int, height: Int): Pair<Int, Int> {
        val w = if (width >= height) SIDE else max(1, SIDE * width / max(1, height))
        val h = if (height >= width) SIDE else max(1, SIDE * height / max(1, width))
        return w to h
    }

    /** A blurred, small copy of a cover picture, to draw scaled up. */
    fun fromCover(cover: Bitmap): ImageBitmap {
        val source = if (cover.config == Bitmap.Config.HARDWARE) cover.copy(Bitmap.Config.ARGB_8888, false) else cover
        val (w, h) = smallSize(source.width, source.height)
        val small = Bitmap.createScaledBitmap(source, w, h, true)
        val pixels = IntArray(w * h)
        small.getPixels(pixels, 0, w, 0, 0, w, h)
        blur(pixels, IntArray(w * h), w, h)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out.asImageBitmap()
    }
}
