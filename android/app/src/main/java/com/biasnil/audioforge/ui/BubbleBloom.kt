package com.biasnil.audioforge.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.audio.NoteMap
import com.biasnil.audioforge.data.MinigamePreview
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Bubble Bloom is the third way to play the same song. Instead of tapping in time (Beat Bubbles) or
 * batting falling tiles (Tiles Beat), you press a glass bubble to pour light into it, hold while the
 * last of its shell fills, then let go exactly as the halo around it closes. Releasing too soon is a
 * harmless fizzle; holding too long or never catching the bubble is a miss. It uses the same analysed
 * notes, difficulty, follow source, approach speed, 300 / 100 / 50 scoring, combo, ranks, shared HUD
 * and result card as the other two games.
 */
private class BloomPlan(
    val times: LongArray,
    val x: FloatArray,
    val y: FloatArray,
    val gold: BooleanArray,
)

private class BloomRun(val plan: BloomPlan, val title: String) {
    val n = plan.times.size
    /** 0 waiting, 1 charging, 2 finished, 3 missed. */
    val state = IntArray(n)
    var next = 0
    /** Index the pointer is filling, or -1. */
    var held = -1
    var heldAt = 0L
    var heldX = 0f
    var heldY = 0f
    var score by mutableIntStateOf(0)
    var combo by mutableIntStateOf(0)
    var maxCombo = 0
    var n300 = 0
    var n100 = 0
    var n50 = 0
    var misses = 0
    var fizzles = 0
    var lastKind = -1
    var lastAt = 0L
    var lastScore = 0
    var lastSpeed = 0
    var shakeAt = 0L
    var missFlashAt = 0L
    val judged get() = n300 + n100 + n50 + misses
    val accuracy get() = if (judged == 0) 1f else (300f * n300 + 100f * n100 + 50f * n50) / (300f * judged)
    val chargeMs: Float get() = chargedFor(held, SystemClock.uptimeMillis())
    fun chargeAt(i: Int, now: Long): Float = chargedFor(i, now)
    private fun chargedFor(i: Int, now: Long): Float {
        if (i < 0 || i != held) return 0f
        return ((now - heldAt) / CHARGE_MS.toFloat()).coerceIn(0f, 1f)
    }
}

/** How long a bubble has to be held before the light is ready to let go. */
private const val CHARGE_MS = 300L
/** Releasing earlier than this before the halo closes only fizzles; nothing is lost and you can press again. */
private const val EARLY_FIZZLE_MS = 560L
/** Holding this long after the halo closes turns a charge into a miss. */
private const val MISS_LATE_MS = 600L
/** 0 slow, 1 normal, 2 fast — the same approach times as Beat Bubbles. */
private fun bloomApproachMs(approach: Int): Long = when (approach.coerceIn(0, 2)) { 0 -> 1550L; 1 -> 1250L; else -> 980L }

private fun buildBloomPlan(notes: NoteMap.Notes, level: Int, focus: Int, scope: Long, seed: Int): BloomPlan {
    val picked = NoteMap.pick(notes, focus.coerceIn(0, 2))
    val gap = when (level.coerceIn(0, 2)) { 0 -> 540L; 1 -> 390L; else -> 260L }
    val firstAt = 1450L + scope
    val rng = Random(seed)
    val times = ArrayList<Long>()
    val xs = ArrayList<Float>()
    val ys = ArrayList<Float>()
    val gold = ArrayList<Boolean>()
    var last = -100_000L
    var px = 0.5f
    var py = 0.48f
    for (i in picked.timesMs.indices) {
        val t = picked.timesMs[i]
        if (t < firstAt || t - last < gap) continue
        var x = 0.22f + rng.nextFloat() * 0.56f
        var y = 0.24f + rng.nextFloat() * 0.46f
        var tries = 0
        while (hypot(x - px, y - py) < 0.24f && tries < 8) {
            x = 0.22f + rng.nextFloat() * 0.56f
            y = 0.24f + rng.nextFloat() * 0.46f
            tries++
        }
        times += t; xs += x; ys += y; gold += picked.strength[i] >= 0.90f
        px = x; py = y; last = t
        if (times.size >= 480) break
    }
    return BloomPlan(times.toLongArray(), xs.toFloatArray(), ys.toFloatArray(), gold.toBooleanArray())
}

