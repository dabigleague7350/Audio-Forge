package com.biasnil.audioforge.ui

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Shared pieces of the redesigned looks (Aqua, Aurora day, Dark Aero, Metro, Technozen).
 *
 * Every scene is drawn from code (no pictures): a layer that never changes, and a layer that reads a 60 second
 * clock (the glass bubbles a 4 minute one) while drawing, so nothing recomposes while it plays. Cycle counts are
 * whole numbers, so the loop has no jump.
 *
 * "More than just bubbles": besides the glass bubbles every scene now has its own living things (fish, turtles,
 * butterflies, glass diamonds, live tiles, cubes ...) that react when you touch the background -- they dart away,
 * spin or flip -- on top of the ripple the touch already makes. Settings -> Appearance -> "Scenery life" sets how
 * many of them there are (off / calm / lively).
 */
object SceneLife {
    /** 0 off, 1 calm, 2 lively. */
    @Volatile
    var level: Int = 1
}

/** One thing in a scene: where (fractions of the screen), how big, how many times it loops per minute and its phase. */
internal class Mote(val x: Float, val y: Float, val size: Float, val cycles: Int, val phase: Float)

/** One step of the scenery clock: about 30 a second is smooth for motion this slow. */
private const val AMBIENT_STEP_MS = 33L

/**
 * Calls [onStep] at a restrained ambient rate, and only while the owning screen is visible and
 * the app is in the foreground. This stops hidden theme canvases from competing with active UI.
 */
@Composable
internal fun DriftLoop(onStep: (elapsedMs: Long) -> Unit) {
    val running = LocalBackdropAnimated.current
    val owner = LocalLifecycleOwner.current
    val latestStep by rememberUpdatedState(onStep)
    LaunchedEffect(running, owner) {
        if (!running) return@LaunchedEffect
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // Start a fresh elapsed-time window each time this screen becomes active. That way a
            // covered/backgrounded scene resumes from its last phase instead of jumping with uptime.
            var lastStepAt = SystemClock.uptimeMillis()
            while (true) {
                delay(AMBIENT_STEP_MS)
                val now = SystemClock.uptimeMillis()
                val elapsed = (now - lastStepAt).coerceAtLeast(0L)
                lastStepAt = now
                latestStep(elapsed)
            }
        }
    }
}

private fun ambientPhase(periodMs: Int): Float {
    val safePeriod = periodMs.coerceAtLeast(1)
    return (SystemClock.uptimeMillis() % safePeriod).toFloat() / safePeriod
}

/** Advance a clock only by time spent actively animating; hidden time is intentionally excluded. */
private fun advanceAmbientPhase(phase: Float, elapsedMs: Long, periodMs: Int): Float {
    val safePeriod = periodMs.coerceAtLeast(1)
    val advanced = phase + elapsedMs.coerceAtLeast(0L).toFloat() / safePeriod
    return advanced - floor(advanced)
}

/** A 0..1 clock that loops every [periodMs], retaining its phase while the backdrop is paused. */
@Composable
internal fun rememberAmbientClock(periodMs: Int): State<Float> {
    val safePeriod = periodMs.coerceAtLeast(1)
    val clock = remember(safePeriod) { mutableFloatStateOf(ambientPhase(safePeriod)) }
    DriftLoop { elapsed ->
        clock.floatValue = advanceAmbientPhase(clock.floatValue, elapsed, safePeriod)
    }
    return clock
}

/** One shared loop updates both scene and bubble clocks, rather than creating two frame jobs. */
@Composable
internal fun rememberSceneClocks(label: String): Pair<State<Float>, State<Float>> {
    val scenePeriod = MotionTokens.ambientLoopMs
    val bubblePeriod = MotionTokens.bubbleLoopMs
    val scene = remember(label) { mutableFloatStateOf(ambientPhase(scenePeriod)) }
    val bubbles = remember(label) { mutableFloatStateOf(ambientPhase(bubblePeriod)) }
    DriftLoop { elapsed ->
        scene.floatValue = advanceAmbientPhase(scene.floatValue, elapsed, scenePeriod)
        bubbles.floatValue = advanceAmbientPhase(bubbles.floatValue, elapsed, bubblePeriod)
    }
    return scene to bubbles
}

/** Paints a layer into its own GPU picture, which is reused on every frame where nothing in it changed. */
internal fun Modifier.cachedLayer(): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }

/** A sine wave of [cycles] whole turns per clock loop. */
internal fun wv(t: Float, cycles: Float, phase: Float): Float = sin(2.0 * PI * (t * cycles + phase)).toFloat()

