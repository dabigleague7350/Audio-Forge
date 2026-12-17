package com.biasnil.audioforge.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.abs
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.cos

/** Which theme's objects [LivingAccent] draws over the background (0 none, for Classic and the plain colour backdrops). */
object ThemeObjectKind {
    const val NONE = 0
    const val AURORA = 1
    const val METRO = 2
    const val DARK_AERO = 3
    const val TECHNOZEN = 4
    const val ECO = 5
    const val AQUA = 6
    const val AERO = 7
    const val NEO = 8
}

private fun Color.hueShifted(degrees: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(this.toArgb(), hsv)
    hsv[0] = (hsv[0] + degrees + 360f) % 360f
    hsv[1] = hsv[1].coerceIn(0.35f, 0.9f)
    hsv[2] = hsv[2].coerceIn(0.55f, 1f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/**
 * Three soft lights over every background, in the colour of the playing cover (else the theme's colour), and, for the
 * special themes, the theme's own objects (fish, leaves, glass cubes, ribbons of light, butterflies, flat shapes...)
 * drawn in shades of that same colour, so everything on the screen follows the current colour as it changes.
 */
@Composable
fun LivingAccent(kind: Int = ThemeObjectKind.NONE) {
    val playback = LocalAppContainer.current.playback
    val track by remember { playback.state.map { it.current }.distinctUntilChanged() }.collectAsStateWithLifecycle(initialValue = null)
    val cover = track?.let { rememberCoverArt(it, decodeSize = 64.dp).value }
    val fromCover = remember(cover) { cover?.themeColor() }
    val colour by animateColorAsState(fromCover ?: MaterialTheme.colorScheme.primary, tween(900), label = "livingAccent")
    val moving = LocalBackdropAnimated.current
    val clock = rememberInfiniteTransition(label = "livingAccentDrift")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(40_000, easing = LinearEasing)), label = "drift")
    // The shades are made once per colour change, not once per frame.
    val shades = remember(colour) { listOf(colour, colour.hueShifted(35f), colour.hueShifted(-35f), lerp(colour, Color.White, 0.55f)) }
    val scratch = remember { Path() }
    Canvas(Modifier.fillMaxSize()) {
        val t = if (moving) clock.value else 0f
        for (k in 0..2) {
            val a = 2.0 * PI * (t + k / 3f)
            val centre = Offset(size.width * (0.15f + 0.35f * k + 0.12f * sin(a).toFloat()), size.height * (0.12f + 0.38f * k + 0.06f * sin(a * 2).toFloat()))
            val radius = size.width * 0.65f
            drawCircle(Brush.radialGradient(listOf(colour.copy(alpha = 0.30f), Color.Transparent), center = centre, radius = radius), radius, centre)
        }
        if (kind != ThemeObjectKind.NONE) drawThemeObjects(kind, t, shades, scratch)
    }
}

/** Where object [i] of [n] sits across the screen (0..1), spread evenly with a little scatter. */
private fun spread(i: Int, n: Int, seed: Float): Float = ((i + 0.5f + 0.35f * sin(seed * 12.9898f + i * 78.233f)) / n).coerceIn(0.02f, 0.98f)

private fun cyc(t: Float, cycles: Int, phase: Float): Float {
    val v = t * cycles + phase
    return v - kotlin.math.floor(v)
}

