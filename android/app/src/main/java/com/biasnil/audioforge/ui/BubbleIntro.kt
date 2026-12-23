package com.biasnil.audioforge.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.biasnil.audioforge.R
import com.biasnil.audioforge.ui.theme.isDark
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** How long the whole intro runs: the length of its sound. */
private const val INTRO_SECONDS = 3.2f

/** How long the bubbles take to sweep up over the deck (the loud rush at the start of the sound). */
private const val BUBBLE_SECONDS = 2.2f

/** When the deck starts to zoom away and the app slides up underneath it. */
private const val EXIT_AT = 2.75f

/** How quickly a tap (or Back) clears the intro. */
private const val SKIP_SECONDS = 0.22f

/** The longest the run waits for its own sound; past this the intro goes without it. */
private const val SOUND_WAIT_MS = 900

/**
 * Whether the library screen (title bar, lists, mini player, tab bar) is out of the way, below the
 * screen, so only the background is left: held while the bubble transition plays (everything then
 * slides up from the bottom as the bubbles clear) and while Clear mode is on.
 */
object UiReveal {
    /** True from launch until the bubbles have cleared (released at once if there is no intro). */
    var introHolding by mutableStateOf(true)
    /** True until the startup storage-access prompt has been answered or is known to be unnecessary. */
    var permissionPending by mutableStateOf(true)
    /** Clear mode: all the buttons are hidden so the bubbles can be popped. */
    var cleanScreen by mutableStateOf(false)
    /** True while a full-screen page (Now Playing, a game page) is on top: the floating Clear button stays out of its way. */
    var fullPage by mutableStateOf(false)
    val hidden: Boolean get() = permissionPending || introHolding || cleanScreen
}

/**
 * One bubble of the transition: where it sits across the screen ([x], 0..1), its size in dp, how much
 * it drifts sideways and how fast it wobbles, how far below the bottom edge it is waiting when the
 * transition starts ([start], a share of the screen height) and how fast it climbs ([travel], how much
 * of its own journey it covers by the end).
 */
private class TransitBubble(
    val x: Float,
    val size: Float,
    val amp: Float,
    val freq: Float,
    val phase: Float,
    /** How far below the bottom edge it waits when the transition starts, as a share of the height. */
    val start: Float,
    /** How much of its climb it still has to do: 1 = it only just clears the top by the end. */
    val travel: Float,
    /** 0 = behind the others (small, hazy), 1 = in front (big, crisp). */
    val depth: Float,
)

/** Whether this launch's intro already ran to its end; the screen can be rebuilt later (a new language, say). */
private fun introOver(): Boolean =
    AeroSounds.introStartMs != 0L && SystemClock.uptimeMillis() - AeroSounds.introStartMs >= (INTRO_SECONDS * 1000).toLong()

