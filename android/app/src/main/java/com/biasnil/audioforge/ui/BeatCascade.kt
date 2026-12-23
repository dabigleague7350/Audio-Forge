package com.biasnil.audioforge.ui

import androidx.activity.compose.BackHandler
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.audio.NoteMap
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.random.Random

/**
 * Beat Cascade: the falling-tiles minigame, a rhythm game of the VSRG kind (the Magic Tiles family) dressed like
 * Beat Bubbles. The song that is playing is listened to once (the same analysis Beat Bubbles uses), its catchy
 * notes become glass bubbles that fall down four lanes, and a ring closes in on each one as it reaches the
 * pads at the bottom. Tap the lane as the ring lands on the pad: 300 / 100 / 50 for how close, a miss when it
 * slips past. Same combo, milestones, ranks (SS to D) and results card as Beat Bubbles.
 *
 * Opened from Now Playing (the minigame button), on the song that is playing; the page's own colours come from
 * the song's cover, like Beat Bubbles' stage.
 */
object BeatCascade {
    /** The best score so far (from Settings), to tell a new best. */
    var bestScore = 0
    /** Set by the app: keeps the best score, combo and rank. */
    var onRunEnded: ((BeatResult) -> Unit)? = null

    const val LANES = 4
    /** Hit windows in ms either side of the pad: 300 / 100 / 50. */
    internal const val PERFECT_MS = 75L
    internal const val GOOD_MS = 140L
    internal const val OK_MS = 210L
    /** The ring starts closing this long before a tile lands (the same cue as Beat Bubbles). */
    internal const val RING_MS = 460L
    /** How long a tile takes from the top of the screen to its pad, by difficulty (0 Easy, 1 Normal, 2 Hard). */
    internal fun approachMs(level: Int): Long {
        val base = when (level) { 0 -> 1500L; 1 -> 1250L; 3 -> 800L; else -> 1000L }
        return base * when (BeatBubbles.approach) { 0 -> 135L; 1 -> 115L; 3 -> 82L; else -> 100L } / 100L
    }
    internal const val FEVER_COMBO = 25
}

/** The planned tiles of one song at one difficulty: when each lands, in which lane, and how strong the note was. */
private class CascadePlan(val times: LongArray, val lanes: IntArray, val strength: FloatArray, val holds: IntArray) {
    /** Speed tiles (the same fast passages as Bubbles Beat): a tile with a neighbour inside the difficulty's gap. */
    fun isSpeed(i: Int): Boolean {
        if (holds[i] > 0) return false
        val gap = BeatBubbles.rushGap
        val before = if (i > 0) times[i] - times[i - 1] else Long.MAX_VALUE
        val after = if (i + 1 < times.size) times[i + 1] - times[i] else Long.MAX_VALUE
        return (before in 1L until gap) || (after in 1L until gap)
    }
}

/** One run: what has been hit or missed so far and the score. */
private class CascadeRun(val plan: CascadePlan, val level: Int, val title: String) {
    val n = plan.times.size
    /** 0 waiting, 1 hit, 2 missed, 3 being held. */
    val state = IntArray(n)
    /** The tile each lane is holding right now (-1 for none). */
    val heldIdx = IntArray(BeatCascade.LANES) { -1 }
    var holds by mutableIntStateOf(0)
    val multiplier: Float get() = GameOptions.comboMultiplier(combo, level)
    val kind = IntArray(n)
    val doneAt = LongArray(n)
    var firstPending = 0
    var score by mutableIntStateOf(0)
    var combo by mutableIntStateOf(0)
    var maxCombo = 0
    var n300 by mutableIntStateOf(0)
    var n100 by mutableIntStateOf(0)
    var n50 by mutableIntStateOf(0)
    var misses by mutableIntStateOf(0)
    val judged: Int get() = n300 + n100 + n50 + misses
    val accuracy: Float get() = if (judged == 0) 1f else (300f * n300 + 100f * n100 + 50f * n50) / (300f * judged)

    // Little floating 300 / 100 / 50 / Miss labels, and the flash of each pad.
    val fxX = FloatArray(12)
    val fxY = FloatArray(12)
    val fxKind = IntArray(12)
    val fxBorn = LongArray(12)
    var fxNext = 0
    val padFlash = LongArray(BeatCascade.LANES)
    var comboPopAt = 0L
    var milestone = ""
    var milestoneAt = 0L
    var missFlashAt = 0L
    var shakeAt = 0L

    fun flash(x: Float, y: Float, kind: Int, now: Long) {
        val i = fxNext
        fxNext = (fxNext + 1) % fxX.size
        fxX[i] = x; fxY[i] = y; fxKind[i] = kind; fxBorn[i] = now
    }
}

private fun milestoneFor(c: Int): String = when (c) {
    10 -> "NICE!"
    25 -> "ON FIRE!"
    50 -> "AMAZING!"
    75 -> "UNREAL!"
    100 -> "UNSTOPPABLE!"
    150, 200, 300, 400, 500 -> "$c COMBO!"
    else -> ""
}

/**
 * Turns the song's catchy notes into falling tiles. Easy thins them out and keeps neighbouring lanes (a calm flow),
 * Normal uses any lane, Hard keeps nearly every note and adds two-lane chords on the strongest ones. Tiles never
 * start before the first one has had its fall.
 */
