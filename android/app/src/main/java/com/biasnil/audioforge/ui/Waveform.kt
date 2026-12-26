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
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
private const val MS_PER_BAR = 250f
private const val VALUES_PER_BAR = 2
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
 * playhead in the middle. Bars before the playhead are filled with colour. Only a swipe
 * moves the song (a tap never jumps): drag to scrub, swipe and let go to keep scrolling with momentum, and hold the
 * finger well above or below the bar while dragging for a finer, slower scrub.
 *
 * Built to stay light and never jump:
 *  - the scrolling runs on its own smooth clock that follows the player gently, instead of
 *    stepping with the player's coarse position updates;
 *  - after a seek it runs on from the place you chose until the player has arrived there, so it
 *    neither snaps back to the old spot nor stands still;
 *  - all bars are drawn as one shape per colour with a soft fade at both edges, not one
 *    shape per bar, and nothing but the drawing is redone every frame;
 *  - when the rest of a song arrives the bars morph into their new heights, and when the next
 *    song starts the old bars sink away while the new ones rise.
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
    /** Sits right under the bars (the times) and takes swipes too, so there is more room to grab the song. */
    footer: @Composable () -> Unit = {},
) {
    val latestPositionNow by rememberUpdatedState(positionNow)
    val latestRate by rememberUpdatedState(rate)
    val latestDrag by rememberUpdatedState(dragMs)
    val latestOnDrag by rememberUpdatedState(onDrag)
    val latestOnSeek by rememberUpdatedState(onSeek)
    val latestDuration by rememberUpdatedState(durationMs)

    // The bar's own clock (ms). Only the drawing reads it.
    val display = remember { mutableFloatStateOf(positionNow().toFloat()) }
    // After a seek: run on from the chosen place until this time (nanos, 0 = no hold), unless the player gets there first.
    val holdUntil = remember { longArrayOf(0L) }
    // True while the ±3 s glide moves the clock itself.
    val gliding = remember { booleanArrayOf(false) }
    LaunchedEffect(isPlaying) {
        var last = withFrameNanos { it }
        while (true) {
            if (isPlaying) {
                val now = withFrameNanos { it }
                val dt = (now - last) / 1_000_000f
                last = now
                if (!gliding[0]) {
                    val real = latestPositionNow().toFloat()
                    var next = display.floatValue + dt * latestRate
                    val error = real - next
                    if (abs(error) < ARRIVED_MS) holdUntil[0] = 0L
                    next = when {
                        // Keep rolling from where you let go while the player catches up.
                        now < holdUntil[0] -> next
                        // Far off (a seek from elsewhere): jump. Otherwise ease in.
                        abs(error) > 400f -> real
                        else -> next + error * 0.08f
                    }
                    display.floatValue = next.coerceAtLeast(0f)
                }
            } else {
                last = System.nanoTime()
                if (!gliding[0]) {
                    val real = latestPositionNow().toFloat()
                    if (abs(real - display.floatValue) < ARRIVED_MS || last > holdUntil[0]) display.floatValue = real
                }
                delay(100)
            }
        }
    }

    // Bar heights morph from the old set to the new one whenever this song's waveform changes.
    val target = remember(waveform) { barHeights(waveform) }
    val morph = remember { Animatable(1f) }
    val fromBars = remember { arrayOfNulls<FloatArray>(1) }
    val toBars = remember { arrayOfNulls<FloatArray>(1) }
    var morphRevision by remember { mutableStateOf(0) }
    // A new song: the last one's bars are kept where they were, to sink away while the new ones rise.
    // This is worked out while composing, so no frame shows the old bars at the new song's position.
    val lastTrack = remember { arrayOf(trackKey) }
    val swap = remember(trackKey) {
        if (lastTrack[0] == trackKey) {
            null
        } else {
            lastTrack[0] = trackKey
            // Read without observing: the clock changes every frame and must not recompose this.
            SongSwap(toBars[0], Snapshot.withoutReadObservation { display.floatValue }).also {
                fromBars[0] = target
                toBars[0] = target
                holdUntil[0] = 0L
                display.floatValue = positionNow().toFloat()
            }
        }
    }
    LaunchedEffect(swap) {
        swap?.progress?.animateTo(1f, tween(MotionTokens.ambientMs, easing = MotionTokens.softLanding))
    }
    LaunchedEffect(target) {
        if (toBars[0] === target) return@LaunchedEffect
        fromBars[0] = toBars[0]
        toBars[0] = target
        morphRevision++
        morph.snapTo(0f)
        morph.animateTo(1f, MotionTokens.waveformMorphTween())
    }
    // The bar fades up when it first appears.
    val appear = remember { Animatable(0.35f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, MotionTokens.ambientLongTween()) }
    val skipGlide = remember { Animatable(1f) }
    LaunchedEffect(skipPulse, skipTargetMs) {
        if (skipPulse > 0) {
            val from = display.floatValue
            val goal = skipTargetMs.coerceIn(0L, latestDuration)
            holdUntil[0] = 0L
            gliding[0] = true
            try {
                skipGlide.snapTo(0f)
                skipGlide.animateTo(1f, MotionTokens.seekGlideTween()) {
                    // Aim at where the player is by now (it plays on during the glide), so there's no step at the end.
                    val real = latestPositionNow()
                    val aim = if (abs(real - goal) < 2_000L) real else goal
                    display.floatValue = from + (aim - from) * value
                }
            } finally {
                gliding[0] = false
            }
        }
    }

    val path = remember { Path() }
    val lastSongPath = remember { Path() }
    val brushes = remember { WaveBrushes() }
    // Bars beyond either end of the song: faint stubs, so the ends are not an empty gap you cannot grab.
    val ghostPath = remember { Path() }
    // While scrubbing fast: how hard (0..1) and which way the bars are being dragged (the echo trail follows it).
    val scrubFx = remember { mutableFloatStateOf(0f) }
    val scrubDir = remember { mutableFloatStateOf(0f) }
    // Round 12 interactivity: where the finger is (x px, -1 = none),
    // the time the scrub started from (for the "+0:12" preview) and a haptic tick every 5 s of scrubbing.
    val touchX = remember { mutableFloatStateOf(-1f) }
    val scrubFrom = remember { mutableFloatStateOf(-1f) }
    val lastTick = remember { longArrayOf(Long.MIN_VALUE) }
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    // 1 = normal scrubbing; lower = finer, while the finger is held well above or below the bar.
    val finePrecision = remember { mutableFloatStateOf(1f) }
    // Round 10: the gestures sit on the whole bar (bars AND the transport buttons laid over it), so a swipe that
    // starts on a button still scrubs; a plain tap on a button still presses it, the way a list item inside a
    // scrolling list still taps. Before, the five buttons covered most of the bar and a drag from them did nothing.
    // The swipe area is the bars plus whatever [footer] puts under them.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                // No tap action: touching the bar only marks the spot. Moving through the song takes a swipe.
                detectTapGestures(
                    onPress = { offset ->
                        touchX.floatValue = offset.x
                        tryAwaitRelease()
                        touchX.floatValue = -1f
                    },
                )
            }
            .pointerInput(Unit) {
                // Round 9: the bars are zoomed in (a screen is only a few seconds), so a slow drag stays precise but a
                // quick swipe goes much further: the faster the finger, the more song each pixel covers.
                var shown = 0f
                detectHorizontalDragGestures(
                    onDragStart = { start ->
                        finePrecision.floatValue = 1f
                        shown = display.floatValue
                        scrubFrom.floatValue = shown
                        touchX.floatValue = start.x
                        lastTick[0] = (shown / 5_000f).toLong()
                    },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        // Fine scrubbing: with the finger held well above or below the bar, the same swipe covers far less
                        // of the song, for landing on an exact spot. A tick tells you when the finer step starts.
                        // A fixed distance, not the bar's height: on a tall bar the finest step would fall off the screen.
                        val offBar = abs(change.position.y - size.height / 2f) / 100.dp.toPx()
                        val precision = if (offBar > 3.4f) 0.12f else if (offBar > 1.7f) 0.35f else 1f
                        if (precision != finePrecision.floatValue) {
                            finePrecision.floatValue = precision
                            haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        }
                        // Same speed whichever way or however fast you drag, so dragging back returns to the same spot.
                        val effective = precision * SCRUB_GAIN
                        // Dragging the bars to the right goes back in the song.
                        val msPerPx = MS_PER_BAR / PITCH_DP.dp.toPx()
                        shown = (shown - amount * msPerPx * effective).coerceIn(0f, latestDuration.toFloat())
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
                        finePrecision.floatValue = 1f
                        // No momentum: the bars stop exactly where the finger left them.
                        latestDrag?.let {
                            display.floatValue = it
                            holdUntil[0] = System.nanoTime() + HOLD_NANOS
                            latestOnSeek(it.toLong())
                        }
                        latestOnDrag(null)
                        scrubFrom.floatValue = -1f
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
    ) {
    Box(Modifier.fillMaxWidth().height(barAreaHeight), contentAlignment = androidx.compose.ui.Alignment.Center) {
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
        val centre = width / 2f
        val inset = sideInset.toPx().coerceAtMost(width * 0.18f)
        val shownMs = latestDrag ?: display.floatValue
        val blend = morph.value
        val from = fromBars[0]
        val to = toBars[0]
        val dim = appear.value
        // 0 -> 1 as one song's bars give way to the next one's.
        val arrived = swap?.progress?.value ?: 1f

        path.rewind()
        ghostPath.rewind()
        lastSongPath.rewind()
        addBars(
            path = path,
            stubs = ghostPath,
            from = from,
            to = to,
            blend = blend,
            shownMs = shownMs,
            endMs = if (latestDuration > 0) latestDuration.toFloat() else Float.MAX_VALUE,
            inset = inset,
            heightScale = 0.35f + 0.65f * arrived,
        )
        if (swap != null && arrived < 1f) {
            addBars(
                path = lastSongPath,
                stubs = null,
                from = swap.bars,
                to = swap.bars,
                blend = 1f,
                shownMs = swap.shownMs,
                endMs = swap.bars?.let { it.size * MS_PER_BAR } ?: Float.MAX_VALUE,
                inset = inset,
                heightScale = 1f - 0.65f * arrived,
            )
        }
        // The loudness right at the playhead: the glow under it beats with the song, gliding from bar to bar.
        val currentBar = floor(shownMs / MS_PER_BAR).toInt()
        val beat = if (isPlaying && latestDrag == null) {
            val here = heightAt(to, currentBar)
            (here + (heightAt(to, currentBar + 1) - here) * (shownMs / MS_PER_BAR - currentBar)).coerceIn(0f, 1f)
        } else {
            0f
        }
        // A soft pool of light under the playhead.
        val glowHalf = 72.dp.toPx()
        drawRect(
            brush = brushes.glow(activeColor, centre, glowHalf),
            topLeft = Offset(centre - glowHalf, 0f),
            size = Size(glowHalf * 2f, height),
            alpha = (0.12f + 0.16f * beat) * dim,
        )
        // The glow dies away toward the top and bottom, so it melts into the card instead of ending in a hard band.
        // (Nothing else is on this layer yet, so only the glow is faded.)
        drawRect(
            brush = brushes.glowFade,
            topLeft = Offset(centre - glowHalf, 0f),
            size = Size(glowHalf * 2f, height),
            blendMode = BlendMode.DstIn,
        )
        clipRect(left = inset, top = 0f, right = width - inset, bottom = height) {
            drawPath(ghostPath, color = inactiveColor.copy(alpha = inactiveColor.alpha * dim * 0.45f))
        }
        // All the bars once in the "not played yet" colour, then the same shape again
        // in the "played" colour, but only left of the playhead. The background card is unchanged.
        clipRect(left = inset, top = 0f, right = width - inset, bottom = height) {
            drawBars(lastSongPath, activeColor, inactiveColor, dim * (1f - arrived), centre)
            drawBars(path, activeColor, inactiveColor, dim * arrived, centre)
        }
        // Bars (and rails) fade in from the left edge and out toward it on the right, instead of being cut off.
        drawRect(brushes.edges(width, inset), blendMode = BlendMode.DstIn)
        // The playhead.
        if (showPlayhead) drawRoundRect(
            color = activeColor,
            topLeft = Offset(centre - 1.dp.toPx(), 0f),
            size = Size(2.dp.toPx(), height),
            cornerRadius = CornerRadius(1.dp.toPx()),
        )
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
        val overlayAlpha by animateFloatAsState(if (dragMs != null) 0.16f else 1f, MotionTokens.feedbackTween(), label = "transportFade")
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = overlayAlpha }, contentAlignment = androidx.compose.ui.Alignment.Center) {
            overlay()
        }
    }
    }
    footer()
    }
}

