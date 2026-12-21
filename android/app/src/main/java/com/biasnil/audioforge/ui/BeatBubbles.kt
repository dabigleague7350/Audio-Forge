package com.biasnil.audioforge.ui

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextLayoutResult
import com.biasnil.audioforge.data.MinigamePreview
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
import androidx.compose.foundation.layout.statusBarsPadding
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
import kotlinx.coroutines.launch
import com.biasnil.audioforge.audio.NoteMap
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.Shadow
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
     * 0 Easy, 1 Normal, 2 Hard. The difficulty changes only two things: how big the bubbles are and how
     * random they are (where they appear, and how much their sizes vary). Every catchy note of the song gets a
     * bubble on every level, and the ring speed and the timing windows are the same on all of them.
     */
    @Volatile
    var difficulty = 0

    private val level get() = difficulty.coerceIn(0, 3)

    /** Hit windows, measured from the moment the ring closes on the bubble (the same on every level). */
    private const val PERFECT_MS = 165L
    private const val GOOD_MS = 340L
    /** How long the approach ring takes to close (quick: the bubbles are planned from the analysed song). */
    /** 0 slow, 1 normal, 2 fast: how early a bubble shows before its note. */
    @Volatile var approach = 1
    /** Bubble size chosen on top of the difficulty: 0 small, 1 normal, 2 large. */
    @Volatile var userSize = 1
    /** Difficulty speeds the rings up: Hard closes them in about two thirds of the time of Easy. */
    internal val ringScale get() = when (level) { 0 -> 1.00f; 1 -> 0.86f; 3 -> 0.64f; else -> 0.72f }
    internal val RING_MS: Long get() = (when (approach) { 0 -> 1180L; 1 -> 930L; 3 -> 600L; else -> 730L } * ringScale).toLong()
    /** How long a bubble stays: the ring's time plus the late side of the hit window and a moment more, so bubbles never pile up. */
    internal val LIFE_MS: Long get() = RING_MS + GOOD_MS + 250L
    internal const val IN_MS = 170L
    internal const val POP_MS = 420L
    /** Only a guard against one note being found twice: bubbles otherwise follow the music freely. */
    internal const val MIN_GAP_MS = 110L
    /** Bubble size by difficulty: Easy a little smaller, Hard a little bigger (the steps are small). */
    internal val SIZE_SCALE get() = when (level) { 0 -> 0.94f; 1 -> 1.00f; 3 -> 1.10f; else -> 1.06f } * (when (userSize) { 0 -> 0.88f; 2 -> 1.14f; else -> 1f })
    /**
     * How unpredictable the bubbles are: Easy follows a calm path, Hard jumps around the whole field.
     * Round 8: a little more scatter on every level, so a run never looks like the same path twice.
     */
    internal val RANDOMNESS get() = when (level) { 0 -> 0.28f; 1 -> 0.68f; else -> 1f }
    /** How much each bubble's size varies around the level's size (+- this share). */
    internal val SIZE_JITTER get() = when (level) { 0 -> 0.02f; 1 -> 0.05f; 3 -> 0.12f; else -> 0.08f }
    /** How far from a bubble's edge a tap still counts (the same on every level). */
    private const val REACH = 1.45f

    /** What the live warm-up detector listens for (only until the song has been analysed). */
    internal val mainOnly get() = false
    internal val bassWeight get() = 0.6f
    internal val midWeight get() = 1.25f
    internal val strictness get() = 1.4f
    internal val mainShare get() = 0.2f

    /** Kept only so old code compiles: the music is never silenced any more, the bubbles are planned from the analysed song. */
    @Volatile
    var musicOnBeat = false

    /** Set from Settings: nudges the sound against the ring, in ms (+ = the music comes later). */
    @Volatile
    var syncMs = 0

    /** Wait from note detection to bubble appearance; read for each note so adjustments apply immediately. */
    var bubbleDelayMs by mutableIntStateOf(350)

    /** 0 lead/melody, 1 backing (bass and high percussion), 2 both. */
    var tuneFocus by mutableIntStateOf(2)

    /**
     * Whether the bubble game runs in Clean screen. Clean screen on its own only clears the screen (the ordinary
     * bubbles stay); the game page's Play and the Options panel in Clean screen turn the game on.
     */
    var gameEnabled by mutableStateOf(false)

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
    internal val gateHoldMs: Int get() = when (level) { 0 -> 260; 1 -> 220; 3 -> 140; else -> 170 }

    /** True while Beat Bubbles is on screen (Clean screen with a song playing): the ordinary bubbles step aside. */
    var gameMode by mutableStateOf(false)

    /** True while the Beat Bubbles page is open: the app background becomes the preview song's cover. */
    var inSection by mutableStateOf(false)

    /** The width of the "right on the beat" window, in ms: a bubble glows while the ring is inside it. */
    internal val perfectWindowMs: Long get() = PERFECT_MS

    // --- The juice: what makes a hit feel good (particles, shockwaves, combo pop, fever, shake, haptics). ---

    /** From this combo on the run is "on fire": golden rims, a glowing screen edge and golden sparks. */
    const val FEVER_COMBO = 25
    val fever: Boolean get() = combo >= FEVER_COMBO

    /** Set by the overlay: a short vibration on a hit (0 = miss, 1..3 = 50 / 100 / 300). */
    var onHaptic: ((Int) -> Unit)? = null

    internal fun hitFeedback() {
        onHaptic?.invoke(lastHitKind)
    }

    /** The number shown in a bubble (1..9, round and round), so the order of the hits is clear when many are out. */
    internal val nums = IntArray(MAX)
    internal var spawnCount = 0

    internal const val PARTS = 120
    internal const val PART_MS = 650L
    internal val pX = FloatArray(PARTS)
    internal val pY = FloatArray(PARTS)
    internal val pVx = FloatArray(PARTS)
    internal val pVy = FloatArray(PARTS)
    internal val pSize = FloatArray(PARTS)
    internal val pBorn = LongArray(PARTS)
    /** 1 = 50, 2 = 100, 3 = 300, 4 = golden (fever). */
    internal val pKind = IntArray(PARTS)
    private var pNext = 0

    internal const val RINGS = 8
    internal const val RING_FX_MS = 520L
    internal val ringX = FloatArray(RINGS)
    internal val ringY = FloatArray(RINGS)
    internal val ringR = FloatArray(RINGS)
    internal val ringBorn = LongArray(RINGS)
    internal val ringKind = IntArray(RINGS)
    private var ringNext = 0

    /** When the combo last went up (the big number pops), a milestone was reached, the screen shook, a miss flashed. */
    @Volatile internal var comboPopAt = 0L
    var milestoneText by mutableStateOf("")
        private set
    var milestoneAt by androidx.compose.runtime.mutableLongStateOf(0L)
        private set
    @Volatile internal var shakeAt = 0L
    @Volatile internal var shakeAmp = 0f
    @Volatile internal var missFlashAt = 0L

    private fun burst(x: Float, y: Float, r: Float, kind: Int, now: Long) {
        val n = when (kind) { 3 -> 18; 2 -> 12; else -> 7 }
        val colourKind = if (fever) 4 else kind
        for (k in 0 until n) {
            val i = pNext
            pNext = (pNext + 1) % PARTS
            val angle = Random.nextFloat() * 6.2831855f
            val speed = r * (1.8f + Random.nextFloat() * 3.4f)
            pX[i] = x + kotlin.math.cos(angle) * r * 0.55f
            pY[i] = y + kotlin.math.sin(angle) * r * 0.55f
            pVx[i] = kotlin.math.cos(angle) * speed
            pVy[i] = kotlin.math.sin(angle) * speed - r * 1.1f
            pSize[i] = 1.6f + Random.nextFloat() * 3.2f
            pBorn[i] = now
            pKind[i] = colourKind
        }
        val j = ringNext
        ringNext = (ringNext + 1) % RINGS
        ringX[j] = x
        ringY[j] = y
        ringR[j] = r
        ringBorn[j] = now
        ringKind[j] = colourKind
    }

    private fun milestoneFor(c: Int): String = when (c) {
        10 -> "NICE!"
        25 -> "ON FIRE!"
        50 -> "AMAZING!"
        75 -> "UNREAL!"
        100 -> "UNSTOPPABLE!"
        150, 200, 300, 400, 500 -> "${c} COMBO!"
        else -> ""
    }

    internal val xs = FloatArray(MAX)
    internal val ys = FloatArray(MAX)
    internal val rs = FloatArray(MAX)
    internal val born = LongArray(MAX)
    internal val poppedAt = LongArray(MAX)
    internal val alive = BooleanArray(MAX)
    internal val slots get() = MAX

    // A hold is a slide: the finger follows the bubble along a curve from its start to [endX], [endY].
    internal val endX = FloatArray(MAX)
    internal val endY = FloatArray(MAX)
    internal val bendX = FloatArray(MAX)
    internal val bendY = FloatArray(MAX)
    private val fingerX = FloatArray(MAX)
    private val fingerY = FloatArray(MAX)
    internal fun ballX(i: Int, p: Float) = (1 - p) * (1 - p) * xs[i] + 2 * (1 - p) * p * bendX[i] + p * p * endX[i]
    internal fun ballY(i: Int, p: Float) = (1 - p) * (1 - p) * ys[i] + 2 * (1 - p) * p * bendY[i] + p * p * endY[i]
    private fun offTheBall(i: Int, now: Long): Boolean {
        val p = holdProgress(i, now)
        return kotlin.math.hypot(fingerX[i] - ballX(i, p), fingerY[i] - ballY(i, p)) > rs[i] * 2.4f
    }

    // --- Hold bubbles: tap as the ring closes, then keep the finger on it until the bar has run out. ---
    /** How long each bubble has to be held, in ms of real time (0 = a plain tap bubble). */
    internal val holdLen = IntArray(MAX)
    /** When the finger went down on a hold bubble (0 = not held now). */
    internal val holdAt = LongArray(MAX)
    internal val holding = BooleanArray(MAX)
    /** The slot of the hold the last tap started, or -1 (read by the touch code to follow that finger). */
    @Volatile internal var lastHoldSlot = -1
    /** A hold lasts this long after the ring closes: from [born] + [RING_MS] to its end. */
    internal fun holdEndAt(i: Int): Long = born[i] + RING_MS + holdLen[i]
    /** 0..1: how much of a held bubble has been held. */
    internal fun holdProgress(i: Int, now: Long): Float =
        if (holdLen[i] <= 0) 0f else ((now - born[i] - RING_MS) / holdLen[i].toFloat()).coerceIn(0f, 1f)
    // --- Fast passages (osu! streams): the bubbles come as a quick line of small ones, each with a shorter ring. ---
    /** True for the bubbles of a fast passage. */
    internal val rush = BooleanArray(MAX)
    /** Which playfields are in the middle of a fast passage (the bubbles then carry on in that line). */
    private val streamOn = BooleanArray(3)
    /**
     * Round 8: the "fast passage" bubbles are gone. They closed almost as soon as they appeared, which
     * read as unfair rather than fast. Every bubble now has the same ring time; the pace comes from how
     * often they come instead (see [canSpawn]). Kept as a never-matching gap so the rest of the code
     * needs no change.
     */
    internal val rushGap get() = -1L
    /** Unused now that no note is a fast one (kept so saved levels and callers stay valid). */
    internal val rushRing get() = 1f
    internal fun ringOf(i: Int): Long = if (rush[i]) (RING_MS * rushRing).toLong() else RING_MS
    internal fun lifeOf(i: Int): Long = ringOf(i) + GOOD_MS + (if (rush[i]) 180L else 320L)
    /** Which playfield (0 whole screen, 1 left, 2 right) each bubble belongs to. */
    private val sideOf = IntArray(MAX)

    /**
     * Almost always one tune per screen: a note gets its bubble when its playfield has no live one, or one
     * that is already well on its way (then there are two for a moment). A third never shows, so a screen
     * has 1 or 2 bubbles until the next note changes it, left or right.
     */
    fun canSpawn(side: Int, now: Long, fast: Boolean = false): Boolean {
        if ((0 until MAX).any { alive[it] && holding[it] && sideOf[it] == side }) return false // nothing over a slide
        if (fast) {
            // A speed stream shows several bubbles in a line at once (up to four).
            var liveFast = 0
            for (j in 0 until MAX) if (alive[j] && born[j] != 0L && sideOf[j] == side && now - born[j] < lifeOf(j)) liveFast++
            return liveFast < 4
        }
        var live = 0
        var youngest = Long.MAX_VALUE
        for (j in 0 until MAX) {
            if (!alive[j] || born[j] == 0L || sideOf[j] != side || holding[j]) continue
            val age = now - born[j]
            if (age >= lifeOf(j)) continue
            live++
            if (age < youngest) youngest = age
        }
        // Round 8: the next bubble comes sooner (the gap is a third shorter) and a third may join while two
        // are still out, so the screen keeps bubbling instead of waiting for each one to clear.
        return live == 0 || (live == 1 && youngest >= 150L) || (live == 2 && youngest >= 420L)
    }

    /** A hold may come even while another bubble is still out (the one a hold starts after is nearly done). */
    fun canSpawnHold(side: Int): Boolean {
        if ((0 until MAX).any { alive[it] && holding[it] && sideOf[it] == side }) return false
        var live = 0
        for (j in 0 until MAX) if (alive[j] && born[j] != 0L && sideOf[j] == side && !holding[j]) live++
        return live <= 1
    }

    // Where the last bubble of each playfield was (as a share of the field) and which way the path was heading:
    // index 0 is the whole screen (portrait), 1 the left half and 2 the right half (landscape).
    private val lastXs = floatArrayOf(0.5f, 0.5f, 0.5f)
    private val lastYs = floatArrayOf(0.45f, 0.45f, 0.45f)
    private val pathAngles = floatArrayOf(0.6f, 0.6f, 0.6f)

    /** Landscape: the middle band (in px) where nothing appears and taps do nothing. NaN when there is none. */
    @Volatile var deadLo = Float.NaN
    @Volatile var deadHi = Float.NaN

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
        result = null
        score = 0
        combo = 0
        maxCombo = 0
        n300 = 0
        n100 = 0
        n50 = 0
        misses = 0
        holds = 0
        sessionTitle = title
        sessionActive = true
        for (k in 0..2) { lastXs[k] = 0.5f; lastYs[k] = 0.45f; pathAngles[k] = 0.6f; streamOn[k] = false }
        for (i in 0 until FX) fxBorn[i] = 0L
        for (i in 0 until PARTS) pBorn[i] = 0L
        for (i in 0 until RINGS) ringBorn[i] = 0L
        spawnCount = 0
        for (i in 0 until MAX) { holding[i] = false; holdLen[i] = 0; holdAt[i] = 0L }
        lastHoldSlot = -1
        milestoneText = ""
        comboPopAt = 0L
        shakeAt = 0L
        missFlashAt = 0L
    }

    /** Ends the run: a long enough one is kept (best score) and, if [showCard], shown as a card. */
    fun endSession(showCard: Boolean) {
        if (!sessionActive) return
        sessionActive = false
        if (judged == 0) return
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
            newBest = judged >= MIN_NOTES && score > bestScore,
        )
        // Short runs can still be reviewed when the player deliberately quits; only full runs improve bests.
        if (judged >= MIN_NOTES) onSessionEnded?.invoke(finished)
        if (showCard) result = finished
    }

    /** Bubbles that faded before anybody hit them are misses. Called every frame while the game runs. */
    fun sweepExpired(now: Long) {
        for (i in 0 until MAX) {
            if (!alive[i] || born[i] == 0L) continue
            if (holding[i]) {
                // Held to its end: done, with a bonus.
                if (offTheBall(i, now)) release(i, now) else if (now >= holdEndAt(i)) finishHold(i, now)
                continue
            }
            if (now - born[i] > lifeOf(i)) {
                alive[i] = false
                born[i] = 0L
                if (combo >= 8) {
                    shakeAt = now
                    shakeAmp = 7f
                }
                missFlashAt = now
                combo = 0
                misses++
                AeroSounds.playMiss()
                flash(xs[i], ys[i], 0, now)
                version++
            }
        }
    }

    /** A hold that was held all the way: it pops with a golden burst and a bonus that grows with its length. */
    private fun finishHold(i: Int, now: Long) {
        holding[i] = false
        alive[i] = false
        xs[i] = endX[i]
        ys[i] = endY[i]
        poppedAt[i] = now
        val bonus = 150 + holdLen[i] / 8
        score += bonus + bonus * GameOptions.comboBonus(combo, difficulty)
        combo++
        if (combo > maxCombo) maxCombo = combo
        comboPopAt = now
        holds++
        val said = milestoneFor(combo)
        if (said.isNotEmpty()) { milestoneText = said; milestoneAt = now; shakeAt = now; shakeAmp = 3.5f }
        burst(xs[i], ys[i], rs[i], 3, now)
        flash(xs[i], ys[i] - rs[i] * 0.4f, 3, now)
        lastPopX = xs[i]
        lastPopY = ys[i]
        AeroSounds.playHit(3, combo, true)
        hitFeedback()
        version++
    }

    /**
     * The finger came off a held bubble. Held for most of it (80 percent): it counts as done. Let go earlier:
     * the hold breaks and the combo is lost (the first tap keeps its points).
     */
    fun release(slot: Int, now: Long) {
        if (slot < 0 || slot >= MAX || !holding[slot] || !alive[slot]) return
        if (holdProgress(slot, now) >= 0.8f) {
            finishHold(slot, now)
        } else {
            holding[slot] = false
            alive[slot] = false
            poppedAt[slot] = now
            if (combo >= 8) { shakeAt = now; shakeAmp = 6f }
            missFlashAt = now
            combo = 0
            flash(xs[slot], ys[slot], 0, now)
            AeroSounds.playMiss()
            version++
        }
    }

    /** A finger that is holding [slot] moved to ([x], [y]): sliding well off the bubble lets go of it. */
    fun holdMoved(slot: Int, x: Float, y: Float, now: Long) {
        if (slot < 0 || slot >= MAX || !holding[slot]) return
        fingerX[slot] = x
        fingerY[slot] = y
        if (offTheBall(slot, now)) release(slot, now)
    }

    /** How many holds were held all the way in this run. */
    var holds by mutableIntStateOf(0)
        private set

    /** The score's combo multiplier; its ceiling follows difficulty from 3x (Easy) up to 10x (Extreme). */
    val multiplier: Float get() = GameOptions.comboMultiplier(combo, difficulty)

    /** The play area: below the score pills and above the Show buttons pill. */
    private const val TOP_FRACTION = 0.17f
    private const val BOTTOM_FRACTION = 0.89f

    /**
     * Puts a bubble on screen. It never lands on top of another one: the next spot is looked for along the
     * gentle path first (each bubble a short step from the last, turning only a little), and if that is
     * taken, over the whole play area; whichever candidate has the most room around it wins.
     */
    /** A random factor around 1 for one bubble's size, as wide as the level's size randomness. */
    fun sizeJitterFactor(): Float = 1f + (Random.nextFloat() * 2f - 1f) * SIZE_JITTER

    /**
     * [zoneLeft]..[zoneRight] is the part of the screen this bubble may land in (the whole width in portrait; in
     * landscape the left or the right half, each played like a portrait screen of its own, [side] 1 or 2).
     */
    fun spawn(width: Float, height: Float, radiusPx: Float, zoneLeft: Float = 0f, zoneRight: Float = width, side: Int = 0, holdMs: Int = 0, fast: Boolean = false) {
        if (width <= 0f || height <= 0f || zoneRight - zoneLeft <= 0f) return
        val zw = zoneRight - zoneLeft
        val now = SystemClock.uptimeMillis()
        var slot = (0 until MAX).firstOrNull { born[it] == 0L }
        if (slot == null) slot = (0 until MAX).minByOrNull { born[it] } ?: return
        // A hold wears a track round it, so it keeps further from the edges (nothing of it may leave the screen).
        val reach = if (holdMs > 0) radiusPx * 1.45f else radiusPx
        val minX = zoneLeft + reach + zw * 0.02f
        val maxX = zoneRight - reach - zw * 0.02f
        val minY = height * TOP_FRACTION + reach
        val maxY = height * BOTTOM_FRACTION - reach
        var bestX = width * 0.5f
        var bestY = height * 0.5f
        if (maxX > minX && maxY > minY) {
            val fromX = (zoneLeft + lastXs[side] * zw).coerceIn(minX, maxX)
            val fromY = (lastYs[side] * height).coerceIn(minY, maxY)
            val heading = pathAngles[side] + (Random.nextFloat() - 0.5f) * 0.8f
            val step = 0.15f + Random.nextFloat() * 0.07f
            // The more random the level, the more often the next bubble goes anywhere at all instead of on along the path.
            val wild = Random.nextFloat() < RANDOMNESS
            val idealX = if (wild) minX + Random.nextFloat() * (maxX - minX)
                else (fromX + kotlin.math.cos(heading) * step * 0.9f * zw).coerceIn(minX, maxX)
            val idealY = if (wild) minY + Random.nextFloat() * (maxY - minY)
                else (fromY + kotlin.math.sin(heading) * step * height).coerceIn(minY, maxY)
            var bestScore = -Float.MAX_VALUE
            for (attempt in 0 until 44) {
                val x: Float
                val y: Float
                if (attempt < 12 && !wild) {
                    // Fan out around the path's direction: straight on, then a little to either side, then wider.
                    val turn = ((attempt + 1) / 2) * 0.55f * (if (attempt % 2 == 0) -1f else 1f)
                    val h = heading + turn
                    x = (fromX + kotlin.math.cos(h) * step * 0.9f * zw).coerceIn(minX, maxX)
                    y = (fromY + kotlin.math.sin(h) * step * height).coerceIn(minY, maxY)
                } else {
                    x = minX + Random.nextFloat() * (maxX - minX)
                    y = minY + Random.nextFloat() * (maxY - minY)
                }
                // Room to spare around the candidate (negative = it would overlap a bubble that is still there).
                var room = Float.MAX_VALUE
                for (j in 0 until MAX) {
                    if (!alive[j] || born[j] == 0L) continue
                    val gap = kotlin.math.hypot(x - xs[j], y - ys[j]) - (reach + rs[j]) * 1.12f
                    if (gap < room) room = gap
                }
                val score = if (room >= 0f) 10f - kotlin.math.hypot(x - idealX, y - idealY) / height else room / height
                if (score > bestScore) {
                    bestScore = score
                    bestX = x
                    bestY = y
                }
            }
            if (fast && streamOn[side]) {
                // Carrying on down the line of a speed stream: a straight run that bounces off the edges.
                val gap = radiusPx * 2.7f
                var h = pathAngles[side]
                var sx = fromX + kotlin.math.cos(h) * gap
                var sy = fromY + kotlin.math.sin(h) * gap
                if (sx < minX || sx > maxX) { h = Math.PI.toFloat() - h; sx = (fromX + kotlin.math.cos(h) * gap).coerceIn(minX, maxX) }
                if (sy < minY || sy > maxY) { h = -h; sy = (fromY + kotlin.math.sin(h) * gap).coerceIn(minY, maxY) }
                bestX = sx
                bestY = sy
                pathAngles[side] = h
            } else {
                pathAngles[side] = kotlin.math.atan2(bestY - fromY, bestX - fromX)
            }
        }
        streamOn[side] = fast
        lastXs[side] = (bestX - zoneLeft) / zw
        lastYs[side] = bestY / height
        xs[slot] = bestX
        ys[slot] = bestY
        rs[slot] = radiusPx
        sideOf[slot] = side
        born[slot] = now
        poppedAt[slot] = 0L
        rush[slot] = fast
        holdLen[slot] = if (holdMs > 0) maxOf(holdMs, 900) else 0 // never a slide too quick to follow
        if (holdMs > 0) {
            val length = radiusPx * (2.5f + minOf(holdMs, 2500) / 800f)
            val angle = kotlin.math.atan2(height * 0.5f - bestY, zoneLeft + zw / 2f - bestX) + (Random.nextFloat() - 0.5f) * 1.6f
            val x2 = (bestX + kotlin.math.cos(angle) * length).coerceIn(minX, maxOf(minX, maxX))
            val y2 = (bestY + kotlin.math.sin(angle) * length).coerceIn(minY, maxOf(minY, maxY))
            val bend = radiusPx * if (Random.nextBoolean()) 1.3f else -1.3f
            endX[slot] = x2
            endY[slot] = y2
            bendX[slot] = ((bestX + x2) / 2f - kotlin.math.sin(angle) * bend).coerceIn(minX, maxOf(minX, maxX))
            bendY[slot] = ((bestY + y2) / 2f + kotlin.math.cos(angle) * bend).coerceIn(minY, maxOf(minY, maxY))
        }
        holdAt[slot] = 0L
        holding[slot] = false
        alive[slot] = true
        spawnCount++
        nums[slot] = (spawnCount - 1) % 9 + 1
        version++
    }

    /** Pops the beat bubble under ([x], [y]), if any: with several in reach, the one the finger is nearest to. */
    fun tap(x: Float, y: Float): Boolean {
        if (!deadLo.isNaN() && x >= deadLo && x <= deadHi) return false // the dead zone in the middle
        val now = SystemClock.uptimeMillis()
        var hit = -1
        var hitRatio = Float.MAX_VALUE
        for (i in 0 until MAX) {
            if (!alive[i] || born[i] == 0L || holding[i] || now - born[i] > lifeOf(i)) continue
            val reach = rs[i] * REACH // forgiving, like a finger needs (more on Easy)
            val dx = x - xs[i]
            val dy = y - ys[i]
            val ratio = (dx * dx + dy * dy) / (reach * reach)
            // In a speed stream the oldest bubble in reach comes first (the line is played in order).
            val inOrder = hit >= 0 && rush[i] && rush[hit] && born[i] < born[hit]
            if (ratio <= 1f && (ratio < hitRatio || inOrder)) {
                hit = i
                hitRatio = ratio
            }
        }
        if (hit < 0) return false
        val i = hit
        // The ring is on the bubble at RING_MS: the closer to that, the better the hit.
        val off = kotlin.math.abs((now - born[i]) - ringOf(i))
        val kind = if (off <= PERFECT_MS) 3 else if (off <= GOOD_MS) 2 else 1
        val base = when (kind) { 3 -> 300; 2 -> 100; else -> 50 }
        // Fast reactions earn up to 50 extra points, decreasing to zero over a little more than the ring's time.
        val reactionMs = (now - born[i]).coerceAtLeast(0L)
        val speedBonus = (50f * (1f - (reactionMs / (ringOf(i) * 1.1f)).coerceIn(0f, 1f))).toInt()
        lastHitKind = kind
        lastSpeedBonus = speedBonus
        score += base + base * GameOptions.comboBonus(combo, difficulty) + speedBonus
        combo++
        if (combo > maxCombo) maxCombo = combo
        when (kind) { 3 -> n300++; 2 -> n100++; else -> n50++ }
        comboPopAt = now
        val said = milestoneFor(combo)
        if (said.isNotEmpty()) {
            milestoneText = said
            milestoneAt = now
            shakeAt = now
            shakeAmp = 3.5f
        }
        burst(xs[i], ys[i], rs[i], kind, now)
        flash(xs[i], ys[i] - rs[i] * 0.4f, kind, now)
        lastPopX = xs[i]
        lastPopY = ys[i]
        if (holdLen[i] > 0) {
            // A hold bubble stays: the finger has to stay on it until its bar has run out.
            holding[i] = true
            holdAt[i] = now
            fingerX[i] = x
            fingerY[i] = y
            lastHoldSlot = i
            version++
            return true
        }
        lastHoldSlot = -1
        alive[i] = false
        poppedAt[i] = now
        version++
        return true
    }

    internal var lastPopX = 0f
    internal var lastPopY = 0f

    fun clear() {
        for (i in 0 until MAX) {
            born[i] = 0L
            alive[i] = false
            holding[i] = false
            holdLen[i] = 0
            rush[i] = false
        }
        for (k in 0..2) streamOn[k] = false
        lastHoldSlot = -1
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
        val flux = when (BeatBubbles.tuneFocus.coerceIn(0, 3)) {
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

/** The width of the dead zone down the middle of the screen in landscape (nothing appears there, taps do nothing). */
private const val DEAD_ZONE_DP = 48

/** The planned notes of one playfield, and how far through them the song is. [side] 0 whole screen, 1 left half, 2 right half. */
private class BeatLane(val picked: NoteMap.Picked, val side: Int) { var next = 0 }

/** A note inside a fast passage (a neighbour closer than [BeatBubbles.rushGap]) is part of a stream. */
private fun isRushNote(times: LongArray, k: Int): Boolean {
    val gap = BeatBubbles.rushGap
    val before = if (k > 0) times[k] - times[k - 1] else Long.MAX_VALUE
    val after = if (k + 1 < times.size) times[k + 1] - times[k] else Long.MAX_VALUE
    return before < gap || after < gap
}

/** The left and right edge (px) of playfield [side]: the whole width, or a half either side of the dead zone. */
private fun fieldOf(side: Int, width: Float, dead: Float): Pair<Float, Float> = when (side) {
    1 -> 0f to (width / 2f - dead / 2f)
    2 -> (width / 2f + dead / 2f) to width
    else -> 0f to width
}

/** How long a sound takes from the player to the speaker, about: the ring closes this much earlier to land on what is heard. */
private const val OUTPUT_DELAY_MS = 70L
/** A note whose ring should have started this long ago or less still gets its bubble (after a seek, say). */
private const val LATE_SPAWN_MS = 200L

/** The beat bubbles, the 300 / 100 / 50 labels and, at the end of a song, the results card. */
@Composable
fun BeatBubbleOverlay() {
    BeatLyricsStrip()
    BeatBubbleLayer()
    BeatResultCard()
}

@Composable
private fun BeatBubbleLayer() {
    val container = LocalAppContainer.current
    val playback = container.playback
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val playing by remember { playback.state.map { it.isPlaying }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = false)
    val currentUri by remember { playback.state.map { it.current?.uri }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = null)
    val active = UiReveal.cleanScreen && playing && BeatBubbles.gameEnabled
    // The ordinary background bubbles vanish at once while the game is on, and come back when it stops.
    SideEffect { BeatBubbles.gameMode = active }
    DisposableEffect(UiReveal.cleanScreen, BeatBubbles.gameEnabled) {
        val gameOn = UiReveal.cleanScreen && BeatBubbles.gameEnabled
        if (gameOn) playback.setStopAtTrackEnd(true)
        onDispose { if (gameOn) playback.setStopAtTrackEnd(false) }
    }
    DisposableEffect(Unit) { onDispose { BeatBubbles.gameMode = false } }
    var areaSize by remember { mutableStateOf(IntSize.Zero) }
    var tick by remember { mutableIntStateOf(0) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val measurer = rememberTextMeasurer()
    // The game's colour is the colour of the cover behind it: rings, rims, sparks and the cards all follow it.
    val accent = rememberStageAccent()
    val view = LocalView.current
    SideEffect {
        BeatBubbles.onHaptic = { kind ->
            view.performHapticFeedback(if (kind >= 3) HapticFeedbackConstants.CLOCK_TICK else HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }
    DisposableEffect(Unit) { onDispose { BeatBubbles.onHaptic = null } }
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
    val numberLabels = remember(measurer) {
        (1..9).map { measurer.measure(it.toString(), TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White)) }
    }
    val comboLabel = remember(BeatBubbles.combo) {
        if (BeatBubbles.combo >= 2) measurer.measure(BeatBubbles.combo.toString(), TextStyle(fontSize = 130.sp, fontWeight = FontWeight.Black)) else null
    }
    val milestoneLabel = remember(BeatBubbles.milestoneAt) {
        if (BeatBubbles.milestoneText.isEmpty()) null
        else measurer.measure(BeatBubbles.milestoneText, TextStyle(fontSize = 36.sp, fontWeight = FontWeight.Black))
    }

    // A run lasts as long as Clean screen stays on for the same song: a new song or leaving Clean screen
    // ends it (and its score is kept if it was long enough).
    DisposableEffect(UiReveal.cleanScreen, BeatBubbles.gameEnabled, currentUri) {
        if (UiReveal.cleanScreen && BeatBubbles.gameEnabled) {
            BeatBubbles.startSession(playback.state.value.current?.title.orEmpty())
        }
        onDispose { BeatBubbles.endSession(showCard = BeatBubbles.showResultCard) }
    }

    // The preview song plays until you leave the game, and only then stops (Show buttons or Back). Leaving
    // is the one thing that ends it: the song itself loops, see below.
    DisposableEffect(UiReveal.cleanScreen) {
        val inGame = UiReveal.cleanScreen
        onDispose {
            if (!UiReveal.cleanScreen) BeatBubbles.gameEnabled = false // leaving Clean screen ends the game
            if (inGame && !UiReveal.cleanScreen && MinigamePreview.isPreview(playback.state.value.current?.uri)) {
                playback.pause()
                playback.seekTo(0L)
            }
        }
    }

    // A finished source track ends the game for both library songs and the preview song.
    // The old preview auto-restart made a minigame appear to continue after its song was over.
    LaunchedEffect(playing, currentUri, UiReveal.cleanScreen) {
        if (playing || !UiReveal.cleanScreen || !BeatBubbles.gameEnabled || !BeatBubbles.sessionActive) return@LaunchedEffect
        delay(450)
        val duration = playback.state.value.durationMs
        if (!playback.state.value.isPlaying && duration > 0 && playback.positionMs() >= duration - 1500L) {
            BeatBubbles.endSession(showCard = BeatBubbles.showResultCard)
            BeatBubbles.gameEnabled = false
            UiReveal.cleanScreen = false
        }
    }

    // The song is never silenced: it plays normally. Before (and while) it plays, it is listened to once
    // (see NoteMap) and the catchy notes are planned, so every ring closes exactly on its sound.
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext

    LaunchedEffect(active, currentUri) {
        if (!active) {
            BeatBubbles.clear()
            return@LaunchedEffect
        }
        if (!BeatBubbles.sessionActive) BeatBubbles.startSession(playback.state.value.current?.title.orEmpty())
        playback.acquireVisualizer()
        val detector = OnsetDetector()
        try {
            var notes: NoteMap.Notes? = currentUri?.let { NoteMap.cached(it) }
            // Not analysed yet: listen to the song in the background; until that is done a short live warm-up
            // finds notes from the sound as it plays.
            val analysing = if (notes == null && currentUri != null) {
                launch { notes = NoteMap.get(appContext, currentUri!!) }
            } else null
            // One lane of planned notes in portrait; in landscape two: the left half plays the melody, the right
            // half the backing, each as a portrait screen of its own.
            var lanes: List<BeatLane> = emptyList()
            var planKey = -1
            var lastPos = -1L
            var lastNotes: NoteMap.Notes? = null
            while (true) {
                withFrameNanos { }
                tick++
                val now = SystemClock.uptimeMillis()
                BeatBubbles.sweepExpired(now)
                val found = notes
                if (found != null) {
                    // Plan the bubbles (again when the source changed or the phone was turned).
                    val width = areaSize.width.toFloat()
                    val land = areaSize.width > areaSize.height
                    val dead = with(density) { DEAD_ZONE_DP.dp.toPx() }
                    BeatBubbles.deadLo = if (land) width / 2f - dead / 2f else Float.NaN
                    BeatBubbles.deadHi = if (land) width / 2f + dead / 2f else Float.NaN
                    val key = BeatBubbles.tuneFocus.coerceIn(0, 3) * 10 + NoteMap.density * 100 + (if (land) 1 else 0)
                    if (lanes.isEmpty() || key != planKey || found !== lastNotes) {
                        lanes = if (land) {
                            val (melody, backing) = NoteMap.pickSides(found)
                            listOf(BeatLane(melody, 1), BeatLane(backing, 2))
                        } else {
                            listOf(BeatLane(NoteMap.pick(found, BeatBubbles.tuneFocus.coerceIn(0, 3)), 0))
                        }
                        planKey = key
                        lastNotes = found
                        lastPos = -1L
                    }
                    val rate = playback.state.value.rate.coerceIn(0.25f, 3f)
                    val pos = playback.positionMs()
                    // The ring starts closing this much of the song before its note: the ring's time, less the
                    // phone's output delay, plus the player's own timing nudge.
                    val leadMs = ((BeatBubbles.RING_MS - OUTPUT_DELAY_MS - BeatBubbles.syncMs) * rate).toLong()
                    if (lastPos < 0L || pos < lastPos - 300L || pos > lastPos + 1500L) {
                        for (lane in lanes) lane.next = NoteMap.firstAtOrAfter(lane.picked.timesMs, pos + leadMs - LATE_SPAWN_MS)
                    }
                    lastPos = pos
                    // A speed bubble's ring is shorter, so it appears later (but still closes on its note).
                    val rushLeadMs = ((BeatBubbles.RING_MS * BeatBubbles.rushRing - OUTPUT_DELAY_MS - BeatBubbles.syncMs) * rate).toLong()
                    for (lane in lanes) {
                        val times = lane.picked.timesMs
                        while (lane.next < times.size &&
                            times[lane.next] - (if (isRushNote(times, lane.next)) rushLeadMs else leadMs) <= pos) {
                            val fast = isRushNote(times, lane.next)
                            // Bubbles Beat is a precision tap game, not a hold-tracking game. Keep its targets
                            // compact and make long-note energy show through the mix rather than huge rings.
                            val holdSong = 0
                            val radius = with(density) { (25.dp + 11.dp * lane.picked.strength[lane.next]).toPx() } * BeatBubbles.SIZE_SCALE * BeatBubbles.sizeJitterFactor() * (if (fast) 0.82f else 1f)
                            val (left, right) = fieldOf(lane.side, width, dead)
                            // A held note keeps sounding for [holdSong] ms of the song, which is that much real time divided by the speed.
                            if (BeatBubbles.canSpawn(lane.side, now, fast) || holdSong > 0 && BeatBubbles.canSpawnHold(lane.side)) {
                                BeatBubbles.spawn(width, areaSize.height.toFloat(), radius, left, right, lane.side, (holdSong / rate).toInt(), fast)
                            }
                            lane.next++
                        }
                    }
                } else {
                    // Warm-up (or a stream that cannot be analysed): bubbles follow the live sound.
                    val strength = detector.feed(playback.visualizer.levels(), now)
                    if (strength > 0f) {
                        val radius = with(density) { (25.dp + 11.dp * strength).toPx() } * BeatBubbles.SIZE_SCALE * BeatBubbles.sizeJitterFactor()
                        val width = areaSize.width.toFloat()
                        val land = areaSize.width > areaSize.height
                        val dead = with(density) { DEAD_ZONE_DP.dp.toPx() }
                        BeatBubbles.deadLo = if (land) width / 2f - dead / 2f else Float.NaN
                        BeatBubbles.deadHi = if (land) width / 2f + dead / 2f else Float.NaN
                        val side = if (land) 1 + (BeatBubbles.spawnCount % 2) else 0
                        val (left, right) = fieldOf(side, width, dead)
                        if (BeatBubbles.canSpawn(side, now)) {
                            BeatBubbles.spawn(width, areaSize.height.toFloat(), radius, left, right, side)
                        }
                    }
                }
            }
        } finally {
            playback.releaseVisualizer()
            BeatBubbles.clear()
        }
    }

    if (!active && BeatBubbles.version == 0) return
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize().onSizeChanged { areaSize = it }) {
            tick // redraw every frame while the bubbles are moving
            BeatBubbles.version
            val now = SystemClock.uptimeMillis()
            // A broken combo or a milestone shakes the picture a little.
            val shakeAge = now - BeatBubbles.shakeAt
            val shakeLeft = if (BeatBubbles.shakeAt != 0L && shakeAge in 0L..320L) 1f - shakeAge / 320f else 0f
            val shakeX = if (shakeLeft > 0f) kotlin.math.sin(now * 0.11f) * BeatBubbles.shakeAmp * shakeLeft * this.density else 0f
            val shakeY = if (shakeLeft > 0f) kotlin.math.cos(now * 0.13f) * BeatBubbles.shakeAmp * shakeLeft * this.density else 0f
            translate(shakeX, shakeY) {
                drawBeatField(accent, judgeLabels, numberLabels, comboLabel, milestoneLabel, now)
            }
        }
        if (active && BeatBubbles.sessionActive && settings.beatShowHud) {
            MinigameMetricStrip(
                score = BeatBubbles.score,
                combo = BeatBubbles.combo,
                accuracy = BeatBubbles.accuracy,
                misses = BeatBubbles.misses,
                accent = accent,
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

/** Everything the game draws in one frame: the edge glow, the big combo, the bubbles, the sparks and the labels. */
private fun DrawScope.drawBeatField(
    accent: Color,
    judgeLabels: List<TextLayoutResult>,
    numberLabels: List<TextLayoutResult>,
    comboLabel: TextLayoutResult?,
    milestoneLabel: TextLayoutResult?,
    now: Long,
) {
    val w = size.width
    val h = size.height
    // Landscape: the dead zone down the middle is invisible (nothing appears there and taps do nothing).
    val gold = Color(0xFFFFE27A)
    val fever = BeatBubbles.fever && BeatBubbles.sessionActive
    val centre = Offset(w / 2f, h / 2f)
    val edge = max(w, h) * 0.75f

    // On fire: the edges of the screen glow gold and breathe.
    if (fever) {
        val breath = 0.5f + 0.5f * kotlin.math.sin(now / 260f)
        drawRect(Brush.radialGradient(0.55f to Color.Transparent, 1f to gold.copy(alpha = 0.14f + 0.10f * breath), center = centre, radius = edge))
    }
    // A missed bubble flashes the edges red for a moment.
    val missAge = now - BeatBubbles.missFlashAt
    if (BeatBubbles.missFlashAt != 0L && missAge in 0L..280L) {
        drawRect(Brush.radialGradient(0.6f to Color.Transparent, 1f to Color(0xFFFF4D6D).copy(alpha = 0.30f * (1f - missAge / 280f)), center = centre, radius = edge))
    }
    // The combo, huge and faint behind the bubbles; it pops every time it goes up.
    if (comboLabel != null && BeatBubbles.sessionActive) {
        val age = (now - BeatBubbles.comboPopAt).coerceAtLeast(0L)
        val pop = 1f + 0.22f * (1f - (age / 220f).coerceIn(0f, 1f))
        val at = Offset(w / 2f, h * 0.34f)
        scale(pop, pop, pivot = at) {
            drawText(
                comboLabel,
                color = if (fever) gold else lerp(accent, Color.White, 0.65f),
                topLeft = Offset(at.x - comboLabel.size.width / 2f, at.y - comboLabel.size.height / 2f),
                alpha = 0.18f,
            )
        }
    }

    val ringColour = lerp(accent, Color.White, 0.55f)
    for (i in 0 until BeatBubbles.slots) {
        val born = BeatBubbles.born[i]
        if (born == 0L) continue
        val r = BeatBubbles.rs[i]
        val slide = BeatBubbles.alive[i] && BeatBubbles.holdLen[i] > 0
        val p = if (slide && BeatBubbles.holding[i]) BeatBubbles.holdProgress(i, now) else 0f
        val c = if (slide) Offset(BeatBubbles.ballX(i, p), BeatBubbles.ballY(i, p)) else Offset(BeatBubbles.xs[i], BeatBubbles.ys[i])
        if (slide && (BeatBubbles.holding[i] || now - born <= BeatBubbles.lifeOf(i))) drawSlideTrack(i, r)
        if (BeatBubbles.alive[i]) {
            val age = now - born
            val isHold = BeatBubbles.holdLen[i] > 0
            val held = BeatBubbles.holding[i]
            // Past its life: counted as a miss by sweepExpired, which also takes it off the screen (a held bubble stays).
            if (!held && age > BeatBubbles.lifeOf(i)) continue
            // Pops in with a little overshoot, then shrinks away at the end if nobody hit it.
            val grow = (age / BeatBubbles.IN_MS.toFloat()).coerceIn(0f, 1f)
            val pop = grow * (1f + 0.18f * kotlin.math.sin(Math.PI * grow).toFloat())
            val leave = if (!held && age > BeatBubbles.lifeOf(i) - 400L) (BeatBubbles.lifeOf(i) - age) / 400f else 1f
            // A ring spreads out from where the bubble is born, so the eye finds it.
            if (age < 360L) {
                val q = age / 360f
                drawCircle(accent.copy(alpha = 0.55f * (1f - q)), radius = r * (1f + 1.6f * q), center = c, style = Stroke(3.dp.toPx() * (1f - q)))
            }
            // The approach ring: it closes in on the bubble, and is on it at the moment to hit.
            val fastBubble = BeatBubbles.rush[i]
            val ringMs = BeatBubbles.ringOf(i)
            val ring = (age / ringMs.toFloat()).coerceIn(0f, 1f)
            val inWindow = kotlin.math.abs(age - ringMs) <= BeatBubbles.perfectWindowMs
            if (ring < 1f) {
                drawCircle(
                    ringColour.copy(alpha = 0.9f * (1f - ring * 0.35f)),
                    radius = r * (2.1f - 1.1f * ring),
                    center = c,
                    style = Stroke((2.5f + 2.5f * ring).dp.toPx()),
                )
            }
            scale(pop * leave, pivot = c) {
                // The glass takes the cover's colour; in the "right now" window it lights up.
                drawCircle(accent.copy(alpha = if (inWindow) 0.34f else 0.16f), radius = r, center = c)
                drawGlassBubble(c, r, now / 1000f, i * 0.17f)
                drawCircle(accent.copy(alpha = 0.9f), radius = r, center = c, style = Stroke(3.dp.toPx()))
                if (inWindow) drawCircle(Color.White.copy(alpha = 0.85f), radius = r + 3.dp.toPx(), center = c, style = Stroke(2.5.dp.toPx()))
                if (fever) drawCircle(gold.copy(alpha = 0.9f), radius = r + 6.dp.toPx(), center = c, style = Stroke(2.dp.toPx()))
                if (held) drawCircle(Color(0xFFFFB300), radius = r * 1.7f, center = c, style = Stroke(5.dp.toPx()))
                if (fastBubble) {
                    // Speed bubble: a gold rim and a chevron badge near the top, so a stream reads as one
                    // quick line while the number stays clear in the middle of the glass.
                    drawCircle(gold.copy(alpha = 0.85f), radius = r + 2.dp.toPx(), center = c, style = Stroke(2.dp.toPx()))
                    val a = r * 0.17f
                    val badgeY = c.y - r * 0.55f
                    for (k in 0..1) {
                        val ox = c.x + (k - 0.5f) * a * 1.1f
                        drawLine(gold, Offset(ox - a * 0.5f, badgeY - a), Offset(ox + a * 0.4f, badgeY), strokeWidth = 2.0.dp.toPx())
                        drawLine(gold, Offset(ox + a * 0.4f, badgeY), Offset(ox - a * 0.5f, badgeY + a), strokeWidth = 2.0.dp.toPx())
                    }
                }
                val label = numberLabels[(BeatBubbles.nums[i] - 1).coerceIn(0, 8)]
                val labelY = if (fastBubble) c.y + r * 0.22f else c.y
                drawText(label, topLeft = Offset(c.x - label.size.width / 2f, labelY - label.size.height / 2f), alpha = 0.92f)
            }
        } else {
            val p = (now - BeatBubbles.poppedAt[i]) / BeatBubbles.POP_MS.toFloat()
            if (p >= 1f) {
                BeatBubbles.born[i] = 0L
            } else {
                drawPop(c, r, p)
            }
        }
    }

    // A shockwave ring and a spray of sparks from every hit.
    for (k in 0 until BeatBubbles.RINGS) {
        val born = BeatBubbles.ringBorn[k]
        if (born == 0L) continue
        val q = (now - born) / BeatBubbles.RING_FX_MS.toFloat()
        if (q !in 0f..1f) continue
        val colour = sparkColour(BeatBubbles.ringKind[k])
        val ease = 1f - (1f - q) * (1f - q)
        val ringAt = Offset(BeatBubbles.ringX[k], BeatBubbles.ringY[k])
        // Round 10: it used to swell to four and a half times the bubble and burn at nearly full white,
        // which read as one big flash over the song. Now the rings stop closer in, they are thinner and
        // dimmer, and the hit is carried by a short-lived glow at the point of impact plus a ring of
        // twelve little ticks that spin as they fade -- smaller, and something to look at.
        val reach = (1f - q) * (1f - q)
        val base = BeatBubbles.ringR[k]
        if (q < 0.65f) {
            val glow = base * 2.2f
            drawCircle(
                Brush.radialGradient(
                    0f to colour.copy(alpha = 0.26f * reach),
                    0.55f to colour.copy(alpha = 0.10f * reach),
                    1f to Color.Transparent,
                    center = ringAt,
                    radius = glow,
                ),
                radius = glow,
                center = ringAt,
            )
        }
        drawCircle(colour.copy(alpha = 0.18f * reach), radius = base * (1f + 2.30f * ease), center = ringAt, style = Stroke(9.dp.toPx() * (1f - q) + 1.5f))
        drawCircle(colour.copy(alpha = 0.62f * reach), radius = base * (1f + 1.80f * ease), center = ringAt, style = Stroke(3.6.dp.toPx() * (1f - q) + 1.2f))
        drawCircle(Color.White.copy(alpha = 0.55f * reach), radius = base * (1f + 1.35f * ease), center = ringAt, style = Stroke(1.6.dp.toPx() * (1f - q) + 0.7f))
        // The ticks: twelve short spokes on the outer ring, turning a little as the wave dies.
        val ticks = 12
        val tickR = base * (1f + 2.30f * ease)
        val spin = q * 0.9f
        val tickAlpha = 0.55f * reach
        if (tickAlpha > 0.02f) {
            for (i in 0 until ticks) {
                val angle = (i.toFloat() / ticks) * (2f * Math.PI.toFloat()) + spin
                val dx = kotlin.math.cos(angle)
                val dy = kotlin.math.sin(angle)
                val outer = tickR * 1.16f
                drawLine(
                    colour.copy(alpha = tickAlpha),
                    start = Offset(ringAt.x + dx * tickR, ringAt.y + dy * tickR),
                    end = Offset(ringAt.x + dx * outer, ringAt.y + dy * outer),
                    strokeWidth = (2.6.dp.toPx() * (1f - q) + 0.8f),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                )
            }
        }
    }
    for (k in 0 until BeatBubbles.PARTS) {
        val born = BeatBubbles.pBorn[k]
        if (born == 0L) continue
        val q = (now - born) / BeatBubbles.PART_MS.toFloat()
        if (q !in 0f..1f) continue
        val t = q * BeatBubbles.PART_MS / 1000f
        val x = BeatBubbles.pX[k] + BeatBubbles.pVx[k] * t
        val y = BeatBubbles.pY[k] + BeatBubbles.pVy[k] * t + 1700f * t * t
        val colour = sparkColour(BeatBubbles.pKind[k])
        val dot = BeatBubbles.pSize[k].dp.toPx() * (1f - 0.6f * q)
        drawCircle(colour.copy(alpha = 0.35f * (1f - q)), radius = dot * 2.2f, center = Offset(x, y))
        drawCircle(Color.White.copy(alpha = 0.95f * (1f - q)), radius = dot, center = Offset(x, y))
    }

    // 300 / 100 / 50 / Miss where bubbles were hit, popping in and floating up.
    if (BeatBubbles.showJudgement) {
        for (k in 0 until BeatBubbles.fxSlots) {
            val born = BeatBubbles.fxBorn[k]
            if (born == 0L) continue
            val age = (now - born) / BeatBubbles.FX_MS.toFloat()
            if (age >= 1f) continue
            val label = judgeLabels[BeatBubbles.fxKind[k].coerceIn(0, 3)]
            val punch = 1f + 0.45f * (1f - (age / 0.18f).coerceIn(0f, 1f))
            val at = Offset(BeatBubbles.fxX[k], BeatBubbles.fxY[k] - 40.dp.toPx() * age)
            scale(punch, punch, pivot = at) {
                drawText(label, topLeft = Offset(at.x - label.size.width / 2f, at.y - label.size.height / 2f), alpha = 1f - age * age)
            }
        }
    }

    // Fusion Wave: every combo milestone sends three shockwave rings out from the middle of the screen.
    if (true) {
        val waveAge = (now - BeatBubbles.milestoneAt) / 900f
        if (BeatBubbles.milestoneAt != 0L && BeatBubbles.milestoneText.isNotEmpty() && waveAge in 0f..1.4f) {
            for (k in 0..2) {
                val q = (waveAge - k * 0.12f).coerceIn(0f, 1f)
                if (q <= 0f || q >= 1f) continue
                // Round 10: a milestone wave is a welcome, not an alarm -- softer, and it stops short of
                // the corners of the screen instead of washing over them.
                val waveColour = if (fever) gold else lerp(accent, Color.White, 0.5f)
                drawCircle(waveColour.copy(alpha = 0.42f * (1f - q)), radius = max(w, h) * 0.82f * q, center = centre, style = Stroke(9.dp.toPx() * (1f - q) + 1.5f))
                drawCircle(Color.White.copy(alpha = 0.30f * (1f - q) * (1f - q)), radius = max(w, h) * 0.66f * q, center = centre, style = Stroke(3.dp.toPx() * (1f - q) + 0.8f))
            }
        }
    }

    // A milestone: the word swells in the middle of the screen, holds and fades.
    if (milestoneLabel != null) {
        val age = (now - BeatBubbles.milestoneAt) / 1100f
        if (age in 0f..1f) {
            val swell = if (age < 0.15f) age / 0.15f else 1f
            val pop = 0.6f + 0.4f * swell + 0.12f * kotlin.math.sin(Math.PI * swell).toFloat()
            val at = Offset(w / 2f, h * 0.2f)
            scale(pop, pop, pivot = at) {
                drawText(
                    milestoneLabel,
                    color = if (BeatBubbles.fever) gold else Color.White,
                    topLeft = Offset(at.x - milestoneLabel.size.width / 2f, at.y - milestoneLabel.size.height / 2f),
                    alpha = if (age > 0.7f) (1f - age) / 0.3f else 1f,
                    shadow = Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, 4f), 10f),
                )
            }
        }
    }
}

/**
 * What makes a bubble a hold: a second rim with a track round it. Before the finger lands the track shows how long
 * the hold is (a longer arc is a longer hold); while it is held the arc fills clockwise and the core pulses.
 */
internal fun DrawScope.drawHoldMark(c: Offset, r: Float, held: Boolean, progress: Float, lengthMs: Int, colour: Color, gold: Color, now: Long) {
    val track = r * 1.30f
    val wide = 5.dp.toPx()
    val topLeft = Offset(c.x - track, c.y - track)
    val box = androidx.compose.ui.geometry.Size(track * 2f, track * 2f)
    // An amber body with a thick rim, so a hold is never taken for a plain bubble.
    val amber = Color(0xFFFFB300)
    drawCircle(amber.copy(alpha = if (held) 0.60f else 0.40f), radius = r, center = c)
    drawCircle(amber, radius = r, center = c, style = Stroke(4.dp.toPx()))
    // The track round it is dashed: the dashes say "keep your finger here".
    val dashed = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12.dp.toPx(), 7.dp.toPx()))
    drawCircle(Color.White.copy(alpha = 0.35f), radius = track, center = c, style = Stroke(wide * 0.6f, pathEffect = dashed))
    // The hold sign: two bold bars under the number.
    val barW = r * 0.15f
    val barH = r * 0.38f
    val barTop = c.y + r * 0.34f
    for (dx in floatArrayOf(-r * 0.17f, r * 0.17f)) {
        drawRoundRect(
            color = Color.White.copy(alpha = 0.95f),
            topLeft = Offset(c.x + dx - barW / 2f, barTop),
            size = androidx.compose.ui.geometry.Size(barW, barH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(barW / 2f),
        )
    }
    if (held) {
        drawArc(gold.copy(alpha = 0.95f), -90f, 360f * progress, false, topLeft, box, style = Stroke(wide, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        drawCircle(Color.White.copy(alpha = 0.30f + 0.20f * kotlin.math.sin(now / 90f)), radius = r * 0.5f, center = c)
    } else {
        val share = (lengthMs / 2600f).coerceIn(0.18f, 1f)
        drawArc(amber.copy(alpha = 0.95f), -90f, 360f * share, false, topLeft, box, style = Stroke(wide, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    }
}

/** The road of a slide, shown from the moment it appears so you see where the finger has to go. */
private fun DrawScope.drawSlideTrack(i: Int, r: Float) {
    val start = Offset(BeatBubbles.xs[i], BeatBubbles.ys[i])
    val end = Offset(BeatBubbles.endX[i], BeatBubbles.endY[i])
    val path = androidx.compose.ui.graphics.Path().apply {
        moveTo(start.x, start.y)
        quadraticTo(BeatBubbles.bendX[i], BeatBubbles.bendY[i], end.x, end.y)
    }
    val cap = androidx.compose.ui.graphics.StrokeCap.Round
    drawPath(path, Color.White.copy(alpha = 0.55f), style = Stroke(r * 1.7f, cap = cap))
    drawPath(path, Color(0xFF8A5A00).copy(alpha = 0.85f), style = Stroke(r * 1.7f - 6.dp.toPx(), cap = cap))
    drawPath(path, Color.White.copy(alpha = 0.8f), style = Stroke(3.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f, 14f))))
    drawCircle(Color(0xFFFFB300), radius = r * 0.55f, center = end)
    drawCircle(Color.White, radius = r * 0.55f, center = end, style = Stroke(3.dp.toPx()))
}

private fun sparkColour(kind: Int): Color = when (kind) {
    4 -> Color(0xFFFFE27A)
    3 -> Color(0xFF6BE4FF)
    2 -> Color(0xFF9CFF8A)
    else -> Color(0xFFFFD54F)
}

/**
 * The card at the end of a run: the rank letter, the score and what it was made of. It takes touches only
 * where it is drawn; tap it to put it away (it also goes by itself after a few seconds).
 */
@Composable
private fun BeatResultCard() {
    val shown = BeatBubbles.result ?: return
    val playback = LocalAppContainer.current.playback
    val accent = rememberStageAccent()
    LaunchedEffect(shown) {
        delay(9000)
        if (BeatBubbles.result === shown) BeatBubbles.result = null
    }
    // The card drops in, the rank letter slams down from big and the score counts up.
    val reveal = remember(shown) { Animatable(0f) }
    LaunchedEffect(shown) { reveal.animateTo(1f, tween(900)) }
    val appear = (reveal.value / 0.35f).coerceIn(0f, 1f)
    val rankIn = ((reveal.value - 0.15f) / 0.3f).coerceIn(0f, 1f)
    val shape = RoundedCornerShape(28.dp)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .padding(horizontal = 28.dp)
                .graphicsLayer {
                    alpha = appear
                    scaleX = 0.85f + 0.15f * appear
                    scaleY = 0.85f + 0.15f * appear
                }
                .clip(shape)
                .background(Brush.verticalGradient(listOf(lerp(accent, Color.Black, 0.70f).copy(alpha = 0.92f), lerp(accent, Color.Black, 0.88f).copy(alpha = 0.96f))))
                .border(1.5.dp, Brush.verticalGradient(listOf(lerp(accent, Color.White, 0.5f).copy(alpha = 0.8f), accent.copy(alpha = 0.35f))), shape)
                .padding(horizontal = 26.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (shown.title.isNotEmpty()) {
                Text(shown.title, color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp, maxLines = 1)
            }
            Text(
                shown.rank,
                color = rankColour(shown.rank),
                fontSize = 72.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.graphicsLayer {
                    alpha = rankIn
                    val grow = 1f + 1.1f * (1f - rankIn)
                    scaleX = grow
                    scaleY = grow
                },
            )
            Text("%,d".format((shown.score * reveal.value).toInt()), color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            if (shown.newBest) {
                Text("\u2605 New best!", color = Color(0xFFFFE27A), fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                ResultStat("Accuracy", "%.1f%%".format(shown.accuracy * 100f * reveal.value))
                ResultStat("Max combo", "${shown.maxCombo}x")
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ResultStat("300", shown.n300.toString(), Color(0xFF6BE4FF))
                ResultStat("100", shown.n100.toString(), Color(0xFF9CFF8A))
                ResultStat("50", shown.n50.toString(), Color(0xFFFFD54F))
                ResultStat("Miss", shown.misses.toString(), Color(0xFFFF6B8B))
            }
            Spacer(Modifier.height(16.dp))
            GameButton("Play again", true, accent) {
                BeatBubbles.result = null
                playback.pause()
                playback.seekTo(0L)
                BeatBubbles.startSession(shown.title)
                BeatBubbles.gameEnabled = true
                BubbleGameMenu.paused = false
                BubbleGameMenu.intro = true
                UiReveal.cleanScreen = true
            }
            GameButton("Done", false, accent) {
                BeatBubbles.result = null
                playback.pause()
                BeatBubbles.gameEnabled = false
                UiReveal.cleanScreen = false
            }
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
