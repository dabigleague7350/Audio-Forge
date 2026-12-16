package com.biasnil.audioforge.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.data.MinigamePreview
import com.biasnil.audioforge.audio.NoteMap
import kotlin.math.abs
import kotlin.random.Random

/** One run of Bubble Catch: where each note falls ([x], a share of the width) and what was caught. */
private class CatchRun(val times: LongArray, val x: FloatArray, val gold: BooleanArray) {
    var next = 0
    var score = 0
    var combo = 0
    var maxCombo = 0
    var n300 = 0
    var n100 = 0
    var n50 = 0
    var misses = 0
    var lastKind = -1
    var lastAt = 0L
    val accuracy: Float
        get() {
            val judged = n300 + n100 + n50 + misses
            return if (judged == 0) 1f else (300f * n300 + 100f * n100 + 50f * n50) / (300f * judged)
        }
}

/** A path the basket can really follow: the closer two notes are, the closer their bubbles fall. */
private fun planCatch(times: LongArray, strength: (Int) -> Float, seed: Int): CatchRun {
    val random = Random(seed)
    var x = 0.5f
    val xs = FloatArray(times.size)
    for (i in times.indices) {
        val gap = if (i == 0) 1000L else times[i] - times[i - 1]
        val reach = (gap / 1100f).coerceIn(0.04f, 0.6f)
        var step = (random.nextFloat() * 2f - 1f) * reach
        if (x + step !in 0.08f..0.92f) step = -step
        x = (x + step).coerceIn(0.08f, 0.92f)
        xs[i] = x
    }
    return CatchRun(times, xs, BooleanArray(times.size) { strength(it) > 0.8f })
}

