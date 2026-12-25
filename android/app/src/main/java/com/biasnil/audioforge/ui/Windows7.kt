package com.biasnil.audioforge.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.biasnil.audioforge.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * The Windows 7 look (Settings > Colours > Windows 7 theme): the blue "Aero Glass" of the
 * time. A deep blue sky with the bright burst of light rising from the bottom left, slow
 * light streaks, glass panels with a diagonal glare, and a taskbar for a tab bar whose
 * Home button is a glossy start orb.
 */
val LocalWin7 = compositionLocalOf { false }

// True while the animated backdrop should run; false while a page covers the library.
val LocalBackdropAnimated = compositionLocalOf { true }

/** The accent: the bright blue of Windows 7's window glass. */
val Win7Accent = Color(0xFF4DA6FF)

private class Streak(val y: Float, val thick: Float, val waves: Float, val phase: Float, val alpha: Float)
private class Win7Mote(val x: Float, val size: Float, val cycles: Int, val phase: Float, val sway: Float)

@Composable
fun Windows7Background(
    modifier: Modifier = Modifier,
    /** The bright daytime desktop instead of the night one (Settings -> Appearance -> Light). */
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.10f),
    /** The accent chosen in Settings > Appearance; the desktop takes some of it. */
    tint: Color? = null,
) {
    val streaks = remember {
        listOf(
            Streak(0.30f, 0.16f, 1.1f, 0.0f, 0.13f),
            Streak(0.52f, 0.12f, 1.6f, 0.35f, 0.10f),
            Streak(0.72f, 0.18f, 0.9f, 0.7f, 0.12f),
        )
    }
    val motes = remember {
        val random = Random(77)
        List(16) { Win7Mote(random.nextFloat(), 2f + random.nextFloat() * 3f, 1 + random.nextInt(2), random.nextFloat(), 0.01f + random.nextFloat() * 0.03f) }
    }
    val animated = LocalBackdropAnimated.current
    val clock = if (animated) {
        rememberInfiniteTransition(label = "win7").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(90_000, easing = LinearEasing)),
            label = "win7Clock",
        )
    } else {
        null
    }
    val streakPath = remember { Path() }
    val rayPath = remember { Path() }
    val bandPath = remember { Path() }

    // Layer 1, never redrawn: the blue, the burst of light and its rays, and the glass band.
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val sky = if (light) {
            arrayOf(0f to Color(0xFF2E78D2), 0.55f to Color(0xFF58A8EE), 1f to Color(0xFF9EDCFF))
        } else {
            arrayOf(0f to Color(0xFF031636), 0.55f to Color(0xFF0A4492), 1f to Color(0xFF1B7FD0))
        }
        drawRect(
            Brush.verticalGradient(*sky.map { it.first to (if (tint == null) it.second else androidx.compose.ui.graphics.lerp(it.second, tint, 0.42f)) }.toTypedArray())
        )
        val origin = Offset(w * 0.22f, h * 1.04f)
        drawRect(
            Brush.radialGradient(
                listOf(Color(0xFFB9E9FF).copy(alpha = 0.60f), Color(0xFF3FA6F5).copy(alpha = 0.22f), Color.Transparent),
                center = origin,
                radius = h * 0.95f,
            )
        )
        // The rays fanning up out of the glow, like the burst on the Windows 7 desktop.
        val reach = h * 1.4f
        listOf(-150f to 0.07f, -128f to 0.05f, -108f to 0.09f, -88f to 0.05f, -68f to 0.07f, -48f to 0.05f, -30f to 0.06f).forEach { (deg, alpha) ->
            val a0 = Math.toRadians((deg - 5.0))
            val a1 = Math.toRadians((deg + 5.0))
            rayPath.reset()
            rayPath.moveTo(origin.x, origin.y)
            rayPath.lineTo(origin.x + cos(a0).toFloat() * reach, origin.y + sin(a0).toFloat() * reach)
            rayPath.lineTo(origin.x + cos(a1).toFloat() * reach, origin.y + sin(a1).toFloat() * reach)
            rayPath.close()
            drawPath(rayPath, Brush.radialGradient(listOf(Color.White.copy(alpha = alpha), Color.Transparent), center = origin, radius = reach))
        }
        // The diagonal glare across the top of every Aero Glass window.
        bandPath.reset()
        bandPath.moveTo(0f, 0f)
        bandPath.lineTo(w * 0.85f, 0f)
        bandPath.lineTo(0f, h * 0.42f)
        bandPath.close()
        drawPath(bandPath, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.01f)), start = Offset(0f, 0f), end = Offset(w * 0.5f, h * 0.3f)))
    }

    // Layer 2: slow light streaks and a few motes of light drifting up.
    Spacer(
        Modifier.fillMaxSize().drawWithCache {
            val w = size.width
            val h = size.height
            val streakBrushes = streaks.map { streak ->
                val topY = streak.y * h
                val thick = streak.thick * h
                Brush.verticalGradient(
                    listOf(Color(0xFFCDEEFF).copy(alpha = 0f), Color(0xFFCDEEFF).copy(alpha = streak.alpha), Color(0xFFCDEEFF).copy(alpha = 0f)),
                    startY = topY - h * 0.08f,
                    endY = topY + thick + h * 0.08f,
                )
            }
            onDrawBehind {
                val t = clock?.value ?: 0.25f
                streaks.forEachIndexed { index, streak ->
                    streakPath.reset()
                    val steps = 30
                    val topY = streak.y * h
                    val thick = streak.thick * h
                    for (i in 0..steps) {
                        val u = i.toFloat() / steps
                        val y = topY + sin(2.0 * PI * (u * streak.waves + t + streak.phase)).toFloat() * h * 0.06f
                        if (i == 0) streakPath.moveTo(w * u, y) else streakPath.lineTo(w * u, y)
                    }
                    for (i in steps downTo 0) {
                        val u = i.toFloat() / steps
                        val y = topY + thick * (0.55f + 0.45f * sin(2.0 * PI * (u + index * 0.27f)).toFloat()) +
                            sin(2.0 * PI * (u * streak.waves + t + streak.phase + 0.06)).toFloat() * h * 0.06f
                        streakPath.lineTo(w * u, y)
                    }
                    streakPath.close()
                    drawPath(streakPath, streakBrushes[index])
                }
                motes.forEach { m ->
                    val rise = 1f - ((t * m.cycles + m.phase) % 1f)
                    val c = Offset(w * (m.x + sin(2.0 * PI * (t * 3 + m.phase)).toFloat() * m.sway), h * rise)
                    val r = m.size.dp.toPx()
                    drawCircle(Color(0xFFD6F2FF).copy(alpha = 0.10f), radius = r * 3f, center = c)
                    drawCircle(Color.White.copy(alpha = 0.55f), radius = r * 0.7f, center = c)
                }
                drawRect(veil)
            }
        },
    )
}

