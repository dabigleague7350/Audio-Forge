package com.biasnil.audioforge.audio

import kotlinx.coroutines.async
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
        /** Which part of the sound each note belongs to most: 0 bass, 1 body (chords), 2 melody, 3 highs. */
        val band: IntArray = IntArray(0),
        /** 0..1 strength of each note in each of the four parts, [VOICES] arrays as long as [timesMs]. */
        val bands: Array<FloatArray> = emptyArray(),
        /** How long the sound of each note keeps going after it starts, in ms (0 when it dies away quickly). */
        val holdMs: IntArray = IntArray(0),
        /** True for notes added where the song plays on but no sound stands out (so no stretch is left empty). */
        val fill: BooleanArray = BooleanArray(0),
    ) {
        val size: Int get() = timesMs.size
    }

    /** The parts of the sound that are listened to on their own, so no single instrument takes over the bubbles. */
    const val VOICES = 4

    /** The notes that get a bubble, in order: when the sound is, and how strong (0.1..1) it is. */
    class Picked(
        val timesMs: LongArray,
        val strength: FloatArray,
        /** For each note: how long to hold it in ms, or 0 for a plain tap. Empty when there are no holds. */
        val holdMs: IntArray = IntArray(0),
        /** For each note: the part of the sound it came from (0 bass, 1 body, 2 melody, 3 highs). */
        val band: IntArray = IntArray(0),
    ) {
        fun hold(i: Int): Int = if (i < holdMs.size) holdMs[i] else 0
        fun band(i: Int): Int = if (i < band.size) band[i] else 2
    }

    private val cache = object : LinkedHashMap<String, Notes>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Notes>?): Boolean = size > 6
    }

    /** The cached notes of [uri], or null when it has not been analyzed yet. */
    fun cached(uri: String): Notes? = synchronized(cache) { cache[uri] }

    /** Forgets what is known of [uri] and listens to it again (the Analyse button). */
    suspend fun reanalyze(context: Context, uri: String): Notes? {
        synchronized(cache) { cache.remove(uri) }
        try { diskFile(context.applicationContext, uri).delete() } catch (_: Exception) { }
        return get(context, uri)
    }

    /** Analyses running right now, so two screens asking for the same song share one analysis. */
    private val inFlight = java.util.concurrent.ConcurrentHashMap<String, kotlinx.coroutines.Deferred<Notes?>>()
    private val analysisScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + AnalysisDispatcher)

    /**
     * Analyzes [uri] (once; later calls take the memory cache, then the copy saved on disk, so a song that was
     * listened to before opens instantly, even after the app was closed). Null for what cannot be decoded.
     * Leaving the screen does not throw the work away: it finishes in the background and is cached.
     */
    suspend fun get(context: Context, uri: String): Notes? {
        cached(uri)?.let { return it }
        val app = context.applicationContext
        val job = inFlight[uri] ?: run {
            val created = analysisScope.async(start = kotlinx.coroutines.CoroutineStart.LAZY) { analyse(app, uri) }
            val previous = inFlight.putIfAbsent(uri, created)
            if (previous == null) {
                created.invokeOnCompletion { inFlight.remove(uri) }
                created.start()
                created
            } else {
                created.cancel()
                previous
            }
        }
        return job.await()
    }

    private suspend fun analyse(app: Context, uri: String): Notes? {
        cached(uri)?.let { return it }
        val file = diskFile(app, uri)
        readDisk(file)?.let { saved ->
            synchronized(cache) { cache[uri] = saved }
            return saved
        }
        var found: Notes? = null
        try {
            val decoded = AudioDecoder.decodeMono(
                app, Uri.parse(uri),
                sampleRate = SR, startMs = 0, maxMs = AnalysisMath.MAX_ANALYZED_SECONDS * 1000L, lowPass = false,
            )
            if (decoded != null) {
                currentCoroutineContext().ensureActive()
                found = find(decoded.samples)
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.w(TAG, "Couldn't analyze $uri", e)
        }
        if (found == null) return null
        synchronized(cache) { cache[uri] = found }
        writeDisk(file, found)
        return found
    }

    // ---- The copy kept on disk (in the cache folder, so Android may clear it: then the song is listened to again). ----

    private const val DISK_VERSION = 7

    private fun diskFile(app: Context, uri: String): java.io.File =
        java.io.File(app.cacheDir, "notemap_v${DISK_VERSION}_${uri.hashCode().toUInt().toString(16)}_${uri.length}.bin")

    private fun writeDisk(file: java.io.File, n: Notes) {
        try {
            val tmp = java.io.File(file.path + ".tmp")
            java.io.DataOutputStream(java.io.BufferedOutputStream(tmp.outputStream())).use { d ->
                d.writeInt(DISK_VERSION)
                d.writeInt(n.timesMs.size); for (v in n.timesMs) d.writeLong(v)
                for (arr in listOf(n.lead, n.backing, n.grid, n.phrase)) { d.writeInt(arr.size); for (v in arr) d.writeFloat(v) }
                d.writeBoolean(n.bpm != null); d.writeDouble(n.bpm ?: 0.0)
                d.writeLong(n.durationMs)
                d.writeInt(n.band.size); for (v in n.band) d.writeInt(v)
                d.writeInt(n.bands.size); for (arr in n.bands) { d.writeInt(arr.size); for (v in arr) d.writeFloat(v) }
                d.writeInt(n.holdMs.size); for (v in n.holdMs) d.writeInt(v)
                d.writeInt(n.fill.size); for (v in n.fill) d.writeBoolean(v)
            }
            if (!tmp.renameTo(file)) tmp.delete()
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't save the notes", e)
        }
    }

    private fun readDisk(file: java.io.File): Notes? {
        if (!file.exists()) return null
        return try {
            java.io.DataInputStream(java.io.BufferedInputStream(file.inputStream())).use { d ->
                if (d.readInt() != DISK_VERSION) return null
                val times = LongArray(d.readInt()); for (i in times.indices) times[i] = d.readLong()
                fun floats(): FloatArray { val a = FloatArray(d.readInt()); for (i in a.indices) a[i] = d.readFloat(); return a }
                val lead = floats(); val backing = floats(); val grid = floats(); val phrase = floats()
                val hasBpm = d.readBoolean(); val bpmValue = d.readDouble()
                val duration = d.readLong()
                val band = IntArray(d.readInt()); for (i in band.indices) band[i] = d.readInt()
                val bandCount = d.readInt()
                val bands = Array(bandCount) { floats() }
                val hold = IntArray(d.readInt()); for (i in hold.indices) hold[i] = d.readInt()
                val fill = BooleanArray(d.readInt()); for (i in fill.indices) fill[i] = d.readBoolean()
                Notes(times, lead, backing, grid, phrase, if (hasBpm) bpmValue else null, duration, band, bands, hold, fill)
            }
        } catch (e: Exception) {
            try { file.delete() } catch (_: Exception) { }
            null
        }
    }

    /** One note while it is being found, before the arrays of [Notes] are made. */
    private class Raw(val frame: Int, val ms: Long, val bs: FloatArray, val fill: Boolean)

    /** Every note in [samples] (mono, [SR] Hz). Plain Kotlin, so it can run in JVM tests. */
    fun find(samples: FloatArray): Notes? {
        if (samples.size < SR * 5) return null
        val frames = (samples.size - FRAME) / HOP + 1
        if (frames < 100) return null

        // 1. Spectral flux per frame in five groups of bins, the loudness, the tonal body and the loudest melody bin.
        val fft = AnalysisMath.Fft(FRAME)
        val window = FloatArray(FRAME) { (0.5 - 0.5 * cos(2 * PI * it / FRAME)).toFloat() }
        val re = DoubleArray(FRAME)
        val im = DoubleArray(FRAME)
        var prev = FloatArray(BINS)
        var cur = FloatArray(BINS)
        val fBass = FloatArray(frames)
        val fLow = FloatArray(frames)
        val fMid = FloatArray(frames)
        val fAir = FloatArray(frames)
        val body = FloatArray(frames)
        val loud = FloatArray(frames)
        val pitch = IntArray(frames)
        for (f in 0 until frames) {
            val start = f * HOP
            var sq = 0.0
            for (i in 0 until FRAME) {
                val x = samples[start + i]
                sq += (x * x).toDouble()
                re[i] = (x * window[i]).toDouble()
                im[i] = 0.0
            }
            loud[f] = sqrt(sq / FRAME).toFloat()
            fft.transform(re, im)
            var bass = 0f
            var low = 0f
            var mid = 0f
            var air = 0f
            var tone = 0f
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
                        b < 23 -> bass += rise * 0.9f // 43 to 240 Hz: bass and kick
                        b < 71 -> low += rise // 250 to 760 Hz: the body of chords, low voices
                        b < 372 -> mid += rise // 760 Hz to 4 kHz: the tune, voices, leads
                        else -> air += rise * 0.6f // above 4 kHz: hats and snares
                    }
                }
                if (b in 8..186) tone += v // 86 Hz to 2 kHz: what a held note keeps going
                if (b in 23..186 && mag > domMag) { // 250 Hz to 2 kHz
                    domMag = mag
                    domBin = b
                }
            }
            fBass[f] = bass
            fLow[f] = low
            fMid[f] = mid
            fAir[f] = air
            body[f] = tone
            pitch[f] = domBin
            val swap = prev; prev = cur; cur = swap
        }

        // Each part is scaled against itself, so a quiet melody counts as much as a loud kick.
        val env = arrayOf(envNormalize(fBass), envNormalize(fLow), envNormalize(fMid), envNormalize(fAir))
        val smoothBody = smooth(body, 5)

        // 2. Peaks well above the local average (about +-0.5 s around them), found in each part on its own.
        val half = (500.0 / HOP_MS).toInt()
        val near = intArrayOf(
            (90.0 / HOP_MS).toInt().coerceAtLeast(1),
            (75.0 / HOP_MS).toInt().coerceAtLeast(1),
            (60.0 / HOP_MS).toInt().coerceAtLeast(1),
            (80.0 / HOP_MS).toInt().coerceAtLeast(1),
        )
        val floor = floatArrayOf(0.14f, 0.13f, 0.12f, 0.20f)
        val found = ArrayList<IntArray>() // frame, voice
        for (v in 0 until VOICES) {
            val e = env[v]
            val sum = DoubleArray(frames + 1)
            val sumSq = DoubleArray(frames + 1)
            for (i in 0 until frames) {
                sum[i + 1] = sum[i] + e[i]
                sumSq[i + 1] = sumSq[i] + e[i].toDouble() * e[i]
            }
            val nr = near[v]
            for (i in nr until frames - nr) {
                val a = max(0, i - half)
                val b = min(frames, i + half + 1)
                val n = (b - a).toDouble()
                val mean = (sum[b] - sum[a]) / n
                val variance = max(0.0, (sumSq[b] - sumSq[a]) / n - mean * mean)
                val threshold = mean + 0.9 * sqrt(variance) + floor[v]
                val value = e[i]
                if (value <= threshold) continue
                var isMax = true
                for (j in i - nr..i + nr) if (e[j] > value) { isMax = false; break }
                if (isMax) found.add(intArrayOf(i, v))
            }
        }
        if (found.size < 12) return null
        found.sortBy { it[0] }

        // Peaks of different parts that land together are one note; it keeps the strength of every part.
        val mergeFrames = (45.0 / HOP_MS).toInt().coerceAtLeast(1)
        val raws = ArrayList<Raw>(found.size)
        var k = 0
        while (k < found.size) {
            var end = k
            while (end + 1 < found.size && found[end + 1][0] - found[k][0] <= mergeFrames) end++
            var bestFrame = found[k][0]
            var bestValue = -1f
            for (m in k..end) {
                val value = env[found[m][1]][found[m][0]]
                if (value > bestValue) { bestValue = value; bestFrame = found[m][0] }
            }
            val tMs = (bestFrame * HOP + FRAME / 2) * 1000.0 / SR - 14.0
            if (tMs >= FIRST_NOTE_MS) raws.add(Raw(bestFrame, tMs.toLong(), strengthsAt(env, bestFrame, frames), false))
            k = end + 1
        }
        if (raws.size < 10) return null

        // 3. The tempo grid.
        val tempo = try { AnalysisMath.tempo(samples) } catch (e: Exception) { null }
        val bpm = tempo?.takeIf { it.confidence >= 0.15 }?.bpm
        val subMs = if (bpm != null) 60_000.0 / bpm / 2.0 else 0.0 // eighth notes
        val firstBeatMs = (tempo?.firstBeat ?: 0.0) * 1000.0

        // 4. Stretches where the song plays on but nothing stood out get notes too, so the game never goes
        // quiet while there is sound: first the small peaks there, else the beat grid, else an even pace.
        val sortedLoud = loud.copyOf().also { it.sort() }
        val loudRef = sortedLoud[((frames - 1) * 0.9f).toInt()]
        val silent = max(loudRef * 0.10f, 0.0015f)
        val beatMs = if (bpm != null) 60_000.0 / bpm else 520.0
        val fillGap = max(650.0, beatMs * 1.4)
        val anyEnv = FloatArray(frames) { f -> max(max(env[0][f], env[1][f]), max(env[2][f], env[3][f] * 0.8f)) }
        fun loudAt(ms: Double): Float = loud[((ms * SR / 1000.0 - FRAME / 2) / HOP).toInt().coerceIn(0, frames - 1)]
        val extra = ArrayList<Raw>()
        fun fillBetween(fromMs: Long, toMs: Long) {
            val lo = fromMs + 260L
            val hi = toMs - 260L
            if (hi - lo < 200L) return
            // Not silent: the sound must be there through most of the stretch.
            var audible = 0
            var probes = 0
            var t = lo
            while (t <= hi) { probes++; if (loudAt(t.toDouble()) > silent) audible++; t += 80L }
            if (probes == 0 || audible < probes * 0.6) return
            val spacing = max(330.0, fillGap * 0.5)
            val f0 = ((lo * SR / 1000.0 - FRAME / 2) / HOP).toInt().coerceIn(2, frames - 3)
            val f1 = ((hi * SR / 1000.0 - FRAME / 2) / HOP).toInt().coerceIn(2, frames - 3)
            val cands = ArrayList<Int>()
            for (f in f0..f1) {
                val v = anyEnv[f]
                if (v < 0.16f) continue
                var isMax = true
                for (j in f - 2..f + 2) if (anyEnv[j] > v) { isMax = false; break }
                if (isMax) cands.add(f)
            }
            cands.sortByDescending { anyEnv[it] }
            val used = ArrayList<Long>()
            fun frameMs(f: Int): Long = ((f * HOP + FRAME / 2) * 1000.0 / SR - 14.0).toLong()
            for (f in cands) {
                val ms = frameMs(f)
                if (used.any { abs(it - ms) < spacing }) continue
                used.add(ms)
                extra.add(Raw(f, ms, strengthsAt(env, f, frames), true))
            }
            // Still a long empty stretch (a pad, a held chord): an even pace on the beat grid.
            val points = ArrayList<Long>()
            points.add(fromMs)
            points.addAll(used.sorted())
            points.add(toMs)
            for (p in 0 until points.size - 1) {
                val a = points[p]
                val b = points[p + 1]
                if (b - a <= fillGap) continue
                val step = if (bpm != null) beatMs else 560.0
                var at = a + step
                while (at < b - 260.0) {
                    if (loudAt(at) > silent) {
                        val f = ((at * SR / 1000.0 - FRAME / 2) / HOP).toInt().coerceIn(2, frames - 3)
                        extra.add(Raw(f, at.toLong(), strengthsAt(env, f, frames), true))
                    }
                    at += step
                }
            }
        }
        for (i in 0 until raws.size - 1) {
            if (raws[i + 1].ms - raws[i].ms > fillGap) fillBetween(raws[i].ms, raws[i + 1].ms)
        }
        val firstMs = raws.first().ms
        if (firstMs > fillGap + FIRST_NOTE_MS) fillBetween(FIRST_NOTE_MS - 260L, firstMs)
        val lastMs = raws.last().ms
        val songMs = samples.size * 1000L / SR
        if (songMs - lastMs > fillGap + 1500L) fillBetween(lastMs, songMs - 1200L)

        val all = ArrayList<Raw>(raws.size + extra.size)
        all.addAll(raws)
        all.addAll(extra)
        all.sortBy { it.ms }

        // 5. What each note is: its grid position, whether it starts a phrase, its part and how long it keeps sounding.
        val n = all.size
        val times = LongArray(n)
        val lead = FloatArray(n)
        val back = FloatArray(n)
        val grid = FloatArray(n)
        val phrase = FloatArray(n)
        val band = IntArray(n)
        val holds = IntArray(n)
        val fills = BooleanArray(n)
        val bandStrength = Array(VOICES) { FloatArray(n) }
        var lastTime = -10_000.0
        var lastPitch = 0
        for (i in 0 until n) {
            val raw = all[i]
            val tMs = raw.ms.toDouble()
            times[i] = raw.ms
            fills[i] = raw.fill
            var top = 0
            for (v in 0 until VOICES) {
                bandStrength[v][i] = raw.bs[v]
                if (raw.bs[v] > raw.bs[top]) top = v
            }
            band[i] = top
            lead[i] = max(raw.bs[1], raw.bs[2])
            back[i] = max(raw.bs[0], raw.bs[3] * 0.8f)
            grid[i] = if (subMs > 0) {
                val off = ((tMs - firstBeatMs) % subMs + subMs) % subMs
                val d = min(off, subMs - off)
                (1.0 - d / 70.0).coerceIn(0.0, 1.0).toFloat()
            } else 0.5f
            val pitchNow = pitch[raw.frame]
            if (raw.fill) {
                phrase[i] = 0.1f
            } else {
                val gap = ((tMs - lastTime) / 450.0).coerceIn(0.0, 1.0)
                val newPitch = if (lastPitch != 0 && pitchNow != 0 && abs(pitchNow - lastPitch) >= 2) 1.0 else 0.0
                phrase[i] = (0.55 * gap + 0.45 * newPitch).toFloat()
                lastTime = tMs
            }
            if (pitchNow != 0) lastPitch = pitchNow
            // Held notes: the tonal body stays near its level for a while after the attack.
            val f0 = raw.frame
            var ref = 0f
            for (j in f0..min(frames - 1, f0 + 3)) ref = max(ref, smoothBody[j])
            val loudRefNote = loud[min(frames - 1, f0 + 2)]
            var j = min(frames - 1, f0 + 4)
            val limit = min(frames - 1, f0 + (3000.0 / HOP_MS).toInt())
            while (j < limit && smoothBody[j] >= ref * 0.86f && loud[j] >= loudRefNote * 0.45f) j++
            val heldMs = ((j - f0) * HOP_MS).toInt()
            holds[i] = if (heldMs >= 600) heldMs else 0
        }

        return Notes(
            timesMs = times,
            lead = normalize(lead),
            backing = normalize(back),
            grid = grid,
            phrase = phrase,
            bpm = bpm,
            durationMs = (samples.size * 1000L) / SR,
            band = band,
            bands = bandStrength,
            holdMs = holds,
            fill = fills,
        )
    }

    /** The strength of every part around [frame] (+-2 frames, the loudest), 0..1. */
    private fun strengthsAt(env: Array<FloatArray>, frame: Int, frames: Int): FloatArray =
        FloatArray(VOICES) { v ->
            var m = 0f
            for (j in max(0, frame - 2)..min(frames - 1, frame + 2)) m = max(m, env[v][j])
            m.coerceIn(0f, 1f)
        }

    /** Scales one part to about 0..1: against its own 95th percentile, but never against nearly nothing. */
    private fun envNormalize(values: FloatArray): FloatArray {
        val sorted = values.copyOf().also { it.sort() }
        val p95 = sorted[((sorted.size - 1) * 0.95f).toInt()]
        val top = max(max(p95, sorted[sorted.size - 1] * 0.15f), 0.001f)
        return FloatArray(values.size) { values[it] / top }
    }

    /** A moving average over [width] frames. */
    private fun smooth(values: FloatArray, width: Int): FloatArray {
        val out = FloatArray(values.size)
        val half = width / 2
        for (i in values.indices) {
            var sum = 0f
            var count = 0
            for (j in max(0, i - half)..min(values.size - 1, i + half)) { sum += values[j]; count++ }
            out[i] = sum / count
        }
        return out
    }

    /** Scales to 0..1 against the 95th percentile, so one huge hit does not flatten everything else. */
    private fun normalize(values: FloatArray): FloatArray {
        val sorted = values.copyOf().also { it.sort() }
        val top = sorted[((sorted.size - 1) * 0.95f).toInt()].coerceAtLeast(0.001f)
        return FloatArray(values.size) { (values[it] / top).coerceIn(0f, 1f) }
    }

    /** How much each of the four parts counts for each source: 0 melody, 1 rhythm, 2 mix of everything. */
    private val VOICE_WEIGHTS = arrayOf(
        floatArrayOf(0.15f, 0.85f, 1.00f, 0.25f),
        floatArrayOf(1.00f, 0.25f, 0.25f, 0.90f),
        floatArrayOf(0.95f, 0.90f, 1.00f, 0.70f),
        // 3 Everything: every part counts in full.
        floatArrayOf(1.00f, 1.00f, 1.00f, 1.00f),
    )

    /** The least time between two notes of the same part (the bass is thinned the most, the melody the least). */
    private val VOICE_GAP_MS = intArrayOf(360, 300, 210, 460)

    /** No two notes of any part closer than this: the same sound found twice. */
    private const val GLOBAL_GAP_MS = 140L

    /**
     * The notes that get a bubble. [focus] 0 melody, 1 rhythm (bass and highs), 2 a mix of everything.
     * Every part of the sound (bass, body, melody, highs) picks its own catchy notes against its own scale, so no
     * single instrument takes over; the parts are then put together. Notes added for the stretches where the song
     * plays on without any peak ([Notes.fill]) are always kept, so the bubbles do not stop while there is sound.
     * Long notes become holds (see [Picked.holdMs]). The difficulty does not thin the notes out.
     */
    fun pick(notes: Notes, focus: Int): Picked = pickPart(notes, focus.coerceIn(0, 3), 1, 0)

    /** How many notes get a bubble: 0 sparse, 1 normal, 2 dense (set from the game settings). */
    @Volatile
    var density = 1

    /** Shrinks or stretches the least time between notes: sparse thins them, dense and Everything let more through. */
    private fun gapScale(focus: Int): Float {
        val d = when (density.coerceIn(0, 3)) { 0 -> 1.35f; 2 -> 0.72f; 3 -> 0f; else -> 1f }
        return if (focus == 3) d * 0.7f else d
    }

    private fun pickPart(notes: Notes, focus: Int, fillMod: Int, fillRem: Int): Picked {
        val n = notes.size
        if (notes.bands.size < VOICES) return pickLegacy(notes, focus)
        // "Every": every tune gets its bubble, whatever the focus.
        if (density >= 3) return pickEvery(notes) { true }
        val w = VOICE_WEIGHTS[focus]
        val score = FloatArray(n)
        for (v in 0 until VOICES) {
            if (w[v] < 0.3f) continue
            val catchy = FloatArray(n) { i ->
                if (notes.fill[i]) 0f
                else notes.bands[v][i] * w[v] * (0.55f + 0.25f * notes.grid[i] + 0.20f * notes.phrase[i])
            }
            for (i in chooseIdx(notes.timesMs, catchy, (VOICE_GAP_MS[v] * gapScale(focus)).toInt(), if (focus == 3) 0.05f else 0.10f)) score[i] = max(score[i], catchy[i])
        }
        for (i in 0 until n) if (notes.fill[i] && i % fillMod == fillRem) score[i] = 0.12f
        val idx = ArrayList<Int>()
        for (i in 0 until n) if (score[i] > 0f) idx.add(i)
        // Two notes closer than the global gap are the same sound: the stronger stays.
        val kept = ArrayList<Int>()
        val globalGap = if (density >= 3) 0L else GLOBAL_GAP_MS
        for (i in idx) {
            val last = kept.lastOrNull()
            if (last != null && notes.timesMs[i] - notes.timesMs[last] < globalGap) {
                if (score[i] > score[last]) { kept.removeAt(kept.size - 1); kept.add(i) }
            } else kept.add(i)
        }
        var best = 0.001f
        for (i in kept) if (!notes.fill[i]) best = max(best, score[i])
        val times = LongArray(kept.size) { notes.timesMs[kept[it]] }
        val strength = FloatArray(kept.size) { m ->
            val i = kept[m]
            if (notes.fill[i]) 0.3f else (score[i] / best).coerceIn(0.1f, 1f)
        }
        val bandOut = IntArray(kept.size) { notes.band[kept[it]] }
        // Holds: a long note that is not cut short by a strong one. Weaker notes inside it are covered by it.
        val holds = IntArray(kept.size)
        val drop = BooleanArray(kept.size)
        var lastHoldEnd = -10_000L
        for (m in kept.indices) {
            if (drop[m]) continue
            val raw = if (notes.holdMs.isNotEmpty()) notes.holdMs[kept[m]] else 0
            val t = times[m]
            if (raw < 600 || strength[m] < 0.3f || t < lastHoldEnd + 900L) continue
            var limit = t + raw
            for (q in m + 1 until kept.size) {
                if (times[q] > t + raw) break
                if (strength[q] >= 0.75f) { limit = times[q] - 160L; break }
            }
            val len = (limit - t).toInt().coerceAtMost(raw)
            if (len < 600) continue
            holds[m] = len
            lastHoldEnd = t + len
            for (q in m + 1 until kept.size) {
                if (times[q] >= t + len) break
                if (times[q] > t + 200L) drop[q] = true
            }
        }
        val keepIdx = kept.indices.filter { !drop[it] }
        return Picked(
            timesMs = LongArray(keepIdx.size) { times[keepIdx[it]] },
            strength = FloatArray(keepIdx.size) { strength[keepIdx[it]] },
            holdMs = IntArray(keepIdx.size) { holds[keepIdx[it]] },
            band = IntArray(keepIdx.size) { bandOut[keepIdx[it]] },
        )
    }

    /** Detections closer than this are the same hit heard twice, not two tunes. */
    private const val SAME_HIT_MS = 45L

    /**
     * The "Every" density: one bubble for every detected tune, none thinned out and none hidden under a hold. A long
     * note still becomes a hold, but one that ends just before the next note starts, so every note after it shows.
     * [use] picks which notes take part (landscape splits them between the two playfields).
     */
    private fun pickEvery(notes: Notes, use: (Int) -> Boolean): Picked {
        val n = notes.size
        val score = FloatArray(n) { i ->
            if (notes.fill.getOrElse(i) { false }) {
                0.2f
            } else {
                var s = 0f
                for (v in 0 until VOICES) s = max(s, notes.bands[v][i])
                max(0.1f, s)
            }
        }
        val kept = ArrayList<Int>()
        for (i in 0 until n) {
            if (!use(i)) continue
            val last = kept.lastOrNull()
            if (last != null && notes.timesMs[i] - notes.timesMs[last] < SAME_HIT_MS) {
                if (score[i] > score[last]) kept[kept.size - 1] = i
            } else kept.add(i)
        }
        var best = 0.001f
        for (i in kept) if (!notes.fill.getOrElse(i) { false }) best = max(best, score[i])
        val holds = IntArray(kept.size)
        for (m in kept.indices) {
            val i = kept[m]
            val raw = notes.holdMs.getOrElse(i) { 0 }
            if (notes.fill.getOrElse(i) { false } || raw < 600) continue
            val next = if (m + 1 < kept.size) notes.timesMs[kept[m + 1]] else Long.MAX_VALUE
            val room = next - notes.timesMs[i] - 120L
            val len = min(raw.toLong(), room).toInt()
            if (len >= 450) holds[m] = len
        }
        return Picked(
            timesMs = LongArray(kept.size) { notes.timesMs[kept[it]] },
            strength = FloatArray(kept.size) { (score[kept[it]] / best).coerceIn(0.1f, 1f) },
            holdMs = holds,
            band = IntArray(kept.size) { notes.band.getOrElse(kept[it]) { 2 } },
        )
    }

    /** Notes made without the parts (cannot happen with notes from [find]): the old lead / backing mix. */
    private fun pickLegacy(notes: Notes, focus: Int): Picked {
        val n = notes.size
        val catchy = FloatArray(n) { i ->
            val base = when (focus) {
                1 -> notes.backing[i] + notes.lead[i] * 0.15f
                2, 3 -> (notes.lead[i] + notes.backing[i]) * 0.85f
                else -> notes.lead[i] + notes.backing[i] * 0.15f
            }
            base * (0.55f + 0.25f * notes.grid[i] + 0.20f * notes.phrase[i])
        }
        return choose(notes, catchy, if (density >= 3) 0 else MIN_GAP_MS)
    }

    /** Indices of the catchiest notes (score above [minCatchy]), none closer than [gapMs] to a better one. */
    private fun chooseIdx(times: LongArray, catchy: FloatArray, gapMs: Int, minCatchy: Float): List<Int> {
        val n = times.size
        if (n == 0) return emptyList()
        val order = (0 until n).sortedByDescending { catchy[it] }
        val taken = BooleanArray((times[n - 1] / 10 + 2).toInt())
        val reach = gapMs / 10
        val chosen = ArrayList<Int>()
        for (i in order) {
            if (catchy[i] < minCatchy) break // sorted: everything after is weaker still
            val slot = (times[i] / 10).toInt()
            var free = true
            for (s in max(0, slot - reach)..min(taken.size - 1, slot + reach)) if (taken[s]) { free = false; break }
            if (!free) continue
            taken[slot] = true
            chosen.add(i)
        }
        chosen.sort()
        return chosen
    }

    /** Keeps the catchiest notes (those with a score above zero), none closer than [gapMs] to a better one. */
    private fun choose(notes: Notes, catchy: FloatArray, gapMs: Int): Picked {
        val chosen = chooseIdx(notes.timesMs, catchy, gapMs, MIN_CATCHY)
        var best = 0.001f
        for (i in chosen) best = max(best, catchy[i])
        return Picked(
            timesMs = LongArray(chosen.size) { notes.timesMs[chosen[it]] },
            strength = FloatArray(chosen.size) { (catchy[chosen[it]] / best).coerceIn(0.1f, 1f) },
        )
    }

    /**
     * Landscape: two playfields, each with its own tune. The left plays the melody (and the body of the chords),
     * the right the rhythm (bass and highs); the notes added for quiet stretches alternate between the two.
     */
    fun pickSides(notes: Notes): Pair<Picked, Picked> {
        // "Every" must not give both sides the same notes: the melody voices go left, rhythm voices right.
        if (density >= 3 && notes.bands.size >= VOICES) {
            val melody = { i: Int -> notes.band.getOrElse(i) { 2 }.let { it == 1 || it == 2 } }
            return pickEvery(notes, melody) to pickEvery(notes) { !melody(it) }
        }
        return pickPart(notes, 0, 2, 0) to pickPart(notes, 1, 2, 1)
    }

    private const val MIN_GAP_MS = 95
    private const val MIN_CATCHY = 0.03f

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