private fun buildPlan(notes: NoteMap.Notes, level: Int, seed: Int, focus: Int): CascadePlan {
    val picked = NoteMap.pick(notes, focus.coerceIn(0, 3))
    // "Every" keeps the notes the song has; the level still sets the fall speed, the windows and the chords.
    val every = NoteMap.density >= 3
    val gap = if (every) 45L else when (level) { 0 -> 340L; 1 -> 220L; 3 -> 105L; else -> 145L }
    val earliest = BeatCascade.approachMs(level) + 500L
    val rng = Random(seed)
    val times = ArrayList<Long>()
    val lanes = ArrayList<Int>()
    val strengths = ArrayList<Float>()
    val holds = ArrayList<Int>()
    // A lane that is holding a long tile has nothing else in it until the hold is over.
    val busyUntil = LongArray(BeatCascade.LANES) { -1L }
    var last = -100_000L
    var prevLane = rng.nextInt(BeatCascade.LANES)
    var repeats = 0
    for (i in picked.timesMs.indices) {
        val tm = picked.timesMs[i]
        if (tm < earliest || tm - last < gap) continue
        val s = picked.strength[i]
        var lane: Int
        var tries = 0
        do {
            lane = if (level == 0) (prevLane + rng.nextInt(3) - 1).coerceIn(0, BeatCascade.LANES - 1) else rng.nextInt(BeatCascade.LANES)
            tries++
        } while ((busyUntil[lane] > tm - 120L || (lane == prevLane && (repeats >= 1 || (every && tm - last < 160L)))) && tries < 12)
        if (busyUntil[lane] > tm - 120L) continue
        repeats = if (lane == prevLane) repeats + 1 else 0
        val hold = picked.hold(i)
        times += tm; lanes += lane; strengths += s; holds += hold
        if (hold > 0) busyUntil[lane] = tm + hold + 200L
        // A chord on a very strong note (Hard, and rarely Normal), never right after another one or on a hold.
        val chordAt = if (level >= 3) 0.66f else if (level == 2) 0.80f else if (level == 1) 0.93f else 2f
        if (hold == 0 && s >= chordAt && tm - last >= gap * 2) {
            var other = rng.nextInt(BeatCascade.LANES)
            if (other == lane) other = (lane + 2) % BeatCascade.LANES
            if (busyUntil[other] <= tm - 120L) {
                times += tm; lanes += other; strengths += s; holds += 0
            }
        }
        prevLane = lane
        last = tm
    }
    return CascadePlan(times.toLongArray(), lanes.toIntArray(), strengths.toFloatArray(), holds.toIntArray())
}

