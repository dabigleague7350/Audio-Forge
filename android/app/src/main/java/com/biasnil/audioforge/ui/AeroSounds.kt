package com.biasnil.audioforge.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.biasnil.audioforge.R
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * The interface sounds. Pages, albums and Now Playing open and close with soft glassy chimes
 * that are synthesised once (nothing bundled for those); the navigation bar and taps use the
 * keypad click, bubbles pop with one of three pop recordings (and, rarely, a little fanfare),
 * and the app greets you with the bubbles intro. All of them play through a SoundPool on the
 * media volume without taking audio focus, so the music is never interrupted. Settings can
 * switch them off; during playback, interface sounds are ducked and gameplay bubbles remain
 * quietly audible.
 */
object AeroSounds {
    enum class Kind {
        PageOpen, PageClose, AlbumOpen, AlbumClose, SheetOpen, SheetClose, Tab, Tap, Dock,
        HitPerfect, HitGood, HitOk, HitQuick, HitTick, BadTick, Miss, Fanfare, FanfareRare,
    }

    @Volatile
    var enabled: Boolean = true

    /** Duck interface sounds under music (Settings > Appearance); gameplay feedback remains audible. */
    @Volatile
    var muteWhilePlaying: Boolean = true

    /** Kept up to date by the app: true while a song is playing. */
    @Volatile
    var musicPlaying: Boolean = false

    /** The "Sound effects volume" setting, 0..1. */
    @Volatile
    var userVolume: Float = 1f

    /** Enabled only when the user opts into gameplay hit/miss ticks; bubble ambience is independent. */
    @Volatile
    var hitSoundsEnabled: Boolean = false

    /** Set by native minigames so ambient bubble pops stay silent under music. */
    @Volatile
    var minigameActive: Boolean = false

    private var pool: SoundPool? = null
    private val ids = ConcurrentHashMap<Kind, Int>()
    private val popIds = ConcurrentHashMap<Int, Int>()
    @Volatile
    private var introId = -1
    @Volatile
    private var keypadId = -1
    private val loaded = ConcurrentHashMap.newKeySet<Int>()
    @Volatile
    private var introPending = true
    @Volatile
    private var introGateOpen = false
    private val introLock = Any()

    /** When the intro sound started (0 = it has not played): the bubble transition on screen follows it. */
    @Volatile
    var introStartMs: Long = 0L

    /** Effects are disabled only by the master switch; music playback changes their level, not availability. */
    @Suppress("UNUSED_PARAMETER")
    private fun allowed(gameplay: Boolean = false): Boolean = enabled

    /** Whether the bubble intro is still going to play this launch (sounds on and no song playing). */
    fun introExpected(): Boolean = introPending && introGateOpen && enabled && !musicPlaying

    /** Called only after startup storage permission has been granted, denied, or skipped. */
    fun openIntroGate() {
        introGateOpen = true
        tryStartIntro()
    }

    private fun tryStartIntro() {
        synchronized(introLock) {
            val p = pool ?: return
            val id = introId
            if (!introGateOpen || !introPending || id <= 0 || id !in loaded) return
            introPending = false
            if (enabled && !musicPlaying) {
                introStartMs = android.os.SystemClock.uptimeMillis()
                p.play(id, 0.9f * userVolume, 0.9f * userVolume, 1, 0, 1f)
            }
        }
    }

