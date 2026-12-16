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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** How long the bubble transition runs: the length of the intro sound. */
private const val INTRO_MS = 4200L

/** When in the run (0..1) the screen starts sliding up: only after the bubbles have started to leave, never before them. */
private const val REVEAL_AT = 0.82f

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
 * One bubble of the transition: where it ends up on the screen ([tx], [ty], as fractions), how big it is
 * (dp across), when in the run it bursts out ([born], 0..1: the lower ones first, so the burst climbs the
 * screen), how fast it floats off the top afterwards ([lift], in screens), how it sways, and when it pops
 * instead ([popAt], 0 = it floats off whole).
 */
private class WipeBubble(
    val tx: Float,
    val ty: Float,
    val size: Float,
    val born: Float,
    val lift: Float,
    val sway: Float,
    val phase: Float,
    val popAt: Float,
)

/**
 * The bubble transition that goes with the intro sound, like the scene change of a certain pineapple-dwelling
 * cartoon: a burst of bubbles of every size shoots out of the bottom of the screen, climbing it as they go
 * (a soft blue tint rises with them, with no edge of its own), fills it, and then the bubbles float up and off
 * the top (a few pop on the way) and only then does the app slide up. It starts the moment the sound does (so
 * it only shows when the sound plays), runs once per launch, and takes no touches.
 */
@Composable
fun BubbleIntroOverlay() {
    var done by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    val bubbles = remember {
        val random = Random(64)
        // An even spread over the whole screen (a jittered grid) so nothing is left bare, in every size.
        val columns = 8
        val rows = 14
        val list = ArrayList<WipeBubble>(columns * rows)
        for (row in 0 until rows) {
            for (column in 0 until columns) {
                val tx = (column + random.nextFloat()) / columns * 1.06f - 0.03f
                val ty = (row + random.nextFloat()) / rows
                val big = random.nextFloat()
                list.add(
                    WipeBubble(
                        tx = tx,
                        ty = ty,
                        size = 20f + big * big * big * 150f,
                        // The bottom of the screen bursts first, the top last.
                        born = 0.02f + (1f - ty) * 0.17f + random.nextFloat() * 0.06f,
                        lift = 0.9f + random.nextFloat() * 1.3f,
                        sway = 4f + random.nextFloat() * 10f,
                        phase = random.nextFloat(),
                        popAt = if (random.nextFloat() < 0.35f) 0.56f + random.nextFloat() * 0.24f else 0f,
                    )
                )
            }
        }
        // Small ones first, so the big, near ones are drawn on top.
        list.sortedBy { it.size }
    }
    // One unit-sized bubble body, drawn at every size by scaling the canvas: clear in the middle, brighter
    // and a little blue towards the rim, like the glass bubbles of the background.
    val body = remember {
        Brush.radialGradient(
            0f to Color(0xFFD8F6FF).copy(alpha = 0.05f),
            0.70f to Color(0xFFD8F6FF).copy(alpha = 0.09f),
            0.90f to Color.White.copy(alpha = 0.22f),
            1f to Color(0xFF9ADFF5).copy(alpha = 0.36f),
            center = Offset.Zero,
            radius = 1f,
        )
    }
    LaunchedEffect(Unit) {
        // Do not let the theme, library, or intro appear behind the Android storage prompt.
        while (UiReveal.permissionPending) delay(50)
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
        // The tint: it climbs the screen behind the burst (its top is a long soft fade, never a line), holds
        // while the bubbles fill the screen, then fades out as they leave.
        val front = smooth((p / 0.34f).coerceIn(0f, 1f))
        val strength = 0.78f * (1f - smooth(((p - 0.56f) / 0.32f).coerceIn(0f, 1f)))
        if (strength > 0.004f) {
            // Where the tint starts, as a fraction of the screen height (above 0 = it already covers all of it),
            // and how long its fade-in is: the tint is a soft haze that thickens downwards, never a line.
            val band = 0.40f
            val edge = (1f + band) * (1f - front) - band
            fun tint(f: Float): Color =
                lerp(Color(0xFF7FD6FF), Color(0xFF0B5FB0), f).copy(alpha = ((f - edge) / band).coerceIn(0f, 1f) * strength)
            val s1 = edge.coerceIn(0f, 1f)
            val s2 = (edge + band).coerceIn(0f, 1f)
            drawRect(Brush.verticalGradient(0f to tint(0f), s1 to tint(s1), s2 to tint(s2), 1f to tint(1f)))
        }
        val origin = Offset(w * 0.5f, h * 1.04f)
        val unit = 1.dp.toPx()
        bubbles.forEach { b ->
            // The burst: out of the bottom of the screen to its place, quick and with a little overshoot.
            val burst = ((p - b.born) / 0.22f).coerceIn(0f, 1f)
            if (burst <= 0f) return@forEach
            val back = burst - 1f
            val ease = 1f + 2.4f * back * back * back + 1.4f * back * back
            // It never parks at its burst destination: upward drift begins as soon as it is born
            // and continues through the entire wipe, so the screen is always in motion.
            val age = (p - b.born).coerceAtLeast(0f)
            val rise = age * b.lift * h * 1.35f
            val radius = b.size * unit / 2f * (0.30f + 0.70f * ease)
            val x = origin.x + (b.tx * w - origin.x) * ease + sin(2.0 * PI * (p * 2f + b.phase)).toFloat() * b.sway * unit * burst
            val y = origin.y + (b.ty * h - origin.y) * ease - rise
            if (y + radius < 0f) return@forEach
            if (b.popAt > 0f && p >= b.popAt) {
                val k = (p - b.popAt) / 0.07f
                if (k < 1f) drawBubblePop(Offset(x, y), radius, k)
                return@forEach
            }
            // The nearer (bigger) a bubble, the clearer it is; it wobbles a little as it floats.
            val near = (b.size / 170f).coerceIn(0f, 1f)
            val alpha = (0.55f + 0.45f * near) * burst.coerceAtMost(1f)
            val wobble = 0.035f * sin(2.0 * PI * (p * 3f + b.phase)).toFloat()
            withTransform({
                translate(x, y)
                scale(radius * (1f + wobble), radius * (1f - wobble), pivot = Offset.Zero)
            }) {
                drawIntroBubble(body, alpha, rim = (1.6f * unit / radius).coerceAtLeast(0.035f))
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