internal fun fract(v: Float): Float = v - floor(v)

/** How many of a scene's living things to show for the "Scenery life" setting: [calm] on Calm, [lively] on Lively, none when off. */
internal fun lifeCount(calm: Int, lively: Int): Int = when (SceneLife.level) {
    0 -> 0
    1 -> calm
    else -> lively
}

/** 1 right after a touch, fading to 0 over about 1.4 seconds (0 when nothing was touched lately). */
internal fun touchFresh(now: Long): Float {
    val at = BackdropTouch.atMs
    if (at <= 0L) return 0f
    return (1f - (now - at) / 1400f).coerceIn(0f, 1f)
}

/**
 * How far [c] is pushed away from the last touch (in px): things near the finger dart away, things far away stay put.
 * [reach] is about how big the thing is.
 */
internal fun shy(c: Offset, reach: Float, now: Long): Offset {
    val fresh = touchFresh(now)
    if (fresh <= 0f) return Offset.Zero
    val dx = c.x - BackdropTouch.x
    val dy = c.y - BackdropTouch.y
    val d = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
    val range = reach * 5f
    if (d > range) return Offset.Zero
    val k = fresh * fresh * (1f - d / range) * reach * 2.2f
    return Offset(dx / d * k, dy / d * k)
}

/** 0..1: how close [c] is to a fresh touch (for things that spin, flip or glow instead of fleeing). */
internal fun nearTouch(c: Offset, reach: Float, now: Long): Float {
    val fresh = touchFresh(now)
    if (fresh <= 0f) return 0f
    val dx = c.x - BackdropTouch.x
    val dy = c.y - BackdropTouch.y
    val d = sqrt(dx * dx + dy * dy)
    val range = reach * 4f
    return if (d >= range) 0f else fresh * (1f - d / range)
}

internal fun mix(a: Color, b: Color, f: Float): Color = androidx.compose.ui.graphics.lerp(a, b, f.coerceIn(0f, 1f))

/** A small tropical fish facing [dir] (1 right, -1 left), about 2 * [size] long, its tail swinging with [flick] (-1..1). */
internal fun DrawScope.sceneFish(c: Offset, size: Float, dir: Float, body: Color, fin: Color, flick: Float, p: Path) {
    fun pt(fx: Float, fy: Float) = Offset(c.x + dir * fx * size, c.y + fy * size)
    // Tail.
    p.reset()
    val tail = pt(-0.85f, 0f)
    p.moveTo(tail.x, tail.y)
    val t1 = pt(-1.55f, -0.55f + flick * 0.35f)
    val t2 = pt(-1.55f, 0.55f + flick * 0.35f)
    p.lineTo(t1.x, t1.y)
    p.lineTo(t2.x, t2.y)
    p.close()
    drawPath(p, fin)
    // Body.
    p.reset()
    val nose = pt(1f, 0f)
    p.moveTo(nose.x, nose.y)
    val a = pt(0.4f, -0.7f)
    val b = pt(-0.6f, -0.45f)
    val tailTop = pt(-0.9f, 0f)
    p.cubicTo(a.x, a.y, b.x, b.y, tailTop.x, tailTop.y)
    val b2 = pt(-0.6f, 0.45f)
    val a2 = pt(0.4f, 0.7f)
    p.cubicTo(b2.x, b2.y, a2.x, a2.y, nose.x, nose.y)
    p.close()
    drawPath(p, body)
    // A fin on top, a glossy stripe and the eye.
    drawCircle(Color.White.copy(alpha = 0.30f), radius = size * 0.22f, center = pt(0.1f, -0.22f))
    drawCircle(Color.White, radius = size * 0.13f, center = pt(0.62f, -0.12f))
    drawCircle(Color(0xFF10202E), radius = size * 0.07f, center = pt(0.65f, -0.12f))
}

/** A four-pointed twinkle. */
internal fun DrawScope.twinkle(c: Offset, r: Float, colour: Color, a: Float) {
    if (a <= 0f) return
    val col = colour.copy(alpha = (colour.alpha * a).coerceIn(0f, 1f))
    drawLine(col, Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = r * 0.16f + 0.8f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    drawLine(col, Offset(c.x, c.y - r), Offset(c.x, c.y + r), strokeWidth = r * 0.16f + 0.8f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    drawCircle(col.copy(alpha = col.alpha * 0.55f), radius = r * 0.28f, center = c)
}

/** The ordinary clock for "now", read once per frame by the scenes. */
internal fun sceneNow(): Long = SystemClock.uptimeMillis()
