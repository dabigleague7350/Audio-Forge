package com.biasnil.audioforge.ui

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.audio.NoteMap
import com.biasnil.audioforge.data.MinigamePreview
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** The throws of one song. [times] is when each bubble is at the top of its arc, which is the beat. */
private class SlicePlan(
    val times: LongArray,
    /** Where the top of the arc is, as a fraction of the width / height. */
    val x: FloatArray,
    val top: FloatArray,
    /** How far it travels sideways over its whole flight, in screen widths. */
    val drift: FloatArray,
    val gold: BooleanArray,
    /** A spiky urchin: slicing it breaks the combo, letting it fall is right. */
    val urchin: BooleanArray,
)

private fun buildSlicePlan(notes: NoteMap.Notes, difficulty: Int, focus: Int, seed: Int): SlicePlan {
    val picked = NoteMap.pick(notes, focus)
    val level = difficulty.coerceIn(0, 3)
    val every = NoteMap.density >= 3
    val minGap = if (every) 60L else when (level) { 0 -> 430L; 1 -> 300L; 3 -> 150L; else -> 210L }
    val urchinRate = when (level) { 0 -> 0f; 1 -> 0.05f; 3 -> 0.16f; else -> 0.10f }
    val random = Random(seed)
    val times = ArrayList<Long>()
    val xs = ArrayList<Float>()
    val tops = ArrayList<Float>()
    val drifts = ArrayList<Float>()
    val gold = ArrayList<Boolean>()
    val urchin = ArrayList<Boolean>()
    var last = -10_000L
    var x = 0.5f
    var top = 0.34f
    var way = 1f
    for (i in picked.timesMs.indices) {
        val tm = picked.timesMs[i]
        val gap = tm - last
        if (gap < minGap) continue
        // An urchin only in a real gap, on the other side of the screen from the bubbles around it.
        if (times.isNotEmpty() && gap >= 700L && random.nextFloat() < urchinRate) {
            times += last + gap / 2
            xs += if (x < 0.5f) 0.78f else 0.22f
            tops += 0.30f + random.nextFloat() * 0.18f
            drifts += 0f
            gold += false
            urchin += true
        }
        if (gap < 280L) {
            // A quick run: the bubbles step along a line, so one long swipe can take them all.
            x += way * 0.15f
            if (x > 0.84f || x < 0.16f) {
                way = -way
                x = x.coerceIn(0.16f, 0.84f)
            }
            top = (top + (random.nextFloat() - 0.5f) * 0.06f).coerceIn(0.26f, 0.48f)
        } else {
            x = (x + (random.nextFloat() - 0.5f) * 0.7f).coerceIn(0.16f, 0.84f)
            top = 0.24f + random.nextFloat() * 0.24f
            way = if (x > 0.5f) -1f else 1f
        }
        times += tm
        xs += x
        tops += top
        drifts += (0.5f - x) * (0.10f + random.nextFloat() * 0.16f)
        gold += picked.strength[i] >= 0.92f
        urchin += false
        last = tm
    }
    return SlicePlan(
        times.toLongArray(), xs.toFloatArray(), tops.toFloatArray(), drifts.toFloatArray(),
        gold.toBooleanArray(), urchin.toBooleanArray(),
    )
}

/** A short piece of the finger's trail. */
private class Cut(val from: Offset, val to: Offset, val at: Long)

