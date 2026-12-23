package com.biasnil.audioforge.ui

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.audio.NoteMap
import com.biasnil.audioforge.data.MinigamePreview
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private const val PI_F = 3.1415927f
private const val TAU_F = 6.2831855f

/** Where the middle of the orbit sits on the screen, as a share of the height. */
private const val CENTRE_Y = 0.50f

private fun wrapAngle(a: Float): Float {
    var x = a
    while (x > PI_F) x -= TAU_F
    while (x <= -PI_F) x += TAU_F
    return x
}

private fun angleGap(a: Float, b: Float): Float = abs(wrapAngle(a - b))

/** How wide the catching shell is (half of it, in radians): wide on Easy, narrow on Hard. */
private fun shellHalf(level: Int): Float = when (level.coerceIn(0, 3)) { 0 -> 0.80f; 1 -> 0.64f; 3 -> 0.44f; else -> 0.52f }

/** The planned shots of one song: when each bubble reaches the ring, and at which angle of the ring. */
private class OrbitPlan(
    val times: LongArray,
    val angle: FloatArray,
    val speed: BooleanArray,
    val gold: BooleanArray,
    /** For a hold: how long the finger has to stay on the spot, in ms (0 = a plain catch). */
    val holds: IntArray,
)

/**
 * Bubbles Orbit plans: every picked note becomes a bubble that drifts in from the edge of the screen along a
 * spoke and reaches the ring on its note. The angles never ask for more than a thumb can sweep in the time between
 * two notes. Notes in a fast passage form a sweep: small bubbles on neighbouring angles, tighter on Hard.
 */
private fun buildOrbitPlan(notes: NoteMap.Notes, difficulty: Int, focus: Int, seed: Int): OrbitPlan {
    val picked = NoteMap.pick(notes, focus.coerceIn(0, 3))
    val level = difficulty.coerceIn(0, 3)
    // "Every" keeps the notes the song has; the level still sets the ring windows and how far the finger travels.
    val minGap = if (NoteMap.density >= 3) 45L else when (level) { 0 -> 205L; 1 -> 150L; 3 -> 80L; else -> 105L }
    val maxJump = when (level) { 0 -> 1.2f; 1 -> 2.0f; 3 -> 3.4f; else -> 2.9f }
    val rng = Random(seed)
    val times = ArrayList<Long>()
    val angles = ArrayList<Float>()
    val strengths = ArrayList<Float>()
    val holds = ArrayList<Int>()
    var last = -10_000L
    var holdUntil = -10_000L
    var angle = -PI_F / 2f
    var dir = 1f
    for (i in picked.timesMs.indices) {
        val tm = picked.timesMs[i]
        // Nothing arrives while a hold is being held: there is only one shell to hold it with.
        if (tm - last < minGap || tm < holdUntil + 160L) continue
        val gapSec = if (times.isEmpty()) 1.5f else (tm - last) / 1000f
        if (tm - last < BeatBubbles.rushGap && times.isNotEmpty()) {
            angle = wrapAngle(angle + 0.46f * dir) // a sweep along the ring
        } else {
            if (rng.nextFloat() < 0.55f) dir = -dir
            val reach = min(maxJump, 3.0f * gapSec + 0.4f) // what a thumb can sweep in this time
            angle = wrapAngle(angle + dir * reach * (0.55f + 0.45f * rng.nextFloat()))
        }
        times += tm
        angles += angle
        strengths += picked.strength[i]
        val hold = picked.hold(i)
        holds += hold
        if (hold > 0) holdUntil = tm + hold
        last = tm
        if (times.size >= 900) break
    }
    val n = times.size
    val speed = BooleanArray(n) { k ->
        val gap = BeatBubbles.rushGap
        val before = if (k > 0) times[k] - times[k - 1] else Long.MAX_VALUE
        val after = if (k + 1 < n) times[k + 1] - times[k] else Long.MAX_VALUE
        before < gap || after < gap
    }
    return OrbitPlan(times.toLongArray(), angles.toFloatArray(), speed, BooleanArray(n) { strengths[it] >= 0.92f }, holds.toIntArray())
}

