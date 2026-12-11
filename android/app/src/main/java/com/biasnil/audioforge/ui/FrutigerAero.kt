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
val AeroAccent = Color(0xFFA8E85A)

/** False while a page covers the screen: the background then holds still instead of animating unseen. */
val LocalBackdropAnimated = compositionLocalOf { true }

private class Bubble(val x: Float, val size: Float, val cycles: Int, val phase: Float, val wobble: Float, val wobbleCycles: Int)
private class Spark(val x: Float, val y: Float, val size: Float, val cycles: Int, val phase: Float)
private class Ribbon(val y: Float, val thick: Float, val waves: Float, val speed: Int, val phase: Float, val slope: Float, val alpha: Float)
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
        List(16) {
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
        List(3) { Cloud(0.05f + random.nextFloat() * 0.6f, 60f + random.nextFloat() * 70f, random.nextFloat(), 0.08f + random.nextFloat() * 0.08f) }
    }
    val ribbons = remember {
        listOf(
            Ribbon(0.18f, 0.10f, 1.3f, 1, 0.0f, 0.10f, 0.20f),
            Ribbon(0.42f, 0.14f, 1.8f, 2, 0.4f, -0.06f, 0.16f),
            Ribbon(0.66f, 0.09f, 1.1f, 1, 0.7f, 0.08f, 0.18f),
        )
    }
    val ribbonPath = remember { androidx.compose.ui.graphics.Path() }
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
                0f to Color(0xFF071F45),
                0.4f to Color(0xFF0B4778),
                0.75f to Color(0xFF0B6E80),
                1f to Color(0xFF1B6B4A),
            )
        )
        // Sun glow.
        drawRect(
            Brush.radialGradient(
                listOf(Color(0xFF7FD6FF).copy(alpha = 0.34f), Color.Transparent),
                center = Offset(w * 0.2f, h * 0.05f),
                radius = w * 1.0f,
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
        // Windows-Vista style light ribbons, slowly waving.
        ribbons.forEachIndexed { index, ribbon ->
            ribbonPath.reset()
            val steps = 28
            val topY = ribbon.y * h
            val thick = ribbon.thick * h
            for (i in 0..steps) {
                val x = w * i / steps
                val u = i.toFloat() / steps
                val y = topY + sin(2.0 * PI * (u * ribbon.waves + t * ribbon.speed + ribbon.phase)).toFloat() * h * 0.05f + u * h * ribbon.slope
                if (i == 0) ribbonPath.moveTo(x, y) else ribbonPath.lineTo(x, y)
            }
            for (i in steps downTo 0) {
                val x = w * i / steps
                val u = i.toFloat() / steps
                val y = topY + thick * (0.6f + 0.4f * sin(2.0 * PI * (u + index * 0.3f)).toFloat()) +
                    sin(2.0 * PI * (u * ribbon.waves + t * ribbon.speed + ribbon.phase + 0.08)).toFloat() * h * 0.05f + u * h * ribbon.slope
                ribbonPath.lineTo(x, y)
            }
            ribbonPath.close()
            drawPath(
                ribbonPath,
                Brush.verticalGradient(
                    listOf(Color(0xFF9FE3FF).copy(alpha = 0.0f), Color(0xFF9FE3FF).copy(alpha = ribbon.alpha), Color(0xFF9FE3FF).copy(alpha = 0.0f)),
                    startY = topY - h * 0.08f,
                    endY = topY + thick + h * 0.08f,
                ),
            )
        }
        // A veil so white text stays readable.
        drawRect(Color.Black.copy(alpha = 0.12f))
        // Bubbles rising, swaying a little.
        bubbles.forEach { b ->
            val r = b.size.dp.toPx() / 2f
            val progress = (b.phase + t * b.cycles) % 1f
            val y = h + r - progress * (h + 2f * r)
            val x = b.x * w + sin(2.0 * PI * (t * b.wobbleCycles + b.phase)).toFloat() * b.wobble.dp.toPx()
            val c = Offset(x, y)
            drawCircle(
                Brush.radialGradient(listOf(Color.White.copy(alpha = 0.04f), Color.White.copy(alpha = 0.18f)), center = c, radius = r),
                radius = r,
                center = c,
            )
            drawCircle(Color.White.copy(alpha = 0.42f), radius = r, center = c, style = Stroke(1.5.dp.toPx()))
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
