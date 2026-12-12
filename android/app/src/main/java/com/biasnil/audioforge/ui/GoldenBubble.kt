package com.biasnil.audioforge.ui

import androidx.compose.animation.core.Animatable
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

private const val FANFARE_MS = 1300

private val HAIR_COLOURS = listOf(
    Color(0xFFFF8FB8), Color(0xFF6FB6FF), Color(0xFF8BE08A), Color(0xFFB596FF), Color(0xFFFFB45E), Color(0xFF5FE0D0),
)
private val OUTFIT_COLOURS = listOf(
    Color(0xFFFFFFFF), Color(0xFFFFE27A), Color(0xFFFF9DB8), Color(0xFF9CD8FF), Color(0xFFB9F0A8), Color(0xFFD9C2FF),
)

/**
 * The fanfare of a golden bubble (1 in 100): a golden ring, confetti, twinkling stars, a little
 * anime-style girl popping up where the bubble was and "Golden bubble #N", the running count.
 * It is drawn above everything, takes no touches, and plays out in about a second.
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
        drawChibi(
            Offset(centre.x, centre.y - 30.dp.toPx() - 14.dp.toPx() * sin(PI * p * 3).toFloat().coerceAtLeast(0f)),
            girl,
            HAIR_COLOURS[(number - 1).coerceAtLeast(0) % HAIR_COLOURS.size],
            OUTFIT_COLOURS[(number - 1).coerceAtLeast(0) % OUTFIT_COLOURS.size],
            winking = number % 2 == 0,
            scratch = hairPath,
        )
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
 * A small original chibi girl in anime style, [s] px tall: twin tails, big shiny eyes, blush, a bow
 * and a little dress. [winking] swaps one eye for a happy arc.
 */
private fun DrawScope.drawChibi(c: Offset, s: Float, hair: Color, outfit: Color, winking: Boolean, scratch: Path) {
    if (s < 2f) return
    val skin = Color(0xFFFFE3D1)
    val ink = Color(0xFF3A2A4A)
    val hairDark = Color(hair.red * 0.78f, hair.green * 0.78f, hair.blue * 0.78f, 1f)
    // Twin tails and the hair behind the head.
    rotate(degrees = 14f, pivot = Offset(c.x - s * 0.50f, c.y)) {
        drawOval(hairDark, topLeft = Offset(c.x - s * 0.64f, c.y - s * 0.05f), size = Size(s * 0.26f, s * 0.78f))
    }
    rotate(degrees = -14f, pivot = Offset(c.x + s * 0.50f, c.y)) {
        drawOval(hairDark, topLeft = Offset(c.x + s * 0.38f, c.y - s * 0.05f), size = Size(s * 0.26f, s * 0.78f))
    }
    drawCircle(hairDark, radius = s * 0.52f, center = Offset(c.x, c.y - s * 0.02f))
    // The dress.
    scratch.reset()
    scratch.moveTo(c.x - s * 0.20f, c.y + s * 0.42f)
    scratch.lineTo(c.x + s * 0.20f, c.y + s * 0.42f)
    scratch.lineTo(c.x + s * 0.34f, c.y + s * 0.92f)
    scratch.lineTo(c.x - s * 0.34f, c.y + s * 0.92f)
    scratch.close()
    drawPath(scratch, outfit)
    drawRect(skin, topLeft = Offset(c.x - s * 0.20f, c.y + s * 0.92f), size = Size(s * 0.14f, s * 0.16f))
    drawRect(skin, topLeft = Offset(c.x + s * 0.06f, c.y + s * 0.92f), size = Size(s * 0.14f, s * 0.16f))
    // The face.
    drawCircle(skin, radius = s * 0.44f, center = Offset(c.x, c.y + s * 0.06f))
    // The fringe: a cap of hair over the top with three points hanging down.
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
    // Eyes: big and shiny.
    for (side in listOf(-1f, 1f)) {
        val ex = c.x + side * s * 0.17f
        val ey = c.y + s * 0.14f
        if (winking && side > 0f) {
            drawArc(ink, startAngle = 200f, sweepAngle = 140f, useCenter = false, topLeft = Offset(ex - s * 0.08f, ey - s * 0.06f), size = Size(s * 0.16f, s * 0.16f), style = Stroke(s * 0.035f, cap = StrokeCap.Round))
        } else {
            drawOval(Color.White, topLeft = Offset(ex - s * 0.085f, ey - s * 0.12f), size = Size(s * 0.17f, s * 0.24f))
            drawOval(hairDark, topLeft = Offset(ex - s * 0.065f, ey - s * 0.10f), size = Size(s * 0.13f, s * 0.21f))
            drawOval(ink, topLeft = Offset(ex - s * 0.035f, ey - s * 0.05f), size = Size(s * 0.07f, s * 0.12f))
            drawCircle(Color.White, radius = s * 0.025f, center = Offset(ex - s * 0.02f, ey - s * 0.06f))
            drawCircle(Color.White.copy(alpha = 0.8f), radius = s * 0.012f, center = Offset(ex + s * 0.03f, ey + s * 0.04f))
        }
    }
    // Blush and a small smile.
    drawOval(Color(0xFFFF8FA8).copy(alpha = 0.45f), topLeft = Offset(c.x - s * 0.36f, c.y + s * 0.22f), size = Size(s * 0.14f, s * 0.07f))
    drawOval(Color(0xFFFF8FA8).copy(alpha = 0.45f), topLeft = Offset(c.x + s * 0.22f, c.y + s * 0.22f), size = Size(s * 0.14f, s * 0.07f))
    drawArc(Color(0xFFC9475F), startAngle = 20f, sweepAngle = 140f, useCenter = false, topLeft = Offset(c.x - s * 0.05f, c.y + s * 0.22f), size = Size(s * 0.10f, s * 0.08f), style = Stroke(s * 0.025f, cap = StrokeCap.Round))
    // A bow.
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
    drawPath(scratch, Color(0xFFFF5C8A))
    drawCircle(Color(0xFFFFB3C8), radius = s * 0.045f, center = bow)
}
