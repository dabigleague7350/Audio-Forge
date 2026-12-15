package com.biasnil.audioforge.audio

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln1p
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Beat Bubbles' score: the song is listened to *before* the game (decoded on the phone, no network) and
 * every note is found with its time, so the bubbles can be planned ahead and the ring closes exactly on
 * the sound while the song plays normally, never silenced.
 *
 * Finding the catchy notes:
 *  1. A spectral-flux onset (how much new sound arrives) is measured separately for the melody range
 *     (about 250 Hz to 4 kHz) and for the backing (bass and high percussion).
 *  2. Peaks well above the song's local average are notes.
 *  3. Each note is scored by how strong it is, how close it sits to the beat grid (the tempo is found with
 *     [AnalysisMath.tempo]), and whether it starts a phrase (after a pause, or on a new pitch). Strong,
 *     on-the-grid phrase starts are what the ear remembers: those are the ones that get a bubble.
 *  4. [pick] then keeps the best notes for the chosen difficulty and keeps a minimum gap between them.
 */
object NoteMap {
    private const val TAG = "NoteMap"
    private const val SR = AnalysisMath.SAMPLE_RATE
    private const val FRAME = 1024
    private const val HOP = 256
    private const val BINS = FRAME / 2
    private const val HOP_MS = HOP * 1000.0 / SR

    /** Notes before this are dropped: a bubble needs its ring's time before the sound. */
    private const val FIRST_NOTE_MS = 900L

    /** All notes found in a song, before any difficulty is applied. The arrays are as long as [timesMs]. */
    class Notes(
        val timesMs: LongArray,
        /** 0..1 strength in the melody range. */
        val lead: FloatArray,
        /** 0..1 strength in bass and high percussion. */
        val backing: FloatArray,
        /** 0..1: how close to a beat of the tempo grid (0.5 when the song has no clear tempo). */
        val grid: FloatArray,
        /** 0..1: starts a phrase (after a pause or on a new pitch). */
        val phrase: FloatArray,
        /** The song's tempo when it has a clear one (a rhythm game's BPM), else null. */
        val bpm: Double? = null,
        /** How much of the song was analysed, in ms. */
        val durationMs: Long = 0L,
    ) {
        val size: Int get() = timesMs.size
    }

    /** The notes that get a bubble, in order: when the sound is, and how strong (0.1..1) it is. */
    class Picked(val timesMs: LongArray, val strength: FloatArray)