@Composable
fun BubbleBloomPage(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val playback = container.playback
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val playState by playback.state.collectAsStateWithLifecycle()
    val track = playState.current
    val accent = rememberStageAccent(track)
    val context = LocalContext.current.applicationContext
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val bubbleRadius = with(density) { when (settings.beatDifficulty.coerceIn(0, 2)) { 0 -> 42.dp.toPx(); 1 -> 46.dp.toPx(); else -> 50.dp.toPx() } }
    val approachMs = bloomApproachMs(settings.beatApproach)
    val playable = track != null && !track.isRadio && track.durationMs >= 20_000L

    var notes by remember(track?.uri) { mutableStateOf(track?.let { NoteMap.cached(it.uri) }) }
    LaunchedEffect(track?.uri) {
        if (playable && notes == null && track != null) notes = NoteMap.get(context, track.uri)
        // Warm the offline test song while the player reads the page, so "Test with Audacity" starts immediately.
        if (MinigamePreview.track.uri != track?.uri) NoteMap.get(context, MinigamePreview.URI)
    }
    val plan = remember(notes, settings.beatDifficulty, settings.beatTuneFocus, settings.beatApproach, track?.uri) {
        notes?.let { buildBloomPlan(it, settings.beatDifficulty, settings.beatTuneFocus, settings.beatApproach * 60L, track?.uri.hashCode()) }
    }

    var phase by remember { mutableIntStateOf(0) } // 0 start screen, 1 playing, 2 result
    var run by remember { mutableStateOf<BloomRun?>(null) }
    var paused by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<BeatResult?>(null) }
    var pendingTest by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    var hint by remember { mutableStateOf("HOLD TO FILL  ·  RELEASE AS THE HALO CLOSES") }

    val labels = remember(measurer) {
        mapOf(
            "HOLD" to measurer.measure("HOLD", TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Black, color = Color.White)),
            "RELEASE" to measurer.measure("RELEASE", TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Black, color = Color.White)),
            "MISS" to measurer.measure("MISS", TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Black, color = Color(0xFFFF6B8B))),
            "300" to measurer.measure("300", TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Black, color = Color(0xFF6BE4FF))),
            "100" to measurer.measure("100", TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Black, color = Color(0xFF9CFF8A))),
            "50" to measurer.measure("50", TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Black, color = Color(0xFFFFD54F))),
        )
    }

    fun finish(showCard: Boolean) {
        val r = run ?: return
        if (phase != 1) return
        playback.pause()
        paused = false
        val qualifies = r.judged >= BeatBubbles.MIN_NOTES
        val done = BeatResult(
            title = r.title, score = r.score, maxCombo = r.maxCombo, accuracy = r.accuracy,
            rank = rankFor(r.accuracy, r.misses), n300 = r.n300, n100 = r.n100, n50 = r.n50,
            misses = r.misses, newBest = qualifies && r.score > settings.beatBestScore,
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
        run = null
    }

    fun start(found: NoteMap.Notes) {
        val built = buildBloomPlan(found, settings.beatDifficulty, settings.beatTuneFocus, settings.beatApproach * 60L, track?.uri.hashCode())
        if (built.times.isEmpty()) return
        val fresh = BloomRun(built, track?.title.orEmpty())
        result = null
        hint = "HOLD TO FILL  ·  RELEASE AS THE HALO CLOSES"
        run = fresh
        phase = 1
        paused = false
        playback.pause()
        playback.seekTo(0L)
        playback.play()
    }

    LaunchedEffect(pendingTest, track?.uri, notes) {
        if (pendingTest && phase == 0 && notes != null && MinigamePreview.isPreview(track?.uri)) {
            pendingTest = false
            start(notes!!)
        }
    }

    /** A released hold that was too short or too early: harmless, the same bubble can be caught again. */
    fun fizzle(r: BloomRun, now: Long) {
        r.held = -1
        if (r.next < r.state.size) r.state[r.next] = 0
        r.fizzles++
        r.heldAt = now
        hint = "HOLD A LITTLE LONGER"
    }

    fun press(x: Float, y: Float, width: Float, height: Float): Boolean {
        val r = run ?: return false
        if (phase != 1 || paused || r.held >= 0 || r.next >= r.n) return false
        val i = r.next
        if (r.state[i] != 0) return false
        val now = SystemClock.uptimeMillis()
        val pos = playback.positionMs()
        val target = r.plan.times[i] + settings.beatSyncMs
        if (pos - target > MISS_LATE_MS || target - pos > approachMs + 300L) return false
        val cx = r.plan.x[i] * width
        val cy = r.plan.y[i] * height
        if (hypot(x - cx, y - cy) > bubbleRadius * 1.55f) return false
        r.held = i
        r.heldAt = now
        r.heldX = x
        r.heldY = y
        r.state[i] = 1
        hint = "HOLD…"
        return true
    }

    fun drag(x: Float, y: Float, width: Float, height: Float) {
        val r = run ?: return
        val i = r.held
        if (i < 0 || phase != 1 || paused) return
        if (i != r.next) { r.held = -1; return }
        val cx = r.plan.x[i] * width
        val cy = r.plan.y[i] * height
        if (hypot(x - cx, y - cy) > bubbleRadius * 1.95f) {
            // The finger wandered off the bubble: the light leaks out, but the bubble is still there.
            val now = SystemClock.uptimeMillis()
            if (i == r.next && r.state[i] == 1) fizzle(r, now)
        }
    }

    fun release(now: Long) {
        val r = run ?: return
        val i = r.held
        if (i < 0 || i != r.next || i >= r.n) { if (i >= 0) r.held = -1; return }
        r.held = -1
        val heldFor = now - r.heldAt
        val target = r.plan.times[i] + settings.beatSyncMs
        val pos = playback.positionMs()
        val delta = pos - target
        if (heldFor < CHARGE_MS || delta < -EARLY_FIZZLE_MS) {
            fizzle(r, now)
            return
        }
        val off = abs(delta)
        val kind = when {
            off <= 175L -> 3
            off <= 360L -> 2
            off <= MISS_LATE_MS -> 1
            else -> 0
        }
        if (kind == 0) {
            r.state[i] = 3
            r.misses++
            r.combo = 0
            r.missFlashAt = now
            r.lastKind = 0
            r.lastAt = now
            r.lastScore = 0
            r.next++
            r.held = -1
            hint = "RELEASED TOO LATE"
            return
        }
        val base = when (kind) { 3 -> 300; 2 -> 100; else -> 50 }
        val reactionMs = (now - r.heldAt).coerceAtLeast(CHARGE_MS)
        val speedBonus = (50f * (1f - ((reactionMs - CHARGE_MS) / (approachMs * 0.95f)).coerceIn(0f, 1f))).toInt()
        val points = (base + base * minOf(r.combo, 100) / 25 + speedBonus) * if (r.plan.gold[i]) 2 else 1
        r.score += points
        r.combo++
        r.maxCombo = maxOf(r.maxCombo, r.combo)
        when (kind) { 3 -> r.n300++; 2 -> r.n100++; else -> r.n50++ }
        r.state[i] = 2
        r.lastKind = kind
        r.lastAt = now
        r.lastScore = points
        r.lastSpeed = speedBonus
        r.next++
        hint = "HOLD TO FILL  ·  RELEASE AS THE HALO CLOSES"
        // A soft pop marks the bloom; hit cues stay silent under the song by design (AeroSounds).
        AeroSounds.playPop(false)
    }

    // The game loop: grace misses, auto-misses from overholding, and the end of the song.
    LaunchedEffect(phase, run, paused) {
        val r = run ?: return@LaunchedEffect
        if (phase != 1 || paused) return@LaunchedEffect
        val delayMs = 0L
        while (run === r && phase == 1 && !paused) {
            withFrameNanos { }
            tick++
            val now = SystemClock.uptimeMillis()
            val pos = playback.positionMs()
            // An unfinished bubble whose moment has gone, including one that is still being held too long.
            if (r.next < r.n) {
                val i = r.next
                val target = r.plan.times[i] + settings.beatSyncMs + delayMs
                if (r.state[i] != 2 && r.state[i] != 3 && pos > target + MISS_LATE_MS) {
                    r.state[i] = 3
                    r.missFlashAt = now
                    if (r.combo >= 8) r.shakeAt = now
                    r.combo = 0
                    r.misses++
                    r.lastKind = 0
                    r.lastAt = now
                    r.lastScore = 0
                    r.held = -1
                    r.next++
                    hint = "MISSED — CATCH THE NEXT ONE"
                }
            }
            val state = playback.state.value
            val lastAt = if (r.n > 0) r.plan.times[r.n - 1] + settings.beatSyncMs else 0L
            val ended = !state.isPlaying && state.durationMs > 0 && pos >= state.durationMs - 1200L
            if (r.next >= r.n && (ended || pos > lastAt + 2200L) && r.held < 0) {
                finish(settings.beatResultCard)
                break
            }
        }
    }

    val live = run
    Box(Modifier.fillMaxSize().background(Color(0xFF05060C))) {
        val cover = track?.let { rememberCoverArt(it, decodeSize = 72.dp).value }
        val soft = remember(cover) { cover?.let { SoftBlur.fromCover(it) } }
        if (soft != null) {
            Image(soft, contentDescription = null, contentScale = ContentScale.Crop, filterQuality = FilterQuality.Low, modifier = Modifier.fillMaxSize().alpha(0.50f))
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF06243B).copy(alpha = 0.78f), Color(0xFF070E1F).copy(alpha = 0.92f)))))
        LivingAccent()

        if (phase == 0) {
            GameStartScreen(
                mode = 2,
                accent = accent,
                songTitle = track?.title.orEmpty(),
                songArtist = track?.artist.orEmpty(),
                playable = playable,
                status = plan?.let { "${it.times.size} bloom bubbles  ·  hold & release" } ?: "",
                analysing = playable && notes == null,
                onPlay = { notes?.let(::start) },
                onTest = {
                    pendingTest = true
                    playback.playQueue(listOf(MinigamePreview.track), 0, from = "Bubble Bloom")
                },
                onBack = onBack,
            )
        } else if (phase == 1 && live != null) {
            val now = SystemClock.uptimeMillis()
            val shake = if (live.shakeAt != 0L && now - live.shakeAt in 0L..260L) 1f - (now - live.shakeAt) / 260f else 0f
            Canvas(
                Modifier.fillMaxSize().pointerInput(live, paused) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val caught = press(down.position.x, down.position.y, w, h)
                        if (caught) down.consume()
                        var prev = down.position
                        var stillDown = true
                        while (stillDown) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.position != prev) {
                                drag(change.position.x, change.position.y, w, h)
                                prev = change.position
                                change.consume()
                            }
                            // A new finger that lands while one is already charging is ignored.
                            if (!change.pressed) {
                                release(SystemClock.uptimeMillis())
                                change.consume()
                                stillDown = false
                            }
                        }
                    }
                },
            ) {
                tick
                val t = SystemClock.uptimeMillis()
                val pos = playback.positionMs()
                val w = size.width
                val h = size.height
                val drift = kotlin.math.sin(t / 700f).toFloat() * (4f + shake * 10f) * density
                translate(drift, 0f) {
                    drawBloomField(live, labels, accent, bubbleRadius, approachMs, settings.beatSyncMs, settings.beatShowJudgement, pos, t, w, h)
                }
            }

            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    FilledIconButton(onClick = { finish(true) }) {
                        Icon(AppIcons.Close, contentDescription = "Finish and show result", tint = Color.White)
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("BUBBLE BLOOM", color = Color(0xFF8FEFFF), fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                        if (settings.beatShowHud) {
                            Text("%,d  ·  ${live.combo}x  ·  %.0f%%".format(live.score, live.accuracy * 100f), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                        }
                    }
                    FilledIconButton(onClick = { paused = true; playback.pause() }) {
                        Icon(AppIcons.Pause, contentDescription = "Pause", tint = Color.White)
                    }
                }
                if (settings.beatShowJudgement && live.lastKind >= 0 && t - live.lastAt < 850L) {
                    val text = when (live.lastKind) { 3 -> "300  ·  +${live.lastScore}"; 2 -> "100  ·  +${live.lastScore}"; 1 -> "50  ·  +${live.lastScore}"; else -> "MISS" }
                    val colour = when (live.lastKind) { 3 -> Color(0xFF6BE4FF); 2 -> Color(0xFF9CFF8A); 1 -> Color(0xFFFFD54F); else -> Color(0xFFFF6B8B) }
                    Text(text, color = colour, fontSize = 15.sp, fontWeight = FontWeight.Black, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp))
                }
            }
            Column(Modifier.align(Alignment.BottomCenter).padding(horizontal = 24.dp, vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(hint, color = Color.White.copy(alpha = 0.92f), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Text("Bubble ${(live.next + 1).coerceAtMost(live.n)} of ${live.n}  ·  ${live.n300 + live.n100 + live.n50} blooms", color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
            }

            BackHandler(enabled = paused) { finish(true) }
            BackHandler(enabled = !paused) { paused = true; playback.pause() }
            if (paused) {
                GameMenuCard(
                    title = "Bubble Bloom",
                    intro = false,
                    onStart = { paused = false; playback.play() },
                    onRestart = { notes?.let(::start) },
                    onQuit = { finish(true) },
                )
            }
        } else {
            val done = result
            if (done != null) {
                CascadeResultCard(done, accent, onAgain = { result = null; phase = 0 }, onClose = onBack)
            } else {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No bubble has bloomed yet", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    GameButton("Back", false, accent, onBack)
                }
            }
            BackHandler(onBack = onBack)
        }
    }
}