internal fun smooth01(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * The app's launch intro. The deck (see LaunchDeck.kt: record, spectrum, name, waveform, library count)
 * is there from the first frame; on the sound's rush a thick column of cartoon bubbles surges up over
 * it, the way the wipes in the pineapple-dwelling cartoon do; as they clear the record lands and the
 * spectrum, name and counts play out; then the deck zooms away and the app slides up into place.
 *
 * It starts with the intro sound (so it only appears when the sound plays), runs once per launch, and a
 * tap or Back skips it. With the phone's animations switched off it isn't shown at all.
 */
@Composable
fun BubbleIntroOverlay() {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val view = LocalView.current
    // Decided on the very first frame, so the theme's scenery never flashes before the deck covers it.
    var running by remember {
        mutableStateOf(
            if (AeroSounds.introStartMs != 0L) !introOver()
            else AeroSounds.introStillToPlay && container.store.settings.value.uiSounds && !container.playback.state.value.isPlaying
        )
    }
    var time by remember { mutableFloatStateOf(0f) }
    var leaving by remember { mutableFloatStateOf(0f) }
    var skipAsked by remember { mutableStateOf(false) }
    val peaks = remember { FloatArray(SPECTRUM_BARS) }
    val appDark by rememberUpdatedState(isDark(container.store.settings.value.appearance))
    val bubbles = remember {
        val random = Random(1999)
        val list = ArrayList<TransitBubble>(338)
        // A thick stream, and every single bubble starts *below* the bottom edge (Round 8: they used to
        // begin halfway up the screen, so the stream looked like it came out of the middle). Each one waits
        // its own depth under the screen, so they arrive in a long, steady column instead of all at once.
        for (k in 0 until 320) {
            val big = random.nextFloat()
            val depth = 0.35f + random.nextFloat() * 0.65f
            list.add(
                TransitBubble(
                    x = random.nextFloat(),
                    size = 9f + big * big * big * 92f,
                    amp = 3f + random.nextFloat() * 11f,
                    freq = 0.9f + random.nextFloat() * 1.8f,
                    phase = random.nextFloat(),
                    // Up to two and a half screens of waiting room below the bottom edge.
                    start = random.nextFloat() * random.nextFloat() * 2.5f,
                    // Everything has passed the top edge by the time the transition ends.
                    travel = 1.05f + random.nextFloat() * 0.9f,
                    depth = depth,
                )
            )
        }
        // Two dozen heroes floating slowly through the stream, also from below.
        for (k in 0 until 18) {
            list.add(
                TransitBubble(
                    x = 0.04f + random.nextFloat() * 0.92f,
                    size = 92f + random.nextFloat() * 86f,
                    amp = 8f + random.nextFloat() * 10f,
                    freq = 0.25f + random.nextFloat() * 0.3f,
                    phase = random.nextFloat(),
                    start = random.nextFloat() * 1.6f,
                    travel = 1.15f + random.nextFloat() * 0.5f,
                    depth = 1f,
                )
            )
        }
        // Far ones first, so the near, big ones are drawn on top.
        list.sortedBy { it.depth }
    }
    // The cartoon bubble body, drawn at radius 1 and scaled to each bubble: a pale blue-glass middle,
    // a bright rim and a clear centre, the way the show's bubbles look.
    val body = remember {
        Brush.radialGradient(
            0f to Color(0xFFF2FDFF).copy(alpha = 0.05f),
            0.55f to Color(0xFF9FE9FF).copy(alpha = 0.16f),
            0.86f to Color(0xFFD6F7FF).copy(alpha = 0.34f),
            1f to Color(0xFF6FC8EE).copy(alpha = 0.52f),
            center = Offset.Zero,
            radius = 1f,
        )
    }
    val sheen = remember {
        Brush.radialGradient(
            0f to Color.White.copy(alpha = 0.95f),
            0.55f to Color.White.copy(alpha = 0.55f),
            1f to Color.White.copy(alpha = 0f),
            center = Offset.Zero,
            radius = 1f,
        )
    }
    LaunchedEffect(Unit) {
        // Never draw behind the Android storage prompt.
        while (UiReveal.permissionPending) delay(50)
        // "Remove animations" in the phone's accessibility settings: no intro to sit through.
        val still = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        // No intro sound (sounds off, or a song is playing): nothing is held back.
        if (still || introOver() || (!AeroSounds.introExpected() && AeroSounds.introStartMs == 0L)) {
            UiReveal.introHolding = false
            running = false
            return@LaunchedEffect
        }
        running = true
        var waited = 0
        while (AeroSounds.introStartMs == 0L && waited < SOUND_WAIT_MS && !skipAsked) {
            delay(50)
            waited += 50
        }
        // If the sound is late (or never comes) the intro still runs, from this moment.
        val started = AeroSounds.introStartMs.takeIf { it != 0L } ?: SystemClock.uptimeMillis()
        // The deck is dark in every theme, so the clock and battery icons have to be light over it.
        withFrameNanos { }
        setDarkBarIcons(view, false)
        var skippedAt = -1f
        var last = 0f
        try {
            while (true) {
                withFrameNanos { }
                val t = (SystemClock.uptimeMillis() - started) / 1000f
                if (skipAsked && skippedAt < 0f) skippedAt = t
                val out = if (skippedAt >= 0f) (t - skippedAt) / SKIP_SECONDS else (t - EXIT_AT) / (INTRO_SECONDS - EXIT_AT)
                if (out >= 1f) break
                if (out > 0f) UiReveal.introHolding = false
                // The spectrum's peak dots fall slowly behind the bars.
                val step = (t - last).coerceIn(0f, 0.1f)
                last = t
                for (i in peaks.indices) peaks[i] = maxOf(peaks[i] - 0.7f * step, barLevel(i, t))
                leaving = smooth01(out)
                time = t
            }
        } finally {
            UiReveal.introHolding = false
            setDarkBarIcons(view, !appDark)
        }
        running = false
    }
    if (!running) return
    val skip: () -> Unit = {
        if (!skipAsked) {
            skipAsked = true
            UiReveal.introHolding = false
            AeroSounds.cancelIntro()
        }
    }
    BackHandler(onBack = skip)
    val accent = MaterialTheme.colorScheme.primary
    val touches = remember { MutableInteractionSource() }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = 1f - leaving
                scaleX = 1f + 0.12f * leaving
                scaleY = 1f + 0.12f * leaving
            }
            // Takes every touch, so nothing underneath can be pressed by accident.
            .clickable(
                interactionSource = touches,
                indication = null,
                onClickLabel = stringResource(R.string.intro_tap_to_skip),
                onClick = skip,
            ),
    ) {
        LaunchDeck(time = { time }, peaks = peaks, accent = accent)
        Canvas(Modifier.fillMaxSize()) { drawBubbleWipe(time / BUBBLE_SECONDS, bubbles, body, sheen) }
    }
}