    private val cache = object : LinkedHashMap<String, Notes>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Notes>?): Boolean = size > 6
    }

    /** The cached notes of [uri], or null when it has not been analyzed yet. */
    fun cached(uri: String): Notes? = synchronized(cache) { cache[uri] }

    /** Forgets what is known of [uri] and listens to it again (the Analyse button). */
    suspend fun reanalyze(context: Context, uri: String): Notes? {
        synchronized(cache) { cache.remove(uri) }
        return get(context, uri)
    }

    /** Analyzes [uri] (once; later calls take the cache). Null for what cannot be decoded (a radio stream, say). */
    suspend fun get(context: Context, uri: String): Notes? {
        cached(uri)?.let { return it }
        val found = withContext(AnalysisDispatcher) {
            try {
                val decoded = AudioDecoder.decodeMono(
                    context.applicationContext, Uri.parse(uri),
                    sampleRate = SR, startMs = 0, maxMs = AnalysisMath.MAX_ANALYZED_SECONDS * 1000L, lowPass = false,
                ) ?: return@withContext null
                currentCoroutineContext().ensureActive()
                find(decoded.samples)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.w(TAG, "Couldn't analyze $uri", e)
                null
            }
        } ?: return null
        synchronized(cache) { cache[uri] = found }
        return found
    }

    /** Every note in [samples] (mono, [SR] Hz). Plain Kotlin, so it can run in JVM tests. */
    fun find(samples: FloatArray): Notes? {
        if (samples.size < SR * 5) return null
        val frames = (samples.size - FRAME) / HOP + 1
        if (frames < 100) return null

        // 1. Spectral flux per frame, split in melody and backing, and the loudest melody bin (the "pitch").
        val fft = AnalysisMath.Fft(FRAME)
        val window = FloatArray(FRAME) { (0.5 - 0.5 * cos(2 * PI * it / FRAME)).toFloat() }
        val re = DoubleArray(FRAME)
        val im = DoubleArray(FRAME)
        var prev = FloatArray(BINS)
        var cur = FloatArray(BINS)
        val leadEnv = FloatArray(frames)
        val backEnv = FloatArray(frames)
        val pitch = IntArray(frames)
        for (f in 0 until frames) {
            val start = f * HOP
            for (i in 0 until FRAME) {
                re[i] = (samples[start + i] * window[i]).toDouble()
                im[i] = 0.0
            }
            fft.transform(re, im)
            var lead = 0f
            var back = 0f
            var domMag = 0f
            var domBin = 0
            for (b in 1 until BINS) {
                val mag = sqrt(re[b] * re[b] + im[b] * im[b]).toFloat()
                val v = ln1p(100f * mag)
                cur[b] = v
                if (f > 0) {
                    val rise = max(0f, v - prev[b])
                    when {
                        b < 4 -> {}
                        b < 23 -> back += rise * 0.9f // 43 to 240 Hz: bass and kick
                        b < 372 -> lead += rise // 250 Hz to 4 kHz: the tune
                        else -> back += rise * 0.6f // above 4 kHz: hats and snares
                    }
                }
                if (b in 23..186 && mag > domMag) { // 250 Hz to 2 kHz
                    domMag = mag
                    domBin = b
                }
            }
            leadEnv[f] = lead
            backEnv[f] = back
            pitch[f] = domBin
            val swap = prev; prev = cur; cur = swap
        }

        // 2. Peaks well above the local average (about +-0.5 s around them) are notes.
        val total = FloatArray(frames) { leadEnv[it] + backEnv[it] }
        val sum = DoubleArray(frames + 1)
        val sumSq = DoubleArray(frames + 1)
        for (i in 0 until frames) {
            sum[i + 1] = sum[i] + total[i]
            sumSq[i + 1] = sumSq[i] + total[i].toDouble() * total[i]
        }
        val half = (500.0 / HOP_MS).toInt()
        val near = (70.0 / HOP_MS).toInt().coerceAtLeast(1)
        val peaks = ArrayList<Int>()
        for (i in near until frames - near) {
            val a = max(0, i - half)
            val b = min(frames, i + half + 1)
            val n = (b - a).toDouble()
            val mean = (sum[b] - sum[a]) / n
            val variance = max(0.0, (sumSq[b] - sumSq[a]) / n - mean * mean)
            val threshold = mean + 1.0 * sqrt(variance) + 0.25
            val v = total[i]
            if (v <= threshold) continue
            var isMax = true
            for (j in i - near..i + near) if (total[j] > v) { isMax = false; break }
            if (isMax && (peaks.isEmpty() || i - peaks.last() > near / 2)) peaks.add(i)
        }
        if (peaks.size < 12) return null

        // 3. The tempo grid and what each note is.
        val tempo = try { AnalysisMath.tempo(samples) } catch (e: Exception) { null }
        val bpm = tempo?.takeIf { it.confidence >= 0.15 }?.bpm
        val subMs = if (bpm != null) 60_000.0 / bpm / 2.0 else 0.0 // eighth notes
        val firstBeatMs = (tempo?.firstBeat ?: 0.0) * 1000.0

        val times = ArrayList<Long>(peaks.size)
        val lead = ArrayList<Float>(peaks.size)
        val back = ArrayList<Float>(peaks.size)
        val grid = ArrayList<Float>(peaks.size)
        val phrase = ArrayList<Float>(peaks.size)
        var lastTime = -10_000.0
        var lastPitch = 0
        for (i in peaks) {
            // The flux peaks as the window fills with the attack; the sound itself began a little earlier.
            val tMs = (i * HOP + FRAME / 2) * 1000.0 / SR - 14.0
            if (tMs < FIRST_NOTE_MS) continue
            var l = 0f
            var bk = 0f
            for (j in max(0, i - 2)..min(frames - 1, i + 2)) {
                l = max(l, leadEnv[j])
                bk = max(bk, backEnv[j])
            }
            val g = if (subMs > 0) {
                val off = ((tMs - firstBeatMs) % subMs + subMs) % subMs
                val d = min(off, subMs - off)
                (1.0 - d / 70.0).coerceIn(0.0, 1.0).toFloat()
            } else 0.5f
            val gap = ((tMs - lastTime) / 450.0).coerceIn(0.0, 1.0)
            val pitchNow = pitch[i]
            val newPitch = if (lastPitch != 0 && pitchNow != 0 && abs(pitchNow - lastPitch) >= 2) 1.0 else 0.0
            times.add(tMs.toLong())
            lead.add(l)
            back.add(bk)
            grid.add(g)
            phrase.add((0.55 * gap + 0.45 * newPitch).toFloat())
            lastTime = tMs
            if (pitchNow != 0) lastPitch = pitchNow
        }
        if (times.size < 10) return null

        return Notes(
            timesMs = times.toLongArray(),
            lead = normalize(lead.toFloatArray()),
            backing = normalize(back.toFloatArray()),
            grid = grid.toFloatArray(),
            phrase = phrase.toFloatArray(),
            bpm = bpm,
            durationMs = (samples.size * 1000L) / SR,
        )
    }

    /** Scales to 0..1 against the 95th percentile, so one huge hit does not flatten everything else. */
    private fun normalize(values: FloatArray): FloatArray {
        val sorted = values.copyOf().also { it.sort() }
        val top = sorted[((sorted.size - 1) * 0.95f).toInt()].coerceAtLeast(0.001f)
        return FloatArray(values.size) { (values[it] / top).coerceIn(0f, 1f) }
    }

    /**
     * The notes that get a bubble: every catchy note there is. The difficulty does not thin them out (it only
     * changes how big and how unpredictable the bubbles are). [focus] 0 lead / 1 backing / 2 both. Notes are
     * ranked by how catchy they are; a note is dropped only when it is very weak, or when it sits closer than
     * [MIN_GAP_MS] to a catchier one (the same sound found twice).
     */
    fun pick(notes: Notes, focus: Int): Picked {
        val n = notes.size
        val catchy = FloatArray(n)
        for (i in 0 until n) {
            val base = when (focus) {
                1 -> notes.backing[i] + notes.lead[i] * 0.15f
                2 -> (notes.lead[i] + notes.backing[i]) * 0.85f
                else -> notes.lead[i] + notes.backing[i] * 0.15f
            }
            catchy[i] = base * (0.55f + 0.25f * notes.grid[i] + 0.20f * notes.phrase[i])
        }
        return choose(notes, catchy, MIN_GAP_MS)
    }

    /** Keeps the catchiest notes (those with a score above zero), none closer than [gapMs] to a better one. */
    private fun choose(notes: Notes, catchy: FloatArray, gapMs: Int): Picked {
        val n = notes.size
        val order = (0 until n).sortedByDescending { catchy[it] }
        val lastMs = notes.timesMs[n - 1]
        val taken = BooleanArray((lastMs / 10 + 2).toInt())
        val reach = gapMs / 10
        val chosen = ArrayList<Int>()
        for (i in order) {
            if (catchy[i] < MIN_CATCHY) break // sorted: everything after is weaker still
            val slot = (notes.timesMs[i] / 10).toInt()
            var free = true
            for (s in max(0, slot - reach)..min(taken.size - 1, slot + reach)) if (taken[s]) { free = false; break }
            if (!free) continue
            taken[slot] = true
            chosen.add(i)
        }
        chosen.sortBy { notes.timesMs[it] }
        var best = 0.001f
        for (i in chosen) best = max(best, catchy[i])
        return Picked(
            timesMs = LongArray(chosen.size) { notes.timesMs[chosen[it]] },
            strength = FloatArray(chosen.size) { (catchy[chosen[it]] / best).coerceIn(0.1f, 1f) },
        )
    }

    /**
     * Landscape has two equally important playfields. First choose the song's strongest onsets as a whole,
     * then distribute them across both halves. The stronger frequency band gets a gentle preference, but a
     * run of melody-only events can never leave the right screen empty (or vice versa).
     */
    fun pickSides(notes: Notes): Pair<Picked, Picked> {
        val n = notes.size
        if (n == 0) return Picked(LongArray(0), FloatArray(0)) to Picked(LongArray(0), FloatArray(0))
        val combined = FloatArray(n) { i ->
            val lead = notes.lead[i]
            val backing = notes.backing[i]
            val base = lead + backing * 0.9f
            base * (0.55f + 0.25f * notes.grid[i] + 0.20f * notes.phrase[i])
        }
        val chosen = choose(notes, combined, 110)
        val leftTimes = ArrayList<Long>()
        val leftStrength = ArrayList<Float>()
        val rightTimes = ArrayList<Long>()
        val rightStrength = ArrayList<Float>()
        for (i in chosen.timesMs.indices) {
            val at = chosen.timesMs[i]
            val original = notes.timesMs.binarySearch(at).let { if (it >= 0) it else (-it - 1).coerceIn(0, n - 1) }
            val preferLeft = notes.lead[original] >= notes.backing[original]
            // Balance first; when counts are tied, use the stronger band as the tie-breaker.
            val toLeft = when {
                leftTimes.size < rightTimes.size -> true
                rightTimes.size < leftTimes.size -> false
                else -> preferLeft
            }
            if (toLeft) {
                leftTimes += at
                leftStrength += chosen.strength[i]
            } else {
                rightTimes += at
                rightStrength += chosen.strength[i]
            }
        }
        return Picked(leftTimes.toLongArray(), leftStrength.toFloatArray()) to
            Picked(rightTimes.toLongArray(), rightStrength.toFloatArray())
    }

    private const val MIN_GAP_MS = 130
    private const val MIN_CATCHY = 0.04f

    /** Index of the first note at or after [ms] in the sorted [times]. */
    fun firstAtOrAfter(times: LongArray, ms: Long): Int {
        var lo = 0
        var hi = times.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (times[mid] < ms) lo = mid + 1 else hi = mid
        }
        return lo
    }
}