private fun DrawScope.halo(c: Offset, radius: Float, colour: Color, alpha: Float, width: Float) {
    drawCircle(colour.copy(alpha = alpha.coerceIn(0f, 1f)), radius = radius, center = c, style = Stroke(width))
}

/** The whole playfield: the glass target, its closing halo, charge ring, hints and floating judgements. */
private fun DrawScope.drawBloomField(
    r: BloomRun,
    labels: Map<String, androidx.compose.ui.text.TextLayoutResult>,
    accent: Color,
    bubbleRadius: Float,
    approachMs: Long,
    syncMs: Int,
    showJudgement: Boolean,
    posMs: Long,
    now: Long,
    w: Float,
    h: Float,
) {
    val white = Color.White
    val bright = Color(0xFF7DE7FF)
    val gold = Color(0xFFFFE27A)
    val plan = r.plan
    val first = r.next
    // Glow that breathes with the music's energy around the field.
    val breath = 0.5f + 0.5f * kotlin.math.sin(now / 620f)
    drawRect(
        Brush.radialGradient(
            0.30f to Color.Transparent,
            1f to accent.copy(alpha = 0.10f + 0.05f * breath),
            center = Offset(w * 0.5f, h * 0.48f),
            radius = maxOf(w, h) * 0.72f,
        )
    )
    if (r.missFlashAt != 0L && now - r.missFlashAt in 0L..260L) {
        val k = 1f - (now - r.missFlashAt) / 260f
        drawRect(
            Brush.radialGradient(0.55f to Color.Transparent, 1f to Color(0xFFFF4D6D).copy(alpha = 0.28f * k), center = Offset(w * 0.5f, h * 0.5f), radius = maxOf(w, h) * 0.75f)
        )
    }

    // Faint guide from what is next to the one after it, so the eye knows where the tune goes.
    var shown = first
    while (shown + 1 < r.n && shown < first + 2 && plan.times[shown + 1] + syncMs - posMs <= approachMs + 500L) shown++
    for (i in first until shown) {
        if (i + 1 <= shown) {
            drawLine(
                white.copy(alpha = 0.10f),
                Offset(plan.x[i] * w, plan.y[i] * h),
                Offset(plan.x[i + 1] * w, plan.y[i + 1] * h),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }

    // Upcoming bubbles, farthest first so the active one is always on top.
    for (i in shown downTo first) {
        if (i >= r.n) continue
        val ahead = plan.times[i] + syncMs - posMs
        if (ahead > approachMs + 500L) continue
        val c = Offset(plan.x[i] * w, plan.y[i] * h)
        val active = i == first
        val radius = bubbleRadius * (if (active) 1f else 0.86f)
        val soon = (1f - (ahead / (approachMs + 500L).toFloat())).coerceIn(0f, 1f)
        val vis = if (active) 1f else 0.22f + 0.32f * soon
        val tint = if (plan.gold[i]) gold else if (active) bright else accent
        // Outer glow.
        drawCircle(
            Brush.radialGradient(0f to tint.copy(alpha = 0.30f * vis), 0.55f to tint.copy(alpha = 0.12f * vis), 1f to Color.Transparent, center = c, radius = radius * 2.2f),
            radius = radius * 2.2f,
            center = c,
            alpha = vis,
        )
        // Glass body.
        drawCircle(
            Brush.radialGradient(
                0f to Color(0xFFE9FCFF).copy(alpha = 0.42f * vis),
                0.55f to tint.copy(alpha = 0.28f * vis),
                0.88f to tint.copy(alpha = 0.44f * vis),
                1f to white.copy(alpha = 0.62f * vis),
                center = c - Offset(radius * 0.16f, radius * 0.22f),
                radius = radius * 1.35f,
            ),
            radius = radius,
            center = c,
        )
        drawCircle(tint.copy(alpha = 0.86f * vis), radius = radius, center = c, style = Stroke(2.6.dp.toPx()))
        drawCircle(white.copy(alpha = 0.30f * vis), radius = radius * 0.78f, center = c, style = Stroke(1.dp.toPx()))
        // Large curved window reflection and a small glint.
        drawArc(white.copy(alpha = 0.80f * vis), 200f, 56f, false, Offset(c.x - radius * 0.72f, c.y - radius * 0.74f), Size(radius * 1.44f, radius * 1.44f), style = Stroke((radius * 0.075f).coerceAtMost(5.dp.toPx()), cap = StrokeCap.Round))
        drawCircle(white.copy(alpha = 0.75f * vis), radius = radius * 0.06f, center = c + Offset(radius * 0.36f, -radius * 0.44f))
        // Soft inner swirls: the light that has already gathered in a golden bubble.
        if (plan.gold[i]) {
            drawArc(gold.copy(alpha = 0.76f * vis), 25f, 100f, false, Offset(c.x - radius * 0.62f, c.y - radius * 0.62f), Size(radius * 1.24f, radius * 1.24f), style = Stroke((radius * 0.06f).coerceAtMost(4.dp.toPx()), cap = StrokeCap.Round))
            drawArc(white.copy(alpha = 0.40f * vis), 210f, 64f, false, Offset(c.x - radius * 0.84f, c.y - radius * 0.84f), Size(radius * 1.68f, radius * 1.68f), style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round))
        }
        if (!active) continue

        val q = (1f - (ahead / approachMs.toFloat())).coerceIn(0f, 1f)
        val ringR = radius * (2.35f - 1.35f * q)
        // The closing halo: wide and faint at first, tight and bright at the moment to let go.
        halo(c, ringR, if (plan.gold[i]) gold else lerpColour(accent, white, 0.58f), 0.32f + 0.60f * q, 2.dp.toPx() + 3.4.dp.toPx() * q)
        halo(c, ringR * 0.86f, white, 0.10f + 0.15f * q, 1.dp.toPx())
        if (abs(ahead) <= 175L && r.state[i] != 2) halo(c, radius + 5.dp.toPx(), white, 0.86f, 2.4.dp.toPx())
        // Overdue: the halo turns coral and pulses until the miss takes the bubble away.
        if (ahead < -175L) {
            val urgent = (0.5f + 0.5f * kotlin.math.sin(now / 70f)).toFloat()
            halo(c, radius + 9.dp.toPx(), Color(0xFFFF6B8B), 0.55f + 0.35f * urgent, 3.dp.toPx())
        }

        val charging = r.held == i && r.state[i] == 1
        val charge = if (charging) r.chargeAt(i, now) else 0f
        if (charging) {
            // Charge track around the bubble.
            halo(c, radius * 1.32f, white.copy(alpha = 0.16f), 1f, 7.dp.toPx())
            drawArc(if (charge >= 1f) gold else bright, -90f, 360f * charge, false, Offset(c.x - radius * 1.32f, c.y - radius * 1.32f), Size(radius * 2.64f, radius * 2.64f), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round))
            if (charge >= 1f) {
                val pulse = 0.5f + 0.5f * kotlin.math.sin(now / 80f)
                drawCircle(gold.copy(alpha = 0.18f + 0.16f * pulse), radius = radius * 1.08f, center = c, style = Stroke(3.dp.toPx()))
            }
            // "HOLD" while filling, then "RELEASE" (and nothing else) once it is full.
            val text = if (charge >= 1f) labels["RELEASE"] else labels["HOLD"]
            if (text != null) drawText(text, topLeft = Offset(c.x - text.size.width / 2f, c.y + radius + 14.dp.toPx()), alpha = 0.95f)
        } else {
            val text = labels["HOLD"]
            if (text != null) drawText(text, topLeft = Offset(c.x - text.size.width / 2f, c.y + radius + 14.dp.toPx()), alpha = (0.30f + 0.45f * q) * 0.95f)
        }
    }

    // Floating judgement near where the last bubble bloomed or popped, plus a ring around a missed one.
    if (showJudgement && r.lastKind >= 0 && now - r.lastAt in 0L..760L) {
        val age = (now - r.lastAt) / 760f
        val idx = (r.next - 1).coerceIn(0, maxOf(0, r.n - 1))
        if (idx in 0 until r.n) {
            val c = Offset(plan.x[idx] * w, plan.y[idx] * h)
            val text = labels[when (r.lastKind) { 3 -> "300"; 2 -> "100"; 1 -> "50"; else -> "MISS" }] ?: null
            if (text != null) {
                val punch = 1f + 0.45f * (1f - (age / 0.20f).coerceIn(0f, 1f))
                scaleAt(c.x, c.y - 48.dp.toPx() * age, punch) {
                    drawText(text, topLeft = Offset(-text.size.width / 2f, -text.size.height / 2f), alpha = (1f - age * age).coerceIn(0f, 1f))
                }
            }
        }
    }
}

private fun lerpColour(a: Color, b: Color, t: Float): Color = Color(
    a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, a.alpha + (b.alpha - a.alpha) * t,
)

/** Scales about ([px], [py]) (drawscope.scale uses the top-left origin, so translate around it). */
private inline fun DrawScope.scaleAt(px: Float, py: Float, factor: Float, block: DrawScope.() -> Unit) {
    translate(px, py) {
        scale(factor, factor, pivot = Offset.Zero) {
            translate(-px, -py) { block() }
        }
    }
}
