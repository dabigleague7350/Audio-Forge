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
import androidx.compose.ui.graphics.drawscope.rotate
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

/**
 * The fanfare of a golden bubble (1 in 100): a golden ring, confetti, twinkling stars, one of six
 * little anime-style characters (a different one each time, shouting a catchphrase) popping up where
 * the bubble was, and "Golden bubble #N", the running count. It is drawn above everything, takes no
 * touches, and plays out in about two seconds.
 */
@Composable
fun GoldenFanfareOverlay() {
    val version = AeroBubbles.goldenVersion
    val progress = remember { Animatable(1f) }
    val measurer = rememberTextMeasurer()
    val hairPath = remember { Path() }
    LaunchedEffect(version) {
        if (version > 0) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(FANFARE_MS, easing = LinearEasing))
        }
    }
    val p = progress.value
    if (p >= 1f) return
    Canvas(Modifier.fillMaxSize()) {
        val centre = Offset(
            AeroBubbles.goldenX.coerceIn(size.width * 0.18f, size.width * 0.82f),
            AeroBubbles.goldenY.coerceIn(size.height * 0.25f, size.height * 0.80f),
        )
        drawFanfare(centre, p)
        // The mascot pops up with a little overshoot, stays, and shrinks away at the end.
        val pop = (p / 0.18f).coerceIn(0f, 1f)
        val overshoot = 1f + 0.25f * sin(PI * pop).toFloat()
        val leave = if (p > 0.85f) (1f - p) / 0.15f else 1f
        val scale = pop * overshoot * leave
        val number = AeroBubbles.goldenCount
        val girl = 74.dp.toPx() * scale
        val who = CAST[(number - 1).coerceAtLeast(0) % CAST.size]
        val hop = 14.dp.toPx() * sin(PI * p * 3).toFloat().coerceAtLeast(0f)
        drawCharacter(Offset(centre.x, centre.y - 30.dp.toPx() - hop), girl, who, p, hairPath)
        // The catchphrase, in a speech bubble above the head.
        if (scale > 0.6f) {
            val said = measurer.measure(who.line, TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF3A2A4A)))
            drawSpeech(Offset(centre.x + girl * 0.15f, centre.y - 30.dp.toPx() - hop - girl * (if (who.gear == Gear.WitchHat) 1.12f else 0.78f)), said, pop * leave)
        }
        // The counter.
        val label = measurer.measure(
            "Golden bubble #$number!",
            TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
        )
        val textAlpha = (leave * (p / 0.1f).coerceIn(0f, 1f))
        drawText(
            label,
            color = Color(0xFFFFE27A).copy(alpha = textAlpha),
            topLeft = Offset(centre.x - label.size.width / 2f, centre.y + 62.dp.toPx()),
            shadow = Shadow(Color.Black.copy(alpha = 0.6f * textAlpha), Offset(0f, 3f), 8f),
        )
        // Who it is, and how many bubbles it took.
        val sub = measurer.measure(
            "${who.name} \u00B7 ${AeroBubbles.total} pops in all",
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


// ---------------------------------------------------------------------------------------------
// The cast: six original characters, drawn with paths (no pictures). Golden bubble #1 is Mochi,
// #2 Kuro, and so on, round and round, so the rare pop is a little different every time.
// ---------------------------------------------------------------------------------------------

private enum class Hair { TwinTails, CatBob, Spiky, LongWitch, Bob, FoxLong }
private enum class Gear { Bow, CatEars, Headband, WitchHat, Headphones, FoxEars }
private enum class Face { Shiny, Wink, Happy, Stars }

private class Character(
    val name: String,
    /** What they shout when the golden bubble pops. */
    val line: String,
    val hair: Color,
    val eyes: Color,
    val outfit: Color,
    val trim: Color,
    val style: Hair,
    val gear: Gear,
    val face: Face,
)

private val CAST = listOf(
    Character("Mochi", "Nice pop!", Color(0xFFFF8FB8), Color(0xFFB04C9A), Color(0xFFFFFFFF), Color(0xFFFF5C8A), Hair.TwinTails, Gear.Bow, Face.Shiny),
    Character("Kuro", "Nyaa~!", Color(0xFF4A4468), Color(0xFF4FC3F7), Color(0xFF7E6BD6), Color(0xFFFFE27A), Hair.CatBob, Gear.CatEars, Face.Wink),
    Character("Ren", "Pop pop pop!", Color(0xFFFF9A3C), Color(0xFF2E8B57), Color(0xFF3DBE8B), Color(0xFFFFFFFF), Hair.Spiky, Gear.Headband, Face.Happy),
    Character("Mira", "Magic!", Color(0xFF9B7BFF), Color(0xFFFFC857), Color(0xFF4A3B8F), Color(0xFFFFE27A), Hair.LongWitch, Gear.WitchHat, Face.Stars),
    Character("Sora", "Beat drop!", Color(0xFF7CCBFF), Color(0xFF2B6FD6), Color(0xFFFFFFFF), Color(0xFF39C2E8), Hair.Bob, Gear.Headphones, Face.Shiny),
    Character("Hana", "Kon kon!", Color(0xFF8BE08A), Color(0xFFE0A030), Color(0xFFE5484D), Color(0xFFFFE27A), Hair.FoxLong, Gear.FoxEars, Face.Wink),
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

/**
 * One character, [s] px tall, head centred on [c]: back hair and ears, the body with a waving arm,
 * the head, the fringe, the face and the accessory. [t] (0..1, the fanfare's progress) drives the wave.
 */
private fun DrawScope.drawCharacter(c: Offset, s: Float, ch: Character, t: Float, scratch: Path) {
    if (s < 2f) return
    val skin = Color(0xFFFFE3D1)
    val ink = Color(0xFF3A2A4A)
    val hair = ch.hair
    val hairDark = darker(hair, 0.78f)
    val wave = sin(t * 2.0 * PI * 5.0).toFloat()

    // Behind the head: the hair that hangs down, and animal ears.
    when (ch.style) {
        Hair.TwinTails -> {
            rotate(degrees = 14f, pivot = Offset(c.x - s * 0.50f, c.y)) {
                drawOval(hairDark, topLeft = Offset(c.x - s * 0.64f, c.y - s * 0.05f), size = Size(s * 0.26f, s * 0.78f))
            }
            rotate(degrees = -14f, pivot = Offset(c.x + s * 0.50f, c.y)) {
                drawOval(hairDark, topLeft = Offset(c.x + s * 0.38f, c.y - s * 0.05f), size = Size(s * 0.26f, s * 0.78f))
            }
        }
        Hair.LongWitch, Hair.FoxLong ->
            drawOval(hairDark, topLeft = Offset(c.x - s * 0.52f, c.y - s * 0.10f), size = Size(s * 1.04f, s * 1.18f))
        Hair.Bob, Hair.CatBob ->
            drawRoundRect(hairDark, topLeft = Offset(c.x - s * 0.54f, c.y - s * 0.14f), size = Size(s * 1.08f, s * 0.84f), cornerRadius = CornerRadius(s * 0.32f, s * 0.32f))
        Hair.Spiky -> Unit
    }
    drawCircle(hairDark, radius = s * 0.52f, center = Offset(c.x, c.y - s * 0.02f))
    if (ch.gear == Gear.CatEars || ch.gear == Gear.FoxEars) {
        val fox = ch.gear == Gear.FoxEars
        for (side in listOf(-1f, 1f)) {
            scratch.reset()
            scratch.moveTo(c.x + side * s * 0.46f, c.y - s * 0.12f)
            scratch.lineTo(c.x + side * s * (if (fox) 0.50f else 0.52f), c.y - s * (if (fox) 0.72f else 0.62f))
            scratch.lineTo(c.x + side * s * 0.14f, c.y - s * 0.40f)
            scratch.close()
            drawPath(scratch, hair)
            scratch.reset()
            scratch.moveTo(c.x + side * s * 0.40f, c.y - s * 0.20f)
            scratch.lineTo(c.x + side * s * 0.46f, c.y - s * 0.54f)
            scratch.lineTo(c.x + side * s * 0.22f, c.y - s * 0.38f)
            scratch.close()
            drawPath(scratch, Color(0xFFFFB3C8))
        }
    }

    // The body: a dress or jacket with a collar, two legs and the arms (one waves).
    scratch.reset()
    scratch.moveTo(c.x - s * 0.22f, c.y + s * 0.42f)
    scratch.lineTo(c.x + s * 0.22f, c.y + s * 0.42f)
    scratch.lineTo(c.x + s * 0.34f, c.y + s * 0.92f)
    scratch.lineTo(c.x - s * 0.34f, c.y + s * 0.92f)
    scratch.close()
    drawPath(scratch, ch.outfit)
    drawRect(ch.trim, topLeft = Offset(c.x - s * 0.34f, c.y + s * 0.86f), size = Size(s * 0.68f, s * 0.06f))
    drawRect(skin, topLeft = Offset(c.x - s * 0.20f, c.y + s * 0.92f), size = Size(s * 0.14f, s * 0.16f))
    drawRect(skin, topLeft = Offset(c.x + s * 0.06f, c.y + s * 0.92f), size = Size(s * 0.14f, s * 0.16f))
    val armWidth = s * 0.10f
    val shoulderL = Offset(c.x - s * 0.20f, c.y + s * 0.50f)
    val shoulderR = Offset(c.x + s * 0.20f, c.y + s * 0.50f)
    val handL = Offset(c.x - s * 0.36f, c.y + s * 0.80f)
    val handR = Offset(c.x + s * (0.42f + 0.04f * wave), c.y + s * (0.20f + 0.05f * wave))
    drawLine(ch.outfit, shoulderL, handL, strokeWidth = armWidth, cap = StrokeCap.Round)
    drawLine(ch.outfit, shoulderR, handR, strokeWidth = armWidth, cap = StrokeCap.Round)
    drawCircle(skin, radius = s * 0.055f, center = handL)
    drawCircle(skin, radius = s * 0.055f, center = handR)

    // The head.
    drawCircle(skin, radius = s * 0.44f, center = Offset(c.x, c.y + s * 0.06f))

    // The fringe (or the spikes).
    if (ch.style == Hair.Spiky) {
        val pts = listOf(
            -0.46f to 0.02f, -0.52f to -0.30f, -0.30f to -0.22f, -0.28f to -0.60f, -0.10f to -0.30f, 0.05f to -0.68f,
            0.16f to -0.30f, 0.34f to -0.58f, 0.36f to -0.22f, 0.54f to -0.30f, 0.46f to 0.02f, 0.30f to -0.06f,
            0.12f to 0.10f, -0.04f to -0.06f, -0.24f to 0.10f, -0.34f to -0.04f,
        )
        scratch.reset()
        pts.forEachIndexed { i, (x, y) ->
            if (i == 0) scratch.moveTo(c.x + x * s, c.y + y * s) else scratch.lineTo(c.x + x * s, c.y + y * s)
        }
        scratch.close()
        drawPath(scratch, hair)
    } else {
        drawArc(hair, startAngle = 180f, sweepAngle = 180f, useCenter = true, topLeft = Offset(c.x - s * 0.47f, c.y - s * 0.40f), size = Size(s * 0.94f, s * 0.94f))
        scratch.reset()
        scratch.moveTo(c.x - s * 0.44f, c.y + s * 0.06f)
        scratch.lineTo(c.x - s * 0.26f, c.y + s * 0.16f)
        scratch.lineTo(c.x - s * 0.10f, c.y + s * 0.02f)
        scratch.lineTo(c.x + s * 0.04f, c.y + s * 0.18f)
        scratch.lineTo(c.x + s * 0.20f, c.y + s * 0.02f)
        scratch.lineTo(c.x + s * 0.44f, c.y + s * 0.06f)
        scratch.lineTo(c.x + s * 0.44f, c.y - s * 0.10f)
        scratch.lineTo(c.x - s * 0.44f, c.y - s * 0.10f)
        scratch.close()
        drawPath(scratch, hair)
    }

    // The eyes.
    for (side in listOf(-1f, 1f)) {
        val ex = c.x + side * s * 0.17f
        val ey = c.y + s * 0.14f
        val closed = ch.face == Face.Happy || (ch.face == Face.Wink && side > 0f)
        if (closed) {
            drawArc(ink, startAngle = 200f, sweepAngle = 140f, useCenter = false, topLeft = Offset(ex - s * 0.08f, ey - s * 0.06f), size = Size(s * 0.16f, s * 0.16f), style = Stroke(s * 0.035f, cap = StrokeCap.Round))
        } else {
            drawOval(Color.White, topLeft = Offset(ex - s * 0.085f, ey - s * 0.12f), size = Size(s * 0.17f, s * 0.24f))
            drawOval(ch.eyes, topLeft = Offset(ex - s * 0.07f, ey - s * 0.10f), size = Size(s * 0.14f, s * 0.21f))
            drawOval(ink, topLeft = Offset(ex - s * 0.035f, ey - s * 0.05f), size = Size(s * 0.07f, s * 0.12f))
            if (ch.face == Face.Stars) {
                // Sparkle eyes: a big four-point glint.
                val g = s * 0.05f
                drawLine(Color.White, Offset(ex - g, ey - s * 0.04f), Offset(ex + g, ey - s * 0.04f), strokeWidth = s * 0.018f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(ex, ey - s * 0.04f - g), Offset(ex, ey - s * 0.04f + g), strokeWidth = s * 0.018f, cap = StrokeCap.Round)
            } else {
                drawCircle(Color.White, radius = s * 0.025f, center = Offset(ex - s * 0.02f, ey - s * 0.06f))
            }
            drawCircle(Color.White.copy(alpha = 0.8f), radius = s * 0.012f, center = Offset(ex + s * 0.03f, ey + s * 0.04f))
        }
    }
    // Blush, and a smile (open when they are cheering).
    drawOval(Color(0xFFFF8FA8).copy(alpha = 0.45f), topLeft = Offset(c.x - s * 0.36f, c.y + s * 0.22f), size = Size(s * 0.14f, s * 0.07f))
    drawOval(Color(0xFFFF8FA8).copy(alpha = 0.45f), topLeft = Offset(c.x + s * 0.22f, c.y + s * 0.22f), size = Size(s * 0.14f, s * 0.07f))
    if (ch.face == Face.Happy || ch.face == Face.Stars) {
        drawArc(Color(0xFFC9475F), startAngle = 0f, sweepAngle = 180f, useCenter = true, topLeft = Offset(c.x - s * 0.07f, c.y + s * 0.20f), size = Size(s * 0.14f, s * 0.13f))
    } else {
        drawArc(Color(0xFFC9475F), startAngle = 20f, sweepAngle = 140f, useCenter = false, topLeft = Offset(c.x - s * 0.05f, c.y + s * 0.22f), size = Size(s * 0.10f, s * 0.08f), style = Stroke(s * 0.025f, cap = StrokeCap.Round))
    }

    // The accessory.
    when (ch.gear) {
        Gear.Bow -> {
            val bow = Offset(c.x + s * 0.30f, c.y - s * 0.38f)
            scratch.reset()
            scratch.moveTo(bow.x, bow.y)
            scratch.lineTo(bow.x + s * 0.16f, bow.y - s * 0.09f)
            scratch.lineTo(bow.x + s * 0.16f, bow.y + s * 0.09f)
            scratch.close()
            scratch.moveTo(bow.x, bow.y)
            scratch.lineTo(bow.x - s * 0.16f, bow.y - s * 0.09f)
            scratch.lineTo(bow.x - s * 0.16f, bow.y + s * 0.09f)
            scratch.close()
            drawPath(scratch, ch.trim)
            drawCircle(Color(0xFFFFB3C8), radius = s * 0.045f, center = bow)
        }
        Gear.Headband -> {
            drawRoundRect(ch.trim, topLeft = Offset(c.x - s * 0.45f, c.y - s * 0.14f), size = Size(s * 0.90f, s * 0.09f), cornerRadius = CornerRadius(s * 0.04f, s * 0.04f))
            drawRoundRect(Color(0xFF9AA5B1), topLeft = Offset(c.x - s * 0.12f, c.y - s * 0.15f), size = Size(s * 0.24f, s * 0.11f), cornerRadius = CornerRadius(s * 0.02f, s * 0.02f))
        }
        Gear.WitchHat -> {
            val sway = s * 0.06f * wave
            scratch.reset()
            scratch.moveTo(c.x - s * 0.34f, c.y - s * 0.20f)
            scratch.lineTo(c.x + s * 0.10f + sway, c.y - s * 1.00f)
            scratch.lineTo(c.x + s * 0.34f, c.y - s * 0.20f)
            scratch.close()
            drawPath(scratch, ch.outfit)
            drawOval(darker(ch.outfit, 0.85f), topLeft = Offset(c.x - s * 0.62f, c.y - s * 0.34f), size = Size(s * 1.24f, s * 0.28f))
            drawRect(ch.trim, topLeft = Offset(c.x - s * 0.33f, c.y - s * 0.30f), size = Size(s * 0.66f, s * 0.07f))
            drawCircle(ch.trim, radius = s * 0.05f, center = Offset(c.x + s * 0.10f + sway * 0.5f, c.y - s * 0.62f))
        }
        Gear.Headphones -> {
            drawArc(ch.trim, startAngle = 180f, sweepAngle = 180f, useCenter = false, topLeft = Offset(c.x - s * 0.50f, c.y - s * 0.46f), size = Size(s * 1.0f, s * 1.0f), style = Stroke(s * 0.06f, cap = StrokeCap.Round))
            drawRoundRect(ch.trim, topLeft = Offset(c.x - s * 0.57f, c.y + s * 0.00f), size = Size(s * 0.14f, s * 0.26f), cornerRadius = CornerRadius(s * 0.05f, s * 0.05f))
            drawRoundRect(ch.trim, topLeft = Offset(c.x + s * 0.43f, c.y + s * 0.00f), size = Size(s * 0.14f, s * 0.26f), cornerRadius = CornerRadius(s * 0.05f, s * 0.05f))
        }
        Gear.CatEars, Gear.FoxEars -> Unit // drawn behind the head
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
