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
import androidx.compose.ui.unit.dp
import com.biasnil.audioforge.audio.AudioDecoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * How loud a song is along its length, for the waveform seek bar: [BUCKETS]
 * values from 0 to 1. Worked out once per song from a quick low-rate decode
 * (the same decoder the key/BPM analysis uses) and kept in memory.
 */
object Waveforms {
    const val BUCKETS = 240

    /** Longer than this (audiobooks, mixes) isn't worth decoding; the plain slider is used. */
    private const val MAX_MS = 10 * 60_000L

    private val cache = LruCache<String, FloatArray>(40)

    fun cached(uri: String): FloatArray? = cache.get(uri)

    /** Null for streams, files the phone can't decode, or songs that are too long. */
    suspend fun load(context: Context, uri: String): FloatArray? {
        cache.get(uri)?.let { return it }
        val parsed = Uri.parse(uri)
        if (parsed.scheme != "content" && parsed.scheme != "file") return null
        val result = withContext(Dispatchers.Default) {
            try {
                val decoded = AudioDecoder.decodeMono(
                    context = context.applicationContext,
                    uri = parsed,
                    sampleRate = 11_025,
                    maxMs = MAX_MS,
                )
                if (decoded == null || !decoded.complete) null else buckets(decoded.samples)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }
        if (result != null) cache.put(uri, result)
        return result
    }

    private fun buckets(samples: FloatArray): FloatArray? {
        if (samples.size < BUCKETS * 8) return null
        val out = FloatArray(BUCKETS)
        for (i in 0 until BUCKETS) {
            val from = (i.toLong() * samples.size / BUCKETS).toInt()
            val to = ((i + 1).toLong() * samples.size / BUCKETS).toInt().coerceAtMost(samples.size)
            var peak = 0f
            var sumSquares = 0.0
            for (j in from until to) {
                val v = abs(samples[j])
                if (v > peak) peak = v
                sumSquares += v * v
            }
            val rms = sqrt(sumSquares / max(1, to - from)).toFloat()
            out[i] = 0.6f * rms + 0.4f * peak
        }
        // Scale so the loud parts nearly fill the bar, then lift the quiet ones a little.
        val sorted = out.sortedArray()
        val reference = sorted[(sorted.size * 0.97f).toInt().coerceAtMost(sorted.size - 1)].coerceAtLeast(1e-4f)
        for (i in out.indices) out[i] = sqrt((out[i] / reference).coerceIn(0f, 1f))
        return out
    }
}

/**
 * Poweramp-style seek bar: the song's loudness as thin bars that fill with
 * colour as it plays. Tap to jump, drag to scrub. While [waveform] is still
 * loading (null) low placeholder bars are shown, and they grow into the real
 * shape when it arrives.
 *
 * [positionNow] is read about 25 times a second, so the fill follows the song
 * smoothly instead of stepping with the 4-per-second position updates.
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

    // Placeholder -> real heights, once per song.
    val appear = remember { Animatable(0f) }
    LaunchedEffect(waveform) {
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

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                    latestOnSeek((fraction * latestDuration).toLong())
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        latestOnDrag((offset.x / size.width).coerceIn(0f, 1f) * latestDuration)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        latestOnDrag((change.position.x / size.width).coerceIn(0f, 1f) * latestDuration)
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
        val bars = max(1, (width / pitch).toInt())
        val shownMs = dragMs ?: currentMs.value
        val progress = if (durationMs > 0) (shownMs / durationMs).coerceIn(0f, 1f) else 0f
        val playedBars = progress * bars
        val grown = appear.value
        val data = waveform
        for (bar in 0 until bars) {
            val real = if (data != null) {
                val from = bar * data.size / bars
                val to = max(from + 1, (bar + 1) * data.size / bars).coerceAtMost(data.size)
                var peak = 0f
                for (k in from until to) if (data[k] > peak) peak = data[k]
                peak
            } else 0f
            val amplitude = PLACEHOLDER + (real - PLACEHOLDER) * grown
            val barHeight = max(minBar, amplitude * height)
            val fill = (playedBars - bar).coerceIn(0f, 1f)
            drawRoundRect(
                color = lerp(inactiveColor, activeColor, fill),
                topLeft = Offset(bar * pitch + (pitch - barWidth) / 2f, (height - barHeight) / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}

private const val PLACEHOLDER = 0.12f