@Composable
fun BeatCascadePage(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val playback = container.playback
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val playState by playback.state.collectAsStateWithLifecycle()
    val track = playState.current
    val appContext = LocalContext.current.applicationContext
    val view = LocalView.current
    DisposableEffect(Unit) {
        AeroSounds.minigameActive = true
        onDispose {
            AeroSounds.minigameActive = false
            MinigameRun.playing = false
        }
    }
    val measurer = rememberTextMeasurer()
    val accent = rememberStageAccent(track)

    // A song with no length (radio) or a very short one cannot be played.
    val playable = track != null && !track.isRadio && track.durationMs >= 20_000L

    val level = settings.beatDifficulty.coerceIn(0, 3)
    var notes by remember(track?.uri) { mutableStateOf(track?.let { NoteMap.cached(it.uri) }) }
    LaunchedEffect(track?.uri) {
        if (playable && notes == null && track != null) notes = NoteMap.get(appContext, track.uri)
    }
    val plan = remember(notes, level, settings.beatTuneFocus, settings.beatDensity) { notes?.let { buildPlan(it, level, track?.uri.hashCode(), settings.beatTuneFocus) } }

    // 0 = ready screen, 1 = playing, 2 = results.
    var phase by remember { mutableIntStateOf(0) }
    var run by remember { mutableStateOf<CascadeRun?>(null) }
    var result by remember { mutableStateOf<BeatResult?>(null) }
    var paused by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    // The test song was asked for: the game starts as soon as its tiles are planned.
    var pendingTest by remember { mutableStateOf(false) }
    val areaPx = remember { IntArray(2) }
    var intro by remember { mutableStateOf(false) }
    DisposableEffect(phase) {
        val playingGame = phase == 1
        if (playingGame) playback.setStopAtTrackEnd(true)
        onDispose { if (playingGame) playback.setStopAtTrackEnd(false) }
    }
    // From Play until the page is left (ready screen excluded): the host draws no background behind the game.
    androidx.compose.runtime.SideEffect { MinigameRun.playing = phase != 0 }

    fun finish(showCard: Boolean, forceCard: Boolean = false, stopPlayback: Boolean = false) {
        val r = run ?: return
        if (phase != 1) return
        if (stopPlayback) playback.pause()
        paused = false
        phase = 2
        if (r.judged > 0) {
            val finished = BeatResult(
                title = r.title,
                score = r.score,
                maxCombo = r.maxCombo,
                accuracy = r.accuracy,
                rank = rankFor(r.accuracy, r.misses),
                n300 = r.n300,
                n100 = r.n100,
                n50 = r.n50,
                misses = r.misses,
                newBest = r.judged >= BeatBubbles.MIN_NOTES && r.score > maxOf(BeatCascade.bestScore, settings.beatBestScore),
            )
            // A deliberate quit still gives a review card for a short run; only a full run
            // contributes to the persistent best score.
            if (r.judged >= BeatBubbles.MIN_NOTES) {
                BeatCascade.bestScore = maxOf(BeatCascade.bestScore, finished.score)
                container.store.update {
                    it.copy(
                        beatBestScore = maxOf(it.beatBestScore, finished.score),
                        beatBestCombo = maxOf(it.beatBestCombo, finished.maxCombo),
                        beatBestRank = if (rankValue(finished.rank) > rankValue(it.beatBestRank)) finished.rank else it.beatBestRank,
                    )
                }
                BeatCascade.onRunEnded?.invoke(finished)
            }
            if (showCard && (settings.beatResultCard || forceCard)) result = finished
            else if (showCard) phase = 0
        }
    }

    fun start() {
        val p = plan ?: return
        val t = track ?: return
        AeroSounds.play(AeroSounds.Kind.Tap)
        run = CascadeRun(p, level, t.title)
        result = null
        paused = false
        playback.seekTo(0L)
        playback.play()
        phase = 1
    }

    LaunchedEffect(pendingTest, plan) {
        if (pendingTest && plan != null && phase == 0 && com.biasnil.audioforge.data.MinigamePreview.isPreview(track?.uri)) {
            pendingTest = false
            playback.pause()
            intro = true
        }
    }

    // Leaving in the middle ends the run quietly (it still counts if it was long enough); the music plays on.
    DisposableEffect(Unit) {
        onDispose {
            if (phase == 1) finish(showCard = false)
        }
    }

    // The game loop: every frame, notes that slipped past the pad are misses; the run ends with the song.
    LaunchedEffect(phase, run) {
        val r = run ?: return@LaunchedEffect
        if (phase != 1) return@LaunchedEffect
        while (phase == 1) {
            withFrameNanos { }
            tick++
            val now = SystemClock.uptimeMillis()
            val pos = playback.positionMs()
            val delayMs = 70L + BeatBubbles.syncMs
            // Holds that were held to their end are done, with a bonus.
            for (l in 0 until BeatCascade.LANES) {
                val h = r.heldIdx[l]
                if (h >= 0 && pos >= r.plan.times[h] + delayMs + r.plan.holds[h]) finishHold(r, l, now, areaPx)
            }
            while (r.firstPending < r.n && r.state[r.firstPending] != 0) r.firstPending++
            var i = r.firstPending
            while (i < r.n && r.plan.times[i] + delayMs + BeatCascade.OK_MS < pos) {
                if (r.state[i] == 0) {
                    r.state[i] = 2
                    r.doneAt[i] = now
                    if (r.combo >= 8) r.shakeAt = now
                    r.missFlashAt = now
                    r.combo = 0
                    r.misses++
                    AeroSounds.playMiss()
                    val w = areaPx[0].toFloat()
                    val h = areaPx[1].toFloat()
                    r.flash(w * (r.plan.lanes[i] + 0.5f) / BeatCascade.LANES, h * 0.80f, 0, now)
                }
                i++
            }
            // Over: every tile is done and the song has run out (or a good while has passed since the last tile).
            val state = playback.state.value
            val lastTile = if (r.n > 0) maxOf(r.plan.times[r.n - 1], r.plan.times.indices.maxOfOrNull { r.plan.times[it] + r.plan.holds[it] } ?: 0L) else 0L
            val ended = !state.isPlaying && state.durationMs > 0 && pos >= state.durationMs - 1500L
            if (ended) {
                finish(showCard = settings.beatResultCard, stopPlayback = true)
                break
            }
            if (r.firstPending >= r.n && r.heldIdx.all { it < 0 } && pos > lastTile + 2500L) {
                // A genuinely exhausted plan can still finish before a longer source track.
                finish(showCard = settings.beatResultCard)
                break
            }
        }
    }

    fun tapLane(lane: Int) {
        val r = run ?: return
        if (phase != 1 || paused) return
        val now = SystemClock.uptimeMillis()
        val pos = playback.positionMs()
        val delayMs = 70L + BeatBubbles.syncMs
        r.padFlash[lane] = now
        // The earliest waiting tile of this lane that is inside the windows.
        var hit = -1
        var i = r.firstPending
        while (i < r.n) {
            val at = r.plan.times[i] + delayMs
            if (at - BeatCascade.OK_MS > pos) break
            if (r.state[i] == 0 && r.plan.lanes[i] == lane && abs(pos - at) <= BeatCascade.OK_MS) { hit = i; break }
            i++
        }
        if (hit < 0) return // an empty tap costs nothing
        val off = abs(pos - (r.plan.times[hit] + delayMs))
        val kind = if (off <= BeatCascade.PERFECT_MS) 3 else if (off <= BeatCascade.GOOD_MS) 2 else 1
        val base = when (kind) { 3 -> 300; 2 -> 100; else -> 50 }
        // Speed tiles pay half as much again, and a hit close to the line earns up to 30 more, like a quick bubble.
        val closeBonus = (30f * (1f - (off / BeatCascade.OK_MS.toFloat()).coerceIn(0f, 1f))).toInt()
        val basePoints = base + base * GameOptions.comboBonus(r.combo, r.level) + closeBonus
        r.score += if (r.plan.isSpeed(hit)) basePoints * 3 / 2 else basePoints
        r.combo++
        if (r.combo > r.maxCombo) r.maxCombo = r.combo
        when (kind) { 3 -> r.n300++; 2 -> r.n100++; else -> r.n50++ }
        r.kind[hit] = kind
        r.doneAt[hit] = now
        if (r.plan.holds[hit] > 0) {
            // A long tile: it stays, and the finger has to stay on its lane until the bar has run out.
            r.state[hit] = 3
            r.heldIdx[lane] = hit
        } else {
            r.state[hit] = 1
        }
        r.comboPopAt = now
        val said = milestoneFor(r.combo)
        if (said.isNotEmpty()) { r.milestone = said; r.milestoneAt = now; r.shakeAt = now }
        val w = areaPx[0].toFloat()
        val h = areaPx[1].toFloat()
        r.flash(w * (lane + 0.5f) / BeatCascade.LANES, h * 0.80f - 40f, kind, now)
        AeroSounds.playHit(kind, r.combo, off <= PERFECT_QUICK)
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun releaseLane(lane: Int) {
        val r = run ?: return
        val h = r.heldIdx[lane]
        if (h < 0) return
        val now = SystemClock.uptimeMillis()
        val pos = playback.positionMs()
        val start = r.plan.times[h] + 70L + BeatBubbles.syncMs
        val progress = ((pos - start) / r.plan.holds[h].toFloat()).coerceIn(0f, 1f)
        // Letting go just before the end still counts.
        if (progress >= 0.75f) {
            finishHold(r, lane, now, areaPx)
        } else {
            // Let go too early: the hold breaks and the combo with it (the first tap keeps its points).
            r.state[h] = 2
            r.heldIdx[lane] = -1
            r.doneAt[h] = now
            r.missFlashAt = now
            if (r.combo >= 8) r.shakeAt = now
            r.combo = 0
            AeroSounds.playMiss()
        }
    }

    val holdLabel = remember(measurer) {
        measurer.measure("HOLD", TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Black, color = Color.White))
    }
    val judgeLabels = remember(measurer, settings.beatShowJudgement) {
        listOf(
            "Miss" to Color(0xFFFF6B8B),
            "50" to Color(0xFFFFD54F),
            "100" to Color(0xFF9CFF8A),
            "300" to Color(0xFF6BE4FF),
        ).map { (text, colour) -> measurer.measure(if (settings.beatShowJudgement) text else "", TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Black, color = colour)) }
    }
    val liveRun = run
    val comboLabel = remember(liveRun?.combo) {
        val c = liveRun?.combo ?: 0
        if (c >= 2) measurer.measure(c.toString(), TextStyle(fontSize = 130.sp, fontWeight = FontWeight.Black)) else null
    }
    val milestoneLabel = remember(liveRun?.milestoneAt) {
        val text = liveRun?.milestone.orEmpty()
        if (text.isEmpty()) null else measurer.measure(text, TextStyle(fontSize = 36.sp, fontWeight = FontWeight.Black))
    }

    // Keep the game transparent so it uses the same live backdrop as Bubbles Beat.
    Box(Modifier.fillMaxSize()) {
        if (phase == 1 && liveRun != null) {
            // The lanes, tiles and effects.
            Canvas(
                Modifier
                    .fillMaxSize()
                    .onSizeChanged { areaPx[0] = it.width; areaPx[1] = it.height }
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            // Every finger is followed, so each lane can hold its own long tile.
                            val down = HashMap<androidx.compose.ui.input.pointer.PointerId, Int>()
                            while (true) {
                                val event = awaitPointerEvent()
                                for (change in event.changes) {
                                    val w = areaPx[0].coerceAtLeast(1)
                                    if (change.changedToDown()) {
                                        val lane = (change.position.x / w * BeatCascade.LANES).toInt().coerceIn(0, BeatCascade.LANES - 1)
                                        down[change.id] = lane
                                        tapLane(lane)
                                        change.consume()
                                    } else if (!change.pressed) {
                                        val lane = down.remove(change.id)
                                        if (lane != null) releaseLane(lane)
                                    }
                                }
                            }
                        }
                    },
            ) {
                tick
                val now = SystemClock.uptimeMillis()
                val pos = playback.positionMs()
                val shakeAge = now - liveRun.shakeAt
                val shakeLeft = if (liveRun.shakeAt != 0L && shakeAge in 0L..320L) 1f - shakeAge / 320f else 0f
                val sx = if (shakeLeft > 0f) kotlin.math.sin(now * 0.11f) * 6f * shakeLeft * density else 0f
                translate(sx, 0f) {
                    drawCascade(liveRun, accent, judgeLabels, comboLabel, milestoneLabel, holdLabel, pos, now)
                }
            }
            // The song's lyrics at the bottom, like Beat Bubbles (Settings > Lyrics in Clear mode and the minigames).
            BeatLyricsStrip(forceVisible = true)
            // The score pills and the controls on top.
            CascadeHud(liveRun, accent, track?.title.orEmpty(), paused, settings.beatShowHud, onPause = {
                if (paused) { paused = false; playback.play() } else { paused = true; playback.pause() }
            }, onQuit = { finish(showCard = true, forceCard = true, stopPlayback = true) })
            BackHandler(enabled = !paused) { paused = true; playback.pause() }
            if (paused) {
                GameMenuCard(
                    title = "Tiles Beat",
                    intro = false,
                    onStart = { paused = false; playback.play() },
                    onRestart = { start() },
                    onQuit = { finish(showCard = true, forceCard = true, stopPlayback = true) },
                )
            }
        } else if (phase == 0) {
            val picked = remember(plan) { plan }
            GameStartScreen(
                mode = 1,
                accent = accent,
                songTitle = track?.title.orEmpty(),
                songArtist = track?.artist.orEmpty(),
                playable = playable,
                status = picked?.let { "${it.times.size} tiles \u00B7 ${it.holds.count { h -> h > 0 }} holds" } ?: "",
                analysing = playable && notes == null,
                onPlay = { playback.pause(); intro = true },
                onTest = {
                    AeroSounds.play(AeroSounds.Kind.Tap)
                    playback.playQueue(listOf(com.biasnil.audioforge.data.MinigamePreview.track), 0, from = "Tiles Beat")
                    pendingTest = true
                },
                onBack = onBack,
            )
        }

        if (intro && phase == 0) {
            LaunchedEffect(playState.isPlaying) { if (playState.isPlaying) playback.pause() }
            BackHandler { intro = false }
            GameMenuCard(title = "Tiles Beat", intro = true, onStart = { intro = false; start() }, onRestart = {}, onQuit = { intro = false })
        }

        // The results card.
        val shown = result
        if (phase == 2 && shown != null) {
            CascadeResultCard(shown, accent, onAgain = { phase = 0; result = null }, onClose = onBack)
        } else if (phase == 2) {
            // A run too short to count.
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Too short to score", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    CascadeButton("Play again", true, accent) { phase = 0 }
                    Spacer(Modifier.height(10.dp))
                    CascadeButton("Back", false, accent) { onBack() }
                }
            }
        }
    }
}

