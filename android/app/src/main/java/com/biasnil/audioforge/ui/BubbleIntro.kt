package com.biasnil.audioforge.ui

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** How long the bubble transition runs: the length of the intro sound. */
private const val INTRO_MS = 3000L

/** When in the run (0..1) the water has cleared enough for the screen to start sliding up. */
private const val REVEAL_AT = 0.50f

/**
 * Whether the library screen (title bar, lists, mini player, tab bar) is out of the way, below the
 * screen, so only the background is left: held while the bubble intro plays (everything then slides
 * up from the bottom as the bubbles clear) and while Clean screen is on.
 */
object UiReveal {
    /** True from launch until the bubbles have cleared (released at once if there is no intro). */
    var introHolding by mutableStateOf(true)
    /** Clean screen: all the buttons are hidden so the bubbles can be popped. */
    var cleanScreen by mutableStateOf(false)
    val hidden: Boolean get() = introHolding || cleanScreen
}

/**
 * One bubble of the transition: where it ends up on the screen ([tx], [ty], as fractions), how big
 * it is (dp across), when in the run it appears ([born], 0..1), how fast it floats off the top
 * afterwards ([lift], in screens) and how it sways.
 */
private class WipeBubble(val tx: Float, val ty: Float, val size: Float, val born: Float, val lift: Float, val sway: Float, val phase: Float)

/**
 * The bubble transition that goes with the intro sound, like the scene change of a certain
 * pineapple-dwelling cartoon: a burst of outlined bubbles of every size shoots out from the bottom of the
 * screen, fills it completely (the water behind them hides the app for a moment), and then the
 * bubbles float up and off the top and the app is there. It starts the moment the sound does (so it
 * only shows when the sound plays), runs once per launch, and takes no touches.
 */
@Composable
fun BubbleIntroOverlay() {
    var done by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    val bubbles = remember {
        val random = Random(64)
        // Big ones first, so the small ones are drawn on top of them.
        List(150) {
            val big = random.nextFloat()
            WipeBubble(
                tx = random.nextFloat() * 1.1f - 0.05f,
                ty = random.nextFloat() * 1.05f,
                size = 22f + big * big * 150f,
                born = 0.05f + random.nextFloat() * 0.22f,
                lift = 0.9f + random.nextFloat() * 1.4f,
                sway = 4f + random.nextFloat() * 10f,
                phase = random.nextFloat(),
            )
        }.sortedByDescending { it.size }
    }
    LaunchedEffect(Unit) {
        // No intro sound (sounds off, or muted while music plays): nothing to wait for, so nothing is held back.
        if (!AeroSounds.introExpected() && AeroSounds.introStartMs == 0L) {
            UiReveal.introHolding = false
            done = true
            return@LaunchedEffect
        }
        var waited = 0
        while (AeroSounds.introStartMs == 0L && waited < 4000) {
            delay(50)
            waited += 50
        }
        val started = AeroSounds.introStartMs
        if (started != 0L) {
            while (true) {
                withFrameNanos { }
                val elapsed = SystemClock.uptimeMillis() - started
                if (elapsed >= INTRO_MS) break
                progress = (elapsed.toFloat() / INTRO_MS).coerceIn(0f, 1f)
                if (progress >= REVEAL_AT) UiReveal.introHolding = false
            }
        }
        UiReveal.introHolding = false
        done = true
    }
    if (done) return
    Canvas(Modifier.fillMaxSize()) {
        val p = progress
        if (p <= 0f) return@Canvas
        val w = size.width
        val h = size.height
        fun smooth(x: Float): Float = x * x * (3f - 2f * x)
        // The water behind the bubbles: it comes up as they burst out, holds while they fill the screen, then clears.
        val water = when {
            p < 0.22f -> smooth((p / 0.22f).coerceIn(0f, 1f)) * 0.90f
            p < 0.52f -> 0.90f
            else -> 0.90f * (1f - smooth(((p - 0.52f) / 0.30f).coerceIn(0f, 1f)))
        }
        if (water > 0f) {
            drawRect(
                Brush.verticalGradient(
                    listOf(Color(0xFF8FE3FF).copy(alpha = water), Color(0xFF1E9BE6).copy(alpha = water), Color(0xFF0B63B8).copy(alpha = water)),
                )
            )
        }
        val origin = Offset(w * 0.5f, h * 0.92f)
        bubbles.forEach { b ->
            // The burst: out of the bottom of the screen to its place, fast at first and then settling.
            val burst = ((p - b.born) / 0.20f).coerceIn(0f, 1f)
            if (burst <= 0f) return@forEach
            val ease = 1f - (1f - burst).pow(3)
            // Then it floats up and away, the faster ones first.
            val rise = (((p - 0.40f) / 0.60f).coerceIn(0f, 1f)).pow(1.6f) * b.lift * h * 1.1f
            val r = b.size.dp.toPx() / 2f * (0.35f + 0.65f * ease)
            val x = origin.x + (b.tx * w - origin.x) * ease + sin(2.0 * PI * (p * 2f + b.phase)).toFloat() * b.sway.dp.toPx() * ease
            val y = origin.y + (b.ty * h - origin.y) * ease - rise
            if (y + r < 0f) return@forEach
            drawCartoonBubble(Offset(x, y), r)
        }
    }
}

/** A bubble drawn the way the cartoon does: an almost clear ball, a thin white outline, a big curved shine and a small glint. */
private fun DrawScope.drawCartoonBubble(c: Offset, r: Float) {
    if (r < 1f) return
    drawCircle(Color.White.copy(alpha = 0.07f), radius = r, center = c)
    drawCircle(Color.White.copy(alpha = 0.92f), radius = r, center = c, style = Stroke((r * 0.045f).coerceAtLeast(1.5.dp.toPx())))
    // The big curved shine along the upper left.
    drawArc(
        Color.White.copy(alpha = 0.95f),
        startAngle = 198f,
        sweepAngle = 66f,
        useCenter = false,
        topLeft = Offset(c.x - r * 0.70f, c.y - r * 0.70f),
        size = Size(r * 1.40f, r * 1.40f),
        style = Stroke(r * 0.17f, cap = StrokeCap.Round),
    )
    // The small glint on the other side.
    drawArc(
        Color.White.copy(alpha = 0.85f),
        startAngle = 18f,
        sweepAngle = 26f,
        useCenter = false,
        topLeft = Offset(c.x - r * 0.72f, c.y - r * 0.72f),
        size = Size(r * 1.44f, r * 1.44f),
        style = Stroke(r * 0.07f, cap = StrokeCap.Round),
    )
}
