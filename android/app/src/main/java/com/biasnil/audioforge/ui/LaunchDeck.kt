package com.biasnil.audioforge.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.R
import java.text.NumberFormat
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * The "deck" behind the launch bubbles: the app's record with a circular spectrum around it
 * (Poweramp / Winamp style, with falling peak dots), the name, the launch sound drawn as a waveform
 * seek bar with its playhead, and the library counting up the way MediaMonkey reports a scan.
 * Everything moves from one clock ([time], seconds since the sound started).
 */

/** Loudness of res/raw/bubble_intro.mp3 every 50 ms (0..100), so the deck moves with the sound itself. */
private val INTRO_SOUND = intArrayOf(
    7, 56, 74, 89, 100, 89, 66, 69, 77, 76, 63, 58, 88, 70, 82, 77, 86, 76, 91, 72, 69, 69, 79, 80, 66,
    50, 40, 33, 33, 34, 42, 24, 32, 29, 32, 78, 49, 31, 24, 21, 51, 55, 37, 23, 25, 64, 57, 27, 36, 30,
    28, 44, 32, 27, 31, 33, 26, 22, 20, 18, 14, 0, 0,
)
private const val SOUND_SECONDS = 3.15f

/** When a ring of light leaves the record: the moment it lands, then on the sound's last four pops. */
private val PULSES = floatArrayOf(0.55f, 1.75f, 2.0f, 2.27f, 2.55f)

internal const val SPECTRUM_BARS = 72

/** The record's width as a share of the stage it shares with the spectrum. */
private const val DISC_SHARE = 0.60f

private const val COUNT_STEPS = 40

private val DECK_TOP = Color(0xFF020A24) // the same as @color/launch_background
private val DECK_MID = Color(0xFF041339)

private fun introLevel(t: Float): Float {
    val x = (t / 0.05f).coerceIn(0f, INTRO_SOUND.lastIndex.toFloat())
    val i = x.toInt()
    val next = INTRO_SOUND[(i + 1).coerceAtMost(INTRO_SOUND.lastIndex)]
    return (INTRO_SOUND[i] + (next - INTRO_SOUND[i]) * (x - i)) / 100f
}

/** Height (0..1) of spectrum bar [i] at [t]; mirrored left to right so the ring reads as one shape. */
internal fun barLevel(i: Int, t: Float): Float {
    val j = min(i, SPECTRUM_BARS - i)
    val wobble = 0.55f + 0.27f * sin(j * 0.83f + t * 11f) + 0.18f * sin(j * 2.17f - t * 7.3f)
    return (introLevel(t) * wobble * smooth01((t - 0.45f) / 0.3f)).coerceIn(0f, 1f)
}

/** Grows from a little over half size, goes slightly past full size and settles. */
private fun overshoot(k: Float): Float {
    val x = k - 1f
    return 0.55f + 0.45f * (1f + 2.7f * x * x * x + 1.7f * x * x)
}

@Composable
internal fun LaunchDeck(time: () -> Float, peaks: FloatArray, accent: Color) {
    val tip = lerp(accent, Color.White, 0.55f)
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(0f to DECK_TOP, 0.62f to DECK_MID, 1f to lerp(DECK_MID, accent, 0.38f)))
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val stage = min(min(maxWidth * 0.80f, maxHeight * 0.44f), 340.dp)
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.weight(0.8f))
                Box(Modifier.size(stage), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) { drawRecordStage(time(), peaks, accent, tip) }
                    Image(
                        painterResource(R.drawable.ic_launcher_trackfusion),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(stage * DISC_SHARE)
                            .graphicsLayer {
                                val t = time()
                                val arrive = ((t - 0.3f) / 0.5f).coerceIn(0f, 1f)
                                val scale = overshoot(arrive) * (1f + 0.05f * introLevel(t))
                                scaleX = scale
                                scaleY = scale
                                alpha = smooth01(arrive * 2f)
                            }
                            .clip(CircleShape),
                    )
                }
                Spacer(Modifier.height(26.dp))
                Wordmark(time)
                Spacer(Modifier.height(16.dp))
                Canvas(Modifier.fillMaxWidth(0.74f).height(40.dp)) { drawSoundBar(time(), accent, tip) }
                Spacer(Modifier.height(20.dp))
                LibraryCount(time)
                Spacer(Modifier.weight(1f))
                Text(
                    stringResource(R.string.intro_tap_to_skip),
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 13.sp,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = 24.dp)
                        .graphicsLayer { alpha = smooth01((time() - 0.7f) / 0.4f) },
                )
            }
        }
    }
}

