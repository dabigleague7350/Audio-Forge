package com.biasnil.audioforge.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Runs inside one player's audio pipeline: headphone correction
 * ([CorrectionDsp]), the 10-band EQ, bass boost / loudness ([ToneDsp]),
 * karaoke vocal removal ([KaraokeDsp]), stereo width / 3D Surround /
 * reverb ([SpatialDsp]), mono / balance ([applyChannels]), then a gain --
 * volume x ReplayGain x EQ post-gain, the desktop's baseVolumeFor() --
 * which can exceed 1 for the volume boost, then the [Limiter]. Anything
 * still over full scale (the limiter switched off) is hard-clipped, same
 * as the desktop.
 *
 * Gain changes are ramped across a buffer so moving the volume slider
 * doesn't click.
 */
@OptIn(UnstableApi::class)
class AudioEffectsProcessor(
    equalizer: EqualizerSettings,
    spatial: SpatialSettings,
    correction: CorrectionSettings,
    tone: ToneSettings,
    karaoke: KaraokeSettings,
    private val channelSettings: ChannelSettings,
) : BaseAudioProcessor() {

    /** Set from the main thread; picked up on the next buffer. */
    @Volatile
    var gain = 1f

    /**
     * Bit-perfect USB output: the audio passes through untouched (no
     * effects, no gain). Set from the main thread.
     */
    @Volatile
    var bypass = false

    /**
     * Whether this song has made a sound yet (anything above about -50
     * dBFS); cleared by PlaybackManager for each new song. Songs' "skip
     * silence" only applies before it, and near the end.
     */
    @Volatile
    var heardSound = false

    /** Set from the main thread; see [Limiter.enabled]. */
    var limiterEnabled: Boolean
        get() = limiter.enabled
        set(value) {
            limiter.enabled = value
        }

    /** Where this player's output goes for the visualizer, while it's the one being heard. */
    @Volatile
    var visualizer: VisualizerTap? = null
    private var sampleRate = 44_100

    // --- Beat Bubbles' music gate -------------------------------------------------------------
    // While [beatGate] is on, the music is held back by [gateDelayMs] and only let through in short
    // windows around the beats the minigame marked ([markBeat]). The visualizer (and so the beat
    // finder) still hears the live, undelayed sound, so a bubble can appear [gateDelayMs] before
    // the matching piece of music reaches the speaker: the ring closes just as the music plays.

    /** Set from the main thread: the minigame holds the music back and plays it only on the beats. */
    @Volatile
    var beatGate = false

    /** How far the music is held back, in milliseconds of the song (set before [beatGate]). */
    @Volatile
    var gateDelayMs = 300f

    /** How long the music plays after each beat, in milliseconds of the song. */
    @Volatile
    var gateHoldMs = 200f

    /** The playback speed the delay and hold times are measured against (the song moves this much faster than the clock). */
    @Volatile
    var gateSpeed = 1f

    /** Frames handled so far (never reset): the clock the beat marks are measured on. */
    @Volatile
    private var inFrames = 0L
    private val beatMarks = java.util.concurrent.ConcurrentLinkedQueue<Long>()
    private var delayBuffer = FloatArray(0)
    private var delayCapacity = 0
    private var delayFrames = 0
    /** 1 = the live sound is heard, 0 = only the gated, delayed sound: eased so switching never clicks. */
    private var liveMix = 1f
    private var gateEnv = 0f
    private var gateWasOn = false
    /** The last frame (in the delayed timeline) the current window keeps the music open for. */
    private var windowEnd = Long.MIN_VALUE
    private var markStarts = LongArray(16)
    private var markEnds = LongArray(16)
    private var markCount = 0
    private var markNext = 0

    /**
     * Main thread: a beat was just found in the live sound. The music that goes with it reaches the
     * speaker [gateDelayMs] later, and is let through for [gateHoldMs] from a moment before it.
     */
    fun markBeat() {
        if (!beatGate) return
        val lag = (BEAT_LAG_MS * sampleRate / 1000f * gateSpeed).toLong()
        beatMarks.add(inFrames - lag)
        while (beatMarks.size > 64) beatMarks.poll()
    }

    private val headphones = CorrectionDsp(correction)
    private val eq = EqualizerDsp(equalizer)
    private val toneDsp = ToneDsp(tone)
    private val vocals = KaraokeDsp(karaoke)
    private val effects = SpatialDsp(spatial)
    private val limiter = Limiter()
    private var appliedGain = 1f
    private var encoding = C.ENCODING_INVALID
    private var channels = 0
    /** One frame's samples, between reading and writing. */
    private var frameSamples = DoubleArray(0)

    private val bytesPerSample: Int get() = if (encoding == C.ENCODING_PCM_16BIT) 2 else 4

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val format = inputAudioFormat.encoding
        if (format != C.ENCODING_PCM_16BIT && format != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        encoding = format
        channels = inputAudioFormat.channelCount
        sampleRate = inputAudioFormat.sampleRate
        headphones.configure(inputAudioFormat.sampleRate, channels)
        eq.configure(inputAudioFormat.sampleRate, channels)
        toneDsp.configure(inputAudioFormat.sampleRate, channels)
        vocals.configure(inputAudioFormat.sampleRate, channels)
        effects.configure(inputAudioFormat.sampleRate, channels)
        limiter.configure(inputAudioFormat.sampleRate, channels)
        frameSamples = DoubleArray(channels)
        return inputAudioFormat // same format out
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        if (bypass) {
            replaceOutputBuffer(size).put(inputBuffer).flip()
            return
        }
        // Decoded PCM is in the platform's byte order.
        inputBuffer.order(ByteOrder.nativeOrder())
        headphones.refresh()
        eq.refresh()
        toneDsp.refresh()
        vocals.refresh()
        effects.refresh()

        val bytesPerSample = bytesPerSample
        val frames = size / (bytesPerSample * channels)
        val output = replaceOutputBuffer(frames * bytesPerSample * channels)
        val startGain = appliedGain
        val endGain = gain
        val useHeadphones = headphones.isActive
        val useEq = eq.isActive
        val useTone = toneDsp.isActive
        val useVocals = vocals.isActive
        val useEffects = effects.isActive
        val mono = channelSettings.mono
        val balance = channelSettings.balance
        val useChannels = mono || balance != 0f
        val samples = frameSamples
        var heard = heardSound
        val tap = visualizer?.takeIf { it.enabled }
        tap?.sampleRate = sampleRate
        val gateOn = beatGate
        val gating = gateOn || liveMix < 1f
        if (gating) prepareGate(gateOn)
        val liveStep = 1f / (0.020f * sampleRate)
        val inBase = inFrames

        for (frame in 0 until frames) {
            val frameGain = if (frames > 1) startGain + (endGain - startGain) * frame / (frames - 1) else endGain
            for (channel in 0 until channels) {
                var sample = if (bytesPerSample == 2) {
                    inputBuffer.getShort() / 32768.0
                } else {
                    inputBuffer.getFloat().toDouble()
                }
                if (!heard && abs(sample) > AUDIBLE) heard = true
                if (useHeadphones) sample = headphones.process(sample, channel)
                if (useEq) sample = eq.process(sample, channel)
                if (useTone) sample = toneDsp.process(sample, channel)
                samples[channel] = sample
            }
            if (useVocals) { // only when there are 2+ channels
                vocals.process(samples[0], samples[1])
                samples[0] = vocals.outLeft
                samples[1] = vocals.outRight
            }
            if (useEffects) { // only when there are 2+ channels
                effects.process(samples[0], samples[1])
                samples[0] = effects.outLeft
                samples[1] = effects.outRight
            }
            if (useChannels) applyChannels(samples, mono, balance)
            for (channel in 0 until channels) samples[channel] *= frameGain
            limiter.process(samples)
            if (gating) {
                val index = inBase + frame
                tapLive(samples, tap)
                gateFrame(samples, index, gateOn, liveStep)
                writeFrame(output, samples, null)
            } else {
                writeFrame(output, samples, tap)
            }
            if ((frame and 255) == 0) inFrames = inBase + frame
        }
        inFrames = inBase + frames
        appliedGain = endGain
        if (heard) heardSound = true
        inputBuffer.position(inputBuffer.limit()) // any partial trailing frame is dropped
        output.flip()
    }

    /** The live sound (not delayed, not gated) goes to the visualizer, so the beat finder never goes deaf. */
    private fun tapLive(samples: DoubleArray, tap: VisualizerTap?) {
        if (tap == null) return
        var mono = 0.0
        for (channel in 0 until minOf(channels, 2)) mono += samples[channel].coerceIn(-1.0, 1.0)
        tap.push(mono.toFloat())
    }

    /** Sets the delay line up when the gate switches on, and takes the beat marks that came in since the last buffer. */
    private fun prepareGate(on: Boolean) {
        if (on) {
            val wanted = (gateDelayMs * sampleRate / 1000f).toInt().coerceIn(1, sampleRate * 3)
            if (!gateWasOn || delayCapacity != sampleRate * 4 || delayBuffer.size != delayCapacity * channels) {
                delayCapacity = sampleRate * 4
                delayBuffer = FloatArray(delayCapacity * channels)
                windowEnd = Long.MIN_VALUE
                markCount = 0
                markNext = 0
                beatMarks.clear()
                gateEnv = 0f
            }
            delayFrames = wanted
        }
        gateWasOn = on
        // New marks: each opens the music a little before its beat and keeps it open for the hold time.
        val pre = (GATE_PRE_MS * sampleRate / 1000f * gateSpeed).toLong()
        val hold = (gateHoldMs * sampleRate / 1000f).toLong()
        if (markNext > 0 && markNext >= markCount) {
            markCount = 0
            markNext = 0
        }
        while (true) {
            val beat = beatMarks.poll() ?: break
            if (markCount == markStarts.size) {
                markStarts = markStarts.copyOf(markCount * 2)
                markEnds = markEnds.copyOf(markCount * 2)
            }
            markStarts[markCount] = beat - pre
            markEnds[markCount] = beat + hold
            markCount++
        }
    }

    /**
     * One frame of the gated sound: the live frame goes into the delay line, and what comes out of it
     * (the frame from [delayFrames] ago) is let through only inside a beat's window.
     */
    private fun gateFrame(samples: DoubleArray, index: Long, on: Boolean, liveStep: Float) {
        val cap = delayCapacity
        if (cap == 0 || delayBuffer.isEmpty()) return
        val write = (index % cap).toInt()
        val read = (((index - delayFrames) % cap + cap) % cap).toInt()
        val delayedIndex = index - delayFrames
        while (markNext < markCount && markStarts[markNext] <= delayedIndex) {
            if (markEnds[markNext] > windowEnd) windowEnd = markEnds[markNext]
            markNext++
        }
        val target = if (delayedIndex <= windowEnd) 1f else 0f
        // Quick to open (so a beat keeps its attack), a little slower to close (so it dies away softly).
        gateEnv += (target - gateEnv) * (if (target > gateEnv) GATE_ATTACK else GATE_RELEASE)
        liveMix = if (on) maxOf(0f, liveMix - liveStep) else minOf(1f, liveMix + liveStep)
        for (channel in 0 until channels) {
            val live = samples[channel]
            val delayed = delayBuffer[read * channels + channel].toDouble()
            delayBuffer[write * channels + channel] = live.toFloat()
            samples[channel] = live * liveMix + delayed * gateEnv * (1f - liveMix)
        }
    }

    /** Clips what's still over full scale, writes the frame, and feeds the visualizer. */
    private fun writeFrame(output: ByteBuffer, samples: DoubleArray, tap: VisualizerTap?) {
        var mono = 0.0
        for (channel in 0 until channels) {
            val out = samples[channel].coerceIn(-1.0, 1.0)
            if (channel < 2) mono += out
            if (bytesPerSample == 2) {
                output.putShort((out * 32767.0).roundToInt().toShort())
            } else {
                output.putFloat(out.toFloat())
            }
        }
        tap?.push(mono.toFloat())
    }

    override fun onFlush() {
        headphones.reset()
        eq.reset() // seek / new track: don't ring with the old audio's filter history
        toneDsp.reset()
        vocals.reset()
        effects.reset()
        limiter.reset()
        appliedGain = gain
        // A seek or a new song: what was held back belongs to the old position.
        if (delayBuffer.isNotEmpty()) delayBuffer.fill(0f)
        beatMarks.clear()
        markCount = 0
        markNext = 0
        windowEnd = Long.MIN_VALUE
    }

    override fun onReset() {
        encoding = C.ENCODING_INVALID
        channels = 0
        appliedGain = gain
    }

    private companion object {
        /** About -50 dBFS: quieter than this doesn't count as the song having started. */
        const val AUDIBLE = 0.003
        /** How late the beat finder notices a note, after it went through the processor (its window and the frame rate). */
        const val BEAT_LAG_MS = 35f
        /** The music opens this long before the beat, so the start of the note is never cut. */
        const val GATE_PRE_MS = 40f
        const val GATE_ATTACK = 0.006f
        const val GATE_RELEASE = 0.0007f
    }
}