/** One run: what has been sliced or missed so far, and the score. */
private class SliceRun(val plan: SlicePlan, val title: String) {
    val n = plan.times.size
    /** 0 in the air (or not thrown yet), 1 sliced or passed, 2 missed. */
    val state = IntArray(n)
    val kind = IntArray(n)
    val doneAt = LongArray(n)
    val cutX = FloatArray(n)
    val cutY = FloatArray(n)
    val cutAngle = FloatArray(n)
    val trail = ArrayList<Cut>()
    var first = 0
    var score by mutableIntStateOf(0)
    var combo by mutableIntStateOf(0)
    var maxCombo = 0
    var n300 by mutableIntStateOf(0)
    var n100 by mutableIntStateOf(0)
    var n50 by mutableIntStateOf(0)
    var misses by mutableIntStateOf(0)
    var lastKind = -1
    var lastAt = 0L
    var missFlashAt = 0L
    val judged get() = n300 + n100 + n50 + misses
    val accuracy get() = if (judged == 0) 1f else (300f * n300 + 100f * n100 + 50f * n50) / (300f * judged)
}

/** Half a bubble's flight in ms: from the bottom edge to the top of the arc. */
private fun halfFlight(approach: Int): Float = when (approach.coerceIn(0, 3)) { 0 -> 1100f; 1 -> 900f; 3 -> 600f; else -> 740f }

private fun sliceRadius(w: Float, h: Float, difficulty: Int, density: Float): Float {
    val base = (min(w, h) * 0.088f).coerceIn(28f * density, 48f * density)
    return base * when (difficulty.coerceIn(0, 3)) { 0 -> 1.15f; 3 -> 0.86f; else -> 1f }
}

/** Where bubble [i] is, [dt] ms after (negative: before) the top of its arc. */
private fun slicePosition(plan: SlicePlan, i: Int, dt: Float, half: Float, w: Float, h: Float, r: Float): Offset {
    val u = dt / half
    val apexY = plan.top[i] * h
    return Offset(plan.x[i] * w + plan.drift[i] * w * (u / 2f), apexY + (h + r * 1.6f - apexY) * u * u)
}

/** True if the swipe from [a] to [b] passes within [r] of [c]. */
private fun crosses(a: Offset, b: Offset, c: Offset, r: Float): Boolean {
    val abx = b.x - a.x
    val aby = b.y - a.y
    val len2 = abx * abx + aby * aby
    val t = if (len2 <= 0f) 0f else (((c.x - a.x) * abx + (c.y - a.y) * aby) / len2).coerceIn(0f, 1f)
    val dx = a.x + abx * t - c.x
    val dy = a.y + aby * t - c.y
    return dx * dx + dy * dy <= r * r
}

/**
 * Bubbles Slice: bubbles are thrown up from below and hang at the top of their arc on the beat. Swipe through them,
 * as near the top as you can, and leave the spiky urchins alone. Same start screen, options, pause menu, scoring and
 * result card as the other three games.
 */
