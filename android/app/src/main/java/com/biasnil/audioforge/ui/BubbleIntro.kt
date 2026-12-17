package com.biasnil.audioforge.ui

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** How long the bubble transition runs: the length of the intro sound. */
private const val INTRO_MS = 4200L

/** When in the run (0..1) the screen starts sliding up: only after the bubbles have started to leave, never before them. */
private const val REVEAL_AT = 0.62f

/**
 * Whether the library screen (title bar, lists, mini player, tab bar) is out of the way, below the
 * screen, so only the background is left: held while the bubble intro plays (everything then slides
 * up from the bottom as the bubbles clear) and while Clean screen is on.
 */
object UiReveal {
    /** True from launch until the bubbles have cleared (released at once if there is no intro). */
    var introHolding by mutableStateOf(true)
    /** True until the startup storage-access prompt has been answered or is known to be unnecessary. */
    var permissionPending by mutableStateOf(true)
    /** Clean screen: all the buttons are hidden so the bubbles can be popped. */
    var cleanScreen by mutableStateOf(false)
    /** True while a full-screen page (Now Playing, a game page) is on top: the floating Clear button stays out of its way. */
    var fullPage by mutableStateOf(false)
    val hidden: Boolean get() = permissionPending || introHolding || cleanScreen
}

/**
 * One bubble of the wipe: across the screen ([x], 0..1), how far through the curtain it sits ([u], 0 = its leading
 * edge, 1 = its trailing edge), its size (dp across), how it sways, and when it pops instead of floating off ([popAt],
 * 0 = never).
 */
private class WipeBubble(
    val x: Float,
    val u: Float,
    val size: Float,
    val sway: Float,
    val phase: Float,
    val popAt: Float,
)

