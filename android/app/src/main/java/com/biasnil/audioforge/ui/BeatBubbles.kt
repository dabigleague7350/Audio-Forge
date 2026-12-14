package com.biasnil.audioforge.ui

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
    private const val MAX = 48
    private const val FX = 10
    /** A run needs at least this many bubbles (popped or missed) to count for a result and the best score. */
    const val MIN_NOTES = 10

    /**
     * 0 Easy, 1 Normal, 2 Hard. Easy: only the main tune gets bubbles, they are big, the ring closes slowly
     * and the timing is forgiving. Hard: nearly every note and kick gets a bubble, they are small, the ring
     * is quick and the timing is tight. The same on every song. There is no cap on how many bubbles can be
     * on screen at once, on any level: every note found gets one.
     */
    @Volatile
    var difficulty = 0

    private val level get() = difficulty.coerceIn(0, 2)

    /** Hit windows, measured from the moment the ring closes on the bubble. */
    private val PERFECT_MS get() = when (level) { 0 -> 230L; 1 -> 170L; else -> 115L }
    private val GOOD_MS get() = when (level) { 0 -> 450L; 1 -> 340L; else -> 230L }
    /** How long the approach ring takes to close. */
    internal val RING_MS get() = when (level) { 0 -> 900L; 1 -> 700L; else -> 520L }
    /** How long a bubble stays: the ring's time plus the late side of the hit window and a moment more, so bubbles never pile up. */
    internal val LIFE_MS get() = RING_MS + GOOD_MS + 250L
    internal const val IN_MS = 170L
    internal const val POP_MS = 420L
    /** Only a guard against one note being found twice: bubbles otherwise follow the music freely. */
    internal const val MIN_GAP_MS = 110L
    /** Bubble size by difficulty: Easy is big (easy to hit), Hard is small. */
    internal val SIZE_SCALE get() = when (level) { 0 -> 1.55f; 1 -> 1.15f; else -> 0.8f }
    /** How far from a bubble's edge a tap still counts (more on Easy). */
    private val REACH get() = when (level) { 0 -> 1.6f; 1 -> 1.45f; else -> 1.3f }

    /** What the detector listens for, by level (read by the detector below). */
    internal val mainOnly get() = level == 0
    internal val bassWeight get() = when (level) { 0 -> 0.15f; 1 -> 0.6f; else -> 1.2f }
    internal val midWeight get() = when (level) { 0 -> 1.5f; 1 -> 1.25f; else -> 1.0f }
    internal val strictness get() = when (level) { 0 -> 1.9f; 1 -> 1.6f; else -> 1.2f }
    /** How loud a note must be next to the loudest recent one to get a bubble (Hard takes every note). */
    internal val mainShare get() = when (level) { 0 -> 0.5f; 1 -> 0.4f; else -> 0.0f }

    /** Set from Settings: in Clean screen the music is silent and plays only on the beats of the bubbles. */
    @Volatile
    var musicOnBeat = true

    /** Set from Settings: nudges the sound against the ring, in ms (+ = the music comes later). */
    @Volatile
    var syncMs = 0

    /** Wait from note detection to bubble appearance; read for each note so adjustments apply immediately. */
    var bubbleDelayMs by mutableIntStateOf(350)

    /** 0 lead/melody, 1 backing (bass and high percussion), 2 both. */
    var tuneFocus by mutableIntStateOf(0)

    /** Last hit judgement and quick-reaction bonus, read by the sound feedback. */
    var lastHitKind: Int = 0
        private set
    var lastSpeedBonus: Int = 0
        private set

    /**
     * About how long a beat takes from the app's sound processor to the speaker (the player's buffer and
     * the output), less how late the beat finder notices it. The music is held back by the ring's time
     * minus this, so it reaches the speaker just as the ring closes on the bubble.
     */
    private const val PIPELINE_MS = 240

    /** How long the music is held back in the music-on-the-beat mode (ms of real time). */
    internal val gateDelayMs: Int get() = max(90, RING_MS.toInt() - PIPELINE_MS + syncMs + bubbleDelayMs.coerceIn(0, 800))

    /** How long the music plays after each beat: a bit shorter on Hard, where the beats come quicker. */
    internal val gateHoldMs: Int get() = when (level) { 0 -> 260; 1 -> 220; else -> 170 }

    /** True while Beat Bubbles is on screen (Clean screen with a song playing): the ordinary bubbles step aside. */
    var gameMode by mutableStateOf(false)

    /** True while the Beat Bubbles page is open: the app background becomes the preview song's cover. */
    var inSection by mutableStateOf(false)

    internal val xs = FloatArray(MAX)
    internal val ys = FloatArray(MAX)
    internal val rs = FloatArray(MAX)
    internal val born = LongArray(MAX)
    internal val poppedAt = LongArray(MAX)
    internal val alive = BooleanArray(MAX)
    internal val slots get() = MAX

    private var lastX = 0.5f
    private var lastY = 0.45f
    private var pathAngle = 0.6f

    /** Bumped when something changes, so the overlay redraws. */
    var version by mutableIntStateOf(0)
        private set

    // --- The score (osu!-style): 300 / 100 / 50 for how close to the ring's closing a bubble is hit, a miss when it fades. ---

    var score by mutableIntStateOf(0)
        private set
    var combo by mutableIntStateOf(0)
        private set
    var maxCombo by mutableIntStateOf(0)
        private set
    var n300 by mutableIntStateOf(0)
        private set
    var n100 by mutableIntStateOf(0)
        private set
    var n50 by mutableIntStateOf(0)
        private set
    var misses by mutableIntStateOf(0)
        private set
    /** Whether a run is going (Clean screen is on); the score bar shows while it is. */
    var sessionActive by mutableStateOf(false)
        private set
    private var sessionTitle = ""
    /** The finished run's card, until it is dismissed. */
    var result by mutableStateOf<BeatResult?>(null)

    /** Set by the app from Settings. */
    var showJudgement = true
    var showResultCard = true
    var showHud = true
    /** The best score so far (from Settings), to tell a new best. */
    var bestScore = 0
    /** Set by the app: keeps the best score, combo and rank. */
    var onSessionEnded: ((BeatResult) -> Unit)? = null

    val judged: Int get() = n300 + n100 + n50 + misses

    /** 0..1: how well the bubbles were hit (300 = full, 100 = a third, 50 = a sixth, a miss = none). */
    val accuracy: Float
        get() = if (judged == 0) 1f else (300f * n300 + 100f * n100 + 50f * n50) / (300f * judged)

    // The little 300 / 100 / 50 / Miss labels that float up where a bubble was hit or missed.
    internal val fxX = FloatArray(FX)
    internal val fxY = FloatArray(FX)
    internal val fxBorn = LongArray(FX)
    internal val fxKind = IntArray(FX) // 0 miss, 1 = 50, 2 = 100, 3 = 300
    internal val fxSlots get() = FX
    internal const val FX_MS = 750L
    private var fxNext = 0

    private fun flash(x: Float, y: Float, kind: Int, now: Long) {
        val i = fxNext
        fxNext = (fxNext + 1) % FX
        fxX[i] = x
        fxY[i] = y
        fxKind[i] = kind
        fxBorn[i] = now
    }

    fun startSession(title: String) {
        score = 0
        combo = 0
        maxCombo = 0
        n300 = 0
        n100 = 0
        n50 = 0
        misses = 0
        sessionTitle = title
        sessionActive = true
        lastX = 0.5f
        lastY = 0.45f
        pathAngle = 0.6f
        for (i in 0 until FX) fxBorn[i] = 0L
    }

    /** Ends the run: a long enough one is kept (best score) and, if [showCard], shown as a card. */
    fun endSession(showCard: Boolean) {
        if (!sessionActive) return
        sessionActive = false
        if (judged < MIN_NOTES) return
        val finished = BeatResult(
            title = sessionTitle,
            score = score,
            maxCombo = maxCombo,
            accuracy = accuracy,
            rank = rankFor(accuracy, misses),
            n300 = n300,
            n100 = n100,
            n50 = n50,
            misses = misses,
            newBest = score > bestScore,
        )
        onSessionEnded?.invoke(finished)
        if (showCard) result = finished
    }

    /** Bubbles that faded before anybody hit them are misses. Called every frame while the game runs. */
    fun sweepExpired(now: Long) {
        for (i in 0 until MAX) {
            if (alive[i] && born[i] != 0L && now - born[i] > LIFE_MS) {
                alive[i] = false
                born[i] = 0L
                combo = 0
                misses++
                AeroSounds.playMiss()
                flash(xs[i], ys[i], 0, now)
                version++
            }
        }
    }

    /** The play area: below the score pills and above the Show buttons pill. */
    private const val TOP_FRACTION = 0.17f
    private const val BOTTOM_FRACTION = 0.89f

    /**
     * Puts a bubble on screen. It never lands on top of another one: the next spot is looked for along the
     * gentle path first (each bubble a short step from the last, turning only a little), and if that is
     * taken, over the whole play area; whichever candidate has the most room around it wins.
     */
    fun spawn(width: Float, height: Float, radiusPx: Float) {
        if (width <= 0f || height <= 0f) return
        val now = SystemClock.uptimeMillis()
        var slot = (0 until MAX).firstOrNull { born[it] == 0L }
        if (slot == null) slot = (0 until MAX).minByOrNull { born[it] } ?: return
        val minX = radiusPx + width * 0.02f
        val maxX = width - radiusPx - width * 0.02f
        val minY = height * TOP_FRACTION + radiusPx
        val maxY = height * BOTTOM_FRACTION - radiusPx
        var bestX = width * 0.5f
        var bestY = height * 0.5f
        if (maxX > minX && maxY > minY) {
            val fromX = (lastX * width).coerceIn(minX, maxX)
            val fromY = (lastY * height).coerceIn(minY, maxY)
            val heading = pathAngle + (Random.nextFloat() - 0.5f) * 0.8f
            val step = 0.15f + Random.nextFloat() * 0.07f
            val idealX = (fromX + kotlin.math.cos(heading) * step * 0.9f * width).coerceIn(minX, maxX)
            val idealY = (fromY + kotlin.math.sin(heading) * step * height).coerceIn(minY, maxY)
            var bestScore = -Float.MAX_VALUE
            for (attempt in 0 until 44) {
                val x: Float
                val y: Float
                if (attempt < 12) {
                    // Fan out around the path's direction: straight on, then a little to either side, then wider.
                    val turn = ((attempt + 1) / 2) * 0.55f * (if (attempt % 2 == 0) -1f else 1f)
                    val h = heading + turn
                    x = (fromX + kotlin.math.cos(h) * step * 0.9f * width).coerceIn(minX, maxX)
                    y = (fromY + kotlin.math.sin(h) * step * height).coerceIn(minY, maxY)
                } else {
                    x = minX + Random.nextFloat() * (maxX - minX)
                    y = minY + Random.nextFloat() * (maxY - minY)
                }
                // Room to spare around the candidate (negative = it would overlap a bubble that is still there).
                var room = Float.MAX_VALUE
                for (j in 0 until MAX) {
                    if (!alive[j] || born[j] == 0L) continue
                    val gap = kotlin.math.hypot(x - xs[j], y - ys[j]) - (radiusPx + rs[j]) * 1.12f
                    if (gap < room) room = gap
                }
                val score = if (room >= 0f) 10f - kotlin.math.hypot(x - idealX, y - idealY) / height else room / height
                if (score > bestScore) {
                    bestScore = score
                    bestX = x
                    bestY = y
                }
            }
            pathAngle = kotlin.math.atan2(bestY - fromY, bestX - fromX)
        }
        lastX = bestX / width
        lastY = bestY / height
        xs[slot] = bestX
        ys[slot] = bestY
        rs[slot] = radiusPx
        born[slot] = now
        poppedAt[slot] = 0L
        alive[slot] = true
        version++
    }

    /** Pops the beat bubble under ([x], [y]), if any: with several in reach, the one the finger is nearest to. */
    fun tap(x: Float, y: Float): Boolean {
        val now = SystemClock.uptimeMillis()
        var hit = -1
        var hitRatio = Float.MAX_VALUE
        for (i in 0 until MAX) {
            if (!alive[i] || born[i] == 0L || now - born[i] > LIFE_MS) continue
            val reach = rs[i] * REACH // forgiving, like a finger needs (more on Easy)
            val dx = x - xs[i]
            val dy = y - ys[i]
            val ratio = (dx * dx + dy * dy) / (reach * reach)
            if (ratio <= 1f && ratio < hitRatio) {
                hit = i
                hitRatio = ratio
            }
        }
        if (hit < 0) return false
        val i = hit
        // The ring is on the bubble at RING_MS: the closer to that, the better the hit.
        val off = kotlin.math.abs((now - born[i]) - RING_MS)
        val kind = if (off <= PERFECT_MS) 3 else if (off <= GOOD_MS) 2 else 1
        val base = when (kind) { 3 -> 300; 2 -> 100; else -> 50 }
        // Fast reactions earn up to 50 extra points, decreasing to zero over the first 800 ms.
        val reactionMs = (now - born[i]).coerceAtLeast(0L)
        val speedBonus = (50f * (1f - (reactionMs / 800f).coerceIn(0f, 1f))).toInt()
        lastHitKind = kind
        lastSpeedBonus = speedBonus
        score += base + base * minOf(combo, 100) / 25 + speedBonus
        combo++
        if (combo > maxCombo) maxCombo = combo
        when (kind) { 3 -> n300++; 2 -> n100++; else -> n50++ }
        flash(xs[i], ys[i] - rs[i] * 0.4f, kind, now)
        alive[i] = false
        poppedAt[i] = now
        version++
        lastPopX = xs[i]
        lastPopY = ys[i]
        return true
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

/** One finished run of Beat Bubbles. [accuracy] is 0..1. */
data class BeatResult(
    val title: String,
    val score: Int,
    val maxCombo: Int,
    val accuracy: Float,
    val rank: String,
    val n300: Int,
    val n100: Int,
    val n50: Int,
    val misses: Int,
    val newBest: Boolean,
)

/** SS = everything perfect; then S, A, B, C and D by accuracy (a miss keeps it from SS). */
fun rankFor(accuracy: Float, misses: Int): String = when {
    accuracy >= 0.999f && misses == 0 -> "SS"
    accuracy >= 0.93f -> "S"
    accuracy >= 0.85f -> "A"
    accuracy >= 0.75f -> "B"
    accuracy >= 0.60f -> "C"
    else -> "D"
}

/** For comparing ranks: SS is the highest, "" (no run yet) the lowest. */
fun rankValue(rank: String): Int = when (rank) {
    "SS" -> 6
    "S" -> 5
    "A" -> 4
    "B" -> 3
    "C" -> 2
    "D" -> 1
    else -> 0
}

internal fun rankColour(rank: String): Color = when (rank) {
    "SS" -> Color(0xFFFFE27A)
    "S" -> Color(0xFFFFC857)
    "A" -> Color(0xFF9CFF8A)
    "B" -> Color(0xFF6BE4FF)
    "C" -> Color(0xFFC49BFF)
    else -> Color(0xFFFF8FA8)
}

/**
 * Finds the notes of the main tune in the live sound. The spectrum is 24 bands from 40 Hz up; the tune
 * (voice, lead, melody) lives in bands 7..18, roughly 230 Hz to 4 kHz, so those carry the decision and
 * the bass only helps a little. A jump has to stand well above the recent average, be among the loudest
 * of the last few seconds (small notes are skipped)
 * and keep a gap from the last bubble: so a busy song gives a bubble per main note, not per hi-hat.
 */
private class OnsetDetector {
    private val previous = FloatArray(VisualizerTap.BANDS)
    private val history = FloatArray(48)
    private var filled = 0
    private var head = 0
    private var lastOnsetMs = 0L
    private var lastFlux = 0f
    /** The strongest recent jump, slowly forgotten, to tell a main note from a small one. */
    private var recentPeak = 0f

    /** Returns the strength (0..1) of a main-tune note that just happened, or 0 when there is none. */
    fun feed(levels: FloatArray, nowMs: Long): Float {
        var leadFlux = 0f
        var backingFlux = 0f
        for (b in 0 until minOf(VisualizerTap.BANDS, levels.size)) {
            val rise = levels[b] - previous[b]
            previous[b] = levels[b]
            if (rise <= 0f) continue
            when {
                b in 7..18 -> leadFlux += rise * BeatBubbles.midWeight
                b < 7 -> backingFlux += rise * 0.9f
                b >= 19 -> backingFlux += rise * 0.65f
            }
        }
        // The visualizer provides frequency bands, not isolated stems: lead emphasizes the midrange;
        // backing emphasizes bass and high percussion. Both combines the two.
        val flux = when (BeatBubbles.tuneFocus.coerceIn(0, 2)) {
            0 -> leadFlux + backingFlux * 0.12f
            1 -> backingFlux + leadFlux * 0.12f
            else -> leadFlux + backingFlux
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
        val k = BeatBubbles.strictness
        val threshold = mean + k * deviation + 0.35f
        recentPeak = max(flux, recentPeak * 0.995f)
        val mainShare = BeatBubbles.mainShare
        val onset = filled >= 12 && flux > threshold && flux >= lastFlux &&
            flux >= recentPeak * mainShare && nowMs - lastOnsetMs > BeatBubbles.MIN_GAP_MS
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
        recentPeak = 0f
    }
}

/** The beat bubbles, the 300 / 100 / 50 labels and, at the end of a song, the results card. */
@Composable
fun BeatBubbleOverlay() {
    BeatBubbleLayer()
    BeatResultCard()
}

@Composable
private fun BeatBubbleLayer() {
    val playback = LocalAppContainer.current.playback
    val playing by remember { playback.state.map { it.isPlaying }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = false)
    val currentUri by remember { playback.state.map { it.current?.uri }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = null)
    val active = UiReveal.cleanScreen && playing
    // The ordinary background bubbles vanish at once while the game is on, and come back when it stops.
    SideEffect { BeatBubbles.gameMode = active }
    DisposableEffect(Unit) { onDispose { BeatBubbles.gameMode = false } }
    var areaSize by remember { mutableStateOf(IntSize.Zero) }
    var tick by remember { mutableIntStateOf(0) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val measurer = rememberTextMeasurer()
    val judgeLabels = remember(measurer) {
        listOf(
            "Miss" to Color(0xFFFF6B8B),
            "50" to Color(0xFFFFD54F),
            "100" to Color(0xFF9CFF8A),
            "300" to Color(0xFF6BE4FF),
        ).map { (text, colour) ->
            measurer.measure(text, TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Black, color = colour))
        }
    }

    // A run lasts as long as Clean screen stays on for the same song: a new song or leaving Clean screen
    // ends it (and its score is kept if it was long enough).
    DisposableEffect(UiReveal.cleanScreen, currentUri) {
        if (UiReveal.cleanScreen) {
            BeatBubbles.startSession(playback.state.value.current?.title.orEmpty())
        }
        onDispose { BeatBubbles.endSession(showCard = BeatBubbles.showResultCard) }
    }

    // The song ran out (it stopped near its end and stayed stopped): the run is over, and the next play starts a new one.
    LaunchedEffect(playing, currentUri, UiReveal.cleanScreen) {
        if (playing || !UiReveal.cleanScreen || !BeatBubbles.sessionActive) return@LaunchedEffect
        delay(2200)
        val duration = playback.state.value.durationMs
        if (!playing && duration > 0 && playback.positionMs() >= duration - 1500L) {
            BeatBubbles.endSession(showCard = BeatBubbles.showResultCard)
        }
    }

    // Music only on the beat: while Clean screen is on the song is held back a moment and plays only around
    // the beats the bubbles mark, so the music lands just as each ring closes. Off again the moment Clean screen ends.
    DisposableEffect(UiReveal.cleanScreen, BeatBubbles.musicOnBeat, BeatBubbles.syncMs, BeatBubbles.difficulty, BeatBubbles.bubbleDelayMs) {
        val gated = UiReveal.cleanScreen && BeatBubbles.musicOnBeat
        if (gated) playback.setBeatGate(true, BeatBubbles.gateDelayMs.toFloat(), BeatBubbles.gateHoldMs.toFloat())
        onDispose { if (gated) playback.setBeatGate(false) }
    }

    LaunchedEffect(active) {
        if (!active) {
            BeatBubbles.clear()
            return@LaunchedEffect
        }
        if (!BeatBubbles.sessionActive) BeatBubbles.startSession(playback.state.value.current?.title.orEmpty())
        playback.acquireVisualizer()
        val detector = OnsetDetector()
        try {
            // Keep a small output-latency compensation when music is not gated. Read the user delay for each note.
            val pending = ArrayDeque<Pair<Long, Float>>()
            while (true) {
                withFrameNanos { }
                tick++
                val now = SystemClock.uptimeMillis()
                BeatBubbles.sweepExpired(now)
                val strength = detector.feed(playback.visualizer.levels(), now)
                if (strength > 0f) {
                    val outputDelayMs = (if (BeatBubbles.musicOnBeat) 0L else 70L) +
                        BeatBubbles.bubbleDelayMs.coerceIn(0, 800).toLong()
                    pending.addLast((now + outputDelayMs) to strength)
                    // The music that goes with this note is let through when its ring closes.
                    if (BeatBubbles.musicOnBeat) playback.markBeat()
                }
                while (pending.isNotEmpty() && pending.first().first <= now) {
                    val hit = pending.removeFirst()
                    val radius = with(density) { (32.dp + 22.dp * hit.second).toPx() } * BeatBubbles.SIZE_SCALE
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
                // Past its life: counted as a miss by sweepExpired, which also takes it off the screen.
                if (age > BeatBubbles.LIFE_MS) continue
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
        // 300 / 100 / 50 / Miss where bubbles were hit, floating up and fading.
        if (BeatBubbles.showJudgement) {
            for (k in 0 until BeatBubbles.fxSlots) {
                val born = BeatBubbles.fxBorn[k]
                if (born == 0L) continue
                val age = (now - born) / BeatBubbles.FX_MS.toFloat()
                if (age >= 1f) continue
                val label = judgeLabels[BeatBubbles.fxKind[k].coerceIn(0, 3)]
                drawText(
                    label,
                    topLeft = Offset(BeatBubbles.fxX[k] - label.size.width / 2f, BeatBubbles.fxY[k] - 40.dp.toPx() * age - label.size.height / 2f),
                    alpha = 1f - age * age,
                )
            }
        }
    }
}

/**
 * The card at the end of a run: the rank letter, the score and what it was made of. It takes touches only
 * where it is drawn; tap it to put it away (it also goes by itself after a few seconds).
 */
@Composable
private fun BeatResultCard() {
    val shown = BeatBubbles.result ?: return
    LaunchedEffect(shown) {
        delay(9000)
        if (BeatBubbles.result === shown) BeatBubbles.result = null
    }
    val shape = RoundedCornerShape(28.dp)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .padding(horizontal = 28.dp)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(Color(0xE60B2A44), Color(0xF0061426))))
                .border(1.dp, Color.White.copy(alpha = 0.45f), shape)
                .clickable { BeatBubbles.result = null }
                .padding(horizontal = 26.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (shown.title.isNotEmpty()) {
                Text(shown.title, color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp, maxLines = 1)
            }
            Text(shown.rank, color = rankColour(shown.rank), fontSize = 72.sp, fontWeight = FontWeight.Black)
            Text("%,d".format(shown.score), color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            if (shown.newBest) {
                Text("\u2605 New best!", color = Color(0xFFFFE27A), fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                ResultStat("Accuracy", "%.1f%%".format(shown.accuracy * 100f))
                ResultStat("Max combo", "${shown.maxCombo}x")
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ResultStat("300", shown.n300.toString(), Color(0xFF6BE4FF))
                ResultStat("100", shown.n100.toString(), Color(0xFF9CFF8A))
                ResultStat("50", shown.n50.toString(), Color(0xFFFFD54F))
                ResultStat("Miss", shown.misses.toString(), Color(0xFFFF6B8B))
            }
            Spacer(Modifier.height(10.dp))
            Text("Tap to close", color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
        }
    }
}

@Composable
private fun ResultStat(label: String, value: String, colour: Color = Color.White) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = colour, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
    }
}
