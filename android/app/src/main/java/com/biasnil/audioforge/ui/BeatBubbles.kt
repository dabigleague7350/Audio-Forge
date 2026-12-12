package com.biasnil.audioforge.ui

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.audio.VisualizerTap
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Beat bubbles, osu!-style: in Clean screen, while a song plays, a bubble appears on screen at every
 * beat or note the music hits (found live from the sound itself, so it also works for songs with no
 * steady tempo), with a ring closing in on it as the "hit now" cue. Tap it before it fades to pop it
 * (it counts like any other pop, golden chance included). Nothing is drawn while the song is paused.
 */
object BeatBubbles {
    private const val MAX = 12
    internal const val LIFE_MS = 1900L
    internal const val IN_MS = 170L
    internal const val POP_MS = 420L
    internal const val RING_MS = 520L

    internal val xs = FloatArray(MAX)
    internal val ys = FloatArray(MAX)
    internal val rs = FloatArray(MAX)
    internal val born = LongArray(MAX)
    internal val poppedAt = LongArray(MAX)
    internal val alive = BooleanArray(MAX)
    internal val slots get() = MAX

    private var lastX = 0.5f
    private var lastY = 0.5f

    /** Bumped when something changes, so the overlay redraws. */
    var version by mutableIntStateOf(0)
        private set

    /** Puts a bubble on screen: [strength] 0..1 (how hard the beat hit) makes it a little bigger. */
    fun spawn(width: Float, height: Float, radiusPx: Float) {
        if (width <= 0f || height <= 0f) return
        val now = SystemClock.uptimeMillis()
        var slot = (0 until MAX).firstOrNull { born[it] == 0L }
        if (slot == null) slot = (0 until MAX).minByOrNull { born[it] } ?: return
        // Several random spots, the one furthest from the last bubble: so the next one is never in the same place.
        var bestX = 0.5f
        var bestY = 0.5f
        var bestDistance = -1f
        repeat(6) {
            val x = 0.12f + Random.nextFloat() * 0.76f
            val y = 0.18f + Random.nextFloat() * 0.58f
            val d = (x - lastX) * (x - lastX) + (y - lastY) * (y - lastY)
            if (d > bestDistance) {
                bestDistance = d
                bestX = x
                bestY = y
            }
        }
        lastX = bestX
        lastY = bestY
        xs[slot] = bestX * width
        ys[slot] = bestY * height
        rs[slot] = radiusPx
        born[slot] = now
        poppedAt[slot] = 0L
        alive[slot] = true
        version++
    }

    /** Pops the beat bubble under ([x], [y]), if any. */
    fun tap(x: Float, y: Float): Boolean {
        val now = SystemClock.uptimeMillis()
        for (i in MAX - 1 downTo 0) {
            if (!alive[i] || born[i] == 0L || now - born[i] > LIFE_MS) continue
            val reach = rs[i] * 1.25f // a little forgiving, like a finger needs
            val dx = x - xs[i]
            val dy = y - ys[i]
            if (dx * dx + dy * dy <= reach * reach) {
                alive[i] = false
                poppedAt[i] = now
                version++
                lastPopX = xs[i]
                lastPopY = ys[i]
                return true
            }
        }
        return false
    }

    internal var lastPopX = 0f
    internal var lastPopY = 0f

    fun clear() {
        for (i in 0 until MAX) {
            born[i] = 0L
            alive[i] = false
        }
        version++
    }
}

/** Finds the beats in the live sound: a jump in the spectrum well above the recent average. */
private class OnsetDetector {
    private val previous = FloatArray(VisualizerTap.BANDS)
    private val history = FloatArray(48)
    private var filled = 0
    private var head = 0
    private var lastOnsetMs = 0L
    private var lastFlux = 0f