/** Dark or light status and navigation bar icons on the window that holds [view]. */
private fun setDarkBarIcons(view: View, dark: Boolean) {
    var context: Context = view.context
    while (context is ContextWrapper && context !is Activity) context = context.baseContext
    val window = (context as? Activity)?.window ?: return
    WindowCompat.getInsetsController(window, view).apply {
        isAppearanceLightStatusBars = dark
        isAppearanceLightNavigationBars = dark
    }
}

/** The bubble column at [raw] (0..1) of its run. */
private fun DrawScope.drawBubbleWipe(raw: Float, bubbles: List<TransitBubble>, body: Brush, sheen: Brush) {
    if (raw <= 0f || raw >= 1f) return
    // Eased out: the stream is already climbing in the first frames.
    val p = 1f - (1f - raw) * (1f - raw)
    val w = size.width
    val h = size.height
    val unit = 1.dp.toPx()
    // The whole column boils: a slow sideways sway of everything, like looking up through water.
    val boil = sin(2.0 * PI * p * 2.2).toFloat() * 5f * unit
    bubbles.forEach { b ->
        val local = p
        val r = (b.size * unit / 2f) * (0.55f + 0.45f * b.depth)
        // A buoyant climb from under the bottom edge: each bubble waits its own depth below the screen
        // and then rises all the way past the top, a little quicker the higher it gets.
        val rise = local * b.travel
        val travel = (1f + b.start) * h + 2f * r
        val y = h + r + b.start * h - rise * travel
        if (y + r < -unit || y - r > h + unit) return@forEach
        val sway = sin(2.0 * PI * (p * b.freq + b.phase)).toFloat() * b.amp * unit * (0.6f + 0.6f * b.depth)
        val x = b.x * w + sway + boil
        if (x + r < 0f || x - r > w) return@forEach
        // Bubbles squish slightly as they rise and wobble, and pop out of sight at the very top.
        val wobble = sin(2.0 * PI * (p * 2.4f + b.phase)).toFloat() * 0.05f
        val fadeEdge = ((y + r) / (h * 0.14f)).coerceIn(0f, 1f)
        val alpha = ((0.82f + 0.18f * b.depth) * fadeEdge).coerceIn(0f, 1f)
        if (alpha <= 0.02f || r < 1.2f) return@forEach
        // Keep the denser 338-bubble stream affordable at startup: small bubbles use a simple body
        // and rim, while only larger bubbles receive the full multi-layer glass reflection.
        withTransform({
            translate(x, y)
            scale(r * (1f + wobble), r * (1f - wobble), pivot = Offset.Zero)
        }) {
            val rimWidth = (2.6f * unit / r).coerceAtLeast(0.055f)
            if (r < 20f * unit) {
                drawCircle(body, radius = 1f, center = Offset.Zero, alpha = alpha)
                drawCircle(
                    Color.White.copy(alpha = 0.85f * alpha),
                    radius = 1f - rimWidth / 2f,
                    center = Offset.Zero,
                    style = Stroke(rimWidth),
                )
            } else {
                drawTransitBubble(body, sheen, alpha, rim = rimWidth)
            }
        }
    }
}

/**
 * A cartoon bubble in unit size (radius 1; the canvas is already scaled): glassy blue body, thick
 * bright rim, the big oval window reflection of the show's bubbles, and a small glint on the far side.
 */
private fun DrawScope.drawTransitBubble(body: Brush, sheen: Brush, alpha: Float, rim: Float) {
    drawCircle(body, radius = 1f, center = Offset.Zero, alpha = alpha)
    // The thick crescent window of the cartoon bubbles: a bold white arc across the upper left,
    // tapering at both ends, with a smaller glint on the far side.
    drawArc(
        Color.White.copy(alpha = 0.96f * alpha),
        startAngle = 186f,
        sweepAngle = 78f,
        useCenter = false,
        topLeft = Offset(-0.70f, -0.70f),
        size = Size(1.40f, 1.40f),
        style = Stroke(0.20f, cap = StrokeCap.Round),
    )
    withTransform({
        translate(0.34f, 0.30f)
        scale(0.26f, 0.15f, pivot = Offset.Zero)
    }) {
        drawCircle(sheen, radius = 1f, center = Offset.Zero, alpha = 0.75f * alpha)
    }
    drawCircle(Color.White.copy(alpha = 0.55f * alpha), radius = 0.055f, center = Offset(0.20f, 0.52f))
    // The thick rim.
    drawCircle(
        Color.White.copy(alpha = 0.92f * alpha),
        radius = 1f - rim / 2f,
        center = Offset.Zero,
        style = Stroke(rim),
    )
    // Cool water gathered at the bottom of the glass.
    drawArc(
        Color(0xFF9DEBFF).copy(alpha = 0.34f * alpha),
        startAngle = 30f,
        sweepAngle = 60f,
        useCenter = false,
        topLeft = Offset(-0.86f, -0.86f),
        size = Size(1.72f, 1.72f),
        style = Stroke(0.05f, cap = StrokeCap.Round),
    )
}
