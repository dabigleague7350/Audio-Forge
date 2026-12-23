package com.biasnil.audioforge.ui

import android.content.Context
import android.net.Uri
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.biasnil.audioforge.audio.AudioDecoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.text.drawText
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sqrt

/**
 * How loud a song is along its length, for the waveform seek bar: [PER_SECOND]
 * values per second of the song, each from 0 to 1. Worked out once per song
 * from a quick low-rate decode (the same decoder the key/BPM analysis uses)
 * and kept in memory.
 *
 * It's done in two steps so the bar doesn't make you wait: the first
 * [FIRST_PART_MS] arrive almost at once (the bar is usable right away, and
 * the rest shows as placeholder bars), then the whole song replaces it.
 */
object Waveforms {
    /** Loudness values per second of audio. The seek bar relies on this. */
    const val PER_SECOND = 8

    private const val SAMPLE_RATE = 8_000
    private const val FIRST_PART_MS = 45_000L

    /** Longer than this (audiobooks, mixes) isn't worth decoding; the plain slider is used. */
    private const val MAX_MS = 10 * 60_000L

    private val cache = LruCache<String, FloatArray>(40)

    fun cached(uri: String): FloatArray? = cache.get(uri)

    private fun file(context: Context, uri: String): File {
        val name = MessageDigest.getInstance("MD5").digest(uri.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(File(context.filesDir, "waveforms"), name)
    }

    /** Whether this song's waveform is already worked out and saved. */
    fun stored(context: Context, uri: String): Boolean = cache.get(uri) != null || file(context, uri).exists()

    private suspend fun read(context: Context, uri: String): FloatArray? = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = file(context, uri).readBytes()
            if (bytes.isEmpty()) null else FloatArray(bytes.size) { (bytes[it].toInt() and 0xFF) / 255f }
        }.getOrNull()
    }

    private suspend fun keep(context: Context, uri: String, data: FloatArray) {
        cache.put(uri, data)
        withContext(Dispatchers.IO) {
            runCatching {
                val target = file(context, uri)
                target.parentFile?.mkdirs()
                target.writeBytes(ByteArray(data.size) { (data[it] * 255f).toInt().coerceIn(0, 255).toByte() })
            }
        }
    }

    /**
     * Null for streams, files the phone can't decode, or songs that are too
     * long. [onFirstPart] gets the start of the song as soon as it's ready
     * (an array shorter than the song); the return value is the whole thing.
     */
    suspend fun load(context: Context, uri: String, onFirstPart: (FloatArray) -> Unit = {}): FloatArray? {
        cache.get(uri)?.let { return it }
        val parsed = Uri.parse(uri)
        if (parsed.scheme != "content" && parsed.scheme != "file") return null
        val app = context.applicationContext
        read(app, uri)?.let { cache.put(uri, it); return it }

        val first = decode(app, parsed, startMs = 0, maxMs = FIRST_PART_MS) ?: return null
        if (first.durationMs > MAX_MS) return null
        val firstRaw = rawBuckets(first.samples) ?: return null
        if (first.complete) {
            val done = normalised(firstRaw)
            keep(app, uri, done)
            return done
        }
        onFirstPart(normalised(firstRaw))

        val rest = decode(app, parsed, startMs = FIRST_PART_MS, maxMs = MAX_MS) ?: return null
        val restRaw = rawBuckets(rest.samples) ?: return null
        val all = FloatArray(firstRaw.size + restRaw.size)
        firstRaw.copyInto(all)
        restRaw.copyInto(all, firstRaw.size)
        val done = normalised(all)
        keep(app, uri, done)
        return done
    }

    private class Part(val samples: FloatArray, val durationMs: Long, val complete: Boolean)

    private suspend fun decode(context: Context, uri: Uri, startMs: Long, maxMs: Long): Part? =
        withContext(Dispatchers.Default) {
            try {
                val decoded = AudioDecoder.decodeMono(
                    context = context,
                    uri = uri,
                    sampleRate = SAMPLE_RATE,
                    startMs = startMs,
                    maxMs = maxMs,
                ) ?: return@withContext null
                Part(decoded.samples, decoded.durationMs, decoded.complete)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }

    /** Loudness of each 1/[PER_SECOND] s slice, before scaling. */
    private fun rawBuckets(samples: FloatArray): FloatArray? {
        val per = SAMPLE_RATE / PER_SECOND
        val count = samples.size / per
        if (count < PER_SECOND) return null
        val out = FloatArray(count)
        for (i in 0 until count) {
            val from = i * per
            val to = from + per
            var peak = 0f
            var sumSquares = 0.0
            for (j in from until to) {
                val v = abs(samples[j])
                if (v > peak) peak = v
                sumSquares += v * v
            }
            val rms = sqrt(sumSquares / per).toFloat()
            out[i] = 0.6f * rms + 0.4f * peak
        }
        return out
    }

    /** Scales so the loud parts nearly fill the bar, then lifts the quiet ones a little. */
    private fun normalised(raw: FloatArray): FloatArray {
        val sorted = raw.sortedArray()
        val reference = sorted[(sorted.size * 0.97f).toInt().coerceAtMost(sorted.size - 1)].coerceAtLeast(1e-4f)
        return FloatArray(raw.size) { sqrt((raw[it] / reference).coerceIn(0f, 1f)) }
    }
}

