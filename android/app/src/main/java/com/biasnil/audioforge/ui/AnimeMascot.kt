package com.biasnil.audioforge.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlin.random.Random
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

private val MASCOT_REPLIES = listOf("Hehe!", "Again!", "Pop pop!", "That tickles~", "Music time?", "Nice taste!", "Ganbare!")

/** The sticker is 459 x 307; the picture is a little taller so there is room above her head for the hops. */
private const val FIG_W = 459f
private const val FIG_H = 400f
private const val STICKER_H = 307f

/** What a figure is doing right now. Read only while drawing, so changing it never recomposes anything. */
internal class FigureMotion {
    /** Seconds, always running: drives every cycle. */
    var clock by mutableFloatStateOf(0f)
    /** 0 standing (small idle bob), 1 walking (a quick bouncy shuffle). */
    var stride by mutableFloatStateOf(0f)
    /** 0..1 while she is in the air after a tap; 0 otherwise. */
    var hop by mutableFloatStateOf(0f)
    /** -1..1 lean into the direction she moves. */
    var lean by mutableFloatStateOf(0f)
    /** 0..1 how much she bounces to the music. */
    var groove by mutableFloatStateOf(0f)
}

/**
 * A character: the real sticker artwork, brought to life by moving the picture itself. She breathes, sways
 * and tilts her head, squashes and stretches as she bounces (to the music, when she walks, and in a big
 * jump after a tap), leans into the way she moves, throws a soft shadow on the ground and lets little
 * sparkles of her hair colour twinkle around her when she dances. The picture's shape is fixed, so give it a
 * width or a height.
 */
@Composable
internal fun AnimeFigure(look: MascotLook, motion: FigureMotion, modifier: Modifier = Modifier) {
    val sticker = ImageBitmap.imageResource(look.image)
    Canvas(modifier.aspectRatio(FIG_W / FIG_H)) {
        drawFigure(sticker, look, motion)
    }
}