/** A long tile that was held to its end (or nearly): a bonus that grows with its length, and the combo goes on. */
private fun finishHold(r: CascadeRun, lane: Int, now: Long, areaPx: IntArray) {
    val h = r.heldIdx[lane]
    if (h < 0) return
    r.heldIdx[lane] = -1
    r.state[h] = 1
    r.doneAt[h] = now
    val bonus = 150 + r.plan.holds[h] / 8
    r.score += bonus + bonus * GameOptions.comboBonus(r.combo, r.level)
    r.combo++
    if (r.combo > r.maxCombo) r.maxCombo = r.combo
    r.holds++
    r.comboPopAt = now
    val said = milestoneFor(r.combo)
    if (said.isNotEmpty()) { r.milestone = said; r.milestoneAt = now; r.shakeAt = now }
    r.flash(areaPx[0] * (lane + 0.5f) / BeatCascade.LANES, areaPx[1] * 0.80f - 40f, 3, now)
    AeroSounds.playHit(3, r.combo, true)
}

/** The bar of a long tile, from its tail down to its head, a rounded glass strip. */
private fun DrawScope.drawHoldBar(cx: Float, yTail: Float, yHead: Float, r: Float, colour: Color, alpha: Float, rim: Color) {
    val top = minOf(yTail, yHead)
    val height = kotlin.math.abs(yHead - yTail)
    if (height < 2f) return
    val half = r * 0.62f
    drawRoundRect(colour.copy(alpha = alpha), topLeft = Offset(cx - half, top), size = Size(half * 2f, height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(half))
    drawRoundRect(rim.copy(alpha = 0.75f), topLeft = Offset(cx - half, top), size = Size(half * 2f, height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(half), style = Stroke(2.dp.toPx()))
}

private val HOLD_AMBER = Color(0xFFFFB300)

/** Small chevrons sliding down a hold's ribbon toward the pad, so it reads as "keep holding" rather than "tap". */
private fun DrawScope.drawHoldChevrons(cx: Float, yTail: Float, yHead: Float, r: Float, now: Long) {
    val top = maxOf(minOf(yTail, yHead), -r)
    val bottom = minOf(maxOf(yTail, yHead), size.height) - r * 0.8f
    val step = r * 0.95f
    if (step < 1f || bottom <= top) return
    var y = top + ((now % 520L) / 520f) * step
    while (y < bottom) {
        drawLine(Color.White.copy(alpha = 0.75f), Offset(cx - r * 0.24f, y - r * 0.12f), Offset(cx, y + r * 0.10f), strokeWidth = 3.dp.toPx())
        drawLine(Color.White.copy(alpha = 0.75f), Offset(cx, y + r * 0.10f), Offset(cx + r * 0.24f, y - r * 0.12f), strokeWidth = 3.dp.toPx())
        y += step
    }
}

/** A hit within this many ms of dead on also gets the bright "quick" cue. */
private const val PERFECT_QUICK = 40L

/** Everything the game draws in one frame: the four lanes, the pads, the tiles with their closing rings and the effects. */
private fun DrawScope.drawCascade(
    run: CascadeRun,
    accent: Color,
    judgeLabels: List<TextLayoutResult>,
    comboLabel: TextLayoutResult?,
    milestoneLabel: TextLayoutResult?,
    holdLabel: TextLayoutResult,
    pos: Long,
    now: Long,
) {
    val w = size.width
    val h = size.height
    val lanes = BeatCascade.LANES
    val laneW = w / lanes
    val padY = h * 0.80f
    val approach = BeatCascade.approachMs(run.level).toFloat()
    val r = laneW * 0.40f
    val gold = Color(0xFFFFE27A)
    val fever = run.combo >= BeatCascade.FEVER_COMBO
    val ring = lerp(accent, Color.White, 0.55f)
    val delayMs = 70L + BeatBubbles.syncMs

    // On fire: the edges glow gold and breathe. A miss flashes them red.
    val centre = Offset(w / 2f, h / 2f)
    val edge = maxOf(w, h) * 0.75f
    if (fever) {
        val breath = 0.5f + 0.5f * kotlin.math.sin(now / 260f)
        drawRect(Brush.radialGradient(0.55f to Color.Transparent, 1f to gold.copy(alpha = 0.14f + 0.10f * breath), center = centre, radius = edge))
    }
    val missAge = now - run.missFlashAt
    if (run.missFlashAt != 0L && missAge in 0L..280L) {
        drawRect(Brush.radialGradient(0.6f to Color.Transparent, 1f to Color(0xFFFF4D6D).copy(alpha = 0.30f * (1f - missAge / 280f)), center = centre, radius = edge))
    }

    // The lanes: glass strips with a thin edge, lighting up when their pad is pressed.
    for (l in 0 until lanes) {
        val x0 = l * laneW
        drawRect(Color.White.copy(alpha = if (l % 2 == 0) 0.045f else 0.025f), topLeft = Offset(x0, 0f), size = Size(laneW, h))
        drawLine(Color.White.copy(alpha = 0.12f), Offset(x0, 0f), Offset(x0, h), 1.dp.toPx())
        val pressAge = now - run.padFlash[l]
        if (run.padFlash[l] != 0L && pressAge in 0L..220L) {
            val q = 1f - pressAge / 220f
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, accent.copy(alpha = 0.34f * q)), startY = padY - h * 0.5f, endY = padY + r), topLeft = Offset(x0, padY - h * 0.5f), size = Size(laneW, h * 0.5f + r))
        }
    }
    drawLine(Color.White.copy(alpha = 0.12f), Offset(w, 0f), Offset(w, h), 1.dp.toPx())

    // The combo, huge and faint behind the tiles.
    if (comboLabel != null) {
        val age = (now - run.comboPopAt).coerceAtLeast(0L)
        val pop = 1f + 0.22f * (1f - (age / 220f).coerceIn(0f, 1f))
        val at = Offset(w / 2f, h * 0.34f)
        scale(pop, pop, pivot = at) {
            drawText(comboLabel, color = if (fever) gold else lerp(accent, Color.White, 0.65f), topLeft = Offset(at.x - comboLabel.size.width / 2f, at.y - comboLabel.size.height / 2f), alpha = 0.18f)
        }
    }

    // The pads: a ring on each lane where the tiles must be hit.
    for (l in 0 until lanes) {
        val c = Offset(laneW * (l + 0.5f), padY)
        drawCircle(ring.copy(alpha = 0.55f), radius = r * 1.12f, center = c, style = Stroke(3.dp.toPx()))
        drawCircle(accent.copy(alpha = 0.12f), radius = r * 1.12f, center = c)
        val pressAge = now - run.padFlash[l]
        if (run.padFlash[l] != 0L && pressAge in 0L..180L) {
            drawCircle(Color.White.copy(alpha = 0.5f * (1f - pressAge / 180f)), radius = r * 1.12f, center = c, style = Stroke(4.dp.toPx()))
        }
    }

    // The tiles: from the first one still waiting to the last one that is on screen.
    var i = run.firstPending
    // Tiles that were just hit or missed stay on screen a moment for their pop, so start a little earlier.
    while (i > 0 && now - run.doneAt[i - 1] < 450L) i--
    val total = run.n
    while (i < total) {
        val hitAt = run.plan.times[i] + delayMs
        val ahead = hitAt - pos
        if (ahead > approach) break
        val lane = run.plan.lanes[i]
        val cx = laneW * (lane + 0.5f)
        val y = padY - ahead / approach * (padY + r)
        val c = Offset(cx, y)
        when (run.state[i]) {
            0 -> {
                if (y > -r * 2f) {
                    val holdLen = run.plan.holds[i]
                    if (holdLen > 0) {
                        // A hold is amber from the start: a solid ribbon with chevrons running toward the pad.
                        val tail = padY - (ahead + holdLen) / approach * (padY + r)
                        drawHoldBar(cx, tail, y, r, HOLD_AMBER, 0.55f, Color.White)
                        drawHoldChevrons(cx, tail, y, r, now)
                        drawCircle(HOLD_AMBER.copy(alpha = 0.55f), radius = r * 1.02f, center = c)
                    }
                    val inWindow = abs(ahead) <= BeatCascade.PERFECT_MS
                    // The ring closes in over the last RING_MS, like a Beat Bubbles bubble.
                    val ringQ = (1f - ahead / BeatCascade.RING_MS.toFloat()).coerceIn(0f, 1f)
                    if (ahead <= BeatCascade.RING_MS) {
                        drawCircle(ring.copy(alpha = 0.9f * (1f - ringQ * 0.35f)), radius = r * (2.1f - 1.1f * ringQ), center = c, style = Stroke((2.5f + 2.5f * ringQ).dp.toPx()))
                    }
                    drawCircle(accent.copy(alpha = if (inWindow) 0.34f else 0.16f), radius = r, center = c)
                    drawGlassBubble(c, r, now / 1000f, i * 0.17f)
                    drawCircle(accent.copy(alpha = 0.9f), radius = r, center = c, style = Stroke(3.dp.toPx()))
                    if (run.plan.isSpeed(i)) {
                        // Speed tile: a gold rim and a double chevron, like a speed bubble.
                        drawCircle(gold.copy(alpha = 0.85f), radius = r + 2.dp.toPx(), center = c, style = Stroke(2.dp.toPx()))
                        val a = r * 0.28f
                        for (k in 0..1) {
                            val ox = c.x + (k - 0.5f) * a * 1.1f
                            drawLine(gold, Offset(ox - a * 0.5f, c.y - a), Offset(ox + a * 0.4f, c.y), strokeWidth = 2.2.dp.toPx())
                            drawLine(gold, Offset(ox + a * 0.4f, c.y), Offset(ox - a * 0.5f, c.y + a), strokeWidth = 2.2.dp.toPx())
                        }
                    }
                    if (inWindow) drawCircle(Color.White.copy(alpha = 0.85f), radius = r + 3.dp.toPx(), center = c, style = Stroke(2.5.dp.toPx()))
                    if (fever) drawCircle(gold.copy(alpha = 0.9f), radius = r + 6.dp.toPx(), center = c, style = Stroke(2.dp.toPx()))
                    if (holdLen > 0) {
                        drawCircle(HOLD_AMBER, radius = r * 1.14f, center = c, style = Stroke(4.dp.toPx()))
                        drawText(holdLabel, topLeft = Offset(c.x - holdLabel.size.width / 2f, c.y - holdLabel.size.height / 2f))
                    }
                }
            }
            1 -> {
                val p = (now - run.doneAt[i]) / 420f
                if (p < 1f) {
                    val pc = Offset(cx, padY)
                    drawPop(pc, r, p)
                    val colour = when (run.kind[i]) { 3 -> Color(0xFF6BE4FF); 2 -> Color(0xFF9CFF8A); else -> Color(0xFFFFD54F) }
                    drawCircle(colour.copy(alpha = 0.85f * (1f - p)), radius = r * (1f + 1.5f * (1f - (1f - p) * (1f - p))), center = pc, style = Stroke(4.dp.toPx() * (1f - p) + 1f))
                }
            }
            3 -> {} // held: drawn below, on its pad
            else -> {
                // A missed tile keeps falling, faded and grey, off the bottom.
                val p = (now - run.doneAt[i]) / 450f
                if (p < 1f) drawCircle(Color(0xFFFF6B8B).copy(alpha = 0.35f * (1f - p)), radius = r * (1f - 0.3f * p), center = c, style = Stroke(3.dp.toPx()))
            }
        }
        i++
    }

    // Tiles being held: the bar runs down into the pad while the finger stays on the lane.
    for (l in 0 until lanes) {
        val h = run.heldIdx[l]
        if (h < 0) continue
        val tailAhead = run.plan.times[h] + delayMs + run.plan.holds[h] - pos
        val yTail = padY - tailAhead / approach * (padY + r)
        val cx = laneW * (l + 0.5f)
        drawHoldBar(cx, yTail, padY, r, gold, 0.50f, Color.White)
        drawHoldChevrons(cx, yTail, padY, r, now)
        val pulse = 0.5f + 0.5f * kotlin.math.sin(now / 90f)
        drawCircle(gold.copy(alpha = 0.30f + 0.25f * pulse), radius = r * 1.12f, center = Offset(cx, padY))
        drawCircle(gold.copy(alpha = 0.95f), radius = r * 1.12f, center = Offset(cx, padY), style = Stroke(3.dp.toPx()))
        // The arc round the pad fills as you hold: when it closes, the hold is done.
        val progress = ((pos - (run.plan.times[h] + delayMs)) / run.plan.holds[h].toFloat()).coerceIn(0f, 1f)
        val ringR = r * 1.34f
        drawArc(Color.White, -90f, 360f * progress, false, Offset(cx - ringR, padY - ringR), Size(ringR * 2f, ringR * 2f), style = Stroke(6.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
        drawText(holdLabel, topLeft = Offset(cx - holdLabel.size.width / 2f, padY - holdLabel.size.height / 2f))
    }

    // 300 / 100 / 50 / Miss, popping in and floating up.
    for (k in run.fxX.indices) {
        val born = run.fxBorn[k]
        if (born == 0L) continue
        val age = (now - born) / 750f
        if (age >= 1f) continue
        val label = judgeLabels[run.fxKind[k].coerceIn(0, 3)]
        val punch = 1f + 0.45f * (1f - (age / 0.18f).coerceIn(0f, 1f))
        val at = Offset(run.fxX[k], run.fxY[k] - 40.dp.toPx() * age)
        scale(punch, punch, pivot = at) {
            drawText(label, topLeft = Offset(at.x - label.size.width / 2f, at.y - label.size.height / 2f), alpha = 1f - age * age)
        }
    }

    // Fusion Wave: every combo milestone sends three shockwave rings out from the middle of the screen.
    if (true) {
        val waveAge = (now - run.milestoneAt) / 900f
        if (run.milestoneAt != 0L && run.milestone.isNotEmpty() && waveAge in 0f..1.4f) {
            for (k in 0..2) {
                val q = (waveAge - k * 0.12f).coerceIn(0f, 1f)
                if (q <= 0f || q >= 1f) continue
                // Round 9: a milestone wave fills the screen and is backed by a white ring.
                val waveColour = if (fever) gold else lerp(accent, Color.White, 0.5f)
                drawCircle(waveColour.copy(alpha = 0.85f * (1f - q)), radius = maxOf(w, h) * 1.15f * q, center = centre, style = Stroke(12.dp.toPx() * (1f - q) + 2f))
                drawCircle(Color.White.copy(alpha = 0.55f * (1f - q) * (1f - q)), radius = maxOf(w, h) * 0.95f * q, center = centre, style = Stroke(4.dp.toPx() * (1f - q) + 1f))
            }
        }
    }

    // A milestone swells in the middle of the screen, holds and fades.
    if (milestoneLabel != null) {
        val age = (now - run.milestoneAt) / 1100f
        if (age in 0f..1f) {
            val swell = if (age < 0.15f) age / 0.15f else 1f
            val pop = 0.6f + 0.4f * swell + 0.12f * kotlin.math.sin(Math.PI * swell).toFloat()
            val at = Offset(w / 2f, h * 0.2f)
            scale(pop, pop, pivot = at) {
                drawText(
                    milestoneLabel,
                    color = if (fever) gold else Color.White,
                    topLeft = Offset(at.x - milestoneLabel.size.width / 2f, at.y - milestoneLabel.size.height / 2f),
                    alpha = if (age > 0.7f) (1f - age) / 0.3f else 1f,
                    shadow = Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, 4f), 10f),
                )
            }
        }
    }
}