/** Bubbles fall to the beat; drag the basket under them. Centre catches score 300, gold bubbles count double. */
@Composable
fun BubbleCatchPage(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val playback = container.playback
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val state by playback.state.collectAsStateWithLifecycle()
    val tracks by container.library.tracks.collectAsStateWithLifecycle()
    val track = state.current
    val context = LocalContext.current.applicationContext
    val accent = rememberStageAccent(track)
    val playable = track != null && !track.isRadio && track.durationMs >= 20_000L

    var notes by remember(track?.uri) { mutableStateOf(track?.let { NoteMap.cached(it.uri) }) }
    LaunchedEffect(track?.uri) { if (playable && notes == null && track != null) notes = NoteMap.get(context, track.uri) }

    var run by remember { mutableStateOf<CatchRun?>(null) }
    var paused by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<BeatResult?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    var basket by remember { mutableFloatStateOf(0.5f) }
    // Nothing plays behind the intro card.
    LaunchedEffect(run == null, state.isPlaying) { if (run == null && result == null && state.isPlaying) playback.pause() }

    fun start() {
        val found = notes ?: return
        val picked = NoteMap.pick(found, settings.beatTuneFocus.coerceIn(0, 2))
        val times = LongArray(picked.timesMs.size) { picked.timesMs[it].toLong() }
        run = planCatch(times, { picked.strength[it] }, track?.uri.hashCode())
        result = null
        paused = false
        playback.seekTo(0L)
        playback.play()
    }

    fun finish(r: CatchRun) {
        val done = BeatResult(
            title = track?.title.orEmpty(), score = r.score, maxCombo = r.maxCombo, accuracy = r.accuracy,
            rank = rankFor(r.accuracy, r.misses), n300 = r.n300, n100 = r.n100, n50 = r.n50, misses = r.misses,
            newBest = r.score > settings.beatBestScore,
        )
        container.store.update {
            it.copy(
                beatBestScore = maxOf(it.beatBestScore, done.score),
                beatBestCombo = maxOf(it.beatBestCombo, done.maxCombo),
                beatBestRank = if (rankValue(done.rank) > rankValue(it.beatBestRank)) done.rank else it.beatBestRank,
            )
        }
        run = null
        playback.pause()
        if (settings.beatResultCard) result = done else onBack()
    }

    val fall = BeatCascade.approachMs(settings.beatDifficulty.coerceIn(0, 2))
    val half = when (settings.beatDifficulty) { 0 -> 0.16f; 1 -> 0.13f; else -> 0.10f }

    LaunchedEffect(run, paused) {
        val r = run ?: return@LaunchedEffect
        if (paused) return@LaunchedEffect
        while (run === r) {
            withFrameNanos { }
            tick++
            val pos = playback.positionMs()
            while (r.next < r.times.size && pos >= r.times[r.next] + 70L + BeatBubbles.syncMs) {
                val off = abs(r.x[r.next] - basket)
                val kind = when { off <= half * 0.45f -> 3; off <= half -> 2; off <= half * 1.4f -> 1; else -> 0 }
                if (kind == 0) {
                    r.misses++
                    r.combo = 0
                    AeroSounds.playMiss()
                } else {
                    when (kind) { 3 -> r.n300++; 2 -> r.n100++; else -> r.n50++ }
                    val base = (when (kind) { 3 -> 300; 2 -> 100; else -> 50 }) * (if (r.gold[r.next]) 2 else 1)
                    r.score += base + base * minOf(r.combo, 100) / 25
                    r.combo++
                    r.maxCombo = maxOf(r.maxCombo, r.combo)
                    AeroSounds.playHit(kind, r.combo, kind == 3)
                }
                r.lastKind = kind
                r.lastAt = SystemClock.uptimeMillis()
                r.next++
            }
            val duration = playback.state.value.durationMs
            val songOver = duration > 0 && pos >= duration - 1500L && !playback.state.value.isPlaying
            if (songOver || r.next >= r.times.size && pos > (r.times.lastOrNull() ?: 0L) + 2500L) finish(r)
        }
    }

    val live = run
    Box(Modifier.fillMaxSize().background(lerp(accent, Color.Black, 0.82f))) {
        LivingAccent()
        if (live != null) {
            BackHandler(enabled = !paused) { paused = true; playback.pause() }
            Canvas(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    awaitEachGesture {
                        var change = awaitFirstDown()
                        while (change.pressed) {
                            basket = (change.position.x / size.width).coerceIn(0f, 1f)
                            change.consume()
                            change = awaitPointerEvent().changes.firstOrNull { it.id == change.id } ?: break
                        }
                    }
                },
            ) {
                tick
                val pos = playback.positionMs() - 70L - BeatBubbles.syncMs
                val floor = size.height * 0.82f
                val r = size.width * 0.065f
                var i = live.next
                while (i < live.times.size && live.times[i] - pos < fall) {
                    val y = floor * (1f - (live.times[i] - pos) / fall.toFloat())
                    val c = Offset(live.x[i] * size.width, y)
                    val colour = if (live.gold[i]) Color(0xFFFFD54F) else lerp(accent, Color.White, 0.35f)
                    drawCircle(colour.copy(alpha = 0.55f), r, c)
                    drawCircle(Color.White, r, c, style = Stroke(2.5.dp.toPx()))
                    drawCircle(Color.White.copy(alpha = 0.9f), r * 0.2f, c + Offset(-r * 0.35f, -r * 0.4f))
                    // Where the next one lands, so you can get there early.
                    if (i == live.next) drawCircle(colour, r * 0.45f, Offset(c.x, floor), style = Stroke(2.dp.toPx()))
                    i++
                }
                val wide = half * 2f * size.width
                val left = basket * size.width - wide / 2f
                val flash = if (SystemClock.uptimeMillis() - live.lastAt < 160L) (if (live.lastKind == 0) Color(0xFFFF4D6D) else Color.White) else accent
                drawRoundRect(flash.copy(alpha = 0.85f), Offset(left, floor), Size(wide, 22.dp.toPx()), CornerRadius(11.dp.toPx()))
                drawRoundRect(Color.White, Offset(basket * size.width - wide * 0.22f, floor), Size(wide * 0.44f, 5.dp.toPx()), CornerRadius(3.dp.toPx()))
            }
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tick
                if (settings.beatShowHud) {
                    Pill("%,d".format(live.score), accent, big = true)
                    Pill("${live.combo}x", accent, big = false)
                    Pill("%.1f%%".format(live.accuracy * 100f), accent, big = false)
                }
                IconButton(onClick = { paused = true; playback.pause() }) { Icon(AppIcons.Pause, contentDescription = "Pause", tint = Color.White) }
            }
            if (settings.beatShowJudgement && live.lastKind >= 0 && SystemClock.uptimeMillis() - live.lastAt < 500L) {
                Text(
                    listOf("Miss", "50", "100", "300")[live.lastKind], color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            if (paused) {
                GameMenuCard("Bubble Catch", intro = false, onStart = { paused = false; playback.play() }, onRestart = { start() }, onQuit = { run = null; onBack() })
            }
        } else {
            val done = result
            if (done != null) {
                CascadeResultCard(done, accent, onAgain = { result = null }, onClose = onBack)
            } else {
                BackHandler(onBack = onBack)
                GameMenuCard(
                    title = "Bubble Catch",
                    intro = true,
                    onStart = {
                        if (playable) start()
                        else {
                            val songs = tracks.filter { !it.isRadio && it.durationMs in 30_000L..20L * 60_000L }
                            if (songs.isNotEmpty()) playback.playShuffled(songs, from = "Bubble Catch")
                            else playback.playQueue(listOf(MinigamePreview.track), 0, from = "Bubble Catch")
                        }
                    },
                    onRestart = {},
                    onQuit = onBack,
                    about = when {
                        !playable -> "Press Start to pick a song, then Start again."
                        notes == null -> "Listening to the song\u2026"
                        else -> "Drag the basket under the falling bubbles. Gold ones count double."
                    },
                )
            }
        }
    }
}