/** Time covered by one bar. Two loudness values (of [Waveforms.PER_SECOND] a second) make a bar. */
private const val MS_PER_BAR = 125f
private const val VALUES_PER_BAR = 1
private const val PLACEHOLDER = 0.12f

/** One height per bar (the louder of its values); null = nothing loaded yet. */
private fun barHeights(waveform: FloatArray?): FloatArray? {
    if (waveform == null) return null
    val count = (waveform.size + VALUES_PER_BAR - 1) / VALUES_PER_BAR
    return FloatArray(count) { n ->
        var peak = 0f
        val from = n * VALUES_PER_BAR
        for (k in from until minOf(from + VALUES_PER_BAR, waveform.size)) if (waveform[k] > peak) peak = waveform[k]
        peak
    }
}

private fun heightAt(bars: FloatArray?, n: Int): Float =
    if (bars != null && n >= 0 && n < bars.size) bars[n] else PLACEHOLDER

/**
 * Poweramp-style seek bar, zoomed in: the song's loudness as bars that scroll past a fixed
 * playhead in the middle. Bars before the playhead are filled with colour. Tap to jump
 * (relative to the playhead), drag to scrub, swipe and let go to keep scrolling with momentum, and hold the
 * finger well above or below the bar while dragging for a finer, slower scrub.
 *
 * Built to stay light and never jump:
 *  - the scrolling runs on its own smooth clock that follows the player gently, instead of
 *    stepping with the player's coarse position updates;
 *  - after a seek it holds on the place you chose until the player has really arrived there
 *    (so it can't snap back to the old spot for a moment);
 *  - all bars are drawn as one shape per colour with a soft fade at both edges, not one
 *    shape per bar, and nothing but the drawing is redone every frame;
 *  - when the waveform changes (the rest of the song arrives, or the next song starts) the
 *    bars morph into their new heights instead of being replaced at once.
 *
 * [trackKey] identifies the song, so the bar knows a different song started.
 */