/** The score, the combo and an accuracy bar at the top, with Pause and Close. */
@Composable
private fun CascadeHud(run: CascadeRun, accent: Color, title: String, paused: Boolean, showScore: Boolean, onPause: () -> Unit, onQuit: () -> Unit) {
    val playback = LocalAppContainer.current.playback
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onQuit) { Icon(AppIcons.Close, contentDescription = "Close", tint = Color.White) }
            Text(title, color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp, maxLines = 1, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            IconButton(onClick = onPause) {
                Icon(if (paused) AppIcons.Play else AppIcons.Pause, contentDescription = if (paused) "Resume" else "Pause", tint = Color.White)
            }
        }
        if (showScore) {
            MinigameMetricStrip(
                score = run.score,
                combo = run.combo,
                accuracy = run.accuracy,
                misses = run.misses,
                accent = accent,
            )
        }
        Spacer(Modifier.height(6.dp))
        // How far into the song.
        val progress = remember { mutableIntStateOf(0) }
        LaunchedEffect(Unit) {
            while (true) { delay(250); progress.intValue = playback.positionMs().toInt() }
        }
        val duration = playback.state.value.durationMs.coerceAtLeast(1L).toFloat()
        Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.15f))) {
            Box(Modifier.fillMaxWidth((progress.intValue / duration).coerceIn(0f, 1f)).height(3.dp).background(lerp(accent, Color.White, 0.5f)))
        }
    }
}

