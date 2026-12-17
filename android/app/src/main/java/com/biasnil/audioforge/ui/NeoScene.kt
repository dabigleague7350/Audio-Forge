package com.biasnil.audioforge.ui

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Neo: the app's own new look (Round 7), built on shaders. On Android 13 and newer the whole sky is one
 * GPU shader — three churning pools of the accent's colour, liquid chrome bands folding through them,
 * a soft violet bloom and a dark vignette, all moving on their own clock. On older phones the same
 * picture is drawn with the ordinary canvas (soft radial pools and bands), so the look exists
 * everywhere; only its material is different.
 */
@android.annotation.SuppressLint("NewApi")
@Composable
fun NeoShaderBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.10f),
    tint: Color? = null,
) {
    BackdropTouchTimer()
    val animated = LocalBackdropAnimated.current
    val (clock, bubbleClock) = rememberSceneClocks("neo")
    val accent = tint ?: Color(0xFF7C8CFF)
    Canvas(modifier.fillMaxSize()) {
        val t = if (animated) clock.value * 26f else 3.4f
        val w = size.width
        val h = size.height
        // Android 13+ paints on the GPU; every other phone (Android 10 included) gets the canvas
        // version of the same picture, and if a driver refuses the program the canvas takes over too.
        var painted = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            painted = NeoGpu.paint(this, w, h, t, accent, light)
        }
        if (!painted) drawNeoFallback(t, accent, light)
        if (tint != null) drawRect(tint.copy(alpha = 0.10f))
    }
    Canvas(Modifier.fillMaxSize()) {
        val tb = if (animated) bubbleClock.value else 0.2f
        // The same chrome orbs and light rings float over the shader as over every other look.
        val w = size.width
        val h = size.height
        val hi = lerp(accent, Color.White, 0.55f)
        for (k in 0 until 5) {
            val phase = (tb * (0.12f + 0.03f * k) + k * 0.21f) % 1f
            val x = w * (0.12f + 0.19f * k) + (w * 0.04f) * kotlin.math.sin((tb * 2f + k) * 3.1f)
            val y = h * (0.18f + 0.16f * (k % 4)) + h * 0.05f * kotlin.math.cos((tb * 1.4f + k * 2f) * 2.3f)
            val r = w * (0.020f + 0.010f * (k % 3)) * (0.7f + 0.3f * phase)
            drawCircle(
                Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.55f), hi.copy(alpha = 0.30f), accent.copy(alpha = 0.10f), Color.Transparent),
                    center = Offset(x - r * 0.3f, y - r * 0.35f),
                    radius = r * 2.2f,
                ),
                radius = r,
                center = Offset(x, y),
            )
            drawCircle(Color.White.copy(alpha = 0.35f), radius = r, center = Offset(x, y), style = androidx.compose.ui.graphics.drawscope.Stroke(1.2f * density))
        }
        drawRect(veil)
        drawBubbleField(AERO_BUBBLES, tb, animated)
        BackdropTouch.version
        drawBackdropTouchEffect()
    }
}

/** The shader-less Neo: three colour pools, the chrome bands and the vignette, drawn by the canvas. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawNeoFallback(t: Float, accent: Color, light: Boolean) {
    val w = size.width
    val h = size.height
    drawRect(
        Brush.verticalGradient(
            if (light) listOf(Color(0xFFEAF1FF), Color(0xFFD8E4FF), Color(0xFFF3E8FF))
            else listOf(Color(0xFF060812), Color(0xFF0B1030), Color(0xFF1A0B2E)),
        )
    )
    for (i in 0 until 3) {
        val fi = i.toFloat()
        val cx = w * (0.5f + 0.30f * kotlin.math.sin(t * 0.7f + fi * 2.1f))
        val cy = h * (0.5f + 0.28f * kotlin.math.cos(t * 0.5f + fi * 1.7f))
        val r = w * (0.45f + 0.08f * i)
        drawCircle(
            Brush.radialGradient(
                listOf(accent.copy(alpha = 0.34f), accent.copy(alpha = 0.10f), Color.Transparent),
                center = Offset(cx, cy),
                radius = r,
            ),
            radius = r,
            center = Offset(cx, cy),
        )
    }
    // Chrome bands: thin ribbons sweeping across the pools, folding a little as they travel.
    for (k in 0 until 3) {
        val y = h * (0.24f + 0.24f * k) + h * 0.05f * kotlin.math.sin(t * 0.9f + k)
        drawLine(
            Brush.linearGradient(listOf(Color.Transparent, Color(0xFFCFE6FF).copy(alpha = 0.30f), Color.Transparent)),
            Offset(0f, y),
            Offset(w, y - h * 0.06f + h * 0.02f * kotlin.math.sin(t * 0.6f + k)),
            strokeWidth = (2.2f + k) * density,
        )
        drawLine(
            Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.20f), Color.Transparent)),
            Offset(0f, y + 3f * density),
            Offset(w, y - h * 0.06f + 3f * density),
            strokeWidth = 1f * density,
        )
    }
    // Fine grain, so the darker sky has a texture rather than a flat fill (the shader's own grain).
    for (i in 0 until 90) {
        val gx = ((i * 37 + t * 7f) % 100f) / 100f * w
        val gy = ((i * 61 + t * 11f) % 100f) / 100f * h
        val a = 0.05f + 0.05f * kotlin.math.sin(i * 1.7f + t)
        drawCircle(Color.White.copy(alpha = if (light) a * 0.6f else a), radius = 0.8f * density, center = Offset(gx, gy))
    }
    // A soft violet bloom drifting across the top, the same one the shader draws.
    val bx = w * (0.5f + 0.38f * kotlin.math.sin(t * 0.31f + 1.7f))
    drawCircle(
        Brush.radialGradient(
            listOf(Color(0xFFBF7BFF).copy(alpha = if (light) 0.10f else 0.20f), Color.Transparent),
            center = Offset(bx, h * 0.22f),
            radius = w * 0.55f,
        ),
        radius = w * 0.55f,
        center = Offset(bx, h * 0.22f),
    )
}