/** One run: what has been caught or missed so far, and the score. */
private class OrbitRun(val plan: OrbitPlan, val title: String) {
    val n = plan.times.size
    /** 0 waiting, 1 caught, 2 missed. */
    val state = IntArray(n)
    val kind = IntArray(n)
    val doneAt = LongArray(n)
    var first = 0
    /** Where the shell points now (radians), set by the finger. */
    var aim = -PI_F / 2f
    /** Whether a finger is down (a hold only counts while it is). */
    var touching = false
    /** The hold being held right now, or -1. */
    var holding = -1
    /**
     * Round 10: these are Compose state, not plain ints. The HUD was reading a plain field that nothing
     * watched, so the score sat at 0 until something else recomposed the page (pause, close, result).
     * Reading a state object in composition is what makes the counter count while you play.
     */
    var score by androidx.compose.runtime.mutableIntStateOf(0)
    var combo by androidx.compose.runtime.mutableIntStateOf(0)
    var maxCombo = 0
    var n300 by androidx.compose.runtime.mutableIntStateOf(0)
    var n100 by androidx.compose.runtime.mutableIntStateOf(0)
    var n50 by androidx.compose.runtime.mutableIntStateOf(0)
    var misses by androidx.compose.runtime.mutableIntStateOf(0)
    var lastKind = -1
    var lastAt = 0L
    var missFlashAt = 0L
    val judged get() = n300 + n100 + n50 + misses
    val accuracy get() = if (judged == 0) 1f else (300f * n300 + 100f * n100 + 50f * n50) / (300f * judged)
}

/**
 * Bubbles Orbit: steer, don't tap. Bubbles drift in from the edge of the screen and reach a ring around the middle on
 * the beat. Point a finger anywhere and the shell on the ring turns towards it; a bubble that reaches the ring inside
 * the shell is caught, and the closer to the middle of the shell, the better the catch (300 / 100 / 50). Fast passages
 * are quick sweeps of small bubbles. Same menu, options, scoring and result card as the other two games.
 */
