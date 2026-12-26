package com.biasnil.audioforge.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Colour-living scenery for every look. The base theme paintings keep their own sky, water and
 * hills; on top of them each theme now gets a small set of signature objects whose glass, cloth or
 * bodies take their colour from whatever accent is being presented right now (the cover's colour
 * with "Colours follow the cover", a custom/Material You accent, or the tinted sky). Objects fade
 * towards deep shade instead of fixed rainbow colours, and they drift, turn and breathe with the
 * same 48 second clock so the overlay is one cheap Canvas, never a pile of composables.
 *
 * Theme keys follow AppBackdrop: 0 Aero, 1 Aurora, 2 Metro, 3 Dark Aero, 4 Technozen, 5 Eco,
 * 6 Aqua, 7 any other (Classic and cover-coloured screens get quiet accent orbs).
 */
/**
 * Touches on the scenery itself. Round 7: the theme's objects (kites, comets, butterflies, cubes,
 * globes, leaves, fish) are alive to the finger the way the glass bubbles are — a tap on one makes
 * it flash and throw out a burst of its own shape, so the background is something to play with
 * rather than a picture. The last few taps are kept, each with its own short life.
 */
object ThemeObjects {
    const val SLOTS = 4
    const val LIFE_MS = 900L

    internal val xs = FloatArray(SLOTS)
    internal val ys = FloatArray(SLOTS)
    internal val born = LongArray(SLOTS)
    private var next = 0

    /** Bumped on every touch, so the scenery redraws. */
    var version by mutableIntStateOf(0)
        private set
    /** When the newest touch happened; 0 once they have played out. */
    var atMs by mutableStateOf(0L)
        private set

    fun poke(x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        val i = next
        next = (next + 1) % SLOTS
        xs[i] = x
        ys[i] = y
        born[i] = now
        atMs = if (now > atMs) now else atMs + 1L
        version++
    }

    internal fun invalidate() { version++ }

    internal fun expire(startedAt: Long) {
        if (atMs == startedAt) {
            atMs = 0L
            version++
        }
    }
}

@Composable
fun AccentThemeObjects(theme: Int, accent: Color, light: Boolean = false, modifier: Modifier = Modifier) {
    val animated = LocalBackdropAnimated.current
    // Keep redrawing for the life of the newest touch, then stop, so an idle screen costs nothing.
    val touchedAt = ThemeObjects.atMs
    androidx.compose.runtime.LaunchedEffect(touchedAt) {
        if (touchedAt > 0L) {
            val until = android.os.SystemClock.uptimeMillis() + ThemeObjects.LIFE_MS
            while (android.os.SystemClock.uptimeMillis() < until) {
                ThemeObjects.invalidate()
                kotlinx.coroutines.delay(16L)
            }
            ThemeObjects.expire(touchedAt)
        }
    }
    ThemeObjects.version
    val clockState = if (animated) {
        rememberInfiniteTransition(label = "accentThemeObjects").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(48_000, easing = LinearEasing), RepeatMode.Restart),
            label = "accentObjectClock",
        )
    } else {
        null
    }
    Canvas(modifier.fillMaxSize()) {
        drawAccentObjects(theme, accent, clockState?.value ?: 0.27f, light)
        // What a touch on the scenery leaves behind: a ring of light and a burst in the theme's shape.
        if (ThemeObjects.atMs > 0L) {
            val accentHi = lerp(accent, Color.White, if (light) 0.58f else 0.40f)
            val now = android.os.SystemClock.uptimeMillis()
            for (i in 0 until ThemeObjects.SLOTS) {
                val started = ThemeObjects.born[i]
                if (started <= 0L) continue
                val age = (now - started).coerceAtLeast(0L)
                if (age >= ThemeObjects.LIFE_MS) continue
                val q = age / ThemeObjects.LIFE_MS.toFloat()
                val c = Offset(ThemeObjects.xs[i], ThemeObjects.ys[i])
                val fade = 1f - q
                drawCircle(accentHi.copy(alpha = 0.55f * fade), radius = (20f + 96f * q) * density, center = c, style = Stroke(2.2f * density))
                drawCircle(Color.White.copy(alpha = 0.35f * fade), radius = (10f + 46f * q) * density, center = c, style = Stroke(1.2f * density))
                // The theme's own shape, thrown out of the object that was touched.
                drawPop(c, (14f + 10f * (1f - q)) * density, q, theme)
            }
        }
    }
}