    /** Starts building and loading the sounds (once). Cheap to call again. */
    fun init(context: Context) {
        if (pool != null) return
        val app = context.applicationContext
        val cacheDir = app.cacheDir
        val p = SoundPool.Builder()
            .setMaxStreams(10)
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
        p.setOnLoadCompleteListener { _, id, status ->
            if (status == 0) {
                loaded.add(id)
                if (id == introId) tryStartIntro()
            }
        }
        Thread {
            // The recordings first, so the intro and the first bubble are ready quickly.
            introId = p.load(app, R.raw.bubble_intro, 1)
            tryStartIntro() // handles the unlikely case where SoundPool completed before the ID was assigned
            keypadId = p.load(app, R.raw.ui_keypad, 1)
            popIds[0] = p.load(app, R.raw.bubble_pop_1, 1)
            popIds[1] = p.load(app, R.raw.bubble_pop_2, 1)
            popIds[2] = p.load(app, R.raw.bubble_pop_3, 1)
            // The golden bubble's fanfare is the original recording again (the synthesised brass is gone).
            ids[Kind.Fanfare] = p.load(app, R.raw.bubble_rare, 1)
            ids[Kind.FanfareRare] = ids[Kind.Fanfare] ?: 0
            // Game hit and character-find cues are synthesised locally and start without a file's leading silence.
            for (kind in listOf(
                Kind.PageOpen, Kind.PageClose, Kind.AlbumOpen, Kind.AlbumClose, Kind.SheetOpen, Kind.SheetClose, Kind.Dock,
                Kind.HitPerfect, Kind.HitGood, Kind.HitOk, Kind.HitQuick, Kind.HitTick, Kind.BadTick, Kind.Miss,
            )) {
                try {
                    val file = File(cacheDir, "aero_${kind.name}_v2.wav")
                    if (!file.exists()) file.writeBytes(wav(synth(kind)))
                    ids[kind] = p.load(file.absolutePath, 1)
                } catch (_: Exception) {
                    // A sound that can't be built is simply silent.
                }
            }
            // tryStartIntro() is called by the load-complete callback and after assigning introId.
            // It deliberately waits for the storage-permission gate before playing.
            tryStartIntro()
        }.start()
    }

    /** [rate] 0.5..2 changes the pitch (and length) a little, so the same sound can play as a short scale. */
    fun play(kind: Kind, rate: Float = 1f) {
        if (!allowed()) return
        when (kind) {
            // The navigation bar and taps: the keypad click, higher for the taps.
            Kind.Tab -> playId(keypadId, 0.9f, rate)
            // The navigation bar has its own sound now: a water droplet, a little higher for each tab.
            Kind.Dock -> playId(ids[Kind.Dock] ?: return, 0.9f, rate)
            Kind.Tap -> playId(keypadId, 0.6f, rate * 1.25f)
            else -> playId(ids[kind] ?: return, 1f, rate)
        }
    }

    /**
     * A bubble pops: one of the three pop recordings at a slightly different pitch each time, or
     * (when [rare], every 100th pop) the fanfare. Returns [rare], so the screen can celebrate too.
     */
    fun playPop(rare: Boolean): Boolean {
        if (!allowed(gameplay = BeatBubbles.gameMode)) return rare
        if (musicPlaying && (BeatBubbles.gameMode || minigameActive)) return rare
        if (rare) {
            playId(ids[if (AeroBubbles.lastWasRare) Kind.FanfareRare else Kind.Fanfare] ?: return rare, 0.72f, 1f, gameplay = true)
        } else {
            val id = popIds[kotlin.random.Random.nextInt(3)] ?: return rare
            playId(id, 0.78f, 0.92f + kotlin.random.Random.nextFloat() * 0.26f, gameplay = true)
        }
        return rare
    }

    /** Combo notes stay in a pentatonic scale, so hit streaks sound musical rather than random. */
    private val comboScale = intArrayOf(0, 2, 4, 7, 9, 12, 9, 7, 4, 2)

    /** A 300/100/50 hit. A quick reaction gets a brighter cue; the combo gently changes pitch. */
    fun playHit(kind: Int, combo: Int, quick: Boolean) {
        if (!hitSoundsEnabled) return
        playId(ids[Kind.HitTick] ?: return, 0.72f, 1f, gameplay = true)
    }

    /** A slightly lower soft tick for a missed note, matching the prototypes' separate game bus. */
    fun playMiss() {
        if (!hitSoundsEnabled) return
        playId(ids[Kind.BadTick] ?: return, 0.62f, 1f, gameplay = true)
    }