/** The bars of the song just left, drawn sinking away while the next song's rise. */
private class SongSwap(val bars: FloatArray?, val shownMs: Float) {
    val progress = Animatable(0f)
}

/** Adds the bars around [shownMs] to [path], and faint stubs for what lies past either end of the song to [stubs]. */
private fun DrawScope.addBars(
    path: Path,
    stubs: Path?,
    from: FloatArray?,
    to: FloatArray?,
    blend: Float,
    shownMs: Float,
    endMs: Float,
    inset: Float,
    heightScale: Float,
) {
    val width = size.width
    val height = size.height
    val pitch = PITCH_DP.dp.toPx()
    val barWidth = BAR_DP.dp.toPx()
    val minBar = 4.dp.toPx()
    // Air above and below: a bar can no longer run into the top or bottom edge of the card (the "broken edges").
    val railGap = 7.dp.toPx()
    val maxBar = (height - 2f * railGap).coerceAtLeast(minBar)
    val centre = width / 2f
    val currentBar = floor(shownMs / MS_PER_BAR).toInt()
    val halfBars = (centre / pitch).toInt() + 2
    for (n in (currentBar - halfBars)..(currentBar + halfBars)) {
        val startMs = n * MS_PER_BAR
        // x of this bar's left edge; it slides smoothly with the clock.
        val x = centre + (startMs - shownMs) / MS_PER_BAR * pitch
        if (x + pitch < inset || x > width - inset) continue
        if (n < 0 || startMs > endMs) {
            val stub = 5.dp.toPx()
            stubs?.addRoundRect(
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
        // Height follows the music only; the floor keeps quiet parts from breaking into dots.
        // Columns grow in from one side and shrink away at the other.
        val mid = x + pitch / 2f
        val t = (minOf(mid - inset, width - inset - mid) / ((width - 2f * inset) * 0.24f)).coerceIn(0f, 1f)
        val grow = 0.35f + 0.65f * t * t * (3f - 2f * t)
        val barHeight = ((0.14f + 0.86f * amplitude.coerceIn(0f, 1f)) * maxBar * grow * heightScale).coerceAtLeast(minBar)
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
}

/** One song's bars: "not played yet" all along, "played" left of the playhead at [centre]. */
private fun DrawScope.drawBars(path: Path, activeColor: Color, inactiveColor: Color, alpha: Float, centre: Float) {
    if (alpha <= 0f) return
    drawPath(path, color = inactiveColor.copy(alpha = inactiveColor.alpha * alpha))
    clipRect(right = centre) {
        drawPath(path, color = activeColor.copy(alpha = activeColor.alpha * alpha))
    }
}

/** The seek bar's gradients, made again only when a size or colour changes (new ones every frame churned memory). */
private class WaveBrushes {
    private var glowColour = Color.Unspecified
    private var glowCentre = -1f
    private var glowBrush: Brush? = null
    private var edgeWidth = -1f
    private var edgeInset = -1f
    private var edgeBrush: Brush? = null

    val glowFade: Brush = Brush.verticalGradient(
        0f to Color.Transparent, 0.35f to Color.Black, 0.65f to Color.Black, 1f to Color.Transparent,
    )

    fun glow(colour: Color, centre: Float, half: Float): Brush {
        val kept = glowBrush
        if (kept != null && colour == glowColour && centre == glowCentre) return kept
        glowColour = colour
        glowCentre = centre
        return Brush.horizontalGradient(
            listOf(Color.Transparent, colour, Color.Transparent),
            startX = centre - half,
            endX = centre + half,
        ).also { glowBrush = it }
    }

    /** An eased curve that starts where the bars are clipped, so none pops in or out. */
    fun edges(width: Float, inset: Float): Brush {
        val kept = edgeBrush
        if (kept != null && width == edgeWidth && inset == edgeInset) return kept
        edgeWidth = width
        edgeInset = inset
        val from = inset / width
        val span = (1f - 2f * from) * 0.24f
        val ease = listOf(0f to 0f, 0.25f to 0.16f, 0.5f to 0.5f, 0.75f to 0.84f, 1f to 1f)
        val stops = ease.map { (at, a) -> (from + span * at) to Color.Black.copy(alpha = a) } +
            ease.asReversed().map { (at, a) -> (1f - from - span * at) to Color.Black.copy(alpha = a) }
        return Brush.horizontalGradient(colorStops = stops.toTypedArray()).also { edgeBrush = it }
    }
}

/** m:ss for the scrub preview. */
private fun formatScrub(ms: Float): String {
    val total = (ms / 1000f).toLong().coerceAtLeast(0L)
    return "%d:%02d".format(total / 60, total % 60)
}

/** Distance between bars and the bar's own width: thin and dense. */
private const val PITCH_DP = 12f
private const val SCRUB_GAIN = 1f
private const val BAR_DP = 8f
/** The longest the bar runs on by itself after a seek, and how close the player must be to take over again. */
private const val HOLD_NANOS = 1_200_000_000L
private const val ARRIVED_MS = 250f