private fun DrawScope.drawAccentObjects(theme: Int, accent: Color, p: Float, light: Boolean) {
    if (size.width < 2f || size.height < 2f) return
    val w = size.width
    val h = size.height
    val hi = lerp(accent, Color.White, if (light) 0.58f else 0.40f)
    val lo = lerp(accent, Color(0xFF03121C), if (light) 0.38f else 0.62f)
    val alpha = if (light) 0.50f else 0.62f
    val t = p * 2f * PI.toFloat()
    when (theme) {
        0 -> { // Aero: kites and glass rings with the accent in their sails.
            for (i in 0 until 6) {
                val cx = w * ((i * 0.173f + 0.08f + 0.025f * sin(t + i)) % 1f)
                val cy = h * (0.16f + (i % 4) * 0.16f + 0.035f * sin(t * 2f + i * 1.7f))
                val s = (13f + (i % 3) * 7f) * density
                rotate(18f + 10f * sin(t + i), Offset(cx, cy)) {
                    val kite = Path().apply {
                        moveTo(cx, cy - s); lineTo(cx + s * 0.72f, cy); lineTo(cx, cy + s * 1.25f); lineTo(cx - s * 0.72f, cy); close()
                    }
                    drawPath(kite, lerp(hi, accent, 0.35f).copy(alpha = alpha * 0.55f))
                    drawPath(kite, hi.copy(alpha = alpha), style = Stroke(width = 1.6f * density))
                    drawLine(accent.copy(alpha = alpha * 0.7f), Offset(cx, cy), Offset(cx + s * 0.55f, cy + s * 0.9f), strokeWidth = 1.2f * density)
                }
                if (i % 2 == 0) drawCircle(hi.copy(alpha = alpha * 0.45f), radius = s * 0.34f, center = Offset(cx + s * 1.9f, cy + s * 0.6f), style = Stroke(width = 1.5f * density))
            }
        }
        1 -> { // Aurora: drifting stars and two comets in the same colour as the light curtains.
            for (i in 0 until 9) {
                val cx = w * ((i * 0.137f + 0.06f + 0.02f * sin(t * 0.7f + i)) % 1f)
                val cy = h * (0.12f + (i % 5) * 0.10f)
                val r = (3f + (i % 3) * 2f) * density * (0.7f + 0.3f * sin(t * 2f + i))
                val c = if (i % 3 == 0) Color.White.copy(alpha = alpha) else hi.copy(alpha = alpha * 0.9f)
                drawLine(c, Offset(cx - r, cy), Offset(cx + r, cy), strokeWidth = 1.4f * density, cap = StrokeCap.Round)
                drawLine(c, Offset(cx, cy - r), Offset(cx, cy + r), strokeWidth = 1.4f * density, cap = StrokeCap.Round)
                drawCircle(Color.White.copy(alpha = alpha), radius = r * 0.26f, center = Offset(cx, cy))
            }
            for (k in 0 until 2) {
                val x = w * ((t * 0.045f + k * 0.47f + 0.25f) % 1f)
                val y = h * (0.12f + k * 0.16f + 0.05f * sin(t + k))
                drawLine(hi.copy(alpha = 0.12f), Offset(x, y), Offset(x - w * 0.16f, y - h * 0.035f), strokeWidth = 5f * density, cap = StrokeCap.Round)
                drawLine(Color.White.copy(alpha = alpha), Offset(x, y), Offset(x - w * 0.11f, y - h * 0.024f), strokeWidth = 1.7f * density, cap = StrokeCap.Round)
                drawCircle(Color.White.copy(alpha = alpha), radius = 2.8f * density, center = Offset(x, y))
            }
        }
        2 -> { // Metro: flat suns, rings and butterflies, all recoloured to the accent.
            val sun = Offset(w * 0.16f, h * 0.22f)
            drawCircle(copyAlpha(hi, alpha * 0.70f), radius = 34f * density, center = sun)
            for (k in 1..2) drawCircle(copyAlpha(accent, alpha * 0.55f), radius = (34f + k * 13f) * density, center = sun, style = Stroke(width = 2f * density))
            for (i in 0 until 4) {
                val cx = w * (0.22f + i * 0.19f + 0.02f * sin(t + i))
                val cy = h * (0.68f - i * 0.06f + 0.02f * cos(t + i))
                val r = (11f + i * 3f) * density
                rotate(t * 12f + i * 32f, Offset(cx, cy)) {
                    drawArc(copyAlpha(hi, alpha * 0.8f), i * 45f, 110f, false, Offset(cx - r * 2f, cy - r * 2f), Size(r * 4f, r * 4f), style = Stroke(width = 2.4f * density, cap = StrokeCap.Round))
                    drawCircle(copyAlpha(lo, alpha * 0.55f), radius = r * 0.42f, center = Offset(cx, cy), style = Stroke(width = 1.6f * density))
                }
            }
            for (i in 0 until 3) {
                val cx = w * (0.62f + i * 0.105f)
                val cy = h * (0.30f + 0.06f * sin(t * 1.4f + i))
                val wing = (9f + 2f * sin(t * 4f + i)) * density
                drawOval(copyAlpha(hi, alpha * 0.62f), Offset(cx - wing, cy - wing * 0.6f), Size(wing, wing * 1.15f))
                drawOval(copyAlpha(accent, alpha * 0.62f), Offset(cx, cy - wing * 0.6f), Size(wing, wing * 1.15f))
                drawLine(lo.copy(alpha = alpha), Offset(cx, cy - wing * 0.6f), Offset(cx, cy + wing * 0.55f), strokeWidth = 1.2f * density)
            }
        }
        3 -> { // Dark Aero: glass cubes turning and neon rings breathing on the grid.
            for (i in 0 until 4) {
                val cx = w * (0.18f + i * 0.21f + 0.02f * sin(t + i * 1.3f))
                val cy = h * (0.30f + (i % 2) * 0.18f + 0.025f * sin(t * 1.7f + i))
                val r = (15f + (i % 3) * 4f) * density
                rotate(t * (10f + i * 3f) + i * 32f, Offset(cx, cy)) {
                    drawRoundRect(copyAlpha(lo, alpha * 0.48f), Offset(cx - r, cy - r), Size(r * 2f, r * 2f), CornerRadius(r * 0.22f, r * 0.22f))
                    drawRoundRect(copyAlpha(hi, alpha * 0.9f), Offset(cx - r, cy - r), Size(r * 2f, r * 2f), CornerRadius(r * 0.22f, r * 0.22f), style = Stroke(width = 1.8f * density))
                    drawLine(copyAlpha(Color.White, alpha * 0.55f), Offset(cx - r * 0.5f, cy - r * 0.5f), Offset(cx + r * 0.2f, cy - r * 0.5f), strokeWidth = 1.4f * density, cap = StrokeCap.Round)
                }
                drawCircle(copyAlpha(accent, alpha * 0.36f), radius = r * 1.6f, center = Offset(cx, cy), style = Stroke(width = 1.4f * density))
            }
        }
        4 -> { // Technozen: little glass globes rolling over the floor and ring lamps in the accent.
            for (i in 0 until 5) {
                val cx = w * (0.14f + i * 0.17f + 0.015f * sin(t + i))
                val cy = h * (0.36f + 0.16f * (i % 3) + 0.02f * sin(t * 1.3f + i * 2f))
                val r = (9f + (i % 3) * 5f) * density
                drawCircle(Brush.radialGradient(listOf(copyAlpha(hi, alpha * 0.85f), copyAlpha(accent, alpha * 0.42f), copyAlpha(lo, alpha * 0.32f)), center = Offset(cx - r * 0.3f, cy - r * 0.3f), radius = r * 1.5f), radius = r, center = Offset(cx, cy))
                drawCircle(copyAlpha(Color.White, alpha * 0.85f), radius = r * 1.04f, center = Offset(cx, cy), style = Stroke(width = 1.4f * density))
                drawCircle(copyAlpha(accent, alpha * 0.6f), radius = r * 1.8f, center = Offset(cx, cy), style = Stroke(width = 1.2f * density))
            }
            for (i in 0 until 2) {
                val cx = w * (0.8f - i * 0.61f)
                val cy = h * (0.15f + i * 0.05f)
                drawLine(copyAlpha(lo, alpha * 0.7f), Offset(cx, 0f), Offset(cx, cy), strokeWidth = 2f * density)
                drawCircle(Brush.radialGradient(listOf(copyAlpha(Color.White, alpha), copyAlpha(hi, alpha * 0.6f), Color.Transparent), center = Offset(cx, cy + 8f * density), radius = 22f * density), radius = 22f * density, center = Offset(cx, cy + 8f * density))
            }
        }
        5 -> { // Eco: accent-coloured leaves tumbling past the hills and dew bubbles on the wind.
            for (i in 0 until 8) {
                val cx = w * ((i * 0.147f + 0.07f + 0.035f * sin(t * 0.8f + i)) % 1f)
                val cy = h * ((0.18f + i * 0.082f + 0.03f * t * 0.1f + 0.04f * sin(t * 1.2f + i * 1.3f)) % 0.82f)
                val s = (5f + (i % 3) * 2.2f) * density
                rotate(25f + 34f * sin(t + i * 1.5f), Offset(cx, cy)) {
                    val leaf = Path().apply {
                        moveTo(cx - s * 1.6f, cy); quadraticBezierTo(cx, cy - s * 1.1f, cx + s * 1.6f, cy); quadraticBezierTo(cx, cy + s * 1.1f, cx - s * 1.6f, cy); close()
                    }
                    drawPath(leaf, lerp(accent, hi, 0.42f).copy(alpha = alpha * 0.72f))
                    drawPath(leaf, copyAlpha(lo, alpha * 0.6f), style = Stroke(width = 1.1f * density))
                    drawLine(copyAlpha(Color.White, alpha * 0.55f), Offset(cx - s * 1.3f, cy), Offset(cx + s * 1.2f, cy), strokeWidth = 1f * density, cap = StrokeCap.Round)
                }
                if (i % 3 == 0) drawCircle(copyAlpha(hi, alpha * 0.42f), radius = s * 1.15f, center = Offset(cx + s * 2.6f, cy - s * 1.2f), style = Stroke(width = 1.3f * density))
            }
        }
        6 -> { // Aqua: fish and jellyfish dyed by the current accent, from edge to edge behind the water.
            for (i in 0 until 5) {
                val cx = w * ((i * 0.227f + 0.05f + 0.055f * t / 2f) % 1f)
                val cy = h * (0.30f + (i % 4) * 0.13f + 0.025f * sin(t + i * 1.6f))
                val body = (12f + (i % 3) * 4f) * density
                val dir = if (i % 2 == 0) 1f else -1f
                val fish = lerp(hi, accent, (i * 0.17f) % 0.7f).copy(alpha = alpha * 0.62f)
                drawOval(fish, Offset(cx - body, cy - body * 0.42f), Size(body * 2f, body * 0.84f))
                val tail = Path().apply {
                    moveTo(cx - dir * body * 0.9f, cy)
                    lineTo(cx - dir * body * 1.8f, cy - body * 0.55f)
                    lineTo(cx - dir * body * 1.8f, cy + body * 0.55f)
                    close()
                }
                drawPath(tail, fish)
                drawCircle(copyAlpha(Color.White, alpha * 0.75f), radius = body * 0.13f, center = Offset(cx + dir * body * 0.45f, cy - body * 0.08f))
                drawCircle(copyAlpha(lo, alpha * 0.9f), radius = body * 0.06f, center = Offset(cx + dir * body * 0.47f, cy - body * 0.08f))
            }
            for (i in 0 until 3) {
                val cx = w * (0.16f + i * 0.32f + 0.02f * sin(t + i))
                val cy = h * (0.60f + 0.05f * sin(t * 1.3f + i * 2f))
                val s = (10f + i * 2f) * density
                drawArc(copyAlpha(hi, alpha * 0.64f), 180f, 180f, true, Offset(cx - s, cy - s), Size(s * 2f, s * 2f))
                for (k in 0 until 4) {
                    val tx = cx - s * 0.75f + k * s * 0.5f
                    val wave = sin(t * 2f + k * 1.2f) * s * 0.25f
                    drawLine(copyAlpha(accent, alpha * 0.58f), Offset(tx, cy), Offset(tx + wave, cy + s * (1.5f + (k % 2) * 0.4f)), strokeWidth = 1.5f * density, cap = StrokeCap.Round)
                }
                drawCircle(copyAlpha(Color.White, alpha * 0.72f), radius = s * 0.16f, center = Offset(cx - s * 0.35f, cy - s * 0.22f))
            }
        }
        else -> { // Classic and other looks: quiet accent orbs and rings, never competing with the list text.
            val count = 7
            for (i in 0 until count) {
                val cx = w * ((i * 0.173f + 0.060f + 0.022f * sin(t * 0.8f + i * 1.4f)) % 1f)
                val cy = h * (0.16f + (i % 5) * 0.14f + 0.03f * sin(t + i))
                val r = (12f + (i % 3) * 7f) * density
                drawCircle(Brush.radialGradient(listOf(copyAlpha(hi, alpha * 0.38f), copyAlpha(accent, alpha * 0.20f), Color.Transparent), center = Offset(cx - r * 0.25f, cy - r * 0.3f), radius = r * 1.5f), radius = r, center = Offset(cx, cy))
                drawCircle(copyAlpha(hi, alpha * 0.68f), radius = r, center = Offset(cx, cy), style = Stroke(width = 1.3f * density))
                drawArc(copyAlpha(Color.White, alpha * 0.8f), 198f, 56f, false, Offset(cx - r * 0.70f, cy - r * 0.72f), Size(r * 1.40f, r * 1.44f), style = Stroke(width = (r * 0.08f).coerceAtLeast(1f * density), cap = StrokeCap.Round))
            }
        }
    }
}

private fun copyAlpha(c: Color, a: Float): Color = Color(c.red, c.green, c.blue, a.coerceIn(0f, 1f))
