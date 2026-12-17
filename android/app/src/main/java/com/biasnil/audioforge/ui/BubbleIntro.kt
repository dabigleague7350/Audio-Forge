package com.biasnil.audioforge.ui

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** How long the bubble transition runs. Kept a little shorter than the intro sound so the app is
 *  already there, rising, while the last of the sound plays. */
private const val INTRO_MS = 3000L

/** When in the run (0..1) the screen starts rising in from below: as the last bubbles clear the top. */
private const val REVEAL_AT = 0.66f

/**
 * Whether the library screen (title bar, lists, mini player, tab bar) is out of the way, below the
 * screen, so only the background is left: held while the bubble transition plays (everything then
 * slides up from the bottom as the bubbles clear) and while Clear mode is on.
 */
object UiReveal {
    /** True from launch until the bubbles have cleared (released at once if there is no intro). */
    var introHolding by mutableStateOf(true)
    /** True until the startup storage-access prompt has been answered or is known to be unnecessary. */
    var permissionPending by mutableStateOf(true)
    /** Clear mode: all the buttons are hidden so the bubbles can be popped. */
    var cleanScreen by mutableStateOf(false)
    /** True while a full-screen page (Now Playing, a game page) is on top: the floating Clear button stays out of its way. */
    var fullPage by mutableStateOf(false)
    val hidden: Boolean get() = permissionPending || introHolding || cleanScreen
}

/**
 * One bubble of the transition: where it starts across the screen ([x], 0..1), its size in dp, how
 * much it drifts sideways and how fast it wobbles, how late it joins the stream ([delay], 0..0.3), and
 * how far it travels before it is gone ([reach], a multiple of the screen height).
 */
private class TransitBubble(
    val x: Float,
    val size: Float,
    val amp: Float,
    val freq: Float,
    val phase: Float,
    val delay: Float,
    val reach: Float,
    /** 0 = behind the others (small, hazy), 1 = in front (big, crisp). */
    val depth: Float,
)

