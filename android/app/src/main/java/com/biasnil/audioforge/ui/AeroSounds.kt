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
        HitPerfect, HitGood, HitOk, HitQuick, Miss, Fanfare, FanfareRare,
        Pop1, Pop2, Pop3,
    }

    /**
     * The bubbles inside the minigames (Bubbles Beat, Bubbles Orbit, Tiles Beat) make no sound of their own: no
     * hit chimes and no miss bloop, so the song plays alone. Set to false to bring the hit cues back.
     */
    const val GAME_BUBBLES_SILENT = true

    /** Bubble pops have their own gain so they stay clear in the library without competing with music. */
    private const val BUBBLE_GAIN = 1.12f

    /**
     * Synthesised sounds are normalised to their requested peak. Background pops are raised enough to
     * read clearly; game hit cues remain lower so score feedback stays distinct.
     */
    private const val POP_PEAK = 0.56
    private const val HIT_PEAK = 0.38

    @Volatile
    var enabled: Boolean = true

    /** Duck interface sounds under music (Settings > Appearance); gameplay feedback remains audible. */
    @Volatile
    var muteWhilePlaying: Boolean = true

    /** Kept up to date by the app: true while a song is playing. */
    @Volatile
    var musicPlaying: Boolean = false

    /**
     * Round 10: the live answer, set once by the app -- `{ playback.isPlaying || gameMode }`.
     *
     * [musicPlaying] was a copy refreshed from a Compose effect, and a copy can go stale: start a song
     * from the notification, from a lock screen or while the composition is idle and the sound engine
     * still believed nothing was playing, so the taps came back at full volume and the bubbles started
     * popping over the music again. This is read at the moment a sound is played, so it cannot lag.
     */
    @Volatile
    var playingNow: () -> Boolean = { musicPlaying }

    /** True right now: music (or a minigame playing its own song) is running. */
    private fun musicNow(): Boolean = try {
        playingNow()
    } catch (t: Throwable) {
        musicPlaying
    }

    /**
     * True while a minigame is running over a song: its background bubbles keep quiet (their pops
     * would double every hit cue) and only the hit feedback is heard, quietly under the music.
     */
    @Volatile
    var silenceBubbles: Boolean = false

    /** Set while any dedicated rhythm-game page is visible (including its paused/test-preview states). */
    @Volatile
    var minigameActive: Boolean = false

    private var pool: SoundPool? = null
    private val ids = ConcurrentHashMap<Kind, Int>()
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

    /** The launch sound's stream while it plays, so a tap can stop it. */
    @Volatile
    private var introStream = 0

    /** True until the launch sound has been started or called off. */
    val introStillToPlay: Boolean get() = introPending

    /** Calls the launch sound off: stops it if it is playing and never starts it later. */
    fun cancelIntro() {
        synchronized(introLock) {
            introPending = false
            introStartMs = 0L
            if (introStream != 0) pool?.stop(introStream)
            introStream = 0
        }
    }

    /** Effects are disabled only by the master switch; music playback changes their level, not availability. */
    @Suppress("UNUSED_PARAMETER")
    private fun allowed(gameplay: Boolean = false): Boolean = enabled

    /** Whether the bubble intro is still going to play this launch (sounds on and no song playing). */
    fun introExpected(): Boolean = introPending && introGateOpen && enabled && !musicNow()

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
            if (enabled && !musicNow()) {
                introStartMs = android.os.SystemClock.uptimeMillis()
                introStream = p.play(id, 0.9f, 0.9f, 1, 0, 1f)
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
            // The three bubble pops are synthesised now (glassy bloops with a tiny water click): the old
            // MP3 pops were muffled and all sounded the same under a song. The fanfare stays the recording.
            // The golden bubble's fanfare is the original recording again (the synthesised brass is gone).
            ids[Kind.Fanfare] = p.load(app, R.raw.bubble_rare, 1)
            ids[Kind.FanfareRare] = ids[Kind.Fanfare] ?: 0
            // Game hit and character-find cues are synthesised locally and start without a file's leading silence.
            for (kind in listOf(
                Kind.PageOpen, Kind.PageClose, Kind.AlbumOpen, Kind.AlbumClose, Kind.SheetOpen, Kind.SheetClose, Kind.Dock,
                Kind.HitPerfect, Kind.HitGood, Kind.HitOk, Kind.HitQuick, Kind.Miss,
                Kind.Pop1, Kind.Pop2, Kind.Pop3,
            )) {
                try {
                    val file = File(cacheDir, "aero_${kind.name}_v5.wav")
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
        // Round 9: a bubble makes no sound at all while a song is playing (its pop only fights the music),
        // and never inside a minigame, where the hit cues are the only bubbles you hear. The counters and
        // the golden fanfare's animation still happen; just the pop itself is silent.
        if (silenceBubbles || minigameActive || musicNow() || BeatBubbles.gameMode) return rare
        if (rare) {
            // The fanfare is kept exactly as it always was, only a touch quieter like the rest.
            playId(ids[if (AeroBubbles.lastWasRare) Kind.FanfareRare else Kind.Fanfare] ?: return rare, 0.72f * BUBBLE_GAIN, 1f, gameplay = true)
        } else {
            val id = when (kotlin.random.Random.nextInt(3)) {
                0 -> ids[Kind.Pop1]
                1 -> ids[Kind.Pop2]
                else -> ids[Kind.Pop3]
            } ?: return rare
            playId(id, 0.82f * BUBBLE_GAIN, 0.94f + kotlin.random.Random.nextFloat() * 0.22f, gameplay = true)
        }
        return rare
    }

    /** Combo notes stay in a pentatonic scale, so hit streaks sound musical rather than random. */
    private val comboScale = intArrayOf(0, 2, 4, 7, 9, 12, 9, 7, 4, 2)

    /** A 300/100/50 hit. A quick reaction gets a brighter cue; the combo gently changes pitch. */
    fun playHit(kind: Int, combo: Int, quick: Boolean) {
        if (GAME_BUBBLES_SILENT) return
        if (!allowed(gameplay = true)) return
        val semitones = comboScale[combo.coerceAtLeast(0) % comboScale.size]
        val rate = Math.pow(2.0, semitones / 12.0).toFloat()
        val sound = if (quick) Kind.HitQuick else when (kind) {
            3 -> Kind.HitPerfect
            2 -> Kind.HitGood
            else -> Kind.HitOk
        }
        playId(ids[sound] ?: return, (if (kind == 3) 0.70f else 0.56f) * BUBBLE_GAIN, rate, gameplay = true)
    }

    /** A missed bubble fades with a quiet descending bloop. */
    fun playMiss() {
        if (GAME_BUBBLES_SILENT) return
        if (!allowed(gameplay = true)) return
        playId(ids[Kind.Miss] ?: return, 0.40f * BUBBLE_GAIN, 1f, gameplay = true)
    }

    private fun playId(id: Int, volume: Float, rate: Float, gameplay: Boolean = false) {
        if (id <= 0 || id !in loaded || !enabled) return
        // The moment a song starts, every interface sound (taps, pages, tabs, dock, sheets) goes quiet at
        // once instead of trailing over the music -- unless "Duck while music plays" is off, and then it
        // only steps back. Read live (see [playingNow]) so a song started from the notification counts too.
        val music = musicNow()
        if (music && !gameplay) {
            if (muteWhilePlaying) return
            val effective = (volume * 0.42f).coerceIn(0f, 1f)
            if (effective <= 0.004f) return
            pool?.play(id, effective, effective, 1, 0, rate.coerceIn(0.5f, 2f))
            return
        }
        val musicFactor = if (music) 0.34f else 1f
        val effective = (volume * musicFactor).coerceIn(0f, 1f)
        if (effective <= 0.004f) return
        pool?.play(id, effective, effective, 1, 0, rate.coerceIn(0.5f, 2f))
    }

    private const val RATE = 22050

    private fun synth(kind: Kind): ShortArray = when (kind) {
        // A soft breath of air with a marimba note inside it: a page sliding in, and the same breath
        // falling away as it closes. The bubbles keep their own recordings; only these are synthesised.
        Kind.PageOpen -> airPage(listOf(880.0), rising = true, air = 0.30, tail = 0.24, gain = 0.34)
        Kind.PageClose -> airPage(listOf(659.3), rising = false, air = 0.26, tail = 0.20, gain = 0.28)
        // Albums open with two marimba notes riding the same breath.
        Kind.AlbumOpen -> airPage(listOf(587.3, 880.0), rising = true, air = 0.34, tail = 0.34, gain = 0.36)
        Kind.AlbumClose -> airPage(listOf(784.0, 493.9), rising = false, air = 0.28, tail = 0.28, gain = 0.30)
        // Now Playing is the big one: a longer breath and a four note run up (or down, on the way out).
        Kind.SheetOpen -> airPage(listOf(523.3, 659.3, 784.0, 1046.5), rising = true, air = 0.42, tail = 0.50, gain = 0.38)
        Kind.SheetClose -> airPage(listOf(1046.5, 784.0, 587.3), rising = false, air = 0.34, tail = 0.36, gain = 0.32)
        // The navigation bar: a pair of water droplets, the second a fifth up.
        Kind.Dock -> droplet()
        // Game feedback: rounder marimba-and-glass hits with a breath of air, so they sit under the song.
        Kind.HitPerfect -> marimbaHit(880.0, decay = 13.0, gain = HIT_PEAK, sparkle = true)
        Kind.HitGood -> marimbaHit(740.0, decay = 16.0, gain = HIT_PEAK * 0.88, sparkle = false)
        Kind.HitOk -> marimbaHit(587.3, decay = 20.0, gain = HIT_PEAK * 0.76, sparkle = false)
        Kind.HitQuick -> marimbaHit(1318.5, decay = 22.0, gain = HIT_PEAK * 0.82, sparkle = true)
        Kind.Miss -> softMiss()
        Kind.Fanfare -> fanfare(rare = false)
        Kind.FanfareRare -> fanfare(rare = true)
        Kind.Pop1 -> bubblePop(0)
        Kind.Pop2 -> bubblePop(1)
        Kind.Pop3 -> bubblePop(2)
        else -> airPage(listOf(1046.5, 784.0, 523.3), rising = false, air = 0.26, tail = 0.34, gain = 0.30)
    }

    /**
     * The app's page sound: a breath of filtered air sweeping up (or down) with one or more soft
     * marimba notes inside it. Warmer and rounder than a bare chime, and it never masks the music.
     */
    private fun airPage(notes: List<Double>, rising: Boolean, air: Double, tail: Double, gain: Double): ShortArray {
        val step = 0.065
        val seconds = (notes.size - 1) * step + tail + 0.10
        val out = DoubleArray((seconds * RATE).toInt())
        notes.forEachIndexed { index, freq -> marimbaInto(out, freq, index * step, tail, 0.9 - index * 0.06) }
        val random = java.util.Random((notes.first() * 1000).toLong())
        var low = 0.0
        for (i in out.indices) {
            val t = i.toDouble() / RATE
            val k = (t / seconds).coerceIn(0.0, 1.0)
            val centre = if (rising) 420.0 + 2400.0 * k else 2600.0 - 2100.0 * k
            val a = (2.0 * PI * centre / RATE).coerceIn(0.0, 1.0)
            low += (random.nextDouble() * 2.0 - 1.0 - low) * a
            val env = sin(PI * k)
            out[i] += low * env * env * air
        }
        return finish(withEcho(out), gain)
    }

    /** A soft marimba note: a fast wooden attack, the body, and a little air on top. */
    private fun marimbaInto(out: DoubleArray, freq: Double, start: Double, tail: Double, level: Double) {
        val startIndex = (start * RATE).toInt()
        val length = ((tail + 0.12) * RATE).toInt()
        for (i in 0 until length) {
            val index = startIndex + i
            if (index >= out.size) break
            val t = i.toDouble() / RATE
            val env = (t / 0.0025).coerceAtMost(1.0) * exp(-t * 7.5)
            val v = sin(2 * PI * freq * t) +
                0.30 * sin(2 * PI * freq * 4.0 * t) * exp(-t * 16.0) +
                0.10 * sin(2 * PI * freq * 9.2 * t) * exp(-t * 26.0)
            out[index] += v * env * level
        }
    }

    /** A game hit: marimba body with a glassy fifth on top, and an optional sparkle a moment later. */
    private fun marimbaHit(freq: Double, decay: Double, gain: Double, sparkle: Boolean): ShortArray {
        val n = (RATE * 0.30).toInt()
        val out = DoubleArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            val env = (t / 0.003).coerceAtMost(1.0) * exp(-t * decay * 0.55)
            var v = sin(2 * PI * freq * t) * 0.9 +
                0.34 * sin(2 * PI * freq * 1.5 * t) * exp(-t * decay * 0.8) +
                0.18 * sin(2 * PI * freq * 2.0 * t) * exp(-t * decay * 1.1)
            if (sparkle && t > 0.045) {
                val t2 = t - 0.045
                v += 0.42 * sin(2 * PI * freq * 3.0 * t2) * exp(-t2 * decay)
            }
            out[i] = v * env
        }
        return finish(out, gain)
    }

    /**
     * A bubble pop: a round glass bloop whose pitch lifts as it bursts, a paper-dry water click at the
     * front and a bright ring that dies away. Three pitches, so a stream of pops plays like a scale
     * rather than a stutter, and each one is short enough to stay out of the song's way.
     */
    private fun bubblePop(variant: Int): ShortArray {
        val n = (RATE * 0.24).toInt()
        val out = DoubleArray(n)
        val base = when (variant) { 0 -> 392.0; 1 -> 466.2; else -> 311.1 }
        val noise = java.util.Random((variant + 1).toLong() * 7919L)
        var phase = 0.0
        var lastNoise = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            // The cavity of the bubble shrinking as it bursts: the pitch climbs though the bloop.
            val f = base * (1.0 + 1.25 * (1.0 - exp(-t * 42.0)))
            phase += 2.0 * PI * f / RATE
            val body = sin(phase) * exp(-t * 24.0) * (1.0 - exp(-t * 2600.0))
            // A whisper of air on the very first milliseconds, like the skin giving way.
            val white = noise.nextDouble() * 2.0 - 1.0
            lastNoise += 0.55 * (white - lastNoise)
            val click = lastNoise * exp(-t * 420.0) * 0.55
            // The bright glass ring afterwards.
            val ring = sin(2.0 * PI * base * 5.1 * t) * exp(-t * 62.0) * 0.22 +
                sin(2.0 * PI * base * 7.6 * t) * exp(-t * 95.0) * 0.10
            // A droplet tail: a quick downward blip under the ring.
            val tail = if (t > 0.05) {
                val u = t - 0.05
                sin(2.0 * PI * (base * 1.9 - 700.0 * u) * u) * exp(-u * 30.0) * 0.14
            } else 0.0
            out[i] = body * 0.82 + click + ring + tail
        }
        return finish(out, POP_PEAK)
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
        return finish(out, 0.20)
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