@Composable
fun WaveformSeekBar(
    waveform: FloatArray?,
    trackKey: String,
    durationMs: Long,
    isPlaying: Boolean,
    rate: Float,
    positionNow: () -> Long,
    dragMs: Float?,
    onDrag: (Float?) -> Unit,
    onSeek: (Long) -> Unit,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier,
    barAreaHeight: Dp = 44.dp,
    /** Off when the transport buttons sit on the waveform: the line would peek out around the pause button. */
    showPlayhead: Boolean = true,
    /** A changing value triggers a short directional motion blur after a ±3 second skip. */
    skipPulse: Int = 0,
    skipDirection: Int = 1,
    skipTargetMs: Long = 0L,
    /** Keep the columns a little in from the card edges without shrinking the card itself. */
    sideInset: Dp = 0.dp,
    /** The transport buttons that lie over the bar; they share its gestures. */
    overlay: (@Composable () -> Unit)? = null,
) {
    val latestPositionNow by rememberUpdatedState(positionNow)
    val latestRate by rememberUpdatedState(rate)
    val latestDrag by rememberUpdatedState(dragMs)
    val latestOnDrag by rememberUpdatedState(onDrag)
    val latestOnSeek by rememberUpdatedState(onSeek)
    val latestDuration by rememberUpdatedState(durationMs)

    // The bar's own clock (ms). Only the drawing reads it.
    val display = remember { mutableFloatStateOf(positionNow().toFloat()) }
    // After a seek: keep the clock on the chosen place until this time (frame nanos, 0 = no hold).
    val holdUntil = remember { longArrayOf(0L) }
    val lastTrack = remember { arrayOf(trackKey) }
    LaunchedEffect(isPlaying) {
        var last = withFrameNanos { it }
        while (true) {
            if (isPlaying) {
                val now = withFrameNanos { it }
                val dt = (now - last) / 1_000_000f
                last = now
                // A tap/skip owns the playhead briefly while its glide runs. Advancing the clock
                // underneath that animation used to double the motion, then snap to the engine's
                // delayed seek position: the waveform appeared to teleport and jitter.
                if (now > holdUntil[0]) {
                    var next = display.floatValue + dt * latestRate
                    val target = latestPositionNow().toFloat()
                    val error = target - next
                    // Far off (a seek from elsewhere, a new song): jump. Otherwise ease in.
                    next = if (abs(error) > 400f) target else next + error * 0.08f
                    display.floatValue = next.coerceAtLeast(0f)
                }
            } else {
                last = System.nanoTime()
                if (last > holdUntil[0]) display.floatValue = latestPositionNow().toFloat()
                delay(100)
            }
        }
    }
    LaunchedEffect(trackKey) {
        if (lastTrack[0] != trackKey) {
            lastTrack[0] = trackKey
            holdUntil[0] = 0L
            display.floatValue = latestPositionNow().toFloat()
        }
    }

    // Bar heights morph from the old set to the new one whenever the waveform changes.
    val target = remember(waveform) { barHeights(waveform) }
    val morph = remember { Animatable(1f) }
    val fromBars = remember { arrayOfNulls<FloatArray>(1) }
    val toBars = remember { arrayOfNulls<FloatArray>(1) }
    var morphRevision by remember { mutableStateOf(0) }
    LaunchedEffect(target) {
        fromBars[0] = toBars[0]
        toBars[0] = target
        morphRevision++
        morph.snapTo(0f)
        morph.animateTo(1f, tween(durationMillis = 520, easing = FastOutSlowInEasing))
    }
    // A new song also dips the brightness a little and brings it back.
    val songFade = remember { Animatable(1f) }
    val skipMotion = remember { Animatable(0f) }
    val skipGlide = remember { Animatable(1f) }
    LaunchedEffect(skipPulse) {
        if (skipPulse > 0) {
            skipMotion.snapTo(1f)
            skipMotion.animateTo(0f, tween(durationMillis = 320, easing = FastOutSlowInEasing))
        }
    }
    LaunchedEffect(skipPulse, skipTargetMs) {
        if (skipPulse > 0) {
            val from = display.floatValue
            val target = skipTargetMs.coerceIn(0L, latestDuration).toFloat()
            holdUntil[0] = System.nanoTime() + 650_000_000L
            skipGlide.snapTo(0f)
            skipGlide.animateTo(1f, tween(durationMillis = 240, easing = FastOutSlowInEasing)) {
                display.floatValue = from + (target - from) * value
            }
            display.floatValue = target
        }
    }
    LaunchedEffect(trackKey) {
        songFade.snapTo(0.35f)
        songFade.animateTo(1f, tween(durationMillis = 600, easing = FastOutSlowInEasing))
    }

    val path = remember { Path() }
    // Bars beyond either end of the song: faint stubs, so the ends are not an empty gap you cannot grab.
    val ghostPath = remember { Path() }
    // While scrubbing fast: how hard (0..1) and which way the bars are being dragged (the echo trail follows it).
    val scrubFx = remember { mutableFloatStateOf(0f) }
    val scrubDir = remember { mutableFloatStateOf(0f) }
    // Round 12 interactivity: where the finger is (x px, -1 = none), a pulse that pops the bars around a tap,
    // the time the scrub started from (for the "+0:12" preview) and a haptic tick every 5 s of scrubbing.
    val touchX = remember { mutableFloatStateOf(-1f) }
    val tapPulse = remember { Animatable(0f) }
    val tapAt = remember { mutableFloatStateOf(0f) }
    val scrubFrom = remember { mutableFloatStateOf(-1f) }
    val lastTick = remember { longArrayOf(Long.MIN_VALUE) }
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // A tap glides the bars to the new place instead of cutting to it.
    val glide = remember { Animatable(0f) }
    // Momentum: a quick swipe keeps the bars scrolling and slows to a stop, like a list does.
    val flingJob = remember { arrayOfNulls<Job>(1) }
    val flingLast = remember { floatArrayOf(0f) }
    val swipeTracker = remember { VelocityTracker() }
    // 1 = normal scrubbing; lower = finer, while the finger is held well above or below the bar.
    val finePrecision = remember { mutableFloatStateOf(1f) }
    // Touching the bar during a fling catches it: land exactly where the bars had got to.
    fun stopFling() {
        val job = flingJob[0] ?: return
        flingJob[0] = null
        if (job.isActive) {
            job.cancel()
            display.floatValue = flingLast[0]
            holdUntil[0] = System.nanoTime() + HOLD_NANOS
            latestOnSeek(flingLast[0].toLong())
            latestOnDrag(null)
            scrubFx.floatValue = 0f
            scrubFrom.floatValue = -1f
        }
    }
    // A new song ends any fling that was still running on the old one.
    LaunchedEffect(trackKey) {
        flingJob[0]?.cancel()
        flingJob[0] = null
    }

    // Round 10: the gestures sit on the whole bar (bars AND the transport buttons laid over it), so a swipe that
    // starts on a button still scrubs; a plain tap on a button still presses it, the way a list item inside a
    // scrolling list still taps. Before, the five buttons covered most of the bar and a drag from them did nothing.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(barAreaHeight)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { offset ->
                        stopFling()
                        // Bars under the finger lift while it is down, a tap or the start of a drag alike.
                        touchX.floatValue = offset.x
                        tryAwaitRelease()
                        touchX.floatValue = -1f
                    },
                ) { offset ->
                    val msPerPx = MS_PER_BAR / PITCH_DP.dp.toPx()
                    val from = display.floatValue
                    val goal = (from + (offset.x - size.width / 2f) * msPerPx)
                        .coerceIn(0f, latestDuration.toFloat())
                    holdUntil[0] = System.nanoTime() + HOLD_NANOS + 260_000_000L
                    latestOnSeek(goal.toLong())
                    haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    tapAt.floatValue = offset.x
                    scope.launch {
                        tapPulse.snapTo(1f)
                        tapPulse.animateTo(0f, tween(durationMillis = 520, easing = FastOutSlowInEasing))
                    }
                    scope.launch {
                        glide.snapTo(0f)
                        glide.animateTo(1f, tween(durationMillis = 260, easing = FastOutSlowInEasing)) {
                            display.floatValue = from + (goal - from) * value
                        }
                        display.floatValue = goal
                    }
                }
            }
            .pointerInput(Unit) {
                // Round 9: the bars are zoomed in (a screen is only a few seconds), so a slow drag stays precise but a
                // quick swipe goes much further: the faster the finger, the more song each pixel covers.
                var shown = 0f
                var gain = 1f
                detectHorizontalDragGestures(
                    onDragStart = { start ->
                        stopFling()
                        swipeTracker.resetTracking()
                        finePrecision.floatValue = 1f
                        shown = display.floatValue
                        gain = 1f
                        scrubFrom.floatValue = shown
                        touchX.floatValue = start.x
                        lastTick[0] = (shown / 5_000f).toLong()
                    },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        swipeTracker.addPosition(change.uptimeMillis, change.position)
                        val dtMs = (change.uptimeMillis - change.previousUptimeMillis).coerceAtLeast(1L)
                        val dpPerMs = abs(amount) / density / dtMs
                        val wanted = (1f + 7f * dpPerMs).coerceAtMost(24f)
                        gain += (wanted - gain) * 0.35f
                        // Fine scrubbing: with the finger held well above or below the bar, the same swipe covers far less
                        // of the song, for landing on an exact spot. A tick tells you when the finer step starts.
                        val offBar = abs(change.position.y - size.height / 2f) / size.height.coerceAtLeast(1)
                        val precision = if (offBar > 3.4f) 0.12f else if (offBar > 1.7f) 0.35f else 1f
                        if (precision != finePrecision.floatValue) {
                            finePrecision.floatValue = precision
                            haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        }
                        val effective = if (precision < 1f) precision else gain
                        // Dragging the bars to the right goes back in the song.
                        val msPerPx = MS_PER_BAR / PITCH_DP.dp.toPx()
                        shown = (shown - amount * msPerPx * effective).coerceIn(0f, latestDuration.toFloat())
                        scrubFx.floatValue = ((gain - 1f) / 10f).coerceIn(0f, 1f)
                        if (amount != 0f) scrubDir.floatValue = if (amount > 0f) 1f else -1f
                        touchX.floatValue = change.position.x
                        // A light tick for every 5 seconds of song passed under the finger.
                        val tick = (shown / 5_000f).toLong()
                        if (tick != lastTick[0]) {
                            lastTick[0] = tick
                            haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        }
                        latestOnDrag(shown)
                    },
                    onDragEnd = {
                        touchX.floatValue = -1f
                        val swipe = swipeTracker.calculateVelocity().x
                        val precise = finePrecision.floatValue < 1f
                        finePrecision.floatValue = 1f
                        if (!precise && abs(swipe) > 1100f && latestDuration > 0L) {
                            // A quick swipe, let go: the bars keep going and slow to a stop (the faster the swipe, the further),
                            // and the song seeks where they come to rest. Touching the bar again catches them.
                            val msPerPx = MS_PER_BAR / PITCH_DP.dp.toPx()
                            val songSpeed = (-swipe * msPerPx * 8f).coerceIn(-180_000f, 180_000f)
                            val startAt = latestDrag ?: shown
                            flingLast[0] = startAt
                            flingJob[0] = scope.launch {
                                val glideOn = Animatable(0f)
                                glideOn.animateDecay(songSpeed, exponentialDecay<Float>(frictionMultiplier = 1.3f)) {
                                    val p = (startAt + value).coerceIn(0f, latestDuration.toFloat())
                                    flingLast[0] = p
                                    scrubFx.floatValue = (abs(this.velocity) / 90_000f).coerceIn(0f, 1f)
                                    scrubDir.floatValue = if (this.velocity > 0f) -1f else 1f
                                    val tick = (p / 5_000f).toLong()
                                    if (tick != lastTick[0]) {
                                        lastTick[0] = tick
                                        haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    }
                                    latestOnDrag(p)
                                }
                                val end = flingLast[0]
                                scrubFx.floatValue = 0f
                                display.floatValue = end
                                holdUntil[0] = System.nanoTime() + HOLD_NANOS
                                latestOnSeek(end.toLong())
                                latestOnDrag(null)
                                scrubFrom.floatValue = -1f
                                flingJob[0] = null
                            }
                        } else {
                            scrubFx.floatValue = 0f
                            latestDrag?.let {
                                // Stay where you let go until the player has arrived there.
                                display.floatValue = it
                                holdUntil[0] = System.nanoTime() + HOLD_NANOS
                                latestOnSeek(it.toLong())
                            }
                            latestOnDrag(null)
                            scrubFrom.floatValue = -1f
                        }
                    },
                    onDragCancel = {
                        scrubFx.floatValue = 0f
                        scrubFrom.floatValue = -1f
                        touchX.floatValue = -1f
                        finePrecision.floatValue = 1f
                        latestOnDrag(null)
                    },
                )
            },
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            // Needed so the edge fade below can erase just the bars.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    ) {
        @Suppress("UNUSED_VARIABLE")
        val redrawOnNewBars = morphRevision
        val width = size.width
        val height = size.height
        val pitch = PITCH_DP.dp.toPx()
        val barWidth = BAR_DP.dp.toPx()
        val minBar = 4.dp.toPx()
        // Air above and below: a bar can no longer run into the top or bottom edge of the card (the "broken edges").
        val railGap = 7.dp.toPx()
        val maxBar = (height - 2f * railGap).coerceAtLeast(minBar)
        val centre = width / 2f
        val inset = sideInset.toPx().coerceAtMost(width * 0.18f)
        val shownMs = latestDrag ?: display.floatValue
        val blend = morph.value
        val from = fromBars[0]
        val to = toBars[0]
        val dim = songFade.value

        path.rewind()
        ghostPath.rewind()
        val currentBar = floor(shownMs / MS_PER_BAR).toInt()
        val halfBars = (centre / pitch).toInt() + 2
        // Motion: the bars next to the playhead breathe with the music, a ripple runs out after a skip, and the
        // bars rise a little while a finger is on them.
        val clock = (System.nanoTime() / 1_000_000L % 100_000L) / 1000f
        val ripple = skipMotion.value
        val fingerLift = if (latestDrag != null) 1.10f else 1f
        val finger = touchX.floatValue
        val pulse = tapPulse.value
        val pulseX = tapAt.floatValue
        // The loudness right at the playhead: the glow under it beats with the song.
        val beat = if (isPlaying) heightAt(to, currentBar).coerceIn(0f, 1f) else 0f
        for (n in (currentBar - halfBars)..(currentBar + halfBars)) {
            val startMs = n * MS_PER_BAR
            val outside = n < 0 || (latestDuration > 0 && startMs > latestDuration)
            // x of this bar's left edge; it slides smoothly with the clock.
            val x = centre + (startMs - shownMs) / MS_PER_BAR * pitch
            if (x + pitch < inset || x > width - inset) continue
            if (outside) {
                val stub = 5.dp.toPx()
                ghostPath.addRoundRect(
                    RoundRect(
                        left = x + (pitch - barWidth) / 2f,
                        top = (height - stub) / 2f,
                        right = x + (pitch + barWidth) / 2f,
                        bottom = (height + stub) / 2f,
                        cornerRadius = CornerRadius(barWidth / 2f),
                    )
                )
                continue
            }
            val a = heightAt(from, n)
            val b = heightAt(to, n)
            val amplitude = a + (b - a) * blend
            val away = abs(x + pitch / 2f - centre) / pitch
            val near = (1f - away / 7f).coerceIn(0f, 1f)
            val breathe = if (isPlaying) 1f + 0.09f * near * sin(clock * 8f + n * 0.85f) else 1f
            val wave = if (ripple > 0.01f) {
                val front = (1f - ripple) * 16f
                1f + 0.32f * ripple * exp(-((away - front) * (away - front)) / 5f)
            } else {
                1f
            }
            // Bars near the finger rise (a soft bump that follows it), and a tap sends a quick pop out from where it landed.
            val mid = x + pitch / 2f
            val touchLift = if (finger >= 0f) {
                val d = (mid - finger) / pitch
                1f + 0.22f * exp(-(d * d) / 6f)
            } else 1f
            val tapPop = if (pulse > 0.01f) {
                val d = abs(mid - pulseX) / pitch - (1f - pulse) * 9f
                1f + 0.35f * pulse * exp(-(d * d) / 3f)
            } else 1f
            val barHeight = (amplitude * height * breathe * wave * fingerLift * touchLift * tapPop).coerceAtLeast(minBar).coerceAtMost(maxBar)
            path.addRoundRect(
                RoundRect(
                    left = x + (pitch - barWidth) / 2f,
                    top = (height - barHeight) / 2f,
                    right = x + (pitch + barWidth) / 2f,
                    bottom = (height + barHeight) / 2f,
                    cornerRadius = CornerRadius(barWidth / 2f),
                )
            )
        }
        // Soft directional echoes create a brief blur in the direction opposite the seek.
        // They are clipped to the bar region, so the transport panel and playhead stay crisp.
        val scrubbing = scrubFx.floatValue
        val motion = max(skipMotion.value, scrubbing)
        if (motion > 0.01f) {
            val travel = if (scrubbing > skipMotion.value) -scrubDir.floatValue else if (skipDirection > 0) -1f else 1f
            for (trail in 1..3) {
                val shift = travel * trail * 2.2.dp.toPx() * motion
                withTransform({ translate(left = shift, top = 0f) }) {
                    clipRect(left = inset, top = 0f, right = width - inset, bottom = height) {
                        drawPath(path, color = inactiveColor.copy(alpha = 0.055f * motion))
                        clipRect(right = centre) {
                            drawPath(path, color = activeColor.copy(alpha = 0.055f * motion))
                        }
                    }
                }
            }
        }
        // A soft pool of light under the playhead.
        val glowHalf = 72.dp.toPx()
        drawRect(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, activeColor.copy(alpha = (0.12f + 0.16f * beat) * dim), Color.Transparent),
                startX = centre - glowHalf,
                endX = centre + glowHalf,
            ),
            topLeft = Offset(centre - glowHalf, 0f),
            size = Size(glowHalf * 2f, height),
        )
        clipRect(left = inset, top = 0f, right = width - inset, bottom = height) {
            drawPath(ghostPath, color = inactiveColor.copy(alpha = inactiveColor.alpha * dim * 0.45f))
        }
        // All the bars once in the "not played yet" colour, then the same shape again
        // in the "played" colour, but only left of the playhead. The background card is unchanged.
        clipRect(left = inset, top = 0f, right = width - inset, bottom = height) {
            drawPath(path, color = inactiveColor.copy(alpha = inactiveColor.alpha * dim))
            clipRect(right = centre) {
                drawPath(path, color = activeColor.copy(alpha = activeColor.alpha * dim))
            }
        }
        // Two hairline rails, above and below the bars, so the strip reads as a track and not as bars cut off by the card.
        val rail = inactiveColor.copy(alpha = (inactiveColor.alpha * 0.9f).coerceIn(0.22f, 0.6f) * dim)
        drawLine(rail, Offset(0f, 3.dp.toPx()), Offset(width, 3.dp.toPx()), strokeWidth = 1.2.dp.toPx(), cap = StrokeCap.Round)
        drawLine(rail, Offset(0f, height - 3.dp.toPx()), Offset(width, height - 3.dp.toPx()), strokeWidth = 1.2.dp.toPx(), cap = StrokeCap.Round)
        // Bars (and rails) fade in from the left edge and out toward it on the right, instead of being cut off.
        val fadeAt = 0.16f
        drawRect(
            Brush.horizontalGradient(colorStops = arrayOf(0f to Color.Transparent, fadeAt to Color.Black, 1f - fadeAt to Color.Black, 1f to Color.Transparent)),
            blendMode = BlendMode.DstIn,
        )
        // The playhead.
        if (showPlayhead) drawRoundRect(
            color = activeColor,
            topLeft = Offset(centre - 1.dp.toPx(), 0f),
            size = Size(2.dp.toPx(), height),
            cornerRadius = CornerRadius(1.dp.toPx()),
        )
        // A ring where a tap landed, fading as the bars glide there.
        if (pulse > 0.01f) {
            drawCircle(
                color = activeColor.copy(alpha = 0.45f * pulse),
                radius = (10.dp.toPx() + 26.dp.toPx() * (1f - pulse)),
                center = Offset(pulseX, height / 2f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()),
            )
        }
        // Scrub preview: while dragging, a pill over the playhead shows where you will land and how far you moved.
        val scrubStart = scrubFrom.floatValue
        if (latestDrag != null && scrubStart >= 0f) {
            val delta = (shownMs - scrubStart) / 1000f
            val sign = if (delta >= 0f) "+" else "\u2212"
            val fine = finePrecision.floatValue
            val label = "${formatScrub(shownMs)}  $sign${formatScrub(abs(delta) * 1000f)}" +
                (if (fine < 0.2f) "  \u00b7  finest" else if (fine < 1f) "  \u00b7  fine" else "")
            val layout = measurer.measure(
                androidx.compose.ui.text.AnnotatedString(label),
                style = androidx.compose.ui.text.TextStyle(
                    color = Color.White,
                    fontSize = androidx.compose.ui.unit.TextUnit(11f, androidx.compose.ui.unit.TextUnitType.Sp),
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                ),
            )
            val padH = 8.dp.toPx()
            val padV = 3.dp.toPx()
            val w = layout.size.width + padH * 2
            val h = layout.size.height + padV * 2
            val left = (centre - w / 2f).coerceIn(0f, (width - w).coerceAtLeast(0f))
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.62f),
                topLeft = Offset(left, 2.dp.toPx()),
                size = Size(w, h),
                cornerRadius = CornerRadius(h / 2f),
            )
            drawText(layout, topLeft = Offset(left + padH, 2.dp.toPx() + padV))
        }
    }
    if (overlay != null) {
        // The transport buttons fade back while you scrub or the bars are flinging, so the bars are what you see, and
        // they come back when you let go. (They stay tappable at any time.)
        val overlayAlpha by animateFloatAsState(if (dragMs != null) 0.16f else 1f, tween(durationMillis = 200), label = "transportFade")
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = overlayAlpha }, contentAlignment = androidx.compose.ui.Alignment.Center) {
            overlay()
        }
    }
    }
}

/** m:ss for the scrub preview. */
private fun formatScrub(ms: Float): String {
    val total = (ms / 1000f).toLong().coerceAtLeast(0L)
    return "%d:%02d".format(total / 60, total % 60)
}

/** Distance between bars and the bar's own width: thicker than before. */
private const val PITCH_DP = 11f
private const val BAR_DP = 7.5f
private const val HOLD_NANOS = 450_000_000L