@Composable
internal fun Pill(text: String, accent: Color, big: Boolean) {
    if (text.isEmpty()) { Spacer(Modifier.height(1.dp)); return }
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.40f))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 4.dp),
    ) {
        Text(text, color = Color.White, fontSize = if (big) 20.sp else 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ReadyScreen(
    playable: Boolean,
    title: String,
    artist: String,
    accent: Color,
    level: Int,
    onLevel: (Int) -> Unit,
    tiles: Int?,
    analysing: Boolean,
    bestScore: Int,
    bestRank: String,
    onStart: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 26.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack) { Icon(AppIcons.Back, contentDescription = "Back", tint = Color.White) }
        }
        Spacer(Modifier.weight(1f))
        Text("MINIGAME", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text("Beat Cascade", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            "Glass bubbles fall down four lanes to the beat of your song. Tap a lane as the ring lands on its pad.",
            color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))
        if (!playable) {
            Text("Play a song first", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Beat Cascade needs a song from your library that is at least 20 seconds long (not radio).", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, textAlign = TextAlign.Center)
        } else {
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2, textAlign = TextAlign.Center)
            Text(artist, color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, maxLines = 1)
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Easy", "Normal", "Hard", "Extreme").forEachIndexed { i, label ->
                    FilterChip(selected = level == i, onClick = { onLevel(i) }, label = { Text(label, maxLines = 1) })
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                when {
                    analysing -> "Listening to the song\u2026"
                    tiles != null -> "$tiles tiles"
                    else -> ""
                },
                color = lerp(accent, Color.White, 0.6f), fontSize = 14.sp,
            )
            if (bestScore > 0) {
                Spacer(Modifier.height(4.dp))
                Text("Best: %,d  %s".format(bestScore, bestRank), color = Color(0xFFFFE27A), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(22.dp))
            Box(Modifier.alpha(if (tiles != null && tiles > 0) 1f else 0.4f)) {
                CascadeButton("Play", true, accent) { if (tiles != null && tiles > 0) onStart() }
            }
        }
        Spacer(Modifier.weight(1.4f))
    }
}