private fun DrawScope.drawThemeObjects(kind: Int, t: Float, shades: List<Color>, path: Path) {
    val w = size.width
    val h = size.height
    val tau = (2.0 * PI).toFloat()
    if (kind == ThemeObjectKind.NEO) {
        // Neo: chrome orbs with a bright rim and a colour ring, sliding slowly over the shader.
        for (i in 0 until 5) {
            val f = cyc(t, 1, i * 0.19f)
            val x = w * (0.10f + 0.20f * i) + sin(tau * (f + i * 0.12f)) * w * 0.03f
            val y = h * (0.16f + 0.17f * (i % 4)) + cos(tau * (f * 1.3f + i)) * h * 0.035f
            val r = w * (0.030f + 0.011f * (i % 3))
            drawCircle(
                Brush.radialGradient(
                    listOf(shades[3].copy(alpha = 0.55f), shades[0].copy(alpha = 0.30f), Color.Transparent),
                    center = Offset(x - r * 0.35f, y - r * 0.4f),
                    radius = r * 1.9f,
                ),
                radius = r,
                center = Offset(x, y),
            )
            drawCircle(shades[3].copy(alpha = 0.55f), radius = r, center = Offset(x, y), style = Stroke(1.2f * density))
            drawCircle(shades[1].copy(alpha = 0.35f), radius = r * 1.9f, center = Offset(x, y), style = Stroke(1f * density))
        }
        return
    }
    when (kind) {
        ThemeObjectKind.AQUA -> {
            // Fish swimming across at different depths, each in another shade of the colour.
            for (i in 0 until 6) {
                val dir = if (i % 2 == 0) 1f else -1f
                val f = cyc(t, 1 + i % 3, i * 0.17f)
                val x = if (dir > 0f) -0.15f * w + f * 1.3f * w else 1.15f * w - f * 1.3f * w
                val y = h * (0.18f + 0.13f * i) + sin(tau * (f * 3f + i)) * h * 0.012f
                val body = shades[(i + 1) % 4].copy(alpha = 0.55f)
                val s = w * (0.035f + 0.012f * (i % 3))
                path.reset()
                path.moveTo(x - dir * s * 1.0f, y)
                path.lineTo(x - dir * s * 1.9f, y - s * 0.7f)
                path.lineTo(x - dir * s * 1.9f, y + s * 0.7f)
                path.close()
                drawPath(path, body)
                drawOval(body, Offset(x - s, y - s * 0.55f), Size(s * 2f, s * 1.1f))
                drawCircle(Color.White.copy(alpha = 0.8f), s * 0.14f, Offset(x + dir * s * 0.55f, y - s * 0.12f))
            }
        }
        ThemeObjectKind.ECO -> {
            // Leaves drifting down and turning, in shades of the colour.
            for (i in 0 until 9) {
                val f = cyc(t, 1 + i % 2, i * 0.11f)
                val x = w * spread(i, 9, 1f) + sin(tau * (f * 2f + i * 0.3f)) * w * 0.05f
                val y = -0.05f * h + f * 1.1f * h
                val s = w * (0.022f + 0.008f * (i % 3))
                withTransform({ translate(x, y); rotate(f * 540f + i * 40f, Offset.Zero) }) {
                    drawOval(shades[i % 4].copy(alpha = 0.55f), Offset(-s, -s * 0.5f), Size(s * 2f, s))
                    drawLine(Color.White.copy(alpha = 0.45f), Offset(-s, 0f), Offset(s, 0f), strokeWidth = 1.2f)
                }
            }
        }
        ThemeObjectKind.AERO -> {
            // Soft clouds and twinkling sparkles.
            for (i in 0 until 3) {
                val x = (cyc(t, 1, i * 0.33f) * 1.4f - 0.2f) * w
                val y = h * (0.12f + 0.2f * i)
                val c = shades[3].copy(alpha = 0.16f)
                drawOval(c, Offset(x, y), Size(w * 0.34f, h * 0.045f))
                drawOval(c, Offset(x + w * 0.07f, y - h * 0.02f), Size(w * 0.2f, h * 0.05f))
            }
            for (i in 0 until 12) {
                val tw = 0.5f + 0.5f * sin(tau * (t * 6f + i * 0.37f))
                val c = Offset(w * spread(i, 12, 2f), h * ((i * 0.61f + 0.07f) % 1f))
                val r = w * 0.012f * (0.5f + tw)
                val col = shades[(i + 3) % 4].copy(alpha = 0.7f * tw)
                drawLine(col, Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = 1.6f)
                drawLine(col, Offset(c.x, c.y - r), Offset(c.x, c.y + r), strokeWidth = 1.6f)
            }
        }
        ThemeObjectKind.AURORA -> {
            // Curtains of light swaying across the sky and the odd shooting star.
            for (i in 0 until 3) {
                val x0 = w * (0.2f + 0.3f * i)
                val sway = sin(tau * (t * 2f + i * 0.31f)) * w * 0.06f
                val col = shades[i + 0]
                drawRect(
                    Brush.verticalGradient(listOf(Color.Transparent, col.copy(alpha = 0.20f), Color.Transparent), startY = h * 0.05f, endY = h * 0.6f),
                    topLeft = Offset(x0 + sway - w * 0.09f, h * 0.05f), size = Size(w * 0.18f, h * 0.55f),
                )
            }
            for (i in 0 until 2) {
                val f = cyc(t, 3, i * 0.5f)
                if (f < 0.25f) {
                    val k = f / 0.25f
                    val start = Offset(w * (0.9f - 0.5f * i) - k * w * 0.35f, h * (0.08f + 0.12f * i) + k * h * 0.12f)
                    drawLine(shades[3].copy(alpha = 0.9f * (1f - k)), start, start + Offset(w * 0.10f, -h * 0.03f), strokeWidth = 2.4f, cap = StrokeCap.Round)
                }
            }
        }
        ThemeObjectKind.DARK_AERO -> {
            // Glossy glass cubes tumbling slowly.
            for (i in 0 until 7) {
                val f = cyc(t, 1 + i % 2, i * 0.14f)
                val x = w * spread(i, 7, 3f) + sin(tau * (f + i)) * w * 0.03f
                val y = h * (1.1f - f * 1.25f)
                val s = w * (0.03f + 0.013f * (i % 3))
                withTransform({ translate(x, y); rotate(f * 360f * (if (i % 2 == 0) 1f else -1f), Offset.Zero) }) {
                    drawRect(shades[i % 4].copy(alpha = 0.14f), Offset(-s, -s), Size(s * 2f, s * 2f))
                    drawRect(shades[(i + 3) % 4].copy(alpha = 0.7f), Offset(-s, -s), Size(s * 2f, s * 2f), style = Stroke(1.6f))
                    drawLine(Color.White.copy(alpha = 0.5f), Offset(-s * 0.7f, -s * 0.7f), Offset(s * 0.2f, -s * 0.7f), strokeWidth = 1.4f)
                }
            }
        }
        ThemeObjectKind.TECHNOZEN -> {
            // Rounded cubes drifting up and butterflies fluttering, all in the colour.
            for (i in 0 until 6) {
                val f = cyc(t, 1, i * 0.17f)
                val s = w * (0.02f + 0.01f * (i % 3))
                val c = Offset(w * spread(i, 6, 4f) + sin(tau * (f * 2f + i)) * w * 0.02f, h * (1.05f - f * 1.15f))
                drawRoundRect(shades[i % 4].copy(alpha = 0.22f), Offset(c.x - s, c.y - s), Size(s * 2f, s * 2f), CornerRadius(s * 0.4f))
                drawRoundRect(shades[(i + 1) % 4].copy(alpha = 0.75f), Offset(c.x - s, c.y - s), Size(s * 2f, s * 2f), CornerRadius(s * 0.4f), style = Stroke(1.5f))
            }
            for (i in 0 until 4) {
                val f = cyc(t, 2, i * 0.25f)
                val c = Offset(w * (0.1f + 0.8f * f), h * (0.25f + 0.15f * i) + sin(tau * (f * 6f + i)) * h * 0.02f)
                val flap = 0.35f + 0.65f * abs(sin(tau * (t * 40f + i)))
                val s = w * 0.018f
                val col = shades[(i + 1) % 4].copy(alpha = 0.75f)
                drawOval(col, Offset(c.x - s * 1.4f, c.y - s * flap), Size(s * 1.3f, s * 2f * flap))
                drawOval(col, Offset(c.x + s * 0.1f, c.y - s * flap), Size(s * 1.3f, s * 2f * flap))
            }
        }
        ThemeObjectKind.METRO -> {
            // Flat circles, rings and triangles drifting, in flat shades of the colour (no gloss).
            for (i in 0 until 9) {
                val f = cyc(t, 1 + i % 2, i * 0.1f)
                val c = Offset(w * spread(i, 9, 5f) + sin(tau * (f + i)) * w * 0.02f, h * (1.08f - f * 1.2f))
                val s = w * (0.02f + 0.012f * (i % 3))
                val col = shades[i % 4].copy(alpha = 0.40f)
                when (i % 3) {
                    0 -> drawCircle(col, s, c)
                    1 -> drawCircle(col, s, c, style = Stroke(s * 0.4f))
                    else -> {
                        path.reset()
                        path.moveTo(c.x, c.y - s); path.lineTo(c.x + s, c.y + s); path.lineTo(c.x - s, c.y + s); path.close()
                        drawPath(path, col)
                    }
                }
            }
        }
    }
}
