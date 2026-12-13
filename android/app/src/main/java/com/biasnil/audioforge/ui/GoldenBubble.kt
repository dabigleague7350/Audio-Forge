package com.biasnil.audioforge.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.CornerRadius
import kotlinx.coroutines.delay
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val FANFARE_MS = 2000
/** The rare find plays longer: she has more to show. */
private const val RARE_FANFARE_MS = 3400

/**
 * The fanfare of a golden bubble (1 in 100): a golden ring, confetti, twinkling stars, one of six
 * anime-style characters (a different one each time, shouting a catchphrase) popping up where
 * the bubble was, and "Golden bubble #N", the running count. It is drawn above everything, takes no
 * touches, and plays out in about two seconds.
 */
@Composable
fun GoldenFanfareOverlay() {
    val version = AeroBubbles.goldenVersion
    val progress = remember { Animatable(1f) }
    val measurer = rememberTextMeasurer()
    val hairPath = remember { Path() }
    val container = LocalAppContainer.current
    // The style of the song's year, fixed for this pop (the song may change while she is on screen).
    val era = remember(version) {
        if (container.store.settings.value.animeEraStyle) eraOf(container.playback.state.value.current?.year ?: 0) else Era.E10
    }
    LaunchedEffect(version) {
        if (version > 0) {
            progress.snapTo(0f)
            val rare = AeroBubbles.lastWasRare
            progress.animateTo(1f, tween(if (rare) RARE_FANFARE_MS else FANFARE_MS, easing = LinearEasing))
        }
    }
    val p = progress.value
    if (p >= 1f) return
    Canvas(Modifier.fillMaxSize()) {
        val centre = Offset(
            AeroBubbles.goldenX.coerceIn(size.width * 0.18f, size.width * 0.82f),
            AeroBubbles.goldenY.coerceIn(size.height * 0.25f, size.height * 0.80f),
        )
        val rare = AeroBubbles.lastWasRare
        drawFanfare(centre, p)
        if (rare) drawRareBurst(centre, p)
        // The mascot pops up with a little overshoot, stays, and shrinks away at the end.
        val pop = (p / 0.18f).coerceIn(0f, 1f)
        val overshoot = 1f + 0.25f * sin(PI * pop).toFloat()
        val leave = if (p > 0.85f) (1f - p) / 0.15f else 1f
        val scale = pop * overshoot * leave
        val number = AeroBubbles.goldenCount
        val girl = 62.dp.toPx() * scale
        val who = if (rare) RARE_CHARACTER else CAST[(number - 1).coerceAtLeast(0) % CAST.size]
        val hop = 14.dp.toPx() * sin(PI * p * 3).toFloat().coerceAtLeast(0f)
        val headY = centre.y - 30.dp.toPx() - hop
        // A bust: cut off at the chest, just above the counter.
        clipRect(top = 0f, bottom = headY + girl * 1.5f) {
            drawCharacter(Offset(centre.x, headY), girl, who, p, hairPath, era)
        }
        // The catchphrase, in a speech bubble above the head.
        if (scale > 0.6f) {
            val said = measurer.measure(who.line, TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF3A2A4A)))
            drawSpeech(Offset(centre.x + girl * 0.15f, centre.y - 30.dp.toPx() - hop - girl * (if (who.gear == Gear.WitchHat) 1.30f else if (who.gear == Gear.Halo) 1.25f else 0.95f)), said, pop * leave)
        }
        // The counter.
        val label = measurer.measure(
            if (rare) "Rare find #${AeroBubbles.rareCount}!" else "Golden bubble #$number!",
            TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
        )
        val textAlpha = (leave * (p / 0.1f).coerceIn(0f, 1f))
        // The rare find's counter changes colour as it plays.
        val labelColour = if (rare) Color.hsv((p * 720f) % 360f, 0.45f, 1f) else Color(0xFFFFE27A)
        drawText(
            label,
            color = labelColour.copy(alpha = textAlpha),
            topLeft = Offset(centre.x - label.size.width / 2f, centre.y + 62.dp.toPx()),
            shadow = Shadow(Color.Black.copy(alpha = 0.6f * textAlpha), Offset(0f, 3f), 8f),
        )
        // Who it is, and how many bubbles it took.
        val sub = measurer.measure(
            if (rare) "${who.name} \u00B7 ${era.label} \u00B7 about 1 in ${AeroBubbles.RARE_ONE_IN} golden bubbles" else "${who.name} \u00B7 ${era.label} \u00B7 ${AeroBubbles.total} pops in all",
            TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
        )
        drawText(
            sub,
            color = Color.White.copy(alpha = 0.9f * textAlpha),
            topLeft = Offset(centre.x - sub.size.width / 2f, centre.y + 62.dp.toPx() + label.size.height + 2.dp.toPx()),
            shadow = Shadow(Color.Black.copy(alpha = 0.55f * textAlpha), Offset(0f, 2f), 6f),
        )
    }
}