private fun smooth01(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * The app's launch transition, built like the bubble wipes of the pineapple-dwelling cartoon: a thick
 * column of bubbles of every size surges up out of the bottom of the screen, wobbling and jostling as
 * it climbs, a handful of big slow ones drifting through it. The leading bubbles reach the top and
 * sail off; the whole stream follows, thinning as it goes, and the app rises into the gap they leave
 * with a final soft pop of foam.
 *
 * It starts with the intro sound (so it only appears when the sound plays), runs once per launch and
 * takes no touches. Everything is drawn from one pre-built list and one unit-sized bubble brush, and
 * bubbles that are off screen cost nothing, so a frame is a few hundred cheap draw calls.
 */
@Composable
fun BubbleIntroOverlay() {
    var done by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    val bubbles = remember {
        val random = Random(1999)
        val list = ArrayList<TransitBubble>(240)
        // The stream: many small bubbles, fewer big ones (size cubed, so the giants are rare), rising
        // at slightly different speeds so the column churns instead of moving as one sheet.
        for (k in 0 until 224) {
            val big = random.nextFloat()
            val depth = random.nextFloat()
            list.add(
                TransitBubble(
                    x = random.nextFloat(),
                    size = 7f + big * big * big * 74f,
                    amp = 2f + random.nextFloat() * 9f,
                    freq = 0.7f + random.nextFloat() * 1.6f,
                    phase = random.nextFloat(),
                    delay = random.nextFloat() * 0.22f,
                    reach = 1.16f + random.nextFloat() * 0.30f,
                    depth = depth,
                )
            )
        }
        // A few heroes: big, slow, glassy bubbles that drift up behind the stream.
        for (k in 0 until 5) {
            list.add(
                TransitBubble(
                    x = 0.08f + random.nextFloat() * 0.84f,
                    size = 104f + random.nextFloat() * 86f,
                    amp = 7f + random.nextFloat() * 7f,
                    freq = 0.28f + random.nextFloat() * 0.22f,
                    phase = random.nextFloat(),
                    delay = random.nextFloat() * 0.10f,
                    reach = 0.92f + random.nextFloat() * 0.12f,
                    depth = 1f,
                )
            )
        }
        // Far ones first, so the near, big ones are drawn on top.
        list.sortedBy { it.depth }
    }
    // The cartoon bubble body, drawn at radius 1 and scaled to each bubble: a pale blue-glass middle,
    // a bright rim and a clear centre, the way the show's bubbles look.
    val body = remember {
        Brush.radialGradient(
            0f to Color(0xFFF2FDFF).copy(alpha = 0.05f),
            0.55f to Color(0xFF9FE9FF).copy(alpha = 0.16f),
            0.86f to Color(0xFFD6F7FF).copy(alpha = 0.34f),
            1f to Color(0xFF6FC8EE).copy(alpha = 0.52f),
            center = Offset.Zero,
            radius = 1f,
        )
    }
    val sheen = remember {
        Brush.radialGradient(
            0f to Color.White.copy(alpha = 0.95f),
            0.55f to Color.White.copy(alpha = 0.55f),
            1f to Color.White.copy(alpha = 0f),
            center = Offset.Zero,
            radius = 1f,
        )
    }
    LaunchedEffect(Unit) {
        // Never draw behind the Android storage prompt.
        while (UiReveal.permissionPending) delay(50)
        // No intro sound (sounds off, or a song is playing): nothing to wait for, so nothing is held back.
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
        val unit = 1.dp.toPx()
        // The stream keeps a little water haze at the bottom that thins out as everything leaves.
        val haze = (1f - smooth01(p / 0.72f)) * 0.5f
        if (haze > 0.01f) {
            drawRect(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    1f to Color(0xFF2FA8DC).copy(alpha = 0.42f * haze),
                    startY = h * 0.55f,
                    endY = h,
                ),
                topLeft = Offset(0f, h * 0.55f),
                size = Size(w, h * 0.45f),
            )
        }
        // The whole column boils: a slow sideways sway of everything, like looking up through water.
        val boil = sin(2.0 * PI * p * 2.2).toFloat() * 5f * unit
        bubbles.forEach { b ->
            val local = ((p - b.delay) / (1f - b.delay)).coerceIn(-1f, 1f)
            if (local <= 0f) return@forEach
            val r = (b.size * unit / 2f) * (0.62f + 0.38f * b.depth)
            // Buoyancy: a slow start, then a steady climb; big hero bubbles float slower.
            val climb = (local * local * (3f - 2f * local) * 0.55f + local * 0.45f)
            val travel = (h + 2f * r) * b.reach
            val y = h + r - travel * climb
            if (y + r < -unit || y - r > h + unit) return@forEach
            val sway = sin(2.0 * PI * (p * b.freq + b.phase)).toFloat() * b.amp * unit * (0.6f + 0.6f * b.depth)
            val x = b.x * w + sway + boil
            if (x + r < 0f || x - r > w) return@forEach
            // Bubbles squish slightly as they rise and wobble, and pop out of sight at the very top.
            val wobble = sin(2.0 * PI * (p * 2.4f + b.phase)).toFloat() * 0.05f
            val fadeEdge = ((y + r) / (h * 0.16f)).coerceIn(0f, 1f)
            val alpha = ((0.42f + 0.58f * b.depth) * fadeEdge).coerceIn(0f, 1f)
            if (alpha <= 0.02f || r < 1.2f) return@forEach
            withTransform({
                translate(x, y)
                scale(r * (1f + wobble), r * (1f - wobble), pivot = Offset.Zero)
            }) {
                drawTransitBubble(body, sheen, alpha, rim = (1.8f * unit / r).coerceAtLeast(0.032f))
            }
        }
        // The last bubble pops into a soft ring of foam as the app rises through it.
        val tail = ((p - 0.80f) / 0.20f).coerceIn(0f, 1f)
        if (tail in 0.001f..0.999f) {
            val fade = (1f - tail).coerceIn(0f, 1f)
            val radius = h * (0.15f + 0.55f * tail)
            drawCircle(
                Color.White.copy(alpha = 0.42f * fade),
                radius = radius,
                center = Offset(w / 2f, h * 0.9f),
                style = Stroke(width = 10.dp.toPx() * fade + 1f),
            )
            drawCircle(
                Color(0xFFBFF4FF).copy(alpha = 0.22f * fade),
                radius = radius * 0.72f,
                center = Offset(w / 2f, h * 0.9f),
            )
        }
    }
}

/**
 * A cartoon bubble in unit size (radius 1; the canvas is already scaled): glassy blue body, thick
 * bright rim, the big oval window reflection of the show's bubbles, and a small glint on the far side.
 */
private fun DrawScope.drawTransitBubble(body: Brush, sheen: Brush, alpha: Float, rim: Float) {
    drawCircle(body, radius = 1f, center = Offset.Zero, alpha = alpha)
    // The window: a wide, soft oval of light across the upper left.
    withTransform({
        translate(-0.30f, -0.34f)
        scale(0.52f, 0.34f, pivot = Offset.Zero)
    }) {
        drawCircle(sheen, radius = 1f, center = Offset.Zero, alpha = 0.85f * alpha)
    }
    // A smaller glint opposite it, and the rim.
    drawCircle(Color.White.copy(alpha = 0.55f * alpha), radius = 0.11f, center = Offset(0.30f, 0.20f))
    drawCircle(Color.White.copy(alpha = 0.20f * alpha), radius = 0.055f, center = Offset(0.18f, 0.42f))
    drawCircle(
        Color.White.copy(alpha = 0.72f * alpha),
        radius = 1f - rim / 2f,
        center = Offset.Zero,
        style = Stroke(rim),
    )
    // Water gathered at the bottom of the glass, like the background bubbles.
    drawArc(
        Color(0xFF9DEBFF).copy(alpha = 0.38f * alpha),
        startAngle = 32f,
        sweepAngle = 56f,
        useCenter = false,
        topLeft = Offset(-0.84f, -0.84f),
        size = Size(1.68f, 1.68f),
        style = Stroke(0.06f, cap = StrokeCap.Round),
    )
}
