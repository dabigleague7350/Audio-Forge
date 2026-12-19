package com.biasnil.audioforge.ui

import android.content.Context
import android.net.Uri
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.biasnil.audioforge.audio.AudioDecoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import kotlin.math.abs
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
 * (relative to the playhead), drag to scrub.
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
    /** Keep the columns a little in from the card edges without shrinking the card itself. */
    sideInset: Dp = 0.dp,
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
                var next = display.floatValue + dt * latestRate
                if (now > holdUntil[0]) {
                    val target = latestPositionNow().toFloat()
                    val error = target - next
                    // Far off (a seek from elsewhere, a new song): jump. Otherwise ease in.
                    next = if (abs(error) > 400f) target else next + error * 0.08f
                }
                display.floatValue = next.coerceAtLeast(0f)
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
    LaunchedEffect(skipPulse) {
        if (skipPulse > 0) {
            skipMotion.snapTo(1f)
            skipMotion.animateTo(0f, tween(durationMillis = 420, easing = FastOutSlowInEasing))
        }
    }
    LaunchedEffect(trackKey) {
        songFade.snapTo(0.35f)
        songFade.animateTo(1f, tween(durationMillis = 600, easing = FastOutSlowInEasing))
    }

    val path = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(barAreaHeight)
            // Needed so the edge fade below can erase just the bars.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val msPerPx = MS_PER_BAR / PITCH_DP.dp.toPx()
                    val goal = (display.floatValue + (offset.x - size.width / 2f) * msPerPx)
                        .coerceIn(0f, latestDuration.toFloat())
                    display.floatValue = goal
                    holdUntil[0] = System.nanoTime() + HOLD_NANOS
                    latestOnSeek(goal.toLong())
                }
            }
            .pointerInput(Unit) {
                var base = 0f
                var moved = 0f
                detectHorizontalDragGestures(
                    onDragStart = {
                        base = display.floatValue
                        moved = 0f
                    },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        moved += amount
                        // Dragging the bars to the right goes back in the song.
                        val msPerPx = MS_PER_BAR / PITCH_DP.dp.toPx()
                        latestOnDrag((base - moved * msPerPx).coerceIn(0f, latestDuration.toFloat()))
                    },
                    onDragEnd = {
                        latestDrag?.let {
                            // Stay where you let go until the player has arrived there.
                            display.floatValue = it
                            holdUntil[0] = System.nanoTime() + HOLD_NANOS
                            latestOnSeek(it.toLong())
                        }
                        latestOnDrag(null)
                    },
                    onDragCancel = { latestOnDrag(null) },
                )
            },
    ) {
        @Suppress("UNUSED_VARIABLE")
        val redrawOnNewBars = morphRevision
        val width = size.width
        val height = size.height
        val pitch = PITCH_DP.dp.toPx()
        val barWidth = BAR_DP.dp.toPx()
        val minBar = 4.dp.toPx()
        val centre = width / 2f
        val inset = sideInset.toPx().coerceAtMost(width * 0.18f)
        val shownMs = latestDrag ?: display.floatValue
        val blend = morph.value
        val from = fromBars[0]
        val to = toBars[0]
        val dim = songFade.value

        path.rewind()
        val currentBar = floor(shownMs / MS_PER_BAR).toInt()
        val halfBars = (centre / pitch).toInt() + 2
        for (n in (currentBar - halfBars)..(currentBar + halfBars)) {
            val startMs = n * MS_PER_BAR
            if (n < 0 || (latestDuration > 0 && startMs > latestDuration)) continue
            // x of this bar's left edge; it slides smoothly with the clock.
            val x = centre + (startMs - shownMs) / MS_PER_BAR * pitch
            if (x + pitch < inset || x > width - inset) continue
            val a = heightAt(from, n)
            val b = heightAt(to, n)
            val amplitude = a + (b - a) * blend
            val barHeight = max(minBar, amplitude * height)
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
        val motion = skipMotion.value
        if (motion > 0.01f) {
            val travel = if (skipDirection > 0) -1f else 1f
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
        // All the bars once in the "not played yet" colour, then the same shape again
        // in the "played" colour, but only left of the playhead. The background card is unchanged.
        clipRect(left = inset, top = 0f, right = width - inset, bottom = height) {
            drawPath(path, color = inactiveColor.copy(alpha = inactiveColor.alpha * dim))
            clipRect(right = centre) {
                drawPath(path, color = activeColor.copy(alpha = activeColor.alpha * dim))
            }
        }
        // The playhead.
        if (showPlayhead) drawRoundRect(
            color = activeColor,
            topLeft = Offset(centre - 1.dp.toPx(), 0f),
            size = Size(2.dp.toPx(), height),
            cornerRadius = CornerRadius(1.dp.toPx()),
        )
    }
}

/** Distance between bars and the bar's own width: thicker than before. */
private const val PITCH_DP = 11f
private const val BAR_DP = 7.5f
private const val HOLD_NANOS = 450_000_000L
