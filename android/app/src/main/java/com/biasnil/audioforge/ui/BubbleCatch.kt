package com.biasnil.audioforge.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.audio.NoteMap
import com.biasnil.audioforge.data.MinigamePreview
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/** The timed targets of one Crush chain. The player traces these bubbles in order. */
private class CrushPlan(
    val times: LongArray,
    val x: FloatArray,
    val y: FloatArray,
    val gold: BooleanArray,
    val strength: FloatArray,
)

private class CrushRun(val plan: CrushPlan, val title: String) {
    var next = 0
    var score = 0
    var combo = 0
    var maxCombo = 0
    var n300 = 0
    var n100 = 0
    var n50 = 0
    var misses = 0
    var chain = 0
    var lastKind = -1
    var lastAt = 0L
    val hitX = FloatArray(8)
    val hitY = FloatArray(8)
    val hitAt = LongArray(8)
    var hitCursor = 0
    val judged get() = n300 + n100 + n50 + misses
    val accuracy get() = if (judged == 0) 1f else (300f * n300 + 100f * n100 + 50f * n50) / (300f * judged)
}

/** Keep the rhythm, but turn each short passage into a readable spatial chain instead of another tap target. */
private fun buildCrushPlan(notes: NoteMap.Notes, difficulty: Int, focus: Int, seed: Int): CrushPlan {
    val picked = NoteMap.pick(notes, focus.coerceIn(0, 2))
    val minGap = when (difficulty.coerceIn(0, 2)) { 0 -> 390L; 1 -> 300L; else -> 235L }
    val times = ArrayList<Long>()
    val xs = ArrayList<Float>()
    val ys = ArrayList<Float>()
    val strengths = ArrayList<Float>()
    val rng = Random(seed)
    var last = -10_000L
    var px = 0.5f
    var py = 0.46f
    for (i in picked.timesMs.indices) {
        val tm = picked.timesMs[i]
        if (tm - last < minGap) continue
        var x = 0.17f + rng.nextFloat() * 0.66f
        var y = 0.20f + rng.nextFloat() * 0.55f
        // Avoid a repetitive line and keep neighbouring targets far enough apart to trace confidently.
        repeat(10) {
            if (hypot(x - px, y - py) < 0.22f) {
                x = 0.15f + rng.nextFloat() * 0.70f
                y = 0.18f + rng.nextFloat() * 0.58f
            }
        }
        times += tm
        xs += x
        ys += y
        strengths += picked.strength[i]
        px = x; py = y; last = tm
        if (times.size >= 650) break
    }
    return CrushPlan(
        times.toLongArray(), xs.toFloatArray(), ys.toFloatArray(),
        BooleanArray(strengths.size) { strengths[it] >= 0.92f }, strengths.toFloatArray(),
    )
}

/**
 * Bubbles Crush is a swipe-chain rhythm game: targets form short connected passages and must be traced in order
 * as each target's timing ring closes. This keeps the same scoring, pause, settings and result language as the
 * other games while giving it a different physical interaction from tap-bubbles and falling tiles.
 */