@Composable
fun BubbleOrbitPage(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val playback = container.playback
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val playState by playback.state.collectAsStateWithLifecycle()
    val track = playState.current
    val context = LocalContext.current.applicationContext
    val view = LocalView.current
    DisposableEffect(Unit) {
        AeroSounds.minigameActive = true
        onDispose {
            AeroSounds.minigameActive = false
            MinigameRun.playing = false
        }
    }
    val accent = rememberStageAccent(track)
    val playable = track != null && !track.isRadio && track.durationMs >= 20_000L

    var notes by remember(track?.uri) { mutableStateOf(track?.let { NoteMap.cached(it.uri) }) }
    LaunchedEffect(track?.uri) {
        if (playable && notes == null && track != null) notes = NoteMap.get(context, track.uri)
        // The test song is listened to in the background, so its game starts at once when asked for.
        NoteMap.get(context, MinigamePreview.URI)
    }
    // The plan is only rebuilt when something it depends on changes (and is cheap: it never touches the audio).
    val plan = remember(notes, track?.uri, settings.beatDifficulty, settings.beatTuneFocus, settings.beatDensity) {
        notes?.let { buildOrbitPlan(it, settings.beatDifficulty, settings.beatTuneFocus, track?.uri.hashCode()) }
    }

    var phase by remember { mutableIntStateOf(0) } // 0 ready, 1 playing, 2 result
    var run by remember { mutableStateOf<OrbitRun?>(null) }
    var paused by remember { mutableStateOf(false) }
    var intro by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<BeatResult?>(null) }
    var pendingTest by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(phase) {
        val playingGame = phase == 1
        if (playingGame) playback.setStopAtTrackEnd(true)
        onDispose { if (playingGame) playback.setStopAtTrackEnd(false) }
    }
    androidx.compose.runtime.SideEffect { MinigameRun.playing = phase != 0 }

    fun finish(showCard: Boolean) {
        val r = run ?: return
        playback.pause()
        run = null
        paused = false
        val qualifies = r.judged >= BeatBubbles.MIN_NOTES
        val done = BeatResult(
            title = r.title, score = r.score, maxCombo = r.maxCombo, accuracy = r.accuracy,
            rank = rankFor(r.accuracy, r.misses), n300 = r.n300, n100 = r.n100,
            n50 = r.n50, misses = r.misses,
            newBest = qualifies && r.score > settings.beatBestScore,
        )
        if (qualifies) {
            container.store.update {
                it.copy(
                    beatBestScore = maxOf(it.beatBestScore, done.score),
                    beatBestCombo = maxOf(it.beatBestCombo, done.maxCombo),
                    beatBestRank = if (rankValue(done.rank) > rankValue(it.beatBestRank)) done.rank else it.beatBestRank,
                )
            }
        }
        result = if (showCard && r.judged > 0) done else null
        phase = if (result != null) 2 else 0
    }

    fun startRun() {
        val p = plan ?: return
        if (p.times.isEmpty()) return
        result = null
        run = OrbitRun(p, track?.title.orEmpty())
        phase = 1
        paused = false
        intro = false
        playback.pause()
        playback.seekTo(0L)
        playback.play()
    }

    LaunchedEffect(pendingTest, track?.uri, plan, phase, paused) {
        if (pendingTest && phase == 0 && !paused && plan != null && MinigamePreview.isPreview(track?.uri)) {
            pendingTest = false
            startRun()
        }
    }

    fun caught(r: OrbitRun, i: Int, kind: Int, now: Long) {
        when (kind) { 3 -> r.n300++; 2 -> r.n100++; else -> r.n50++ }
        val base = when (kind) { 3 -> 300; 2 -> 100; else -> 50 }
        var points = base + base * GameOptions.comboBonus(r.combo, settings.beatDifficulty)
        if (r.plan.speed[i]) points = points * 3 / 2
        if (r.plan.gold[i]) points *= 2
        r.score += points
        r.combo++
        r.maxCombo = maxOf(r.maxCombo, r.combo)
        // A caught hold stays (state 3) until it has been held through.
        if (r.plan.holds[i] > 0) {
            r.state[i] = 3
            r.holding = i
        } else {
            r.state[i] = 1
        }
        r.kind[i] = kind
        r.doneAt[i] = now
        r.lastKind = kind
        r.lastAt = now
        // Only the rhythm judgement is audible; ambient bubble-pop sounds are silent in minigames.
        AeroSounds.playHit(kind, r.combo, kind == 3 && r.plan.speed[i])
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun missed(r: OrbitRun, i: Int, now: Long) {
        r.misses++
        r.combo = 0
        r.state[i] = 2
        r.doneAt[i] = now
        r.lastKind = 0
        r.lastAt = now
        r.missFlashAt = now
        AeroSounds.playMiss()
    }

    LaunchedEffect(run, paused) {
        val live = run ?: return@LaunchedEffect
        if (paused) return@LaunchedEffect
        // A hold that was on when the game was paused is counted as caught: there was no way to keep holding it.
        live.holding.takeIf { it >= 0 }?.let { live.state[it] = 1; live.holding = -1 }
        while (run === live && !paused) {
            withFrameNanos { }
            tick++
            val pos = playback.positionMs()
            val now = SystemClock.uptimeMillis()
            val sync = settings.beatSyncMs
            val half = shellHalf(settings.beatDifficulty)
            val h = live.holding
            if (h >= 0) {
                val held = (pos - (live.plan.times[h] + sync)).toFloat() / live.plan.holds[h]
                val onIt = live.touching && angleGap(live.aim, live.plan.angle[h]) <= half * 1.25f
                if (held >= 1f || (!onIt && held >= 0.75f)) {
                    // Held through (or let go right at the end): a bonus, and the bubble pops.
                    live.holding = -1
                    live.state[h] = 1
                    live.doneAt[h] = now
                    val bonus = 150 + live.plan.holds[h] / 8
                    live.score += bonus + bonus * GameOptions.comboBonus(live.combo, settings.beatDifficulty)
                    live.combo++
                    live.maxCombo = maxOf(live.maxCombo, live.combo)
                    AeroSounds.playHit(3, live.combo, true)
                } else if (!onIt) {
                    // Let go too early: the hold breaks and the combo with it (the catch keeps its points).
                    live.holding = -1
                    live.state[h] = 2
                    live.doneAt[h] = now
                    live.combo = 0
                    live.missFlashAt = now
                    AeroSounds.playMiss()
                }
            }
            var i = live.first
            while (i < live.n) {
                val delta = pos - (live.plan.times[i] + sync) // + = the bubble is already past the ring
                if (delta < -45L) break
                if (live.state[i] == 0) {
                    val err = angleGap(live.aim, live.plan.angle[i])
                    if (err <= half) {
                        val q = err / half
                        val kind = if (q < 0.42f && abs(delta) <= 100L) 3 else if (q < 0.78f) 2 else 1
                        caught(live, i, kind, now)
                    } else if (delta > 150L) {
                        missed(live, i, now)
                    }
                }
                i++
            }
            while (live.first < live.n && live.state[live.first] != 0) live.first++
            val state = playback.state.value
            val lastTime = live.plan.times.lastOrNull() ?: 0L
            val ended = state.durationMs > 0 && pos >= state.durationMs - 800L && !state.isPlaying
            if (ended || (live.first >= live.n && live.holding < 0 && pos > lastTime + 1600L)) {
                finish(settings.beatResultCard)
                break
            }
        }
    }

    // Keep the game transparent so it uses the same live backdrop as Bubbles Beat.
    Box(Modifier.fillMaxSize()) {
        val live = run
        if (phase == 0) {
            GameStartScreen(
                mode = 2,
                accent = accent,
                songTitle = track?.title.orEmpty(),
                songArtist = track?.artist.orEmpty(),
                playable = playable,
                status = plan?.let { p ->
                    val tempo = notes?.bpm?.let { " \u00B7 %.0f BPM".format(it) }.orEmpty()
                    "${p.times.size} bubbles$tempo"
                } ?: "",
                analysing = playable && notes == null,
                onPlay = { playback.pause(); intro = true },
                onTest = {
                    pendingTest = true
                    playback.playQueue(listOf(MinigamePreview.track), 0, from = "Bubbles Orbit")
                },
                onBack = onBack,
            )
            if (intro) {
                androidx.compose.runtime.LaunchedEffect(playState.isPlaying) { if (playState.isPlaying) playback.pause() }
                BackHandler { intro = false }
                GameMenuCard(title = "Bubbles Orbit", intro = true, onStart = { startRun() }, onRestart = {}, onQuit = { intro = false })
            } else {
                BackHandler(onBack = onBack)
            }
        } else if (phase == 1 && live != null) {
            val approachMs = when (settings.beatApproach.coerceIn(0, 3)) { 0 -> 1550f; 1 -> 1250f; 3 -> 760f; else -> 980f }
            val half = shellHalf(settings.beatDifficulty)
            val sync = settings.beatSyncMs
            Canvas(
                Modifier.fillMaxSize().pointerInput(live) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        live.aim = atan2(down.position.y - size.height * CENTRE_Y, down.position.x - size.width / 2f)
                        live.touching = true
                        var change = down
                        while (change.pressed) {
                            val event = awaitPointerEvent()
                            val next = event.changes.firstOrNull { it.id == change.id } ?: break
                            live.aim = atan2(next.position.y - size.height * CENTRE_Y, next.position.x - size.width / 2f)
                            next.consume()
                            change = next
                        }
                        live.touching = false
                    }
                },
            ) {
                tick
                val now = SystemClock.uptimeMillis()
                val pos = playback.positionMs()
                val w = size.width
                val h = size.height
                val c = Offset(w / 2f, h * CENTRE_Y)
                // Round 8: centred on the screen and a size smaller, so the whole orbit is in view at once.
                val ringR = min(w, h) * 0.185f
                val outer = hypot(w, h) * 0.5f + 60.dp.toPx()
                val gold = Color(0xFFFFE27A)
                val ringColour = lerp(accent, Color.White, 0.55f)
                val sinceHit = now - live.lastAt
                val pulse = if (live.lastAt != 0L && sinceHit in 0L..220L) 1f - sinceHit / 220f else 0f

                // Layered radial lighting: a broad ambient halo, a glass edge and a slow breathing inner glow.
                val breathing = 0.5f + 0.5f * sin(now / 1450f)
                drawCircle(
                    Brush.radialGradient(
                        0f to accent.copy(alpha = 0.20f + 0.08f * pulse),
                        0.42f to accent.copy(alpha = 0.12f + 0.05f * breathing),
                        1f to Color.Transparent,
                        center = c,
                        radius = ringR * 3.0f,
                    ),
                    radius = ringR * 3.0f, center = c,
                )
                drawCircle(
                    accent.copy(alpha = 0.08f + 0.04f * breathing),
                    radius = ringR * 1.12f,
                    center = c,
                    style = Stroke(18.dp.toPx()),
                )
                drawCircle(
                    Color.White.copy(alpha = 0.12f + 0.04f * breathing),
                    radius = ringR * 1.04f,
                    center = c,
                    style = Stroke(1.5f.dp.toPx()),
                )
                // A hit lights the ring from inside with a soft bloom and the ring itself goes bright; no expanding rings.
                if (pulse > 0f) {
                    drawCircle(
                        Brush.radialGradient(0f to Color.White.copy(alpha = 0.50f * pulse), 0.45f to accent.copy(alpha = 0.30f * pulse), 1f to Color.Transparent, center = c, radius = ringR * 3.4f),
                        radius = ringR * 3.4f, center = c,
                    )
                    drawCircle(ringColour.copy(alpha = 0.85f * pulse), radius = ringR, center = c, style = Stroke(4.5.dp.toPx()))
                }
                val missAge = now - live.missFlashAt
                if (live.missFlashAt != 0L && missAge in 0L..280L) {
                    drawCircle(Color(0xFFFF4D6D).copy(alpha = 0.18f * (1f - missAge / 280f)), radius = ringR * 1.8f, center = c)
                }
                // The ring: a bright inner line, a soft outer halo and 24 tick marks that turn slowly with
                // the song, so the orbit reads as a dial instead of a plain circle.
                drawCircle(Color.White.copy(alpha = 0.16f), radius = ringR, center = c, style = Stroke(2.dp.toPx()))
                drawCircle(accent.copy(alpha = 0.35f), radius = ringR + 5.dp.toPx(), center = c, style = Stroke(1.dp.toPx()))
                val spin = (pos / 1000f) * 0.18f
                for (k in 0 until 24) {
                    val a = spin + k * (2.0 * PI / 24)
                    val near = kotlin.math.abs(((a - live.aim + PI) % (2.0 * PI)) - PI) < 0.5
                    val inner = ringR + 7.dp.toPx()
                    val outerTick = inner + if (near) 11.dp.toPx() else 7.dp.toPx()
                    drawLine(
                        if (near) ringColour.copy(alpha = 0.95f) else Color.White.copy(alpha = 0.28f),
                        Offset(c.x + (cos(a) * inner).toFloat(), c.y + (sin(a) * inner).toFloat()),
                        Offset(c.x + (cos(a) * outerTick).toFloat(), c.y + (sin(a) * outerTick).toFloat()),
                        strokeWidth = if (near) 2.6.dp.toPx() else 1.4.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                // A trail behind the shell, fading the way a shooting star does.
                for (t in 0 until 6) {
                    val back = live.aim - half * (0.10f + t * 0.16f)
                    val rr = ringR - t * 1.6.dp.toPx()
                    drawCircle(
                        Color.White.copy(alpha = 0.20f - t * 0.03f),
                        radius = (5f - t * 0.6f).dp.toPx(),
                        center = Offset(c.x + cos(back) * rr, c.y + sin(back) * rr),
                    )
                }
                // Round 9: the middle is the beat core, not a bubble -- a four-point star that swells on
                // every hit inside two turning rings, so the centre belongs to the orbit instead of
                // repeating what the bubbles look like.
                val coreR = ringR * 0.30f * (1f + 0.16f * pulse)
                val coreSpin = pos / 1000f
                drawCircle(
                    Brush.radialGradient(0f to accent.copy(alpha = 0.50f + 0.28f * pulse), 0.55f to accent.copy(alpha = 0.14f), 1f to Color.Transparent, center = c, radius = coreR * 2.5f),
                    radius = coreR * 2.5f, center = c,
                )
                drawCircle(Color.White.copy(alpha = 0.26f), radius = coreR * 1.52f, center = c, style = Stroke(1.2.dp.toPx()))
                for (k in 0 until 3) {
                    drawArc(
                        Color.White.copy(alpha = 0.55f),
                        startAngle = -coreSpin * 46f + k * 120f, sweepAngle = 46f, useCenter = false,
                        topLeft = Offset(c.x - coreR * 1.95f, c.y - coreR * 1.95f),
                        size = Size(coreR * 3.9f, coreR * 3.9f),
                        style = Stroke(2.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                val starPath = Path()
                for (i in 0 until 8) {
                    val ang = -PI / 2 + coreSpin * 0.55 + i * PI / 4
                    val rad = if (i % 2 == 0) coreR * (1.02f + 0.22f * pulse) else coreR * 0.27f
                    val x = c.x + (cos(ang) * rad).toFloat()
                    val y = c.y + (sin(ang) * rad).toFloat()
                    if (i == 0) starPath.moveTo(x, y) else starPath.lineTo(x, y)
                }
                starPath.close()
                drawPath(starPath, Brush.radialGradient(0f to Color.White, 0.62f to ringColour, 1f to accent, center = c, radius = coreR))
                drawPath(starPath, Color.White.copy(alpha = 0.60f), style = Stroke(1.3.dp.toPx()))

                // The bubbles: from the first one still waiting to the last that is near enough to show.
                var i = (live.first - 16).coerceAtLeast(0)
                var shownAhead = 0
                while (i < live.n) {
                    val ahead = live.plan.times[i] + sync - pos
                    if (ahead > approachMs) break
                    val a = live.plan.angle[i]
                    val dirX = cos(a)
                    val dirY = sin(a)
                    val onRing = Offset(c.x + dirX * ringR, c.y + dirY * ringR)
                    val speed = live.plan.speed[i]
                    val baseR = (min(w, h) * 0.052f).coerceIn(18.dp.toPx(), 30.dp.toPx()) * (if (speed) 0.78f else 1f)
                    when (live.state[i]) {
                        0 -> {
                            val q = (ahead / approachMs).coerceIn(0f, 1f)
                            val dist = ringR + (outer - ringR) * q
                            val p = Offset(c.x + dirX * dist, c.y + dirY * dist)
                            val r = baseR * (0.55f + 0.45f * (1f - q))
                            val colour = when {
                                live.plan.gold[i] -> gold
                                speed -> Color(0xFF7DE7FF)
                                else -> lerp(accent, Color.White, 0.25f)
                            }
                            // The spoke and its landing mark show where the next few bubbles will arrive.
                            if (shownAhead < 4) {
                                drawLine(colour.copy(alpha = 0.16f), onRing, p, strokeWidth = 1.5.dp.toPx())
                                drawCircle(colour.copy(alpha = 0.30f + 0.5f * (1f - q)), radius = 4.dp.toPx() + 3.dp.toPx() * (1f - q), center = onRing)
                                shownAhead++
                            }
                            val holdMs = live.plan.holds[i]
                            if (holdMs > 0) {
                                // A hold drags an amber tail back along its spoke: keep the shell on it that long.
                                val tail = ringR + (outer - ringR) * ((ahead + holdMs) / approachMs).coerceIn(0f, 1.6f)
                                drawLine(Color(0xFFFFB300).copy(alpha = 0.75f), p, Offset(c.x + dirX * tail, c.y + dirY * tail), strokeWidth = r * 0.9f, cap = StrokeCap.Round)
                                drawCircle(Color(0xFFFFB300), radius = r * 1.25f, center = p, style = Stroke(3.5.dp.toPx()))
                            }
                            drawCircle(colour.copy(alpha = 0.16f), radius = r, center = p)
                            drawGlassBubble(p, r, now / 1000f, i * 0.17f)
                            drawCircle(colour.copy(alpha = 0.95f), radius = r, center = p, style = Stroke(2.5.dp.toPx()))
                            if (speed) {
                                val s = r * 0.30f
                                for (k in 0..1) {
                                    val ox = p.x + (k - 0.5f) * s * 1.1f
                                    drawLine(Color.White, Offset(ox - s * 0.5f, p.y - s), Offset(ox + s * 0.4f, p.y), strokeWidth = 2.dp.toPx())
                                    drawLine(Color.White, Offset(ox + s * 0.4f, p.y), Offset(ox - s * 0.5f, p.y + s), strokeWidth = 2.dp.toPx())
                                }
                            }
                        }
                        3 -> {
                            // Being held: an amber disc on the ring with its arc filling up.
                            val done = ((pos - (live.plan.times[i] + sync)).toFloat() / live.plan.holds[i]).coerceIn(0f, 1f)
                            val pulse = 0.5f + 0.5f * sin(now / 90f)
                            drawCircle(Color(0xFFFFB300).copy(alpha = 0.45f + 0.25f * pulse), radius = baseR * 1.2f, center = onRing)
                            drawArc(Color.White, -90f, 360f * done, false, Offset(onRing.x - baseR * 1.6f, onRing.y - baseR * 1.6f), Size(baseR * 3.2f, baseR * 3.2f), style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
                        }
                        1 -> {
                            val p = (now - live.doneAt[i]) / 420f
                            if (p in 0f..1f) {
                                drawPop(onRing, baseR, p)
                                val k = when (live.kind[i]) { 3 -> Color(0xFF6BE4FF); 2 -> Color(0xFF9CFF8A); else -> Color(0xFFFFD54F) }
                                drawCircle(k.copy(alpha = 0.85f * (1f - p)), radius = baseR * (1f + 1.6f * p), center = onRing, style = Stroke(4.dp.toPx() * (1f - p) + 1f))
                            }
                        }
                        else -> {
                            val p = (now - live.doneAt[i]) / 450f
                            if (p in 0f..1f) {
                                val out = Offset(c.x + dirX * (ringR + ringR * 0.5f * p), c.y + dirY * (ringR + ringR * 0.5f * p))
                                drawCircle(Color(0xFFFF6B8B).copy(alpha = 0.4f * (1f - p)), radius = baseR * (1f - 0.3f * p), center = out, style = Stroke(3.dp.toPx()))
                            }
                        }
                    }
                    i++
                }

                // The shell: an arc of the ring that follows the finger (a glossy line over a wider glow).
                val startDeg = Math.toDegrees((live.aim - half).toDouble()).toFloat()
                val sweepDeg = Math.toDegrees((2f * half).toDouble()).toFloat()
                val topLeft = Offset(c.x - ringR, c.y - ringR)
                val box = Size(ringR * 2f, ringR * 2f)
                drawArc(accent.copy(alpha = 0.30f), startDeg, sweepDeg, false, topLeft, box, style = Stroke(18.dp.toPx(), cap = StrokeCap.Round))
                drawArc(ringColour, startDeg, sweepDeg, false, topLeft, box, style = Stroke(10.dp.toPx(), cap = StrokeCap.Round))
                drawArc(Color.White.copy(alpha = 0.75f), startDeg + sweepDeg * 0.12f, sweepDeg * 0.76f, false, topLeft + Offset(2.dp.toPx(), 2.dp.toPx()), Size(box.width - 4.dp.toPx(), box.height - 4.dp.toPx()), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                val handle = Offset(c.x + cos(live.aim) * ringR, c.y + sin(live.aim) * ringR)
                drawCircle(Color.White, radius = 5.dp.toPx(), center = handle)
            }
            BeatLyricsStrip(forceVisible = true)
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                FilledIconButton(onClick = { finish(true) }) {
                    Icon(AppIcons.Close, contentDescription = "Finish and show result", tint = Color.White)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("BUBBLES ORBIT", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    if (settings.beatShowJudgement && live.lastKind >= 0 && SystemClock.uptimeMillis() - live.lastAt < 850L) {
                        val judgement = when (live.lastKind) { 3 -> "300"; 2 -> "100"; 1 -> "50"; else -> "MISS" }
                        val judgementColor = when (live.lastKind) { 3 -> Color(0xFF6BE4FF); 2 -> Color(0xFF9CFF8A); 1 -> Color(0xFFFFD54F); else -> Color(0xFFFF6B8B) }
                        Text(judgement, color = judgementColor, fontSize = 15.sp, fontWeight = FontWeight.Black)
                    }
                }
                FilledIconButton(onClick = { paused = true; playback.pause() }) {
                    Icon(AppIcons.Pause, contentDescription = "Pause", tint = Color.White)
                }
            }
            if (settings.beatShowHud) {
                MinigameMetricStrip(
                    score = live.score,
                    combo = live.combo,
                    accuracy = live.accuracy,
                    misses = live.misses,
                    accent = accent,
                    modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 58.dp, start = 12.dp, end = 12.dp),
                )
            }
            if (paused) {
                GameMenuCard(
                    title = "Bubbles Orbit",
                    intro = false,
                    onStart = { paused = false; playback.play() },
                    onRestart = { startRun() },
                    onQuit = { finish(true) },
                )
            }
            BackHandler(enabled = paused) { finish(true) }
            BackHandler(enabled = !paused) { paused = true; playback.pause() }
        } else {
            val done = result
            if (done != null) {
                CascadeResultCard(done, accent, onAgain = { result = null; phase = 0 }, onClose = onBack)
            } else {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Too short to score", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    GameButton("Back", false, accent, onBack)
                }
            }
            BackHandler(onBack = onBack)
        }
    }
}