@Composable
fun BubbleSlicePage(onBack: () -> Unit) {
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
    var analysisFinished by remember(track?.uri) { mutableStateOf(!playable || track?.let { NoteMap.cached(it.uri) } != null) }
    LaunchedEffect(track?.uri, playable) {
        if (playable && notes == null && track != null) notes = NoteMap.get(context, track.uri)
        analysisFinished = true
        // The test song is listened to in the background, so its game starts at once when asked for.
        NoteMap.get(context, MinigamePreview.URI)
    }
    val plan = remember(notes, track?.uri, settings.beatDifficulty, settings.beatTuneFocus, settings.beatDensity) {
        notes?.let { buildSlicePlan(it, settings.beatDifficulty, settings.beatTuneFocus, track?.uri.hashCode()) }
    }

    var phase by remember { mutableIntStateOf(0) } // 0 ready, 1 playing, 2 result
    var run by remember { mutableStateOf<SliceRun?>(null) }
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
    SideEffect { MinigameRun.playing = phase != 0 }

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
        run = SliceRun(p, track?.title.orEmpty())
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

    fun slice(r: SliceRun, i: Int, at: Offset, angle: Float, error: Long, now: Long) {
        r.state[i] = 1
        r.doneAt[i] = now
        r.cutX[i] = at.x
        r.cutY[i] = at.y
        r.cutAngle[i] = angle
        r.lastAt = now
        if (r.plan.urchin[i]) {
            r.kind[i] = 0
            r.lastKind = 0
            r.misses++
            r.combo = 0
            r.missFlashAt = now
            AeroSounds.playMiss()
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            return
        }
        // Wider windows on the easier levels.
        val perfect = when (settings.beatDifficulty.coerceIn(0, 3)) { 0 -> 180L; 1 -> 145L; 3 -> 100L; else -> 120L }
        val kind = if (error <= perfect) 3 else if (error <= perfect * 2) 2 else 1
        when (kind) { 3 -> r.n300++; 2 -> r.n100++; else -> r.n50++ }
        val base = when (kind) { 3 -> 300; 2 -> 100; else -> 50 }
        var points = base + base * GameOptions.comboBonus(r.combo, settings.beatDifficulty)
        if (r.plan.gold[i]) points *= 2
        r.score += points
        r.combo++
        r.maxCombo = maxOf(r.maxCombo, r.combo)
        r.kind[i] = kind
        r.lastKind = kind
        AeroSounds.playHit(kind, r.combo, false)
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    LaunchedEffect(run, paused) {
        val live = run ?: return@LaunchedEffect
        if (paused) return@LaunchedEffect
        while (run === live && !paused) {
            withFrameNanos { }
            tick++
            val pos = playback.positionMs()
            val now = SystemClock.uptimeMillis()
            val half = halfFlight(settings.beatApproach)
            val sync = settings.beatSyncMs
            var i = live.first
            while (i < live.n) {
                val dt = pos - (live.plan.times[i] + sync)
                if (dt < -half) break
                if (live.state[i] == 0 && dt > half) {
                    // It fell back out of sight.
                    if (live.plan.urchin[i]) {
                        live.state[i] = 1
                        live.doneAt[i] = 0L
                    } else {
                        live.state[i] = 2
                        live.doneAt[i] = now
                        live.misses++
                        live.combo = 0
                        live.lastKind = 0
                        live.lastAt = now
                        live.missFlashAt = now
                        AeroSounds.playMiss()
                    }
                }
                i++
            }
            while (live.first < live.n && live.state[live.first] != 0) live.first++
            live.trail.removeAll { now - it.at > 160L }
            val state = playback.state.value
            val lastTime = live.plan.times.lastOrNull() ?: 0L
            val ended = state.durationMs > 0 && pos >= state.durationMs - 800L && !state.isPlaying
            if (ended || (live.first >= live.n && pos > lastTime + half.toLong() + 800L)) {
                finish(settings.beatResultCard)
                break
            }
        }
    }

    val measurer = rememberTextMeasurer()
    val labels = remember(measurer, settings.beatShowJudgement) {
        listOf(
            "Ouch" to Color(0xFFFF6B8B),
            "50" to Color(0xFFFFD54F),
            "100" to Color(0xFF9CFF8A),
            "300" to Color(0xFF6BE4FF),
        ).map { (text, colour) ->
            measurer.measure(if (settings.beatShowJudgement) text else "", TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Black, color = colour))
        }
    }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF07101F), lerp(accent, Color.Black, 0.72f), Color(0xFF05060C))))) {
        val live = run
        if (phase == 0) {
            GameStartScreen(
                mode = 3,
                accent = accent,
                songTitle = track?.title.orEmpty(),
                songArtist = track?.artist.orEmpty(),
                playable = playable,
                status = plan?.let { p ->
                    val tempo = notes?.bpm?.let { " \u00B7 %.0f BPM".format(it) }.orEmpty()
                    "${p.times.size} bubbles$tempo"
                } ?: if (analysisFinished && playable) context.getString(R.string.game_analysis_unavailable) else "",
                analysing = playable && !analysisFinished,
                startEnabled = notes != null,
                onPlay = { playback.pause(); intro = true },
                onTest = {
                    pendingTest = true
                    playback.playQueue(listOf(MinigamePreview.track), 0, from = "Bubbles Slice")
                },
                onBack = onBack,
            )
            if (intro) {
                LaunchedEffect(playState.isPlaying) { if (playState.isPlaying) playback.pause() }
                BackHandler { intro = false }
                GameMenuCard(
                    title = stringResource(R.string.game_name_slice),
                    intro = true,
                    onStart = { startRun() },
                    onRestart = {},
                    onQuit = { intro = false },
                    about = stringResource(R.string.game_slice_intro),
                )
            } else {
                BackHandler(onBack = onBack)
            }
        } else if (phase == 1 && live != null) {
            val half = halfFlight(settings.beatApproach)
            val sync = settings.beatSyncMs
            Canvas(
                Modifier.fillMaxSize().pointerInput(live) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val now = SystemClock.uptimeMillis()
                            for (change in event.changes) {
                                if (change.pressed && change.previousPressed) {
                                    val a = change.previousPosition
                                    val b = change.position
                                    // A still finger cuts nothing: it has to move.
                                    if ((b - a).getDistance() >= 3.dp.toPx() && !paused) {
                                        live.trail.add(Cut(a, b, now))
                                        val w = size.width.toFloat()
                                        val h = size.height.toFloat()
                                        val r = sliceRadius(w, h, settings.beatDifficulty, density)
                                        val pos = playback.positionMs()
                                        var i = live.first
                                        while (i < live.n) {
                                            val dt = pos - (live.plan.times[i] + sync)
                                            if (dt < -half) break
                                            if (live.state[i] == 0 && dt <= half) {
                                                val c = slicePosition(live.plan, i, dt.toFloat(), half, w, h, r)
                                                if (crosses(a, b, c, r)) slice(live, i, c, atan2(b.y - a.y, b.x - a.x), abs(dt), now)
                                            }
                                            i++
                                        }
                                    }
                                }
                                change.consume()
                            }
                        }
                    }
                },
            ) {
                tick
                val now = SystemClock.uptimeMillis()
                val pos = playback.positionMs()
                drawSlice(live, pos - sync, now, half, settings.beatDifficulty, accent, labels)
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
                    Text("BUBBLES SLICE", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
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
                    title = stringResource(R.string.game_name_slice),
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
                    Text(stringResource(R.string.game_too_short), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    GameButton("Back", false, accent, onBack)
                }
            }
            BackHandler(onBack = onBack)
        }
    }
}