/** The burst: a golden ring, confetti thrown out that falls back, and twinkling stars. [p] runs 0..1. */
private fun DrawScope.drawFanfare(c: Offset, p: Float) {
    val fade = if (p > 0.7f) (1f - p) / 0.3f else 1f
    val burst = 1f - (1f - (p / 0.6f).coerceIn(0f, 1f)).let { it * it }
    drawCircleRing(c, 30.dp.toPx() + 240.dp.toPx() * burst, Color(0xFFFFE27A).copy(alpha = 0.75f * fade), 4.dp.toPx() * (1f - p) + 1f)
    drawCircleRing(c, 20.dp.toPx() + 150.dp.toPx() * burst, Color.White.copy(alpha = 0.5f * fade), 2.dp.toPx() * (1f - p) + 1f)
    val colours = listOf(Color(0xFFFF6B8B), Color(0xFFFFD54F), Color(0xFF6BE4FF), Color(0xFF9CFF8A), Color(0xFFC49BFF))
    for (k in 0 until 40) {
        val angle = 2.0 * PI * k / 40 + (k % 5) * 0.09
        val speed = (130f + (k % 6) * 45f).dp.toPx()
        val x = c.x + cos(angle).toFloat() * speed * burst
        val y = c.y + sin(angle).toFloat() * speed * burst + 220.dp.toPx() * p * p - 60.dp.toPx() * p
        rotate(degrees = k * 40f + p * 540f, pivot = Offset(x, y)) {
            drawRect(
                colours[k % colours.size].copy(alpha = fade),
                topLeft = Offset(x, y),
                size = Size(5.dp.toPx(), 9.dp.toPx()),
            )
        }
    }
    for (k in 0 until 5) {
        val star = Offset(c.x + (k - 2) * 52.dp.toPx(), c.y - (90f + (k % 2) * 34f).dp.toPx() - 30.dp.toPx() * p)
        val s = (6f + 10f * abs(sin(2.0 * PI * (p * 3 + k * 0.2)).toFloat())).dp.toPx()
        drawLine(Color(0xFFFFF3B0).copy(alpha = fade), Offset(star.x - s, star.y), Offset(star.x + s, star.y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        drawLine(Color(0xFFFFF3B0).copy(alpha = fade), Offset(star.x, star.y - s), Offset(star.x, star.y + s), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(Color.White.copy(alpha = fade), radius = s * 0.3f, center = star)
    }
}

private fun DrawScope.drawCircleRing(c: Offset, radius: Float, colour: Color, width: Float) {
    drawCircle(colour, radius = radius, center = c, style = Stroke(width))
}

/**
 * What only the rare find has: a rainbow of rings that spreads out, a slow spinning sunburst behind her,
 * and falling stars in every colour. [p] runs 0..1 over the fanfare.
 */
private fun DrawScope.drawRareBurst(c: Offset, p: Float) {
    val fade = if (p > 0.8f) (1f - p) / 0.2f else 1f
    val grow = 1f - (1f - (p / 0.7f).coerceIn(0f, 1f)).let { it * it }
    // The rainbow rings.
    for (k in 0 until 6) {
        val hue = (k * 60f + p * 360f) % 360f
        drawCircleRing(c, 40.dp.toPx() + (70f + k * 26f).dp.toPx() * grow, Color.hsv(hue, 0.55f, 1f).copy(alpha = 0.55f * fade), 3.dp.toPx())
    }
    // The sunburst: wedges of light turning slowly behind the character.
    rotate(degrees = p * 120f, pivot = c) {
        for (k in 0 until 12) {
            val a0 = (k * 30f) * (PI / 180f).toFloat()
            val a1 = (k * 30f + 12f) * (PI / 180f).toFloat()
            val reach = (150f + 90f * grow).dp.toPx()
            val ray = Path().apply {
                moveTo(c.x, c.y)
                lineTo(c.x + cos(a0) * reach, c.y + sin(a0) * reach)
                lineTo(c.x + cos(a1) * reach, c.y + sin(a1) * reach)
                close()
            }
            drawPath(ray, Color.hsv((k * 30f + p * 200f) % 360f, 0.35f, 1f).copy(alpha = 0.16f * fade))
        }
    }
    // Stars drifting down in every colour.
    for (k in 0 until 24) {
        val x = c.x + ((k * 53) % 320 - 160).dp.toPx() * (0.5f + grow * 0.5f)
        val y = c.y - 180.dp.toPx() + ((k * 37) % 120).dp.toPx() + 380.dp.toPx() * ((p * (0.6f + (k % 5) * 0.12f) + k * 0.07f) % 1f)
        val size = (4f + (k % 4) * 2f).dp.toPx()
        val col = Color.hsv((k * 47f + p * 300f) % 360f, 0.4f, 1f).copy(alpha = 0.9f * fade)
        drawLine(col, Offset(x - size, y), Offset(x + size, y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        drawLine(col, Offset(x, y - size), Offset(x, y + size), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    }
}


// ---------------------------------------------------------------------------------------------
// The cast: six original characters in a clean, modern anime style (proper proportions, big shaded
// eyes with lashes and highlights, flowing hair with a sheen, a school or stage outfit), drawn with
// paths, no pictures. Golden bubble #1 is Aoi, #2 Hikari, and so on, round and round.
// ---------------------------------------------------------------------------------------------

private enum class Hair { Long, TwinTails, Ponytail, Bob }
private enum class Gear { Bow, Headphones, WitchHat, Hairpin, CatEars, Beret, Halo }

private class Character(
    val name: String,
    /** What she says when the golden bubble pops. */
    val line: String,
    val hair: Color,
    val eyes: Color,
    val outfit: Color,
    val trim: Color,
    val ribbon: Color,
    val style: Hair,
    val gear: Gear,
    /** Hair in rainbow-pastel holographic colours instead of one colour (the rare character). */
    val holo: Boolean = false,
)

private val CAST = listOf(
    Character("Aoi", "Nice pop!", Color(0xFF26304F), Color(0xFF3FA7E0), Color(0xFFF4F6FA), Color(0xFF1F2F57), Color(0xFFE23B55), Hair.Long, Gear.Hairpin),
    Character("Hikari", "Pop pop pop!", Color(0xFFFFB347), Color(0xFFD9544D), Color(0xFFFFFFFF), Color(0xFFE23B55), Color(0xFFFF6F91), Hair.TwinTails, Gear.Bow),
    Character("Yuki", "Beat drop!", Color(0xFFDDE8F5), Color(0xFF6FA8FF), Color(0xFF39445E), Color(0xFF8FD3FF), Color(0xFF8FD3FF), Hair.Bob, Gear.Headphones),
    Character("Mizuki", "Magic!", Color(0xFF7A4BC8), Color(0xFFFFC857), Color(0xFF2B2253), Color(0xFFFFD36B), Color(0xFFFFD36B), Hair.Long, Gear.WitchHat),
    Character("Rin", "Nyaa~!", Color(0xFF3B2A3A), Color(0xFF58C79A), Color(0xFFF3E4EE), Color(0xFFE15C8E), Color(0xFFE15C8E), Hair.Ponytail, Gear.CatEars),
    Character("Akari", "Kon kon!", Color(0xFFE2506B), Color(0xFFF2B33D), Color(0xFFFFFFFF), Color(0xFF2F3E6B), Color(0xFFFFD36B), Hair.Bob, Gear.Beret),
)

/** The rare find: one golden bubble in [AeroBubbles.RARE_ONE_IN] brings her instead of the six above. */
private val RARE_CHARACTER = Character(
    "Hoshi", "You found me~!",
    Color(0xFFB69CFF), Color(0xFFFFD54F), Color(0xFF1B1F4B), Color(0xFFFFE27A), Color(0xFFFF7BD5),
    Hair.Long, Gear.Halo, holo = true,
)

private fun darker(c: Color, k: Float) = Color(c.red * k, c.green * k, c.blue * k, 1f)

/** A white speech bubble with a tail pointing down at [tip]'s x, centred on [tip]. [size] 0..1 scales it in and out. */
private fun DrawScope.drawSpeech(tip: Offset, text: androidx.compose.ui.text.TextLayoutResult, size: Float) {
    if (size <= 0.02f) return
    val padX = 12.dp.toPx() * size
    val padY = 7.dp.toPx() * size
    val w = (text.size.width + 24.dp.toPx()) * size
    val h = (text.size.height + 14.dp.toPx()) * size
    val left = tip.x - w / 2f
    val top = tip.y - h - 8.dp.toPx() * size
    drawRoundRect(Color.White.copy(alpha = 0.96f * size.coerceAtMost(1f)), topLeft = Offset(left, top), size = Size(w, h), cornerRadius = CornerRadius(h / 2f, h / 2f))
    val tail = Path().apply {
        moveTo(tip.x - 7.dp.toPx() * size, top + h - 1f)
        lineTo(tip.x + 3.dp.toPx() * size, top + h - 1f)
        lineTo(tip.x, tip.y)
        close()
    }
    drawPath(tail, Color.White.copy(alpha = 0.96f * size.coerceAtMost(1f)))
    if (size > 0.85f) drawText(text, topLeft = Offset(left + padX, top + padY))
}

/** The art style of a decade of anime, taken from the year of the song that is playing. */
private enum class Era(val label: String) { E80("80s style"), E90("90s style"), E00("2000s style"), E10("2010s style") }

/** Unknown years and anything from 2010 on use the newest style. */
private fun eraOf(year: Int): Era = when {
    year in 1..1989 -> Era.E80
    year in 1990..1999 -> Era.E90
    year in 2000..2009 -> Era.E00
    else -> Era.E10
}

/**
 * What changes with the decade: the 80s have thick dark outlines, tanned skin, small round eyes and bold
 * cream streaks in puffy hair; the 90s sharper hair with cream streaks, tall eyes and freckle lines; the
 * 2000s big glossy eyes with a bright lower half, pale skin, blush and white shards in the hair; the
 * 2010s soft pastel shading, outlines of the skin's own colour and a wide gentle sheen on the hair.
 */
private class EraStyle(
    val skin: Color,
    val skinShade: Color,
    val outline: Float,
    val outlineColour: Color,
    val eyeW: Float,
    val eyeH: Float,
    val lash: Float,
    val brow: Float,
    val blush: Float,
    val freckles: Boolean,
    val glossyEyes: Boolean,
    val darkEyes: Boolean,
    val doubleHighlight: Boolean,
)

private fun styleOf(era: Era) = when (era) {
    Era.E80 -> EraStyle(Color(0xFFF2CFA8), Color(0xFFD9A06E), 0.034f, Color(0xFF3A2418), 0.85f, 0.85f, 0.030f, 0.032f, 0f, false, false, true, false)
    Era.E90 -> EraStyle(Color(0xFFFBDDBF), Color(0xFFE8B896), 0.024f, Color(0xFF3A2A33), 0.95f, 1.12f, 0.034f, 0.022f, 0.14f, true, false, false, true)
    Era.E00 -> EraStyle(Color(0xFFFFEBE0), Color(0xFFF3C9B8), 0.016f, Color(0xFF4A2F3A), 1.05f, 1.18f, 0.045f, 0.018f, 0.45f, false, true, false, true)
    Era.E10 -> EraStyle(Color(0xFFFFF0E8), Color(0xFFF6D3C4), 0.008f, Color(0xFFB88477), 1.10f, 1.10f, 0.026f, 0.016f, 0.32f, false, false, false, false)
}

private fun lighter(c: Color, k: Float = 0.45f) = Color(c.red + (1f - c.red) * k, c.green + (1f - c.green) * k, c.blue + (1f - c.blue) * k, 1f)

private fun Path.m(o: Offset) = moveTo(o.x, o.y)
private fun Path.l(o: Offset) = lineTo(o.x, o.y)
private fun Path.cu(a: Offset, b: Offset, d: Offset) = cubicTo(a.x, a.y, b.x, b.y, d.x, d.y)

/**
 * One character as a bust: [s] px is the height of her head, centred on [c], with the shoulders reaching
 * about 1.5 heads below (the caller cuts the picture off there). Order of drawing: the hair behind, neck,
 * shoulders and uniform, the head, the face, the fringe and side locks, the accessory. [t] (0..1, the
 * fanfare's progress) drives the sway of the hair and the blinking.
 */
private fun DrawScope.drawCharacter(c: Offset, s: Float, ch: Character, t: Float, scratch: Path, era: Era = Era.E10) {
    if (s < 2f) return
    val st = styleOf(era)
    val skin = st.skin
    val skinShade = st.skinShade
    val ink = Color(0xFF2B2240)
    val hairDark = darker(ch.hair, 0.72f)
    val hairLight = lighter(ch.hair)
    val sway = sin(t * 2.0 * PI * 3.0).toFloat()
    val blink = ((t * 9f) % 1f) > 0.94f
    fun p(x: Float, y: Float) = Offset(c.x + x * s, c.y + y * s)
    val hairBrush = if (ch.holo) {
        Brush.verticalGradient(
            listOf(Color(0xFFFF9BD8), Color(0xFFB69CFF), Color(0xFF7FE7FF)),
            startY = c.y - 0.5f * s,
            endY = c.y + 1.7f * s,
        )
    } else {
        Brush.verticalGradient(listOf(ch.hair, hairDark), startY = c.y - 0.5f * s, endY = c.y + 1.7f * s)
    }

    /** The decade's line art around whatever was just drawn into [scratch]. */
    fun outline() {
        if (st.outline > 0.005f) drawPath(scratch, st.outlineColour, style = Stroke(st.outline * s, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }

    rotate(degrees = 2.5f * sway, pivot = p(0f, 1.5f)) {
        // The hair behind.
        when (ch.style) {
            Hair.Long -> {
                scratch.reset()
                scratch.m(p(-0.50f, -0.20f)); scratch.cu(p(-0.72f, 0.50f), p(-0.62f, 1.30f), p(-0.42f, 1.75f))
                scratch.l(p(0.42f, 1.75f)); scratch.cu(p(0.62f, 1.30f), p(0.72f, 0.50f), p(0.50f, -0.20f)); scratch.close()
                drawPath(scratch, hairBrush)
                outline()
            }
            Hair.Bob -> {
                scratch.reset()
                scratch.m(p(-0.50f, -0.10f)); scratch.cu(p(-0.62f, 0.55f), p(-0.52f, 0.80f), p(-0.36f, 0.84f))
                scratch.l(p(0.36f, 0.84f)); scratch.cu(p(0.52f, 0.80f), p(0.62f, 0.55f), p(0.50f, -0.10f)); scratch.close()
                drawPath(scratch, hairBrush)
                outline()
            }
            Hair.TwinTails -> {
                drawCircle(hairDark, radius = 0.50f * s, center = p(0f, -0.02f))
                for (side in listOf(-1f, 1f)) {
                    val sw = 0.06f * sway * side
                    scratch.reset()
                    scratch.m(p(side * 0.40f, -0.20f)); scratch.cu(p(side * 1.00f + sw, 0.10f), p(side * 1.05f + sw, 1.00f), p(side * 0.85f + sw, 1.80f))
                    scratch.cu(p(side * 0.60f + sw, 1.10f), p(side * 0.58f, 0.50f), p(side * 0.36f, 0.15f)); scratch.close()
                    drawPath(scratch, hairBrush)
                outline()
                }
            }
            Hair.Ponytail -> {
                drawCircle(hairDark, radius = 0.50f * s, center = p(0f, -0.02f))
                scratch.reset()
                scratch.m(p(0.30f, -0.45f)); scratch.cu(p(1.05f + 0.05f * sway, -0.50f), p(1.00f, 0.60f), p(0.70f, 1.55f))
                scratch.cu(p(0.62f, 0.90f), p(0.50f, 0.10f), p(0.30f, -0.10f)); scratch.close()
                drawPath(scratch, hairBrush)
                outline()
            }
        }

        // Neck, shoulders and the uniform: a V of collar, a skin-coloured neckline and a ribbon bow.
        scratch.reset()
        scratch.m(p(-0.13f, 0.45f)); scratch.l(p(0.13f, 0.45f)); scratch.l(p(0.17f, 0.95f)); scratch.l(p(-0.17f, 0.95f)); scratch.close()
        drawPath(scratch, skinShade)
        scratch.reset()
        scratch.m(p(-1.05f, 1.62f)); scratch.cu(p(-1.00f, 1.05f), p(-0.55f, 0.86f), p(-0.14f, 0.80f))
        scratch.l(p(0.14f, 0.80f)); scratch.cu(p(0.55f, 0.86f), p(1.00f, 1.05f), p(1.05f, 1.62f)); scratch.close()
        drawPath(scratch, ch.outfit)
        outline()
        scratch.reset()
        scratch.m(p(-0.16f, 0.80f)); scratch.l(p(0.16f, 0.80f)); scratch.l(p(0f, 1.08f)); scratch.close()
        drawPath(scratch, skin)
        for (side in listOf(-1f, 1f)) {
            scratch.reset()
            scratch.m(p(side * 0.16f, 0.80f)); scratch.l(p(side * 0.80f, 1.06f)); scratch.l(p(side * 0.10f, 1.52f)); scratch.l(p(0f, 1.08f)); scratch.close()
            drawPath(scratch, ch.trim)
            drawLine(Color.White.copy(alpha = 0.75f), p(side * 0.74f, 1.08f), p(side * 0.12f, 1.46f), strokeWidth = 0.025f * s)
        }
        // The bow at the chest.
        for (side in listOf(-1f, 1f)) {
            scratch.reset()
            scratch.m(p(0f, 1.20f)); scratch.l(p(side * 0.26f, 1.08f)); scratch.l(p(side * 0.26f, 1.34f)); scratch.close()
            drawPath(scratch, ch.ribbon)
        }
        drawCircle(darker(ch.ribbon, 0.85f), radius = 0.05f * s, center = p(0f, 1.20f))

        // The head, with a pointed chin and a soft shade towards it.
        scratch.reset()
        scratch.m(p(-0.40f, -0.05f)); scratch.cu(p(-0.40f, 0.45f), p(-0.18f, 0.62f), p(0f, 0.66f))
        scratch.cu(p(0.18f, 0.62f), p(0.40f, 0.45f), p(0.40f, -0.05f)); scratch.cu(p(0.40f, -0.40f), p(0.20f, -0.52f), p(0f, -0.52f))
        scratch.cu(p(-0.20f, -0.52f), p(-0.40f, -0.40f), p(-0.40f, -0.05f)); scratch.close()
        drawPath(scratch, Brush.verticalGradient(listOf(skin, skin, skinShade), startY = c.y - 0.3f * s, endY = c.y + 0.7f * s))
        outline()

        // The face, in the decade's style: eye size and shape, lashes, brows, blush, freckles.
        val ew = st.eyeW
        val eh = st.eyeH
        for (side in listOf(-1f, 1f)) {
            val ex = side * 0.19f
            val ey = 0.16f
            val iris = if (side > 0f) (ch.eyes2 ?: ch.eyes) else ch.eyes
            if (blink) {
                drawArc(ink, startAngle = 20f, sweepAngle = 140f, useCenter = false, topLeft = p(ex - 0.12f * ew, ey - 0.06f), size = Size(0.24f * ew * s, 0.12f * s), style = Stroke(0.03f * s, cap = StrokeCap.Round))
            } else {
                drawOval(Color.White, topLeft = p(ex - 0.115f * ew, ey - 0.15f * eh), size = Size(0.23f * ew * s, 0.30f * eh * s))
                val irisColours = if (st.darkEyes) {
                    listOf(Color(0xFF2B1A12), Color(0xFF4A2C1B), Color(0xFF6B4A33))
                } else {
                    listOf(darker(iris, 0.55f), iris, lighter(iris))
                }
                drawOval(
                    Brush.verticalGradient(irisColours, startY = c.y + (ey - 0.13f * eh) * s, endY = c.y + (ey + 0.13f * eh) * s),
                    topLeft = p(ex - 0.085f * ew, ey - 0.13f * eh),
                    size = Size(0.17f * ew * s, 0.27f * eh * s),
                )
                drawOval(ink, topLeft = p(ex - 0.04f * ew, ey - 0.06f * eh), size = Size(0.08f * ew * s, 0.14f * eh * s))
                if (st.glossyEyes) {
                    // The 2000s eye: a bright crescent across the lower half of the iris.
                    drawOval(lighter(iris, 0.6f).copy(alpha = 0.6f), topLeft = p(ex - 0.07f * ew, ey + 0.01f * eh), size = Size(0.14f * ew * s, 0.10f * eh * s))
                }
                drawCircle(Color.White, radius = (if (era == Era.E10) 0.036f else 0.03f) * s, center = p(ex - 0.03f * ew, ey - 0.08f * eh))
                if (st.doubleHighlight) drawCircle(Color.White.copy(alpha = 0.8f), radius = 0.014f * s, center = p(ex + 0.035f * ew, ey + 0.07f * eh))
                drawArc(ink, startAngle = 195f, sweepAngle = 150f, useCenter = false, topLeft = p(ex - 0.125f * ew, ey - 0.17f * eh), size = Size(0.25f * ew * s, 0.30f * eh * s), style = Stroke(st.lash * s, cap = StrokeCap.Round))
                drawLine(ink, p(ex + side * 0.12f * ew, ey - 0.06f * eh), p(ex + side * 0.165f * ew, ey - 0.10f * eh), strokeWidth = st.lash * 0.9f * s, cap = StrokeCap.Round)
            }
            drawArc(hairDark, startAngle = 200f, sweepAngle = 110f, useCenter = false, topLeft = p(ex - 0.11f, ey - 0.30f * eh), size = Size(0.22f * s, 0.16f * s), style = Stroke(st.brow * s, cap = StrokeCap.Round))
            if (st.blush > 0f) {
                val cheek = if (era == Era.E10) 0.13f else 0.11f
                drawCircle(
                    Brush.radialGradient(listOf(Color(0xFFFF8FA8).copy(alpha = st.blush), Color.Transparent), center = p(side * 0.28f, 0.34f), radius = cheek * s),
                    radius = cheek * s,
                    center = p(side * 0.28f, 0.34f),
                )
            }
            if (st.freckles) {
                for (k in 0..2) {
                    drawLine(skinShade, p(side * (0.22f + k * 0.045f), 0.31f), p(side * (0.235f + k * 0.045f), 0.34f), strokeWidth = 0.012f * s, cap = StrokeCap.Round)
                }
            }
        }
        drawLine(skinShade, p(0f, 0.31f), p(0.018f, 0.35f), strokeWidth = 0.016f * s, cap = StrokeCap.Round)
        drawArc(Color(0xFFD1485F), startAngle = 10f, sweepAngle = 160f, useCenter = true, topLeft = p(-0.07f, 0.41f), size = Size(0.14f * s, 0.10f * s))

        // The fringe in pointed locks, with the sheen of the hair, and the locks that frame the face.
        scratch.reset()
        scratch.m(p(-0.47f, 0.03f)); scratch.cu(p(-0.55f, -0.70f), p(0.55f, -0.70f), p(0.47f, 0.03f))
        scratch.l(p(0.36f, 0.00f)); scratch.l(p(0.30f, 0.14f)); scratch.l(p(0.16f, -0.06f)); scratch.l(p(0.04f, 0.18f))
        scratch.l(p(-0.10f, -0.06f)); scratch.l(p(-0.24f, 0.12f)); scratch.l(p(-0.36f, -0.02f)); scratch.close()
        drawPath(scratch, hairBrush)
                outline()
        val cream = Color(0xFFFFE7B5)
        when (era) {
            Era.E80 -> for (k in 0..2) {
                // Bold cream streaks in puffy hair.
                drawArc(cream.copy(alpha = 0.9f), startAngle = 200f + k * 28f, sweepAngle = 18f, useCenter = false, topLeft = p(-0.40f + k * 0.02f, -0.54f + k * 0.03f), size = Size((0.80f - k * 0.04f) * s, (0.74f - k * 0.06f) * s), style = Stroke(0.045f * s, cap = StrokeCap.Round))
            }
            Era.E90 -> {
                for (k in 0..1) {
                    drawArc(cream.copy(alpha = 0.85f), startAngle = 205f + k * 40f, sweepAngle = 22f, useCenter = false, topLeft = p(-0.40f, -0.54f), size = Size(0.80f * s, 0.74f * s), style = Stroke(0.03f * s, cap = StrokeCap.Round))
                }
                for (k in 0..3) {
                    // Short sharp strokes through the fringe.
                    drawLine(cream.copy(alpha = 0.8f), p(-0.30f + 0.17f * k, -0.40f + (k % 2) * 0.05f), p(-0.24f + 0.17f * k, -0.28f + (k % 2) * 0.05f), strokeWidth = 0.022f * s, cap = StrokeCap.Round)
                }
            }
            Era.E00 -> for (k in 0..4) {
                // White shards: thin spikes of light in the fringe.
                val x = -0.30f + 0.15f * k
                scratch.reset()
                scratch.m(p(x, -0.48f)); scratch.l(p(x + 0.035f, -0.28f)); scratch.l(p(x - 0.035f, -0.28f)); scratch.close()
                drawPath(scratch, Color.White.copy(alpha = 0.75f))
            }
            Era.E10 -> {
                // A wide soft sheen and one round glint.
                drawArc(hairLight.copy(alpha = 0.55f), startAngle = 205f, sweepAngle = 50f, useCenter = false, topLeft = p(-0.40f, -0.54f), size = Size(0.80f * s, 0.74f * s), style = Stroke(0.05f * s, cap = StrokeCap.Round))
                drawCircle(Color.White.copy(alpha = 0.7f), radius = 0.022f * s, center = p(-0.22f, -0.40f))
            }
        }
        for (side in listOf(-1f, 1f)) {
            scratch.reset()
            scratch.m(p(side * 0.44f, -0.05f)); scratch.cu(p(side * 0.52f, 0.30f), p(side * 0.50f, 0.70f), p(side * 0.40f, 1.05f))
            scratch.cu(p(side * 0.36f, 0.70f), p(side * 0.34f, 0.35f), p(side * 0.30f, 0.05f)); scratch.close()
            drawPath(scratch, hairBrush)
                outline()
        }

        // The accessory.
        when (ch.gear) {
            Gear.Bow -> for (side in listOf(-1f, 1f)) {
                scratch.reset()
                scratch.m(p(0.36f, -0.46f)); scratch.l(p(0.36f + side * 0.22f, -0.58f)); scratch.l(p(0.36f + side * 0.22f, -0.34f)); scratch.close()
                drawPath(scratch, ch.ribbon)
                drawCircle(darker(ch.ribbon, 0.85f), radius = 0.045f * s, center = p(0.36f, -0.46f))
            }
            Gear.Headphones -> {
                drawArc(ch.trim, startAngle = 180f, sweepAngle = 180f, useCenter = false, topLeft = p(-0.50f, -0.56f), size = Size(1.00f * s, 1.05f * s), style = Stroke(0.07f * s, cap = StrokeCap.Round))
                drawRoundRect(ch.trim, topLeft = p(-0.58f, 0.00f), size = Size(0.15f * s, 0.30f * s), cornerRadius = CornerRadius(0.06f * s, 0.06f * s))
                drawRoundRect(ch.trim, topLeft = p(0.43f, 0.00f), size = Size(0.15f * s, 0.30f * s), cornerRadius = CornerRadius(0.06f * s, 0.06f * s))
            }
            Gear.WitchHat -> {
                val tip = 0.06f * sway
                scratch.reset()
                scratch.m(p(-0.42f, -0.42f)); scratch.l(p(0.08f + tip, -1.25f)); scratch.l(p(0.42f, -0.42f)); scratch.close()
                drawPath(scratch, ch.outfit)
                drawOval(darker(ch.outfit, 0.85f), topLeft = p(-0.72f, -0.54f), size = Size(1.44f * s, 0.30f * s))
                drawRect(ch.trim, topLeft = p(-0.41f, -0.52f), size = Size(0.82f * s, 0.08f * s))
                drawCircle(ch.trim, radius = 0.05f * s, center = p(0.10f + tip * 0.5f, -0.78f))
            }
            Gear.Hairpin -> {
                val star = p(-0.30f, -0.18f)
                scratch.reset()
                scratch.m(Offset(star.x, star.y - 0.12f * s)); scratch.l(Offset(star.x + 0.035f * s, star.y - 0.035f * s))
                scratch.l(Offset(star.x + 0.12f * s, star.y)); scratch.l(Offset(star.x + 0.035f * s, star.y + 0.035f * s))
                scratch.l(Offset(star.x, star.y + 0.12f * s)); scratch.l(Offset(star.x - 0.035f * s, star.y + 0.035f * s))
                scratch.l(Offset(star.x - 0.12f * s, star.y)); scratch.l(Offset(star.x - 0.035f * s, star.y - 0.035f * s)); scratch.close()
                drawPath(scratch, ch.ribbon)
            }
            Gear.CatEars -> for (side in listOf(-1f, 1f)) {
                scratch.reset()
                scratch.m(p(side * 0.46f, -0.30f)); scratch.l(p(side * 0.40f, -0.82f)); scratch.l(p(side * 0.10f, -0.54f)); scratch.close()
                drawPath(scratch, ch.hair)
                scratch.reset()
                scratch.m(p(side * 0.40f, -0.38f)); scratch.l(p(side * 0.37f, -0.68f)); scratch.l(p(side * 0.19f, -0.50f)); scratch.close()
                drawPath(scratch, Color(0xFFFFB3C8))
            }
            Gear.Halo -> {
                // A glowing halo floating over her head and a gold star pin on each side.
                val glow = 0.6f + 0.4f * sin(t * 2.0 * PI * 5.0).toFloat()
                drawOval(Color(0xFFFFE27A).copy(alpha = 0.30f * glow), topLeft = p(-0.36f, -0.90f), size = Size(0.72f * s, 0.24f * s), style = Stroke(0.12f * s))
                drawOval(Color(0xFFFFF3B0), topLeft = p(-0.32f, -0.86f), size = Size(0.64f * s, 0.16f * s), style = Stroke(0.035f * s))
                for (side in listOf(-1f, 1f)) {
                    val star = p(side * 0.38f, -0.20f)
                    scratch.reset()
                    scratch.m(Offset(star.x, star.y - 0.11f * s)); scratch.l(Offset(star.x + 0.03f * s, star.y - 0.03f * s))
                    scratch.l(Offset(star.x + 0.11f * s, star.y)); scratch.l(Offset(star.x + 0.03f * s, star.y + 0.03f * s))
                    scratch.l(Offset(star.x, star.y + 0.11f * s)); scratch.l(Offset(star.x - 0.03f * s, star.y + 0.03f * s))
                    scratch.l(Offset(star.x - 0.11f * s, star.y)); scratch.l(Offset(star.x - 0.03f * s, star.y - 0.03f * s)); scratch.close()
                    drawPath(scratch, ch.trim)
                }
            }
            Gear.Beret -> {
                rotate(degrees = -8f, pivot = p(0f, -0.50f)) {
                    drawOval(ch.trim, topLeft = p(-0.52f, -0.66f), size = Size(1.04f * s, 0.38f * s))
                    drawCircle(darker(ch.trim, 0.8f), radius = 0.04f * s, center = p(0f, -0.68f))
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// The counter for the rare pop.
// ---------------------------------------------------------------------------------------------

/**
 * A small badge at the top right with the golden bubble count: it slides in for a few seconds after
 * every golden pop (the count is saved with the other bubble counters, and also shown in Settings and
 * in Clean screen, where this badge steps aside because the counters are already on screen).
 */
@Composable
fun GoldenCounterBadge() {
    val version = AeroBubbles.goldenVersion
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(version) {
        if (version > 0) {
            visible = true
            delay(4500)
            visible = false
        }
    }
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible && !UiReveal.cleanScreen,
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 10.dp, end = 12.dp),
            enter = fadeIn() + slideInVertically { -it * 2 },
            exit = fadeOut() + slideOutVertically { -it * 2 },
        ) {
            GoldenCounterPill()
        }
    }
}

/** "★ 7 golden" in a gold-rimmed glass pill. */
@Composable
internal fun GoldenCounterPill() {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color(0xFF3A2A00).copy(alpha = 0.62f),
        contentColor = Color(0xFFFFE27A),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("\u2605", fontSize = 16.sp)
            Text("  ${AeroBubbles.goldenCount} golden", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}
