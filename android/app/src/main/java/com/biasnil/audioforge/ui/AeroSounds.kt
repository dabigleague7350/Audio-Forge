package com.biasnil.audioforge.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Soft, glassy interface sounds in the spirit of the Frutiger Aero era: little water-drop
 * bells, airy chimes and bubble "bloops". Nothing is bundled: each sound is synthesised
 * once on a background thread, kept as a tiny WAV in the cache folder and played through
 * a SoundPool, so they cost no download size, play instantly and never take audio focus
 * away from the music. They play on the media volume (the same slider as the music, not the
 * notification one), also while a song is playing, and Settings can switch them all off.
 */
object AeroSounds {
    enum class Kind { PageOpen, PageClose, AlbumOpen, AlbumClose, SheetOpen, SheetClose, Tab, Pop, Tap }

    @Volatile
    var enabled: Boolean = true

    private var pool: SoundPool? = null
    private val ids = ConcurrentHashMap<Kind, Int>()
    private val loaded = ConcurrentHashMap.newKeySet<Int>()

    /** Starts building and loading the sounds (once). Cheap to call again. */
    fun init(context: Context) {
        if (pool != null) return
        val cacheDir = context.applicationContext.cacheDir
        val p = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    // USAGE_GAME is on the media volume, and unlike USAGE_MEDIA a SoundPool
                    // using it never asks for audio focus, so the music is not interrupted.
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
        pool = p
        p.setOnLoadCompleteListener { _, id, status -> if (status == 0) loaded.add(id) }
        Thread {
            for (kind in Kind.entries) {
                try {
                    val file = File(cacheDir, "aero_${kind.name}_${when (kind) { Kind.Pop -> "v3"; Kind.Tab -> "v2"; else -> "v1" }}.wav")
                    if (!file.exists()) file.writeBytes(wav(synth(kind)))
                    ids[kind] = p.load(file.absolutePath, 1)
                } catch (_: Exception) {
                    // A sound that can't be built is simply silent.
                }
            }
        }.start()
    }

    fun play(kind: Kind) {
        if (!enabled) return
        val id = ids[kind] ?: return
        if (id !in loaded) return
        pool?.play(id, 1f, 1f, 1, 0, 1f)
    }

    private const val RATE = 22050

    private fun synth(kind: Kind): ShortArray = when (kind) {
        // Two glass notes going up / down: a window sliding in and out.
        Kind.PageOpen -> chime(listOf(659.3, 987.8), step = 0.07, tail = 0.30, gain = 0.40)
        Kind.PageClose -> chime(listOf(987.8, 659.3), step = 0.06, tail = 0.24, gain = 0.32)
        // An album is a little richer: a three note arpeggio.
        Kind.AlbumOpen -> chime(listOf(523.3, 659.3, 784.0), step = 0.06, tail = 0.38, gain = 0.40)
        Kind.AlbumClose -> chime(listOf(784.0, 587.3, 440.0), step = 0.06, tail = 0.32, gain = 0.32)
        // Now Playing is the big one: a sparkling run up, and a soft fall back down.
        Kind.SheetOpen -> chime(listOf(523.3, 659.3, 784.0, 1046.5), step = 0.07, tail = 0.55, gain = 0.42)
        Kind.SheetClose -> chime(listOf(1046.5, 784.0, 523.3), step = 0.06, tail = 0.40, gain = 0.32)
        Kind.Tab -> swish()
        Kind.Tap -> tick(1500.0, 0.26)
        Kind.Pop -> bloop()
    }

    /** Bell-like notes: a sine plus two inharmonic partials, a fast attack, an exponential decay and a soft echo. */
    private fun chime(notes: List<Double>, step: Double, tail: Double, gain: Double): ShortArray {
        val seconds = (notes.size - 1) * step + tail
        val out = DoubleArray((seconds * RATE).toInt() + RATE / 5)
        notes.forEachIndexed { index, freq ->
            val start = (index * step * RATE).toInt()
            val length = ((tail + 0.1) * RATE).toInt()
            for (i in 0 until length) {
                val idx = start + i
                if (idx >= out.size) break
                val t = i.toDouble() / RATE
                val attack = (t / 0.004).coerceAtMost(1.0)
                val env = attack * exp(-t * 9.0)
                val wave = sin(2 * PI * freq * t) +
                    0.35 * sin(2 * PI * freq * 2.76 * t) * exp(-t * 6.0) +
                    0.18 * sin(2 * PI * freq * 5.4 * t) * exp(-t * 14.0)
                out[idx] += wave * env
            }
        }
        return finish(withEcho(out), gain)
    }