private fun DrawScope.drawSlice(
    run: SliceRun,
    pos: Long,
    now: Long,
    half: Float,
    difficulty: Int,
    accent: Color,
    labels: List<TextLayoutResult>,
) {
    val w = size.width
    val h = size.height
    val r = sliceRadius(w, h, difficulty, density)
    val gold = Color(0xFFFFE27A)
    val rim = lerp(accent, Color.White, 0.35f)

    // A miss washes the bottom of the screen red for a moment.
    val flash = (now - run.missFlashAt) / 260f
    if (run.missFlashAt > 0L && flash < 1f) {
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFFFF3D5A).copy(alpha = 0.45f * (1f - flash))), startY = h * 0.55f, endY = h))
    }

    var i = (run.first - 12).coerceAtLeast(0)
    while (i < run.n) {
        val dt = pos - run.plan.times[i]
        if (dt < -half) break
        when (run.state[i]) {
            0 -> if (dt <= half) {
                val c = slicePosition(run.plan, i, dt.toFloat(), half, w, h, r)
                if (run.plan.urchin[i]) {
                    drawUrchin(c, r, now)
                } else {
                    val colour = if (run.plan.gold[i]) gold else rim
                    // A ring closes on the bubble as it nears the top: that is the moment to cut.
                    if (dt < 0) {
                        val q = (-dt / half).coerceIn(0f, 1f)
                        drawCircle(colour.copy(alpha = 0.65f * (1f - q)), radius = r * (1.08f + 1.1f * q), center = c, style = Stroke(2.5.dp.toPx()))
                    }
                    drawCircle(colour.copy(alpha = if (abs(dt) <= 120L) 0.40f else 0.18f), radius = r, center = c)
                    drawGlassBubble(c, r, now / 1000f, i * 0.17f)
                    drawCircle(colour.copy(alpha = 0.95f), radius = r, center = c, style = Stroke(3.dp.toPx()))
                }
            }
            1 -> if (run.doneAt[i] > 0L) {
                val p = (now - run.doneAt[i]) / 480f
                if (p in 0f..1f) {
                    val at = Offset(run.cutX[i], run.cutY[i])
                    val angle = run.cutAngle[i]
                    // The two halves fly apart across the cut and drop.
                    val colour = if (run.plan.urchin[i]) Color(0xFF9B59D0) else if (run.plan.gold[i]) gold else rim
                    val nx = -sin(angle)
                    val ny = cos(angle)
                    val degrees = Math.toDegrees(angle.toDouble()).toFloat()
                    for (side in 0..1) {
                        val way = if (side == 0) 1f else -1f
                        val off = Offset(at.x + nx * way * r * 1.2f * p, at.y + ny * way * r * 1.2f * p + r * 2.2f * p * p)
                        val start = if (side == 0) degrees else degrees + 180f
                        drawArc(colour.copy(alpha = 0.75f * (1f - p)), start, 180f, true, Offset(off.x - r, off.y - r), Size(r * 2f, r * 2f))
                        drawArc(Color.White.copy(alpha = 0.8f * (1f - p)), start, 180f, true, Offset(off.x - r, off.y - r), Size(r * 2f, r * 2f), style = Stroke(2.dp.toPx()))
                    }
                    for (k in 0 until 7) {
                        val a = angle + k * 0.9f
                        val d = r * (0.6f + 2.2f * p)
                        drawCircle(colour.copy(alpha = 1f - p), radius = 3.dp.toPx() * (1f - p) + 1f, center = Offset(at.x + cos(a) * d, at.y + sin(a) * d))
                    }
                    val label = labels[run.kind[i].coerceIn(0, 3)]
                    drawText(label, topLeft = Offset(at.x - label.size.width / 2f, at.y - r * 1.6f - label.size.height - r * p), alpha = 1f - p * p)
                }
            }
        }
        i++
    }

    // The blade: the finger's trail, brightest at the tip.
    for (cut in run.trail) {
        val age = ((now - cut.at) / 160f).coerceIn(0f, 1f)
        drawLine(accent.copy(alpha = 0.45f * (1f - age)), cut.from, cut.to, strokeWidth = 14.dp.toPx() * (1f - age) + 2f, cap = StrokeCap.Round)
        drawLine(Color.White.copy(alpha = 0.95f * (1f - age)), cut.from, cut.to, strokeWidth = 4.dp.toPx() * (1f - age) + 1f, cap = StrokeCap.Round)
    }
}

/** The urchin: a dark spiky ball with a red heart, so it never looks like a bubble to slice. */
private fun DrawScope.drawUrchin(c: Offset, r: Float, now: Long) {
    val spin = (now % 4000L) / 4000f * 6.2832f
    val body = r * 0.72f
    for (k in 0 until 12) {
        val a = spin + k * 0.5236f
        drawLine(
            Color(0xFF7B3FA8),
            Offset(c.x + cos(a) * body * 0.8f, c.y + sin(a) * body * 0.8f),
            Offset(c.x + cos(a) * r * 1.18f, c.y + sin(a) * r * 1.18f),
            strokeWidth = 4.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
    drawCircle(Color(0xFF1D0F2B), radius = body, center = c)
    drawCircle(Color(0xFF9B59D0), radius = body, center = c, style = Stroke(2.5.dp.toPx()))
    drawCircle(Color(0xFFFF4D6D), radius = body * 0.32f, center = c)
}