@Composable
fun BubbleCatchPage(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val playback = container.playback
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val playState by playback.state.collectAsStateWithLifecycle()
    val track = playState.current
    val context = LocalContext.current.applicationContext
    val accent = rememberStageAccent(track)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val measurer = rememberTextMeasurer()
    val chainLabels = remember(measurer) {
        (1..9).map { measurer.measure(it.toString(), TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Black, color = Color.White)) }
    }
    val playable = track != null && !track.isRadio && track.durationMs >= 20_000L

    var notes by remember(track?.uri) { mutableStateOf(track?.let { NoteMap.cached(it.uri) }) }
    LaunchedEffect(track?.uri) {
        if (playable && notes == null && track != null) notes = NoteMap.get(context, track.uri)
        NoteMap.get(context, MinigamePreview.URI)
    }

    var phase by remember { mutableIntStateOf(0) } // 0 ready, 1 playing, 2 result
    var run by remember { mutableStateOf<CrushRun?>(null) }
    var paused by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<BeatResult?>(null) }
    var pendingTest by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }

    fun finish(showCard: Boolean = true) {
        val r = run ?: return
        playback.pause()
        run = null
        paused = false
        val qualifiesForBest = r.judged >= BeatBubbles.MIN_NOTES
        val done = BeatResult(
            title = r.title, score = r.score, maxCombo = r.maxCombo, accuracy = r.accuracy,
            rank = rankFor(r.accuracy, r.misses), n300 = r.n300, n100 = r.n100,
            n50 = r.n50, misses = r.misses,
            newBest = qualifiesForBest && r.score > settings.beatBestScore,
        )
        // A short run still gets its review card, but only a meaningful run can replace a saved best.
        if (qualifiesForBest) {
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

    fun startRun(found: NoteMap.Notes) {
        val plan = buildCrushPlan(found, settings.beatDifficulty, settings.beatTuneFocus, track?.uri.hashCode())
        if (plan.times.isEmpty()) return
        result = null
        run = CrushRun(plan, track?.title.orEmpty())
        phase = 1
        paused = false
        playback.pause()
        playback.seekTo(0L)
        playback.play()
    }

    LaunchedEffect(pendingTest, track?.uri, notes) {
        if (pendingTest && notes != null && MinigamePreview.isPreview(track?.uri)) {
            pendingTest = false
            startRun(notes!!)
        }
    }

    fun attemptAt(position: Offset, width: Float, height: Float) {
        val r = run ?: return
        val i = r.next
        if (i !in r.plan.times.indices || width <= 0f || height <= 0f) return
        val target = Offset(r.plan.x[i] * width, r.plan.y[i] * height)
        val targetRadius = minOf(minOf(width, height) * 0.085f, with(density) { 42.dp.toPx() })
        if (hypot(position.x - target.x, position.y - target.y) > targetRadius * 1.85f) return
        val delta = playback.positionMs() - r.plan.times[i] - settings.beatSyncMs
        // A little lead is allowed for finger travel, but an early swipe is not scored until the ring is near.
        if (delta < -230L || delta > 480L) return
        val kind = when (abs(delta)) { in 0L..105L -> 3; in 106L..245L -> 2; else -> 1 }
        when (kind) { 3 -> r.n300++; 2 -> r.n100++; else -> r.n50++ }
        val base = when (kind) { 3 -> 300; 2 -> 100; else -> 50 }
        val chainBonus = if (r.chain > 0 && r.chain % 4 == 0) 75 else 0
        val points = (base + base * minOf(r.combo, 100) / 25 + chainBonus) * if (r.plan.gold[i]) 2 else 1
        r.score += points
        r.combo++
        r.chain++
        r.maxCombo = maxOf(r.maxCombo, r.combo)
        r.lastKind = kind
        r.lastAt = SystemClock.uptimeMillis()
        r.hitX[r.hitCursor] = position.x
        r.hitY[r.hitCursor] = position.y
        r.hitAt[r.hitCursor] = r.lastAt
        r.hitCursor = (r.hitCursor + 1) % r.hitAt.size
        AeroSounds.playPop(false)
        AeroSounds.playHit(kind, r.combo, kind == 3)
        r.next++
    }

    LaunchedEffect(run, paused) {
        val live = run ?: return@LaunchedEffect
        if (paused) return@LaunchedEffect
        while (run === live && !paused) {
            withFrameNanos { }
            tick++
            val pos = playback.positionMs()
            while (live.next < live.plan.times.size && pos > live.plan.times[live.next] + settings.beatSyncMs + 480L) {
                live.misses++
                live.combo = 0
                live.chain = 0
                live.lastKind = 0
                live.lastAt = SystemClock.uptimeMillis()
                AeroSounds.playMiss()
                live.next++
            }
            val duration = playback.state.value.durationMs
            if ((duration > 0 && pos >= duration - 800L && !playback.state.value.isPlaying) ||
                (live.next >= live.plan.times.size && pos > (live.plan.times.lastOrNull() ?: 0L) + 1400L)) {
                finish(settings.beatResultCard)
                break
            }
        }
    }

    val live = run
    val cover = track?.let { rememberCoverArt(it, decodeSize = 96.dp).value }
    val soft = remember(cover) { cover?.let { SoftBlur.fromCover(it) } }
    Box(Modifier.fillMaxSize().background(Color(0xFF05060C))) {
        if (soft != null) {
            Image(
                bitmap = soft,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Low,
                modifier = Modifier.fillMaxSize().alpha(0.54f),
            )
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF071426).copy(alpha = 0.76f), Color(0xFF090D1D).copy(alpha = 0.90f)))))
        LivingAccent()
        if (phase == 0) {
            GameStartScreen(
                mode = 2,
                accent = accent,
                songTitle = track?.title.orEmpty(),
                songArtist = track?.artist.orEmpty(),
                playable = playable,
                status = notes?.let { "${buildCrushPlan(it, settings.beatDifficulty, settings.beatTuneFocus, track?.uri.hashCode()).times.size} chain bubbles" } ?: "",
                analysing = playable && notes == null,
                onPlay = { notes?.let(::startRun) },
                onTest = {
                    pendingTest = true
                    playback.playQueue(listOf(MinigamePreview.track), 0, from = "Bubbles Crush")
                },
                onBack = onBack,
            )
        } else if (phase == 1 && live != null) {
            val sync = settings.beatSyncMs
            val approachWindowMs = when (settings.beatApproach.coerceIn(0, 2)) {
                0 -> 1550f
                1 -> 1250f
                else -> 980f
            }
            Canvas(
                Modifier.fillMaxSize().pointerInput(live, sync) {
                    awaitEachGesture {
                        var change = awaitFirstDown(requireUnconsumed = false)
                        attemptAt(change.position, size.width.toFloat(), size.height.toFloat())
                        while (change.pressed) {
                            val event = awaitPointerEvent()
                            val next = event.changes.firstOrNull { it.id == change.id } ?: break
                            if (next.position != change.position) {
                                attemptAt(next.position, size.width.toFloat(), size.height.toFloat())
                                next.consume()
                            }
                            change = next
                        }
                    }
                },
            ) {
                tick
                val now = SystemClock.uptimeMillis()
                val pos = playback.positionMs()
                val radius = minOf(minOf(size.width, size.height) * 0.085f, 42.dp.toPx())
                val first = live.next
                // Show a short route ahead, but do not clutter the playfield with distant future notes.
                var end = first
                while (end + 1 < live.plan.times.size && end < first + 4 && live.plan.times[end + 1] - pos <= 3000L) end++
                for (i in first..end) {
                    if (i + 1 <= end) {
                        drawLine(
                            Color.White.copy(alpha = if (i == first) 0.56f else 0.20f),
                            Offset(live.plan.x[i] * size.width, live.plan.y[i] * size.height),
                            Offset(live.plan.x[i + 1] * size.width, live.plan.y[i + 1] * size.height),
                            strokeWidth = if (i == first) 3.dp.toPx() else 1.5.dp.toPx(),
                        )
                    }
                    val c = Offset(live.plan.x[i] * size.width, live.plan.y[i] * size.height)
                    val left = (live.plan.times[i] + sync - pos).toFloat()
                    val approach = (left / approachWindowMs).coerceIn(0f, 1f)
                    val colour = when {
                        live.plan.gold[i] -> Color(0xFFFFD45E)
                        i == first -> Color(0xFF7DE7FF)
                        else -> listOf(Color(0xFF9D8BFF), Color(0xFF59D8CC), Color(0xFFFF9A77))[i % 3]
                    }
                    val visibility = if (i == first) 1f else 0.56f
                    drawCircle(
                        Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.58f * visibility), colour.copy(alpha = 0.88f * visibility), colour.copy(alpha = 0.14f * visibility)),
                            center = c - Offset(radius * 0.24f, radius * 0.30f),
                            radius = radius * 1.45f,
                        ),
                        radius,
                        c,
                    )
                    drawCircle(colour.copy(alpha = visibility), radius, c, style = Stroke(if (i == first) 3.dp.toPx() else 2.dp.toPx()))
                    drawCircle(Color.White.copy(alpha = 0.26f * visibility), radius * 0.76f, c, style = Stroke(1.dp.toPx()))
                    drawCircle(Color.White.copy(alpha = 0.78f * visibility), radius * 0.13f, c + Offset(-radius * 0.34f, -radius * 0.40f))
                    val label = chainLabels[(i % 9)]
                    drawText(label, topLeft = Offset(c.x - label.size.width / 2f, c.y - label.size.height / 2f), alpha = 0.94f * visibility)
                    if (i == first) {
                        drawCircle(Color.White.copy(alpha = 0.70f), radius * (1.18f + (1f - approach) * 0.45f), c, style = Stroke(2.dp.toPx() * (0.55f + approach)))
                    }
                }
                // Recent swipe sparks fade naturally instead of leaving a permanent trail.
                for (i in live.hitAt.indices) {
                    val age = now - live.hitAt[i]
                    if (age in 0L..260L) {
                        val fade = 1f - age / 260f
                        drawCircle(Color.White.copy(alpha = 0.5f * fade), radius * 0.42f * fade, Offset(live.hitX[i], live.hitY[i]))
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                FilledIconButton(onClick = { finish(true) }) {
                    Icon(AppIcons.Close, contentDescription = "Finish and show result", tint = Color.White)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("BUBBLES CRUSH", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    if (settings.beatShowHud) {
                        Text("%,d   ·   ${live.combo}x".format(live.score), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
                    }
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
            Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("SWIPE THE CHAIN", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                if (settings.beatShowHud) {
                    Spacer(Modifier.height(4.dp))
                    Text("${live.next.coerceAtMost(live.plan.times.size)} / ${live.plan.times.size}  ·  ${live.n300 + live.n100 + live.n50} hits", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
                }
            }
            if (paused) {
                GameMenuCard(
                    title = "Bubbles Crush",
                    intro = false,
                    onStart = { paused = false; playback.play() },
                    onRestart = {
                        val found = notes
                        if (found != null) startRun(found)
                    },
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
                    Text("No chain was played yet", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    GameButton("Back", false, accent, onBack)
                }
            }
            BackHandler(onBack = onBack)
        }
    }
}