    /** A tiny glass "tick". */
    private fun tick(freq: Double, gain: Double): ShortArray {
        val out = DoubleArray((0.07 * RATE).toInt())
        for (i in out.indices) {
            val t = i.toDouble() / RATE
            out[i] = (sin(2 * PI * freq * t) + 0.5 * sin(2 * PI * freq * 1.5 * t)) * exp(-t * 90.0)
        }
        return finish(out, gain)
    }

    /**
     * The tab sound: a soft glassy "swish" (air sliding past, a band that sweeps upward) that
     * lands on one warm bell note.
     */
    private fun swish(): ShortArray {
        val out = DoubleArray((0.26 * RATE).toInt())
        val random = java.util.Random(5)
        var low = 0.0
        var band = 0.0
        for (i in out.indices) {
            val t = i.toDouble() / RATE
            val sweep = (t / 0.10).coerceAtMost(1.0)
            // Noise through a low-pass whose cut-off rises with the sweep, minus a slower copy of itself.
            val a = 0.05 + 0.30 * sweep
            low += a * (random.nextGaussian() - low)
            band += 0.04 * (low - band)
            val air = (low - band) * sin(PI * sweep.coerceAtMost(1.0)) * exp(-t * 14.0)
            val bell = if (t >= 0.07) {
                val u = t - 0.07
                (sin(2 * PI * 1318.5 * u) + 0.30 * sin(2 * PI * 1318.5 * 2.76 * u) * exp(-u * 10.0)) * exp(-u * 16.0)
            } else 0.0
            out[i] = 1.6 * air + 0.9 * bell
        }
        return finish(withEcho(out), 0.34)
    }

    /**
     * A bubble popping: a dry, soft "pop" (a very short low-passed burst of air), the water
     * snapping shut under it as one quick falling thump, and a tiny wet tick after.
     */
    private fun bloop(): ShortArray {
        val out = DoubleArray((0.14 * RATE).toInt())
        val random = java.util.Random(23)
        var phase = 0.0
        var low = 0.0
        for (i in out.indices) {
            val t = i.toDouble() / RATE
            low += (0.55 * exp(-t * 55.0) + 0.04) * (random.nextGaussian() - low)
            val burst = low * exp(-t * 150.0)
            val freq = 140.0 + 520.0 * exp(-t * 70.0)
            phase += 2 * PI * freq / RATE
            val thump = sin(phase) * exp(-t * 38.0)
            val tick = if (t > 0.045) 0.22 * sin(2 * PI * 1900.0 * (t - 0.045)) * exp(-(t - 0.045) * 160.0) else 0.0
            out[i] = 1.3 * burst + thump + tick
        }
        return finish(out, 0.6)
    }

    private fun withEcho(dry: DoubleArray): DoubleArray {
        val out = dry.copyOf()
        for ((delaySeconds, level) in listOf(0.045 to 0.30, 0.10 to 0.18, 0.17 to 0.10)) {
            val delay = (delaySeconds * RATE).toInt()
            for (i in dry.indices) {
                if (i + delay < out.size) out[i + delay] += dry[i] * level
            }
        }
        return out
    }

    /** Scales to [gain] of full scale and fades the last few milliseconds so there is never a click. */
    private fun finish(samples: DoubleArray, gain: Double): ShortArray {
        var peak = 0.0
        for (v in samples) if (kotlin.math.abs(v) > peak) peak = kotlin.math.abs(v)
        if (peak == 0.0) peak = 1.0
        val fade = (0.01 * RATE).toInt().coerceAtLeast(1)
        return ShortArray(samples.size) { i ->
            val toEnd = samples.size - i
            val f = if (toEnd < fade) toEnd.toDouble() / fade else 1.0
            (samples[i] / peak * gain * f * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun wav(pcm: ShortArray): ByteArray {
        val dataLength = pcm.size * 2
        val buffer = ByteBuffer.allocate(44 + dataLength).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("RIFF".toByteArray())
        buffer.putInt(36 + dataLength)
        buffer.put("WAVE".toByteArray())
        buffer.put("fmt ".toByteArray())
        buffer.putInt(16)
        buffer.putShort(1) // PCM
        buffer.putShort(1) // mono
        buffer.putInt(RATE)
        buffer.putInt(RATE * 2)
        buffer.putShort(2)
        buffer.putShort(16)
        buffer.put("data".toByteArray())
        buffer.putInt(dataLength)
        for (sample in pcm) buffer.putShort(sample)
        return buffer.array()
    }
}
