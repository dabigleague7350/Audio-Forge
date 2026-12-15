package com.biasnil.audioforge.ui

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
import androidx.compose.material3.Icon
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.abs
import kotlin.random.Random

/**
 * Beat Tiles: the falling-tiles minigame, a rhythm game of the VSRG kind (the Magic Tiles family) dressed like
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
    internal fun approachMs(level: Int): Long = when (level) { 0 -> 1500L; 1 -> 1250L; else -> 1000L }
    internal const val FEVER_COMBO = 25
}

/** The planned tiles of one song at one difficulty: when each lands, in which lane, and how strong the note was. */
private class CascadePlan(val times: LongArray, val lanes: IntArray, val strength: FloatArray)

/** One run: what has been hit or missed so far and the score. */
private class CascadeRun(val plan: CascadePlan, val level: Int, val title: String) {
    val n = plan.times.size
    /** 0 waiting, 1 hit, 2 missed. */
    val state = IntArray(n)
    val kind = IntArray(n)
    val doneAt = LongArray(n)
    var firstPending = 0
    var score by mutableIntStateOf(0)
    var combo by mutableIntStateOf(0)
    var maxCombo = 0
    var n300 = 0
    var n100 = 0
    var n50 = 0
    var misses = 0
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
private fun buildPlan(notes: NoteMap.Notes, level: Int, seed: Int): CascadePlan {
    val picked = NoteMap.pick(notes, 2)
    val gap = when (level) { 0 -> 420L; 1 -> 270L; else -> 170L }
    val earliest = BeatCascade.approachMs(level) + 500L
    val rng = Random(seed)
    val times = ArrayList<Long>()
    val lanes = ArrayList<Int>()
    val strengths = ArrayList<Float>()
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
        } while (lane == prevLane && repeats >= 1 && tries < 6)
        repeats = if (lane == prevLane) repeats + 1 else 0
        times += tm; lanes += lane; strengths += s
        // A chord on a very strong note (Hard, and rarely Normal), never right after another one.
        val chordAt = if (level == 2) 0.80f else if (level == 1) 0.93f else 2f
        if (s >= chordAt && tm - last >= gap * 2) {
            var other = rng.nextInt(BeatCascade.LANES)
            if (other == lane) other = (lane + 2) % BeatCascade.LANES
            times += tm; lanes += other; strengths += s
        }
        prevLane = lane
        last = tm
    }
    return CascadePlan(times.toLongArray(), lanes.toIntArray(), strengths.toFloatArray())
}