private fun smooth01(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * The bubble transition that goes with the intro sound, built like the bubble wipe of a certain pineapple-dwelling
 * cartoon: a curtain of bubbles of every size surges up from the bottom edge of the screen in one go, with a
 * wobble, covering everything in blue water and foam as it climbs. The leading edge reaches the top, and then the
 * trailing edge follows it up: the curtain floats off the top (a few bubbles pop on the way) and the app is
 * revealed beneath it, sliding up as the last bubbles leave. It starts the moment the sound does (so it only shows
 * when the sound plays), runs once per launch and takes no touches.
 *
 * Everything is drawn from one pre-built list of bubbles and one unit-sized bubble brush, so a frame is only a
 * few hundred cheap draw calls.
 */
@Composable
fun BubbleIntroOverlay() {
    val container = LocalAppContainer.current
    val redesignIntro by container.store.settings
        .map { it.redesignIntro }
        .distinctUntilChanged()
        .collectAsStateWithLifecycle(initialValue = false)
    if (!redesignIntro) {
        SideEffect { UiReveal.introHolding = false }
        return
    }
    var done by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    val bubbles = remember {
        val random = Random(2007)
        val list = ArrayList<WipeBubble>(300)
        // Foam: many small bubbles, a few big ones (the size is cubed so the big ones are rare).
        for (k in 0 until 300) {
            val big = random.nextFloat()
            list.add(
                WipeBubble(
                    x = random.nextFloat() * 1.12f - 0.06f,
                    u = random.nextFloat(),
                    size = 14f + big * big * big * 210f,
                    sway = 3f + random.nextFloat() * 12f,
                    phase = random.nextFloat(),
                    popAt = if (random.nextFloat() < 0.28f) 0.62f + random.nextFloat() * 0.30f else 0f,
                )
            )
        }
        // Small ones first, so the big, near ones are drawn on top.
        list.sortedBy { it.size }
    }
    val body = remember {
        Brush.radialGradient(
            0f to Color(0xFFBDF8FF).copy(alpha = 0.06f),
            0.70f to Color(0xFFBDF8FF).copy(alpha = 0.10f),
            0.90f to Color.White.copy(alpha = 0.26f),
            1f to Color(0xFF45E0D0).copy(alpha = 0.40f),
            center = Offset.Zero,
            radius = 1f,
        )
    }
    LaunchedEffect(Unit) {
        // Do not let the theme, library, or intro appear behind the Android storage prompt.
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
        // The leading edge of the curtain (the screen's y it has reached) and its trailing edge: the front rushes
        // up first; the back follows once the front has covered the top, so for a moment everything is covered.
        val front = h * (1.10f - 1.35f * smooth01(p / 0.58f))
        val back = h * (1.35f - 1.75f * smooth01((p - 0.40f) / 0.60f))
        if (back <= front) return@Canvas
        // The water: a blue haze between the two edges, soft at both, thicker towards the bottom of the curtain.
        val soft = h * 0.14f
        val top = front - soft
        val span = back - front + 2f * soft
        val fade = (soft / span).coerceIn(0.01f, 0.45f)
        drawRect(
            Brush.verticalGradient(
                0f to Color.Transparent,
                fade to Color(0xFF45E0D0).copy(alpha = 0.55f),
                1f - fade to Color(0xFF145B78).copy(alpha = 0.72f),
                1f to Color.Transparent,
                startY = top,
                endY = top + span,
            ),
            topLeft = Offset(0f, top),
            size = androidx.compose.ui.geometry.Size(w, span),
        )
        bubbles.forEach { b ->
            // Each bubble keeps its place in the curtain (u), so the whole mass rises, stretches and then thins out.
            val wave = sin(2.0 * PI * (p * 2.6f + b.phase)).toFloat()
            val y = front + (back - front) * b.u + wave * 6f * unit
            val x = (b.x * w) + sin(2.0 * PI * (p * 1.7f + b.phase * 1.3f)).toFloat() * b.sway * unit
            val radius = b.size * unit / 2f
            if (y + radius < 0f || y - radius > h) return@forEach
            if (b.popAt > 0f && p >= b.popAt) {
                val k = (p - b.popAt) / 0.07f
                if (k < 1f) drawBubblePop(Offset(x, y), radius, k)
                return@forEach
            }
            // A bubble swells as the leading edge reaches it, and gets clearer the nearer (bigger) it is.
            val grow = smooth01((y - front) / (h * 0.10f) + 0.35f).let { 1f - (1f - it) * 0.70f }
            val near = (b.size / 220f).coerceIn(0f, 1f)
            val alpha = (0.60f + 0.40f * near).coerceAtMost(1f)
            val wobble = 0.04f * sin(2.0 * PI * (p * 3.2f + b.phase)).toFloat()
            val r = radius * grow
            if (r < 1f) return@forEach
            withTransform({
                translate(x, y)
                scale(r * (1f + wobble), r * (1f - wobble), pivot = Offset.Zero)
            }) {
                drawIntroBubble(body, alpha, rim = (1.6f * unit / r).coerceAtLeast(0.035f))
            }
        }
    }
}

/**
 * A bubble in unit size (radius 1; the canvas is scaled to the real size): a clear glass body, a thin bright
 * rim, one clean curved window reflection, a small glint on the far side and a soft crescent of light
 * gathered at the bottom, like the glass bubbles of the background.
 */
private fun DrawScope.drawIntroBubble(body: Brush, alpha: Float, rim: Float) {
    drawCircle(body, radius = 1f, center = Offset.Zero, alpha = alpha)
    drawCircle(Color.White.copy(alpha = 0.80f * alpha), radius = 1f - rim / 2f, center = Offset.Zero, style = Stroke(rim))
    // The bottom crescent: light that went through the bubble and gathers on the far side.
    drawArc(
        Color(0xFFBDF3FF).copy(alpha = 0.40f * alpha),
        startAngle = 25f,
        sweepAngle = 70f,
        useCenter = false,
        topLeft = Offset(-0.82f, -0.82f),
        size = Size(1.64f, 1.64f),
        style = Stroke(0.075f, cap = StrokeCap.Round),
    )
    // The window reflection along the upper left, tapering into a small glint on the other side.
    drawArc(
        Color.White.copy(alpha = 0.92f * alpha),
        startAngle = 200f,
        sweepAngle = 58f,
        useCenter = false,
        topLeft = Offset(-0.68f, -0.68f),
        size = Size(1.36f, 1.36f),
        style = Stroke(0.085f, cap = StrokeCap.Round),
    )
    drawArc(
        Color.White.copy(alpha = 0.75f * alpha),
        startAngle = 270f,
        sweepAngle = 18f,
        useCenter = false,
        topLeft = Offset(-0.68f, -0.68f),
        size = Size(1.36f, 1.36f),
        style = Stroke(0.045f, cap = StrokeCap.Round),
    )
}

/** A bubble bursting: its skin flies outwards as a thinning ring with a few droplets, over [k] 0..1. */
private fun DrawScope.drawBubblePop(c: Offset, r: Float, k: Float) {
    val fade = 1f - k
    drawCircle(
        Color.White.copy(alpha = 0.75f * fade),
        radius = r * (1f + 0.45f * k),
        center = c,
        style = Stroke((r * 0.05f * fade).coerceAtLeast(1f)),
    )
    for (i in 0 until 7) {
        val angle = (i / 7f) * 2.0 * PI + r
        val reach = r * (1.05f + 0.9f * k)
        drawCircle(
            Color.White.copy(alpha = 0.85f * fade),
            radius = (r * 0.07f * fade).coerceAtLeast(0.8f),
            center = Offset(c.x + cos(angle).toFloat() * reach, c.y + sin(angle).toFloat() * reach),
        )
    }
}
