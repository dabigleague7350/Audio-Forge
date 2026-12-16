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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The colour [accent] turned round the colour wheel by [degrees] (a neighbour colour, for the soft glows). */
private fun shifted(accent: Color, degrees: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(android.graphics.Color.argb(255, (accent.red * 255).toInt(), (accent.green * 255).toInt(), (accent.blue * 255).toInt()), hsv)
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
    val clock = rememberInfiniteTransition(label = "colourBackdrop").animateFloat(0f, 1f, infiniteRepeatable(tween(60_000, easing = LinearEasing)), label = "colourBackdropClock")
    val warm = shifted(accent, 32f)
    val cool = shifted(accent, -36f)
    Canvas(modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0f
        val w = size.width
        val h = size.height
        val top = if (light) lerp(Color.White, accent, 0.20f) else lerp(Color.Black, accent, 0.30f)
        val bottom = if (light) lerp(Color.White, accent, 0.07f) else lerp(Color.Black, accent, 0.10f)
        drawRect(Brush.verticalGradient(listOf(top, bottom)))
        val a = 2.0 * PI * t
        val c1 = Offset(w * (0.25f + 0.12f * cos(a).toFloat()), h * (0.22f + 0.07f * sin(a).toFloat()))
        val c2 = Offset(w * (0.80f + 0.10f * sin(a).toFloat()), h * (0.72f + 0.08f * cos(a).toFloat()))
        val glow = if (light) 0.30f else 0.34f
        drawCircle(Brush.radialGradient(listOf(warm.copy(alpha = glow), Color.Transparent), center = c1, radius = w * 0.85f), radius = w * 0.85f, center = c1)
        drawCircle(Brush.radialGradient(listOf(cool.copy(alpha = glow), Color.Transparent), center = c2, radius = w * 0.95f), radius = w * 0.95f, center = c2)
        // A little light from the top edge, so the page does not sit flat.
        drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (light) 0.35f else 0.07f), Color.Transparent), endY = h * 0.25f))
    }
}