    /** Returns the strength (0..1) of a beat that just happened, or 0 when there is none. */
    fun feed(levels: FloatArray, nowMs: Long): Float {
        var flux = 0f
        // The bass and low mids carry the beat and the notes; weigh them most.
        for (b in 0 until minOf(16, levels.size)) {
            val rise = levels[b] - previous[b]
            if (rise > 0f) flux += rise * (if (b < 8) 1.4f else 1f)
            previous[b] = levels[b]
        }
        history[head] = flux
        head = (head + 1) % history.size
        if (filled < history.size) filled++
        var mean = 0f
        for (i in 0 until filled) mean += history[i]
        mean /= filled
        var variance = 0f
        for (i in 0 until filled) variance += (history[i] - mean) * (history[i] - mean)
        val deviation = sqrt(variance / filled)
        val threshold = mean + 1.5f * deviation + 0.35f
        val onset = filled >= 12 && flux > threshold && flux >= lastFlux && nowMs - lastOnsetMs > 140L
        lastFlux = flux
        if (!onset) return 0f
        lastOnsetMs = nowMs
        return ((flux - threshold) / max(threshold, 0.5f)).coerceIn(0.05f, 1f)
    }

    fun reset() {
        previous.fill(0f)
        history.fill(0f)
        filled = 0
        lastFlux = 0f
    }
}

@Composable
fun BeatBubbleOverlay() {
    val playback = LocalAppContainer.current.playback
    val playing by remember { playback.state.map { it.isPlaying }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = false)
    val active = UiReveal.cleanScreen && playing
    var areaSize by remember { mutableStateOf(IntSize.Zero) }
    var tick by remember { mutableIntStateOf(0) }
    val density = androidx.compose.ui.platform.LocalDensity.current

    LaunchedEffect(active) {
        if (!active) {
            BeatBubbles.clear()
            return@LaunchedEffect
        }
        playback.acquireVisualizer()
        val detector = OnsetDetector()
        try {
            // The tap sees the sound a moment before the speaker plays it: spawn a little later to line up.
            val outputDelayMs = 70L
            val pending = ArrayDeque<Pair<Long, Float>>()
            while (true) {
                withFrameNanos { }
                tick++
                val now = SystemClock.uptimeMillis()
                val strength = detector.feed(playback.visualizer.levels(), now)
                if (strength > 0f) pending.addLast((now + outputDelayMs) to strength)
                while (pending.isNotEmpty() && pending.first().first <= now) {
                    val hit = pending.removeFirst()
                    val radius = with(density) { (32.dp + 22.dp * hit.second).toPx() }
                    BeatBubbles.spawn(areaSize.width.toFloat(), areaSize.height.toFloat(), radius)
                }
            }
        } finally {
            playback.releaseVisualizer()
            BeatBubbles.clear()
        }
    }

    if (!active && BeatBubbles.version == 0) return
    Canvas(Modifier.fillMaxSize().onSizeChanged { areaSize = it }) {
        tick // redraw every frame while the bubbles are moving
        BeatBubbles.version
        val now = SystemClock.uptimeMillis()
        for (i in 0 until BeatBubbles.slots) {
            val born = BeatBubbles.born[i]
            if (born == 0L) continue
            val centre = Offset(BeatBubbles.xs[i], BeatBubbles.ys[i])
            val r = BeatBubbles.rs[i]
            if (BeatBubbles.alive[i]) {
                val age = now - born
                if (age > BeatBubbles.LIFE_MS) {
                    BeatBubbles.alive[i] = false
                    BeatBubbles.born[i] = 0L
                    continue
                }
                // Pops in with a little overshoot, then shrinks away at the end if nobody hit it.
                val grow = (age / BeatBubbles.IN_MS.toFloat()).coerceIn(0f, 1f)
                val pop = grow * (1f + 0.18f * kotlin.math.sin(Math.PI * grow).toFloat())
                val leave = if (age > BeatBubbles.LIFE_MS - 400L) (BeatBubbles.LIFE_MS - age) / 400f else 1f
                // The approach ring: it closes in on the bubble, and is on it at the moment to hit.
                val ring = (age / BeatBubbles.RING_MS.toFloat()).coerceIn(0f, 1f)
                if (ring < 1f) {
                    drawCircle(Color.White.copy(alpha = 0.75f * (1f - ring * 0.6f)), radius = r * (2.1f - 1.1f * ring), center = centre, style = Stroke(2.5.dp.toPx()))
                }
                scale(pop * leave, pivot = centre) {
                    drawGlassBubble(centre, r, now / 1000f, i * 0.17f)
                }
            } else {
                val p = (now - BeatBubbles.poppedAt[i]) / BeatBubbles.POP_MS.toFloat()
                if (p >= 1f) {
                    BeatBubbles.born[i] = 0L
                } else {
                    drawPop(centre, r, p)
                }
            }
        }
    }
}