private fun DrawScope.drawFigure(sticker: ImageBitmap, look: MascotLook, m: FigureMotion) {
    val u = size.width / FIG_W
    val tau = (2.0 * PI).toFloat()
    val groove = m.groove
    val stride = m.stride
    // Bounces: about 2 a second when walking, a calm 1.4 when dancing, a slow breath when standing.
    val rate = 0.45f + 1.5f * stride + 1.0f * groove
    val phase = m.clock * rate * tau
    val bounce = abs(sin(phase * 0.5f)) // 0 on the ground, 1 at the top of the bounce
    val big = max(stride, groove)

    var lift = bounce * (1.5f + 6f * big) * u
    var squashY = 1f + 0.010f * sin(m.clock * 2.1f * tau * 0.25f) + big * (0.025f * bounce - 0.012f * (1f - bounce))
    var tilt = sin(phase * 0.25f) * (0.8f + 1.6f * groove + 1.0f * stride) + m.lean * 5f

    // The tap: a big hop with a stretch on the way up and a squash on landing.
    val k = m.hop
    if (k > 0f) {
        val air = 4f * k * (1f - k)
        lift += air * 20f * u
        val landing = max(0f, 1f - k / 0.16f) + max(0f, (k - 0.84f) / 0.16f)
        squashY += 0.05f * air - 0.06f * landing
    }
    val squashX = 1f - (squashY - 1f) * 0.7f

    val w = size.width
    val groundY = size.height - 4f * u
    val pivot = Offset(w / 2f, groundY)

    // The shadow stays put and shrinks as she rises.
    val air01 = (lift / (70f * u)).coerceIn(0f, 1f)
    val shadowW = w * 0.62f * (1f - 0.35f * air01)
    drawOval(
        Color.Black.copy(alpha = 0.22f * (1f - 0.6f * air01)),
        topLeft = Offset(w / 2f - shadowW / 2f, groundY - 7f * u),
        size = Size(shadowW, 14f * u),
    )

    // The whole body moves, not just the legs: the picture is drawn in horizontal slices, and each slice (head, shoulders,
    // waist, hips, feet) moves a little differently, so the body bends, sways and swings as one flowing shape.
    val t = m.clock
    val seg = t / 3.4f
    val move = if (groove > 0.35f) seg.toInt() % 4 else -1
    val segT = seg - seg.toInt()
    val env = sin(PI.toFloat() * segT) // eases every dance move in and out
    val walkPh = t * 6.6f
    val breathe = t * 1.3f
    // A tap turns her all the way round once; the twirl dance move does the same.
    val spin = when {
        k > 0f -> tau * (k * k * (3f - 2f * k))
        move == 1 -> tau * (segT * segT * (3f - 2f * segT))
        else -> 0f
    }
    val facing = abs(cos(spin * 0.5f)).coerceAtLeast(0.12f)
    // f runs from 0 (the top of her head) to 1 (her feet, which stay planted).
    fun sideways(f: Float): Float {
        val free = (1f - 0.9f * f)
        var dx = 3.5f * sin(breathe * 0.7f - f * 1.6f) * (1f - f) // breathing: the upper body drifts a little
        if (stride > 0.02f) {
            // Walking: the hips swing with each step, the shoulders swing the other way, the head follows.
            val step = walkPh * 0.5f
            dx += stride * (6f * sin(step) * sin(PI.toFloat() * f) - 5f * sin(step - 0.5f) * (1f - f) * (1f - f))
        }
        if (groove > 0.02f) {
            dx += groove * when (move) {
                0 -> 16f * sin(t * 4.2f - f * 2.4f) * free * free                     // S-shaped sway
                2 -> 10f * env * (1f - f) * (1f - f)                                   // bow: head and shoulders lean forward
                3 -> 13f * sin(t * 5f) * (0.4f - f) * 2f * (1f - 0.6f * f)             // hip swing against the shoulders
                else -> 4f * sin(t * 3f - f * 2f) * free
            }
        }
        return dx
    }
    fun vertical(f: Float): Float {
        // Bow: the head dips; walking: the whole body rises and falls with each step.
        val bow = if (groove > 0.02f && move == 2) groove * 15f * env * (1f - f) * (1f - f) else 0f
        val step = if (stride > 0.02f) -stride * 2.2f * abs(sin(walkPh * 0.5f)) * (1f - f * 0.5f) else 0f
        return bow + step
    }
    val strips = 24
    val imgW = sticker.width
    val imgH = sticker.height
    val baseTop = size.height - STICKER_H * u - 6f * u
    val fullH = STICKER_H * u
    translate(left = 0f, top = -lift) {
        rotate(degrees = tilt, pivot = pivot) {
            scale(scaleX = squashX, scaleY = squashY, pivot = pivot) {
                for (i in 0 until strips) {
                    val f0 = i / strips.toFloat()
                    val f1 = (i + 1) / strips.toFloat()
                    val srcTop = (imgH * f0).toInt()
                    val srcBottom = if (i == strips - 1) imgH else (imgH * f1).toInt()
                    if (srcBottom <= srcTop) continue
                    val top = baseTop + fullH * f0 + vertical(f0) * u
                    val bottom = baseTop + fullH * f1 + vertical(f1) * u
                    val width = w * facing
                    val left = w / 2f - width / 2f + sideways((f0 + f1) / 2f) * u * facing
                    drawImage(
                        image = sticker,
                        srcOffset = IntOffset(0, srcTop),
                        srcSize = IntSize(imgW, srcBottom - srcTop),
                        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                        dstSize = IntSize(width.roundToInt().coerceAtLeast(1), (bottom - top + 1f).roundToInt().coerceAtLeast(1)),
                    )
                }
            }
        }
    }

    // Sparkles in her hair colour, twinkling around her while she dances or hops.
    val sparkle = max(groove, if (k > 0f) 1f else 0f)
    if (sparkle > 0.05f) {
        for (i in 0 until 5) {
            val seed = i * 1.7f
            val tw = 0.5f + 0.5f * sin(m.clock * (2.2f + i * 0.35f) * tau * 0.5f + seed * 3f)
            val x = w * (0.12f + 0.76f * ((i * 0.37f + 0.1f) % 1f))
            val y = size.height * (0.10f + 0.5f * ((i * 0.53f + 0.2f) % 1f)) - lift * 0.4f
            val r = (4f + 4f * tw) * u * 1.6f
            val c = look.hair.copy(alpha = 0.85f * sparkle * tw)
            drawLine(c, Offset(x - r, y), Offset(x + r, y), strokeWidth = 2f * u * 1.4f, cap = StrokeCap.Round)
            drawLine(c, Offset(x, y - r), Offset(x, y + r), strokeWidth = 2f * u * 1.4f, cap = StrokeCap.Round)
            drawCircle(Color.White.copy(alpha = 0.9f * sparkle * tw), radius = r * 0.28f, center = Offset(x, y))
        }
    }
}