/**
 * The tab bar as a Windows 7 taskbar: a full-width strip of dark blue glass with a bright top
 * edge, the Home button as a glossy start orb, and the selected tab as a glowing taskbar button.
 */
@Composable
fun Win7TaskBar(
    items: List<Pair<String, LibraryTab?>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val glass = Brush.verticalGradient(listOf(Color(0xE64A74A6), Color(0xE61C4373), Color(0xE60B2142)))
    Box(
        Modifier
            .fillMaxWidth()
            .background(glass)
            .drawBehind {
                drawRect(
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), endY = size.height * 0.5f),
                    size = Size(size.width, size.height * 0.5f),
                )
                drawLine(Color.White.copy(alpha = 0.6f), Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
            }
            .navigationBarsPadding()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            items.forEach { (key, tab) ->
                val isSelected = key == selected
                val icon = when {
                    key == HOME_TAB_KEY -> AppIcons.Home
                    tab != null -> tab.icon
                    else -> AppIcons.MoreHoriz
                }
                val label = when {
                    key == HOME_TAB_KEY -> "Home"
                    tab != null -> stringResource(tab.title)
                    else -> stringResource(R.string.tab_more)
                }
                val shape = RoundedCornerShape(6.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp)
                        .clip(shape)
                        .then(
                            if (isSelected) {
                                Modifier
                                    .background(Brush.verticalGradient(listOf(Color(0x77D6EEFF), Color(0x2278B4F0))))
                                    .border(1.dp, Color.White.copy(alpha = 0.55f), shape)
                            } else {
                                Modifier
                            }
                        )
                        .clickable {
                            if (!isSelected) AeroSounds.play(AeroSounds.Kind.Tab)
                            onSelect(key)
                        }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (key == HOME_TAB_KEY) {
                        // The glossy start orb.
                        Box(
                            Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(Color(0xFF9EDBFF), Color(0xFF1F7BD8), Color(0xFF0A3A86)),
                                        center = Offset(30f, 22f),
                                        radius = 70f,
                                    )
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.75f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    } else {
                        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                    Text(
                        text = label,
                        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = if (isSelected) 1f else 0.78f),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
