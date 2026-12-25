package com.biasnil.audioforge.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The colour [accent] turned round the colour wheel by [degrees] (a neighbour colour, for the soft glows). */
private fun shifted(accent: Color, degrees: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(
        android.graphics.Color.argb(
            255,
            (accent.red * 255).toInt(),
            (accent.green * 255).toInt(),
            (accent.blue * 255).toInt(),
        ),
        hsv,
    )
    hsv[0] = (hsv[0] + degrees + 360f) % 360f
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/**
 * The main background when the app has its own colour (a custom colour, Material You, or the playing cover's
 * colour) and no glass look is on: a soft gradient of that colour, with two glows of neighbouring colours that
 * drift slowly (a 60 second loop), so the whole page fits the colour that was chosen instead of staying plain.
 */
@Composable
fun ColourBackdrop(accent: Color, light: Boolean, modifier: Modifier = Modifier) {
    val animated = LocalBackdropAnimated.current
    val clock = if (animated) {
        rememberInfiniteTransition(label = "colourBackdrop").animateFloat(
            0f,
            1f,
            infiniteRepeatable(tween(60_000, easing = LinearEasing)),
            label = "colourBackdropClock",
        )
    } else {
        null
    }
    val palette = remember(accent, light) {
        val glow = if (light) 0.30f else 0.34f
        arrayOf(
            if (light) lerp(Color.White, accent, 0.20f) else lerp(Color.Black, accent, 0.30f),
            if (light) lerp(Color.White, accent, 0.07f) else lerp(Color.Black, accent, 0.10f),
            shifted(accent, 32f).copy(alpha = glow),
            shifted(accent, -36f).copy(alpha = glow),
            Color.White.copy(alpha = if (light) 0.35f else 0.07f),
        )
    }

    Spacer(
        modifier.fillMaxSize().drawWithCache {
            val w = size.width
            val h = size.height
            val baseBrush = Brush.verticalGradient(listOf(palette[0], palette[1]))
            val r1 = w * 0.85f
            val r2 = w * 0.95f
            val warmBrush = Brush.radialGradient(listOf(palette[2], Color.Transparent), center = Offset.Zero, radius = r1)
            val coolBrush = Brush.radialGradient(listOf(palette[3], Color.Transparent), center = Offset.Zero, radius = r2)
            val topLightBrush = Brush.verticalGradient(listOf(palette[4], Color.Transparent), endY = h * 0.25f)

            onDrawBehind {
                val t = clock?.value ?: 0f
                drawRect(baseBrush)
                val a = 2.0 * PI * t
                val x1 = w * (0.25f + 0.12f * cos(a).toFloat())
                val y1 = h * (0.22f + 0.07f * sin(a).toFloat())
                val x2 = w * (0.80f + 0.10f * sin(a).toFloat())
                val y2 = h * (0.72f + 0.08f * cos(a).toFloat())
                translate(x1, y1) { drawCircle(warmBrush, radius = r1, center = Offset.Zero) }
                translate(x2, y2) { drawCircle(coolBrush, radius = r2, center = Offset.Zero) }
                drawRect(topLightBrush)
            }
        },
    )
}
