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
private const val INTRO_MS = 2000L

/** When in the run (0..1) the screen starts rising in from below: as the last bubbles clear the top. */
private const val REVEAL_AT = 0.52f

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
        val list = ArrayList<TransitBubble>(320)
        // A thick stream: hundreds of bubbles of every size, packed across the whole width, so the
        // screen fills within a few frames the way the cartoon's bubble wipes do.
        for (k in 0 until 300) {
            val big = random.nextFloat()
            val depth = 0.35f + random.nextFloat() * 0.65f
            list.add(
                TransitBubble(
                    x = random.nextFloat(),
                    size = 9f + big * big * big * 96f,
                    amp = 3f + random.nextFloat() * 11f,
                    freq = 0.9f + random.nextFloat() * 1.8f,
                    phase = random.nextFloat(),
                    // Most start just below the screen; a quarter are already up it, so it is never empty.
                    delay = 0f,
                    reach = 0.30f + random.nextFloat() * random.nextFloat() * 0.55f,
                    depth = depth,
                )
            )
        }
        // A dozen heroes floating slowly through the stream.
        for (k in 0 until 12) {
            list.add(
                TransitBubble(
                    x = 0.04f + random.nextFloat() * 0.92f,
                    size = 96f + random.nextFloat() * 84f,
                    amp = 8f + random.nextFloat() * 10f,
                    freq = 0.25f + random.nextFloat() * 0.3f,
                    phase = random.nextFloat(),
                    delay = 0f,
                    reach = 0.18f + random.nextFloat() * 0.34f,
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
        // A breath of clean water at the bottom, gone by the time the stream is up.
        val haze = (1f - (p / 0.5f)).coerceIn(0f, 1f) * 0.35f
        if (haze > 0.01f) {
            drawRect(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    1f to Color(0xFF2FA8DC).copy(alpha = 0.30f * haze),
                    startY = h * 0.60f,
                    endY = h,
                ),
                topLeft = Offset(0f, h * 0.60f),
                size = Size(w, h * 0.40f),
            )
        }
        // The whole column boils: a slow sideways sway of everything, like looking up through water.
        val boil = sin(2.0 * PI * p * 2.2).toFloat() * 5f * unit
        bubbles.forEach { b ->
            val local = p
            val r = (b.size * unit / 2f) * (0.55f + 0.45f * b.depth)
            // Fast, buoyant climb: everything moves up at once, the whole column reaching the top in
            // about two thirds of the run, a little faster the further it has come.
            val climb = (local * 1.55f).coerceIn(0f, 1.6f)
            val travel = (h + 2f * r)
            val y = h + r - (b.reach + climb) * travel
            if (y + r < -unit || y - r > h + unit) return@forEach
            val sway = sin(2.0 * PI * (p * b.freq + b.phase)).toFloat() * b.amp * unit * (0.6f + 0.6f * b.depth)
            val x = b.x * w + sway + boil
            if (x + r < 0f || x - r > w) return@forEach
            // Bubbles squish slightly as they rise and wobble, and pop out of sight at the very top.
            val wobble = sin(2.0 * PI * (p * 2.4f + b.phase)).toFloat() * 0.05f
            val fadeEdge = ((y + r) / (h * 0.14f)).coerceIn(0f, 1f)
            val alpha = ((0.82f + 0.18f * b.depth) * fadeEdge).coerceIn(0f, 1f)
            if (alpha <= 0.02f || r < 1.2f) return@forEach
            withTransform({
                translate(x, y)
                scale(r * (1f + wobble), r * (1f - wobble), pivot = Offset.Zero)
            }) {
                drawTransitBubble(body, sheen, alpha, rim = (2.6f * unit / r).coerceAtLeast(0.055f))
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
    // The thick crescent window of the cartoon bubbles: a bold white arc across the upper left,
    // tapering at both ends, with a smaller glint on the far side.
    drawArc(
        Color.White.copy(alpha = 0.96f * alpha),
        startAngle = 186f,
        sweepAngle = 78f,
        useCenter = false,
        topLeft = Offset(-0.70f, -0.70f),
        size = Size(1.40f, 1.40f),
        style = Stroke(0.20f, cap = StrokeCap.Round),
    )
    withTransform({
        translate(0.34f, 0.30f)
        scale(0.26f, 0.15f, pivot = Offset.Zero)
    }) {
        drawCircle(sheen, radius = 1f, center = Offset.Zero, alpha = 0.75f * alpha)
    }
    drawCircle(Color.White.copy(alpha = 0.55f * alpha), radius = 0.055f, center = Offset(0.20f, 0.52f))
    // The thick rim.
    drawCircle(
        Color.White.copy(alpha = 0.92f * alpha),
        radius = 1f - rim / 2f,
        center = Offset.Zero,
        style = Stroke(rim),
    )
    // Cool water gathered at the bottom of the glass.
    drawArc(
        Color(0xFF9DEBFF).copy(alpha = 0.34f * alpha),
        startAngle = 30f,
        sweepAngle = 60f,
        useCenter = false,
        topLeft = Offset(-0.86f, -0.86f),
        size = Size(1.72f, 1.72f),
        style = Stroke(0.05f, cap = StrokeCap.Round),
    )
}