@Composable
fun BeatCascadePage(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val playback = container.playback
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val track by remember(playback) { playback.state.map { it.current }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = playback.state.value.current)
    val appContext = LocalContext.current.applicationContext
    val view = LocalView.current
    val measurer = rememberTextMeasurer()
    // Snapshot the delegated State value before checking nullable properties.
    // Kotlin cannot smart-cast a delegated `by` property across repeated reads.
    val currentTrack = track
    val accent = rememberStageAccent(currentTrack)

    // A song with no length (radio) or a very short one cannot be played.
    val playable = currentTrack?.let { !it.isRadio && it.durationMs >= 20_000L } == true

    var level by remember { mutableIntStateOf(settings.beatDifficulty.coerceIn(0, 2)) }
    var notes by remember(currentTrack?.uri) {
        mutableStateOf(currentTrack?.let { NoteMap.cached(it.uri) })
    }
    LaunchedEffect(currentTrack?.uri) {
        val selectedTrack = currentTrack
        if (playable && notes == null && selectedTrack != null) {
            notes = NoteMap.get(appContext, selectedTrack.uri)
        }
    }
    val plan = remember(notes, level) {
        notes?.let { buildPlan(it, level, currentTrack?.uri.hashCode()) }
    }

    // 0 = ready screen, 1 = playing, 2 = results.
    var phase by remember { mutableIntStateOf(0) }
    var run by remember { mutableStateOf<CascadeRun?>(null) }
    var result by remember { mutableStateOf<BeatResult?>(null) }
    var paused by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    val areaPx = remember { IntArray(2) }

    fun finish(showCard: Boolean) {
        val r = run ?: return
        if (phase != 1) return
        phase = 2
        if (r.judged >= BeatBubbles.MIN_NOTES) {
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
                newBest = r.score > BeatCascade.bestScore,
            )
            BeatCascade.onRunEnded?.invoke(finished)
            if (showCard) result = finished
        }
    }

    fun start() {
        val p = plan ?: return
        val t = currentTrack ?: return
        AeroSounds.play(AeroSounds.Kind.Tap)
        run = CascadeRun(p, level, t.title)
        result = null
        paused = false
        playback.seekTo(0L)
        playback.play()
        phase = 1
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
            val lastTile = if (r.n > 0) r.plan.times[r.n - 1] else 0L
            val ended = !state.isPlaying && state.durationMs > 0 && pos >= state.durationMs - 1500L
            if (r.firstPending >= r.n && (ended || pos > lastTile + 2500L)) {
                finish(showCard = true)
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
        r.score += base + base * minOf(r.combo, 100) / 25
        r.combo++
        if (r.combo > r.maxCombo) r.maxCombo = r.combo
        when (kind) { 3 -> r.n300++; 2 -> r.n100++; else -> r.n50++ }
        r.state[hit] = 1
        r.kind[hit] = kind
        r.doneAt[hit] = now
        r.comboPopAt = now
        val said = milestoneFor(r.combo)
        if (said.isNotEmpty()) { r.milestone = said; r.milestoneAt = now; r.shakeAt = now }
        val w = areaPx[0].toFloat()
        val h = areaPx[1].toFloat()
        r.flash(w * (lane + 0.5f) / BeatCascade.LANES, h * 0.80f - 40f, kind, now)
        AeroSounds.playHit(kind, r.combo, off <= PERFECT_QUICK)
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    val judgeLabels = remember(measurer) {
        listOf(
            "Miss" to Color(0xFFFF6B8B),
            "50" to Color(0xFFFFD54F),
            "100" to Color(0xFF9CFF8A),
            "300" to Color(0xFF6BE4FF),
        ).map { (text, colour) -> measurer.measure(text, TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Black, color = colour)) }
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

    // The page's backdrop: the song's cover, soft and dark, like the Beat Bubbles stage.
    val cover = currentTrack?.let { rememberCoverArt(it, decodeSize = 96.dp).value }
    val soft = remember(cover) { cover?.let { SoftBlur.fromCover(it) } }

    Box(Modifier.fillMaxSize().background(Color(0xFF05060C))) {
        if (soft != null) {
            Image(bitmap = soft, contentDescription = null, contentScale = ContentScale.Crop, filterQuality = FilterQuality.Low, modifier = Modifier.fillMaxSize().alpha(0.55f))
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(lerp(accent, Color.Black, 0.80f).copy(alpha = 0.78f), Color.Black.copy(alpha = 0.88f)))))

        if (phase == 1 && liveRun != null) {
            // The lanes, tiles and effects.
            Canvas(
                Modifier
                    .fillMaxSize()
                    .onSizeChanged { areaPx[0] = it.width; areaPx[1] = it.height }
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                for (change in event.changes) {
                                    if (change.changedToDown()) {
                                        val w = areaPx[0].coerceAtLeast(1)
                                        tapLane((change.position.x / w * BeatCascade.LANES).toInt().coerceIn(0, BeatCascade.LANES - 1))
                                        change.consume()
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
                    drawCascade(liveRun, accent, judgeLabels, comboLabel, milestoneLabel, pos, now)
                }
            }
            // The score pills and the controls on top.
            CascadeHud(liveRun, accent, currentTrack?.title.orEmpty(), paused, onToggleLyrics = { container.store.update { it.copy(cleanLyrics = !it.cleanLyrics) } }, onPause = {
                if (paused) { paused = false; playback.play() } else { paused = true; playback.pause() }
            }, onQuit = { finish(showCard = true); onBack() })
            if (paused) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Paused", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black)
                        Spacer(Modifier.height(14.dp))
                        CascadeButton("Resume", true, accent) { paused = false; playback.play() }
                        Spacer(Modifier.height(10.dp))
                        CascadeButton("Quit run", false, accent) { finish(showCard = true); onBack() }
                    }
                }
            }
        } else if (phase == 0) {
            ReadyScreen(
                playable = playable,
                title = currentTrack?.title.orEmpty(),
                artist = currentTrack?.artist.orEmpty(),
                accent = accent,
                level = level,
                onLevel = { level = it },
                tiles = plan?.times?.size,
                analysing = playable && notes == null,
                bestScore = BeatCascade.bestScore,
                bestRank = "—",
                onStart = { start() },
                onBack = onBack,
            )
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
        BeatLyricsStrip(forceVisible = true)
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
                    val inWindow = abs(ahead) <= BeatCascade.PERFECT_MS
                    // The ring closes in over the last RING_MS, like a Beat Bubbles bubble.
                    val ringQ = (1f - ahead / BeatCascade.RING_MS.toFloat()).coerceIn(0f, 1f)
                    if (ahead <= BeatCascade.RING_MS) {
                        drawCircle(ring.copy(alpha = 0.9f * (1f - ringQ * 0.35f)), radius = r * (2.1f - 1.1f * ringQ), center = c, style = Stroke((2.5f + 2.5f * ringQ).dp.toPx()))
                    }
                    drawCircle(accent.copy(alpha = if (inWindow) 0.34f else 0.16f), radius = r, center = c)
                    drawGlassBubble(c, r, now / 1000f, i * 0.17f)
                    drawCircle(accent.copy(alpha = 0.9f), radius = r, center = c, style = Stroke(3.dp.toPx()))
                    if (inWindow) drawCircle(Color.White.copy(alpha = 0.85f), radius = r + 3.dp.toPx(), center = c, style = Stroke(2.5.dp.toPx()))
                    if (fever) drawCircle(gold.copy(alpha = 0.9f), radius = r + 6.dp.toPx(), center = c, style = Stroke(2.dp.toPx()))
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
            else -> {
                // A missed tile keeps falling, faded and grey, off the bottom.
                val p = (now - run.doneAt[i]) / 450f
                if (p < 1f) drawCircle(Color(0xFFFF6B8B).copy(alpha = 0.35f * (1f - p)), radius = r * (1f - 0.3f * p), center = c, style = Stroke(3.dp.toPx()))
            }
        }
        i++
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
private fun CascadeHud(run: CascadeRun, accent: Color, title: String, paused: Boolean, onToggleLyrics: () -> Unit, onPause: () -> Unit, onQuit: () -> Unit) {
    val playback = LocalAppContainer.current.playback
    val settings by LocalAppContainer.current.store.settings.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onQuit) { Icon(AppIcons.Back, contentDescription = "Quit", tint = Color.White) }
            Text(title, color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp, maxLines = 1, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            IconButton(onClick = onToggleLyrics) {
                Icon(AppIcons.Lyrics, contentDescription = if (settings.cleanLyrics) "Hide lyrics" else "Show lyrics", tint = if (settings.cleanLyrics) accent else Color.White.copy(alpha = 0.65f))
            }
            IconButton(onClick = onPause) {
                Icon(if (paused) AppIcons.Play else AppIcons.Pause, contentDescription = if (paused) "Resume" else "Pause", tint = Color.White)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Pill("%,d".format(run.score), accent, big = true)
            Pill(if (run.combo > 1) "${run.combo}x" else "", accent, big = false)
            Pill("%.1f%%".format(run.accuracy * 100f), accent, big = false)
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
private fun Pill(text: String, accent: Color, big: Boolean) {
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
        Text("Beat Tiles", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            "Glass bubbles fall down four lanes to the beat of your song. Tap a lane as the ring lands on its pad.",
            color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))
        if (!playable) {
            Text("Play a song first", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Beat Tiles needs a song from your library that is at least 20 seconds long (not radio).", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, textAlign = TextAlign.Center)
        } else {
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2, textAlign = TextAlign.Center)
            Text(artist, color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, maxLines = 1)
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Easy", "Normal", "Hard").forEachIndexed { i, label ->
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
private fun CascadeButton(text: String, filled: Boolean, accent: Color, onClick: () -> Unit) {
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
private fun CascadeResultCard(shown: BeatResult, accent: Color, onAgain: () -> Unit, onClose: () -> Unit) {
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