/** The light behind the record, the spectrum with its falling peaks, two turning arcs and the pulses. */
private fun DrawScope.drawRecordStage(t: Float, peaks: FloatArray, accent: Color, tip: Color) {
    val c = center
    val edge = size.minDimension / 2f
    val disc = edge * DISC_SHARE
    val level = introLevel(t)
    val arrive = smooth01((t - 0.3f) / 0.5f)
    if (arrive <= 0f) return
    drawCircle(
        Brush.radialGradient(
            listOf(accent.copy(alpha = (0.30f + 0.30f * level) * arrive), Color.Transparent),
            center = c,
            radius = edge * 1.2f,
        ),
        radius = edge * 1.2f,
        center = c,
    )
    val inner = disc + 8.dp.toPx()
    val reach = (edge - inner) * 0.9f
    val stroke = 3.dp.toPx()
    for (i in 0 until SPECTRUM_BARS) {
        val angle = (i * 2.0 * PI / SPECTRUM_BARS - PI / 2).toFloat()
        val dx = cos(angle)
        val dy = sin(angle)
        val bar = barLevel(i, t)
        val end = inner + 2.dp.toPx() + reach * bar
        drawLine(
            lerp(accent, tip, bar),
            Offset(c.x + dx * inner, c.y + dy * inner),
            Offset(c.x + dx * end, c.y + dy * end),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
            alpha = arrive,
        )
        val peak = inner + 7.dp.toPx() + reach * peaks[i]
        drawCircle(tip, radius = stroke * 0.42f, center = Offset(c.x + dx * peak, c.y + dy * peak), alpha = 0.75f * arrive)
    }
    for ((index, gap) in floatArrayOf(10f, 20f).withIndex()) {
        val radius = edge + gap.dp.toPx()
        val start = if (index == 0) t * 95f else -t * 60f
        val sweep = if (index == 0) 70f else 38f
        for (half in 0..1) {
            drawArc(
                tip.copy(alpha = (if (index == 0) 0.6f else 0.3f) * arrive),
                startAngle = start + half * 180f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(c.x - radius, c.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }
    for (hit in PULSES) {
        val k = (t - hit) / 0.55f
        if (k > 0f && k < 1f) {
            drawCircle(
                Color.White.copy(alpha = 0.40f * (1f - k)),
                radius = disc + (edge * 1.35f - disc) * k,
                center = c,
                style = Stroke(1.dp.toPx() + 3.dp.toPx() * (1f - k)),
            )
        }
    }
}

/** The launch sound as a waveform seek bar: the part already heard is lit, with a playhead. */
private fun DrawScope.drawSoundBar(t: Float, accent: Color, tip: Color) {
    val shown = smooth01((t - 0.85f) / 0.4f)
    if (shown <= 0f) return
    val step = size.width / INTRO_SOUND.size
    val played = (t / SOUND_SECONDS).coerceIn(0f, 1f) * size.width
    val lit = lerp(accent, tip, 0.45f)
    val unlit = Color.White.copy(alpha = 0.22f)
    val middle = size.height / 2f
    for (i in INTRO_SOUND.indices) {
        val x = step * (i + 0.5f)
        val half = max(3.dp.toPx(), size.height * 0.86f * INTRO_SOUND[i] / 100f) * shown / 2f
        drawLine(
            if (x <= played) lit else unlit,
            Offset(x, middle - half),
            Offset(x, middle + half),
            strokeWidth = step * 0.55f,
            cap = StrokeCap.Round,
        )
    }
    drawLine(Color.White, Offset(played, 0f), Offset(played, size.height), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round, alpha = shown)
}

/** The app's name, one letter after another. */
@Composable
private fun Wordmark(time: () -> Float) {
    val name = stringResource(R.string.app_name)
    // Letters are laid out one by one, so a mirrored layout must not turn the name around.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row {
            name.forEachIndexed { i, letter ->
                Text(
                    letter.toString(),
                    color = Color.White,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.graphicsLayer {
                        val k = smooth01((time() - 0.7f - i * 0.045f) / 0.35f)
                        alpha = k
                        translationY = (1f - k) * 22.dp.toPx()
                    },
                )
            }
        }
    }
}

/** Songs, albums and artists counting up; a short note while the first scan is still running. */
@Composable
private fun LibraryCount(time: () -> Float) {
    val container = LocalAppContainer.current
    val tracks by container.library.tracks.collectAsStateWithLifecycle()
    val scanning by container.library.scanning.collectAsStateWithLifecycle()
    val albums = remember(tracks) { tracks.mapNotNullTo(HashSet()) { it.album.ifBlank { null } }.size }
    val artists = remember(tracks) { tracks.mapNotNullTo(HashSet()) { it.artist.ifBlank { null } }.size }
    val step by remember { derivedStateOf { (smooth01((time() - 1.05f) / 0.9f) * COUNT_STEPS).toInt() } }
    Row(
        modifier = Modifier.height(52.dp).graphicsLayer { alpha = smooth01((time() - 1.0f) / 0.35f) },
        horizontalArrangement = Arrangement.spacedBy(32.dp),
    ) {
        if (tracks.isNotEmpty()) {
            CountColumn(tracks.size * step / COUNT_STEPS, stringResource(R.string.tab_songs))
            CountColumn(albums * step / COUNT_STEPS, stringResource(R.string.tab_albums))
            CountColumn(artists * step / COUNT_STEPS, stringResource(R.string.tab_artists))
        } else if (scanning) {
            Text(stringResource(R.string.intro_reading_library), color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
        }
    }
}

@Composable
private fun CountColumn(count: Int, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(NumberFormat.getIntegerInstance().format(count.toLong()), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Color.White.copy(alpha = 0.62f), fontSize = 12.sp)
    }
}
