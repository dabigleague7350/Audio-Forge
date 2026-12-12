package com.biasnil.audioforge.ui

import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.max
import kotlin.math.min

/** Draws [image] over the whole canvas like ContentScale.Crop: scaled to fill, centred, the overflow cut off. */
fun DrawScope.drawCoverImage(image: ImageBitmap) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val scale = max(w / image.width, h / image.height)
    val srcW = min(image.width, (w / scale).toInt().coerceAtLeast(1))
    val srcH = min(image.height, (h / scale).toInt().coerceAtLeast(1))
    drawImage(
        image = image,
        srcOffset = IntOffset((image.width - srcW) / 2, (image.height - srcH) / 2),
        srcSize = IntSize(srcW, srcH),
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1)),
        filterQuality = FilterQuality.High,
    )
}