    private fun playId(id: Int, volume: Float, rate: Float, gameplay: Boolean = false) {
        if (id <= 0 || id !in loaded || (!enabled && !gameplay)) return
        // While a song plays every interface sound (taps, pages, tabs, dock, sheets) is silent. Only the
        // bubbles (background pops and the minigame hits) stay, kept well below the song.
        if (musicPlaying && !gameplay) return
        val musicFactor = if (musicPlaying) { if (gameplay) 0.55f else 0.2f } else 1f
        val effective = (volume * musicFactor * userVolume).coerceIn(0f, 1f)
        if (effective <= 0.004f) return
        pool?.play(id, effective, effective, 1, 0, rate.coerceIn(0.5f, 2f))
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
        // The navigation bar: a water droplet.
        Kind.Dock -> droplet()
        Kind.HitPerfect -> pluckHit(784.0, decay = 15.0, gain = 0.55, sparkle = true)
        Kind.HitGood -> pluckHit(659.3, decay = 18.0, gain = 0.48, sparkle = false)
        Kind.HitOk -> pluckHit(523.3, decay = 22.0, gain = 0.40, sparkle = false)
        Kind.HitQuick -> pluckHit(1174.7, decay = 24.0, gain = 0.45, sparkle = true)
        Kind.HitTick -> softTick(1500.0)
        Kind.BadTick -> softTick(700.0)
        Kind.Miss -> softMiss()
        Kind.Fanfare -> fanfare(rare = false)
        Kind.FanfareRare -> fanfare(rare = true)
        else -> chime(listOf(1046.5, 784.0, 523.3), step = 0.06, tail = 0.40, gain = 0.32)
    }

    /** A short, quiet sine tick, deliberately much softer than the old musical hit chimes. */
    private fun softTick(frequency: Double): ShortArray {
        val n = (RATE * 0.038).toInt()
        return ShortArray(n) { i ->
            val t = i.toDouble() / RATE
            val decay = (1.0 - i.toDouble() / n).coerceAtLeast(0.0)
            val sample = sin(2.0 * PI * frequency * t) * decay * decay * 0.22
            (sample * Short.MAX_VALUE).toInt().toShort()
        }
    }

