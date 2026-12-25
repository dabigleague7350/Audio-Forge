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

/**
 * How long the bubble transition runs. Round 10 took it from 3.4 s to 2.2 s: it is the first thing
 * anybody sees, and the first second of it was a still, empty screen while the app waited for the
 * sound to load. The stream now starts moving on the first frame and is gone in a little over two.
 */
private const val INTRO_MS = 2200L

/** When in the run (0..1) the screen starts rising in from below: as the last bubbles clear the top. */
private const val REVEAL_AT = 0.58f

/** The longest the run waits for its own sound; past this the bubbles go without it. */
private const val SOUND_WAIT_MS = 900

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
 * One bubble of the transition: where it sits across the screen ([x], 0..1), its size in dp, how much
 * it drifts sideways and how fast it wobbles, how far below the bottom edge it is waiting when the
 * transition starts ([start], a share of the screen height) and how fast it climbs ([travel], how much
 * of its own journey it covers by the end).
 */
private class TransitBubble(
    val x: Float,
    val size: Float,
    val amp: Float,
    val freq: Float,
    val phase: Float,
    /** How far below the bottom edge it waits when the transition starts, as a share of the height. */
    val start: Float,
    /** How much of its climb it still has to do: 1 = it only just clears the top by the end. */
    val travel: Float,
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
        val list = ArrayList<TransitBubble>(338)
        // A thick stream, and every single bubble starts *below* the bottom edge (Round 8: they used to
        // begin halfway up the screen, so the stream looked like it came out of the middle). Each one waits
        // its own depth under the screen, so they arrive in a long, steady column instead of all at once.
        for (k in 0 until 320) {
            val big = random.nextFloat()
            val depth = 0.35f + random.nextFloat() * 0.65f
            list.add(
                TransitBubble(
                    x = random.nextFloat(),
                    size = 9f + big * big * big * 92f,
                    amp = 3f + random.nextFloat() * 11f,
                    freq = 0.9f + random.nextFloat() * 1.8f,
                    phase = random.nextFloat(),
                    // Up to two and a half screens of waiting room below the bottom edge.
                    start = random.nextFloat() * random.nextFloat() * 2.5f,
                    // Everything has passed the top edge by the time the transition ends.
                    travel = 1.05f + random.nextFloat() * 0.9f,
                    depth = depth,
                )
            )
        }
        // Two dozen heroes floating slowly through the stream, also from below.
        for (k in 0 until 18) {
            list.add(
                TransitBubble(
                    x = 0.04f + random.nextFloat() * 0.92f,
                    size = 92f + random.nextFloat() * 86f,
                    amp = 8f + random.nextFloat() * 10f,
                    freq = 0.25f + random.nextFloat() * 0.3f,
                    phase = random.nextFloat(),
                    start = random.nextFloat() * 1.6f,
                    travel = 1.15f + random.nextFloat() * 0.5f,
                    depth = 1f,
                )
            )
        }
        // A second wave from deeper down, so the end of the stream is as full as its start.
        for (k in 0 until 230) {
            val big = random.nextFloat()
            list.add(
                TransitBubble(
                    x = random.nextFloat(),
                    size = 9f + big * big * big * 92f,
                    amp = 3f + random.nextFloat() * 11f,
                    freq = 0.9f + random.nextFloat() * 1.8f,
                    phase = random.nextFloat(),
                    start = 1.3f + random.nextFloat() * 2.5f,
                    travel = 1f + random.nextFloat() * 0.05f,
                    depth = 0.35f + random.nextFloat() * 0.65f,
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
        while (AeroSounds.introStartMs == 0L && waited < SOUND_WAIT_MS) {
            delay(50)
            waited += 50
        }
        // If the sound is late (or never comes) the bubbles still run, from this moment: a quieter
        // intro is better than an empty screen that waits for one.
        val started = AeroSounds.introStartMs.takeIf { it != 0L } ?: SystemClock.uptimeMillis()
        while (true) {
            withFrameNanos { }
            val elapsed = SystemClock.uptimeMillis() - started
            if (elapsed >= INTRO_MS) break
            // Eased out: the stream is already climbing in the first frames instead of easing in from
            // a standstill, which is what made the start feel slow.
            val raw = (elapsed.toFloat() / INTRO_MS).coerceIn(0f, 1f)
            progress = 1f - (1f - raw) * (1f - raw)
            if (raw >= REVEAL_AT) UiReveal.introHolding = false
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
            // A buoyant climb from under the bottom edge: each bubble waits its own depth below the screen
            // and then rises all the way past the top, a little quicker the higher it gets.
            val rise = local * b.travel
            val travel = (1f + b.start) * h + 2f * r
            // Near the end the stream scrambles: each bubble darts higher and aside by its own amount.
            val scramble = smooth01((p - 0.7f) / 0.25f)
            val y = h + r + b.start * h - rise * travel - scramble * ((b.phase * 7.3f) % 1f) * h * 0.18f
            if (y + r < -unit || y - r > h + unit) return@forEach
            val sway = sin(2.0 * PI * (p * b.freq + b.phase)).toFloat() * b.amp * unit * (0.6f + 0.6f * b.depth)
            val x = b.x * w + sway + boil + scramble * sin(b.phase * 40f + p * 9f) * 28f * unit
            if (x + r < 0f || x - r > w) return@forEach
            // Bubbles squish slightly as they rise and wobble, and pop out of sight at the very top.
            val wobble = sin(2.0 * PI * (p * 2.4f + b.phase)).toFloat() * 0.05f
            val fadeEdge = ((y + r) / (h * 0.14f)).coerceIn(0f, 1f)
            val alpha = ((0.82f + 0.18f * b.depth) * fadeEdge).coerceIn(0f, 1f)
            if (alpha <= 0.02f || r < 1.2f) return@forEach
            // Keep the denser 338-bubble stream affordable at startup: small bubbles use a simple body
            // and rim, while only larger bubbles receive the full multi-layer glass reflection.
            withTransform({
                translate(x, y)
                scale(r * (1f + wobble), r * (1f - wobble), pivot = Offset.Zero)
            }) {
                val rimWidth = (2.6f * unit / r).coerceAtLeast(0.055f)
                if (r < 20f * unit) {
                    drawCircle(body, radius = 1f, center = Offset.Zero, alpha = alpha)
                    drawCircle(
                        Color.White.copy(alpha = 0.85f * alpha),
                        radius = 1f - rimWidth / 2f,
                        center = Offset.Zero,
                        style = Stroke(rimWidth),
                    )
                } else {
                    drawTransitBubble(body, sheen, alpha, rim = rimWidth)
                }
            }
        }
        // The last bubble pops into a soft ring of foam as the app rises through it.
        val tail = ((p - 0.84f) / 0.16f).coerceIn(0f, 1f)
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
