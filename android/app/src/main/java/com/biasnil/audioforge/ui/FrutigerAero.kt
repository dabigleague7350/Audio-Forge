package com.biasnil.audioforge.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import androidx.compose.ui.unit.dp

/** The Frutiger Aero accent: fresh lime, like the green of the old glossy icons. */
val AeroAccent = Color(0xFFB8F34A)

/** False while a page covers the screen: the background then holds still instead of animating unseen. */
val LocalBackdropAnimated = compositionLocalOf { true }

private class Bubble(val x: Float, val size: Float, val cycles: Int, val phase: Float, val wobble: Float, val wobbleCycles: Int)
private class Spark(val x: Float, val y: Float, val size: Float, val cycles: Int, val phase: Float)
private class Cloud(val y: Float, val size: Float, val phase: Float, val alpha: Float)

/**
 * Frutiger Aero: a glossy sky fading from blue to aqua to lime green, a bright sun glow,
 * slow clouds, glass bubbles floating up and twinkling sparkles. One 60 second clock drives
 * everything (each particle repeats a whole number of times in it, so it loops without a jump),
 * and it is read only while drawing, so nothing recomposes.
 */
@Composable
fun FrutigerAeroBackground(modifier: Modifier = Modifier) {
    val bubbles = remember {
        val random = Random(11)
        List(24) {
            Bubble(random.nextFloat(), 14f + random.nextFloat() * 54f, 2 + random.nextInt(3), random.nextFloat(),
                6f + random.nextFloat() * 16f, 3 + random.nextInt(3))
        }
    }
    val sparks = remember {
        val random = Random(5)
        List(34) { Spark(random.nextFloat(), random.nextFloat(), 3f + random.nextFloat() * 5f, 2 + random.nextInt(5), random.nextFloat()) }
    }
    val clouds = remember {
        val random = Random(23)
        List(5) { Cloud(0.05f + random.nextFloat() * 0.6f, 60f + random.nextFloat() * 70f, random.nextFloat(), 0.16f + random.nextFloat() * 0.14f) }
    }
    val animated = LocalBackdropAnimated.current
    val clock = rememberInfiniteTransition().animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(60_000, easing = LinearEasing)),
    )
    Canvas(modifier.fillMaxSize()) {
        val t = if (animated) clock.value else 0.37f
        val w = size.width
        val h = size.height
        // Sky.
        drawRect(
            Brush.verticalGradient(
                0f to Color(0xFF1B8FE0),
                0.45f to Color(0xFF2EB5E8),
                0.75f to Color(0xFF3FD0C0),
                1f to Color(0xFF7BE07A),
            )
        )
        // Sun glow.
        drawRect(
            Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                center = Offset(w * 0.22f, h * 0.06f),
                radius = w * 0.95f,
            )
        )
        // Clouds drifting across.
        clouds.forEach { cloud ->
            val r = cloud.size.dp.toPx()
            val x = ((cloud.phase + t) % 1f) * (w + 2f * r) - r
            val y = cloud.y * h
            listOf(Offset(x - r * 0.7f, y + r * 0.1f) to 0.75f, Offset(x, y) to 1f, Offset(x + r * 0.8f, y + r * 0.15f) to 0.7f).forEach { (c, scale) ->
                drawCircle(
                    Brush.radialGradient(listOf(Color.White.copy(alpha = cloud.alpha), Color.Transparent), center = c, radius = r * scale),
                    radius = r * scale,
                    center = c,
                )
            }
        }
        // A light veil so white text stays readable on the bright sky.
        drawRect(Color.Black.copy(alpha = 0.2f))
        // Bubbles rising, swaying a little.
        bubbles.forEach { b ->
            val r = b.size.dp.toPx() / 2f
            val progress = (b.phase + t * b.cycles) % 1f
            val y = h + r - progress * (h + 2f * r)
            val x = b.x * w + sin(2.0 * PI * (t * b.wobbleCycles + b.phase)).toFloat() * b.wobble.dp.toPx()
            val c = Offset(x, y)
            drawCircle(
                Brush.radialGradient(listOf(Color.White.copy(alpha = 0.04f), Color.White.copy(alpha = 0.24f)), center = c, radius = r),
                radius = r,
                center = c,
            )
            drawCircle(Color.White.copy(alpha = 0.55f), radius = r, center = c, style = Stroke(1.5.dp.toPx()))
            // The window-shaped shine at the top left and a soft rim light at the bottom right.
            drawOval(Color.White.copy(alpha = 0.7f), topLeft = Offset(c.x - r * 0.6f, c.y - r * 0.72f), size = Size(r * 0.55f, r * 0.3f))
            drawArc(
                Color.White.copy(alpha = 0.35f),
                startAngle = 20f,
                sweepAngle = 60f,
                useCenter = false,
                topLeft = Offset(c.x - r * 0.78f, c.y - r * 0.78f),
                size = Size(r * 1.56f, r * 1.56f),
                style = Stroke(2.dp.toPx()),
            )
        }
        // Twinkling sparkles.
        sparks.forEach { s ->
            val twinkle = 0.5f + 0.5f * sin(2.0 * PI * (t * s.cycles + s.phase)).toFloat()
            val alpha = twinkle * twinkle * 0.9f
            val r = s.size.dp.toPx()
            val c = Offset(s.x * w, s.y * h)
            drawCircle(Color.White.copy(alpha = alpha), radius = r * 0.45f, center = c)
            drawLine(Color.White.copy(alpha = alpha * 0.8f), Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = 1.dp.toPx())
            drawLine(Color.White.copy(alpha = alpha * 0.8f), Offset(c.x, c.y - r), Offset(c.x, c.y + r), strokeWidth = 1.dp.toPx())
        }
    }
}