    /** Bright glass pluck with fading partials and an optional second sparkle. */
    private fun pluckHit(freq: Double, decay: Double, gain: Double, sparkle: Boolean): ShortArray {
        val n = (RATE * 0.32).toInt()
        val out = DoubleArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            val env = (t / 0.002).coerceAtMost(1.0) * exp(-t * decay)
            var v = sin(2 * PI * freq * t) +
                0.45 * sin(2 * PI * freq * 2.0 * t) * exp(-t * decay * 1.6) +
                0.22 * sin(2 * PI * freq * 3.01 * t) * exp(-t * decay * 2.5)
            if (sparkle && t > 0.055) {
                val t2 = t - 0.055
                v += 0.55 * sin(2 * PI * freq * 1.5 * t2) * exp(-t2 * decay * 1.3)
            }
            out[i] = v * env
        }
        return finish(out, gain)
    }

    private fun softMiss(): ShortArray {
        val n = (RATE * 0.20).toInt()
        val out = DoubleArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            phase += 2.0 * PI * (200.0 - 80.0 * (t / 0.20)) / RATE
            out[i] = sin(phase) * exp(-t * 14.0) * (1.0 - exp(-t * 1200.0))
        }
        return finish(out, 0.30)
    }

    private fun brass(out: DoubleArray, freq: Double, start: Double, duration: Double, level: Double) {
        val startIndex = (start * RATE).toInt()
        val length = ((duration + 0.3) * RATE).toInt()
        val beta = freq * 0.0035 / 5.5
        for (i in 0 until length) {
            val index = startIndex + i
            if (index >= out.size) break
            val t = i.toDouble() / RATE
            val vibrato = beta * sin(2 * PI * 5.5 * t) * (t / 0.25).coerceAtMost(1.0)
            val env = (t / 0.02).coerceAtMost(1.0) *
                (if (t < duration) 1.0 else exp(-(t - duration) * 13.0)) *
                (0.82 + 0.18 * exp(-t * 3.0))
            var value = 0.0
            for (harmonic in 1..7) {
                value += sin(2 * PI * freq * harmonic * t + harmonic * vibrato) / harmonic *
                    (if (harmonic <= 4) 1.0 else 0.6)
            }
            out[index] += value * env * level
        }
    }

    private fun pluck(out: DoubleArray, freq: Double, start: Double, level: Double, decay: Double) {
        val startIndex = (start * RATE).toInt()
        val length = (1.3 * RATE).toInt()
        for (i in 0 until length) {
            val index = startIndex + i
            if (index >= out.size) break
            val t = i.toDouble() / RATE
            val env = (t / 0.003).coerceAtMost(1.0) * exp(-t * decay)
            val value = sin(2 * PI * freq * t) +
                0.4 * sin(2 * PI * freq * 2.0 * t) * exp(-t * 9.0) +
                0.15 * sin(2 * PI * freq * 3.0 * t) * exp(-t * 14.0)
            out[index] += value * env * level
        }
    }

    /** Brass call into a major chord and bell run; the rare version adds a longer two-octave harp flourish. */
    private fun fanfare(rare: Boolean): ShortArray {
        val total = if (rare) 3.4 else 2.1
        val out = DoubleArray((total * RATE).toInt() + RATE / 5)
        val g4 = 392.0; val c5 = 523.25; val e5 = 659.25; val g5 = 784.0
        val c6 = 1046.5; val e6 = 1318.5; val g6 = 1568.0
        if (!rare) {
            brass(out, g4, 0.00, 0.10, 0.80)
            brass(out, c5, 0.12, 0.10, 0.80)
            brass(out, e5, 0.24, 0.10, 0.85)
            brass(out, g5, 0.36, 0.34, 1.00)
            for (frequency in doubleArrayOf(c5, e5, g5, c6)) brass(out, frequency, 0.74, 0.60, 0.55)
            doubleArrayOf(c6, e6, g6, 2093.0, 2637.0).forEachIndexed { index, frequency ->
                pluck(out, frequency, 0.78 + index * 0.07, 0.35, 9.0)
            }
        } else {
            val run = doubleArrayOf(261.6, 293.7, 329.6, 392.0, 440.0, 523.25, 587.3, 659.25, 784.0, 880.0, 1046.5, 1174.7, 1318.5, 1568.0, 1760.0, 2093.0)
            run.forEachIndexed { index, frequency -> pluck(out, frequency, index * 0.055, 0.42, 5.0) }
            val d5 = 587.3; val f5 = 740.0; val a5 = 880.0; val d6 = 1174.7
            brass(out, a5 / 2, 0.95, 0.10, 0.80)
            brass(out, d5, 1.07, 0.10, 0.80)
            brass(out, f5, 1.19, 0.10, 0.85)
            brass(out, a5, 1.31, 0.38, 1.00)
            for (frequency in doubleArrayOf(d5, f5, a5, d6)) brass(out, frequency, 1.78, 1.10, 0.60)
            doubleArrayOf(d6, 1480.0, 1760.0, 2349.0, 2960.0, 3520.0).forEachIndexed { index, frequency ->
                pluck(out, frequency, 1.84 + index * 0.09, 0.32, 6.0)
            }
            doubleArrayOf(2349.0, 2960.0, 3520.0).forEachIndexed { index, frequency ->
                pluck(out, frequency, 2.5 + index * 0.16, 0.20, 7.0)
            }
        }
        return finish(withEcho(out), 0.62)
    }

    /** A water droplet: a sine gliding up fast with a soft second partial and a quick decay. */
    private fun droplet(): ShortArray {
        val n = (RATE * 0.22).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            val freq = 520.0 + 900.0 * (1.0 - exp(-t * 55.0))
            phase += 2.0 * PI * freq / RATE
            val env = exp(-t * 22.0) * (1.0 - exp(-t * 900.0))
            val v = (sin(phase) + 0.35 * sin(2.0 * phase)) * env * 0.5
            out[i] = (v.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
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