@Composable
internal fun CascadeButton(text: String, filled: Boolean, accent: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .clip(shape)
            .then(if (filled) Modifier.background(accent) else Modifier.background(Color.White.copy(alpha = 0.10f)).border(1.dp, accent.copy(alpha = 0.6f), shape))
            .clickable(onClick = onClick)
            .padding(horizontal = 44.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

/** The card at the end of a run: the rank letter slams in, the score counts up. Same look as Beat Bubbles' card. */
@Composable
internal fun CascadeResultCard(shown: BeatResult, accent: Color, onAgain: () -> Unit, onClose: () -> Unit) {
    val reveal = remember(shown) { Animatable(0f) }
    LaunchedEffect(shown) { reveal.animateTo(1f, tween(900)) }
    val appear = (reveal.value / 0.35f).coerceIn(0f, 1f)
    val rankIn = ((reveal.value - 0.15f) / 0.3f).coerceIn(0f, 1f)
    val shape = RoundedCornerShape(28.dp)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f * appear)), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .padding(horizontal = 28.dp)
                .graphicsLayer { alpha = appear; scaleX = 0.85f + 0.15f * appear; scaleY = 0.85f + 0.15f * appear }
                .clip(shape)
                .background(Brush.verticalGradient(listOf(lerp(accent, Color.Black, 0.70f).copy(alpha = 0.94f), lerp(accent, Color.Black, 0.88f).copy(alpha = 0.97f))))
                .border(1.5.dp, Brush.verticalGradient(listOf(lerp(accent, Color.White, 0.5f).copy(alpha = 0.8f), accent.copy(alpha = 0.35f))), shape)
                .padding(horizontal = 26.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (shown.title.isNotEmpty()) Text(shown.title, color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp, maxLines = 1)
            Text(
                shown.rank,
                color = rankColour(shown.rank),
                fontSize = 72.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.graphicsLayer { alpha = rankIn; val g = 1f + 1.1f * (1f - rankIn); scaleX = g; scaleY = g },
            )
            Text("%,d".format((shown.score * reveal.value).toInt()), color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            if (shown.newBest) Text("\u2605 New best!", color = Color(0xFFFFE27A), fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                Stat("Accuracy", "%.1f%%".format(shown.accuracy * 100f * reveal.value))
                Stat("Max combo", "${shown.maxCombo}x")
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Stat("300", shown.n300.toString(), Color(0xFF6BE4FF))
                Stat("100", shown.n100.toString(), Color(0xFF9CFF8A))
                Stat("50", shown.n50.toString(), Color(0xFFFFD54F))
                Stat("Miss", shown.misses.toString(), Color(0xFFFF6B8B))
            }
            Spacer(Modifier.height(16.dp))
            CascadeButton("Play again", true, accent, onAgain)
            Spacer(Modifier.height(8.dp))
            CascadeButton("Done", false, accent, onClose)
        }
    }
}

@Composable
private fun Stat(label: String, value: String, colour: Color = Color.White) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = colour, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
    }
}