/** Advances [FigureMotion.clock] every frame, runs a hop (after a tap) on top of whatever else she is doing, and calls [onTick]. */
@Composable
private fun RunFigureClock(motion: FigureMotion, onTick: (dt: Float) -> Unit = {}) {
    val tick by rememberUpdatedState(onTick)
    LaunchedEffect(motion) {
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
            last = now
            motion.clock += dt
            if (motion.hop > 0f) {
                motion.hop += dt / 0.6f
                if (motion.hop >= 1f) motion.hop = 0f
            }
            tick(dt)
        }
    }
}

private fun easeOut(t: Float): Float { val u = 1f - t; return 1f - u * u * u }

/**
 * The app's mascot: one anime girl who lives on Home, always there. She does not walk around any more --
 * she stands in the greeting card, breathing, swaying, with a little hop now and then, and dances on the
 * spot when music plays. Tapping her makes her jump and say her catchphrase (or a reply), and she changes
 * to the next of the cast whenever a new song starts, greeting it with a speech bubble.
 *
 * It is deliberately cheap: one picture moved by a shader-free transform, one frame clock, and a text
 * bubble that is only composed while it is showing.
 */
@Composable
fun AnimeMascot(modifier: Modifier = Modifier, onSay: (String?) -> Unit = {}) {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    if (!settings.animeMascot) return
    val playing by remember { container.playback.state.map { it.isPlaying }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = false)
    val songUri by remember { container.playback.state.map { it.current?.uri }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = null)
    val songTitle by remember { container.playback.state.map { it.current?.title }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = null)
    val playingNow by rememberUpdatedState(playing)
    // One character per song, so a new track brings a new face; without a song she stays put.
    val look = remember(songUri) { mascotFor(songUri?.hashCode() ?: 0) }
    val motion = remember { FigureMotion() }
    var taps by remember { mutableIntStateOf(0) }
    var said by remember { mutableStateOf<String?>(null) }

    RunFigureClock(motion) { dt ->
        // In place: no walking, no leaning. She grooves with the music (or hums to herself when it is quiet).
        val target = if (playingNow) 1f else 0.30f
        motion.groove += (target - motion.groove) * (dt * 3.0f).coerceAtMost(1f)
        motion.stride += (0f - motion.stride) * (dt * 6f).coerceAtMost(1f)
        motion.lean += (0f - motion.lean) * (dt * 6f).coerceAtMost(1f)
        // A small hop every few seconds keeps her alive without any wandering.
        if (motion.hop == 0f && motion.clock % 6.5f < dt) motion.hop = 0.001f
    }
    // A new song: say something about it for a moment.
    LaunchedEffect(songUri) {
        if (songUri != null && songTitle != null) {
            said = "\u266A " + songTitle!!.take(24)
            onSay(said)
            delay(2400)
            if (said?.startsWith("\u266A") == true) { said = null; onSay(null) }
        }
    }
    LaunchedEffect(taps) {
        if (taps > 0) {
            val line = if (taps % 3 == 1) "${look.name}: ${look.line}" else MASCOT_REPLIES[taps % MASCOT_REPLIES.size]
            said = line
            onSay(line)
            delay(2200)
            if (said == line) { said = null; onSay(null) }
        }
    }
    Box(modifier.height(96.dp), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .fillMaxHeight()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    AeroSounds.play(AeroSounds.Kind.Tap)
                    taps++
                    motion.hop = 0.001f
                },
            contentAlignment = Alignment.BottomCenter,
        ) {
            AnimeFigure(look, motion, Modifier.fillMaxHeight())
        }
        said?.let { line ->
            Text(
                line,
                color = Color(0xFF16324F),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.94f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

/**
 * One character of the cast on the minigame's page: she dances in place (each a little out of step with
 * the next) and hops when tapped. No walking: the cast is a gallery, not a crowd.
 */
@Composable
internal fun RosterFigure(look: MascotLook, index: Int) {
    val motion = remember { FigureMotion() }
    LaunchedEffect(motion) { motion.clock = index * 0.37f }
    RunFigureClock(motion) {
        val t = motion.clock + index * 1.1f
        val dance = 0.5f + 0.5f * sin(t * 0.8f)
        motion.groove = 0.35f + 0.65f * dance
        motion.stride = 0.25f * dance
        motion.lean = sin(t * 1.7f) * 0.4f
    }
    Box(
        Modifier
            .fillMaxSize()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                AeroSounds.play(AeroSounds.Kind.Tap)
                motion.hop = 0.001f
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimeFigure(look, motion, Modifier.fillMaxHeight())
    }
}
