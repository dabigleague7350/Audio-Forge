package com.biasnil.audioforge.ui

import android.content.Context
import android.net.Uri
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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

        val first = decode(app, parsed, startMs = 0, maxMs = FIRST_PART_MS) ?: return null
        if (first.durationMs > MAX_MS) return null
        val firstRaw = rawBuckets(first.samples) ?: return null
        if (first.complete) {
            val done = normalised(firstRaw)
            cache.put(uri, done)
            return done
        }
        onFirstPart(normalised(firstRaw))

        val rest = decode(app, parsed, startMs = FIRST_PART_MS, maxMs = MAX_MS) ?: return null
        val restRaw = rawBuckets(rest.samples) ?: return null
        val all = FloatArray(firstRaw.size + restRaw.size)
        firstRaw.copyInto(all)
        restRaw.copyInto(all, firstRaw.size)
        val done = normalised(all)
        cache.put(uri, done)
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

/** How much of the song the zoomed waveform shows at once. */
private const val VISIBLE_MS = 18_000f

/**
 * Poweramp-style seek bar, zoomed in: the song's loudness as thin bars that
 * scroll past a fixed playhead in the middle, so it moves with the music
 * (about [VISIBLE_MS] of the song is on screen). Bars before the playhead are
 * filled with colour. Tap to jump (relative to the playhead), drag to scrub.
 * While [waveform] is still loading (null) low placeholder bars are shown,
 * and they grow into the real shape when it arrives; a partly loaded
 * waveform shows placeholders for the part that isn't ready yet.
 *
 * [positionNow] is read about 25 times a second, so it scrolls smoothly
 * instead of stepping with the 4-per-second position updates.
 */
@Composable
fun WaveformSeekBar(
    waveform: FloatArray?,
    durationMs: Long,
    isPlaying: Boolean,
    positionMs: Long,
    positionNow: () -> Long,
    dragMs: Float?,
    onDrag: (Float?) -> Unit,
    onSeek: (Long) -> Unit,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier,
    barAreaHeight: Dp = 44.dp,
) {
    val currentMs = remember { mutableStateOf(positionNow().toFloat()) }
    val latestPositionNow by rememberUpdatedState(positionNow)
    LaunchedEffect(isPlaying, positionMs) {
        currentMs.value = latestPositionNow().toFloat()
        if (isPlaying) {
            while (true) {
                delay(40)
                currentMs.value = latestPositionNow().toFloat()
            }
        }
    }

    // Placeholder -> real heights, whenever new data arrives.
    val appear = remember { Animatable(0f) }
    LaunchedEffect(waveform == null) {
        if (waveform == null) {
            appear.snapTo(0f)
        } else {
            appear.animateTo(1f, tween(durationMillis = 480))
        }
    }

    val latestDrag by rememberUpdatedState(dragMs)
    val latestOnDrag by rememberUpdatedState(onDrag)
    val latestOnSeek by rememberUpdatedState(onSeek)
    val latestDuration by rememberUpdatedState(durationMs)
    val latestWaveform by rememberUpdatedState(waveform)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(barAreaHeight)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val msPerPx = VISIBLE_MS / size.width
                    val target = currentMs.value + (offset.x - size.width / 2f) * msPerPx
                    latestOnSeek(target.coerceIn(0f, latestDuration.toFloat()).toLong())
                }
            }
            .pointerInput(Unit) {
                var base = 0f
                var moved = 0f
                detectHorizontalDragGestures(
                    onDragStart = {
                        base = currentMs.value
                        moved = 0f
                    },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        moved += amount
                        // Dragging the bars to the right goes back in the song.
                        val msPerPx = VISIBLE_MS / size.width
                        latestOnDrag((base - moved * msPerPx).coerceIn(0f, latestDuration.toFloat()))
                    },
                    onDragEnd = {
                        latestDrag?.let { latestOnSeek(it.toLong()) }
                        latestOnDrag(null)
                    },
                    onDragCancel = { latestOnDrag(null) },
                )
            },
    ) {
        val width = size.width
        val height = size.height
        val pitch = 4.dp.toPx()
        val barWidth = 2.5.dp.toPx()
        val minBar = 3.dp.toPx()
        val msPerBar = VISIBLE_MS * pitch / width
        val shownMs = dragMs ?: currentMs.value
        val centre = width / 2f
        val grown = appear.value
        val data = latestWaveform
        val perBar = Waveforms.PER_SECOND * msPerBar / 1000f // values per bar

        // The bar at the playhead is the one whose time span holds shownMs.
        val currentBar = floor(shownMs / msPerBar).toInt()
        val halfBars = (centre / pitch).toInt() + 2
        for (n in (currentBar - halfBars)..(currentBar + halfBars)) {
            val startMs = n * msPerBar
            if (n < 0 || (durationMs > 0 && startMs > durationMs)) continue
            // x of this bar's left edge: it slides by the part of a bar already played.
            val x = centre + (startMs - shownMs) / msPerBar * pitch
            if (x < -pitch || x > width) continue

            val real = if (data != null) {
                val from = (n * perBar).toInt()
                val to = max(from + 1, ((n + 1) * perBar).toInt())
                if (from < data.size) {
                    var peak = 0f
                    for (k in from until minOf(to, data.size)) if (data[k] > peak) peak = data[k]
                    peak
                } else PLACEHOLDER // not loaded yet
            } else PLACEHOLDER
            val amplitude = PLACEHOLDER + (real - PLACEHOLDER) * grown
            val barHeight = max(minBar, amplitude * height)
            val fill = when {
                startMs + msPerBar <= shownMs -> 1f
                startMs >= shownMs -> 0f
                else -> (shownMs - startMs) / msPerBar
            }
            // The bars fade out towards both edges, so the bar sits softly in the screen.
            val away = abs(x + pitch / 2f - centre) / centre
            val edgeFade = (1f - away * away * 0.7f).coerceIn(0.15f, 1f)
            val tint = lerp(inactiveColor, activeColor, fill)
            drawRoundRect(
                color = tint.copy(alpha = tint.alpha * edgeFade),
                topLeft = Offset(x + (pitch - barWidth) / 2f, (height - barHeight) / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
        // The playhead.
        drawRoundRect(
            color = activeColor,
            topLeft = Offset(centre - 1.dp.toPx(), 0f),
            size = Size(2.dp.toPx(), height),
            cornerRadius = CornerRadius(1.dp.toPx()),
        )
    }
}

private const val PLACEHOLDER = 0.12f
