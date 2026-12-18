package com.biasnil.audioforge.ui

import android.graphics.Paint
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb

/**
 * Neo, done as what it was always meant to be: **light**, not a theme.
 *
 * Neo is not a background and it never repaints a screen. It is one lighting pass laid over
 * whatever look is on: three soft volumetric shafts sweeping slowly across the glass, a drifting
 * caustic lattice like sunlight through water, and a wide specular band that glides over the
 * surface. It adds light only, so every look (Aero, Aqua, Eco, Aurora, Metro, Technozen, Classic)
 * keeps its own colours, and text sits on top of it unchanged.
 *
 * On Android 13 and newer the whole pass is one AGSL shader (the platform's own `RuntimeShader`,
 * reached through a plain `Paint`, so it does not depend on any Compose version). Android 10, 11
 * and 12 draw the same light with gradients and arcs on the canvas, so the look is identical on
 * every phone the app supports. Nothing here is required for the app to work: if a driver rejects
 * the program the canvas version is drawn instead.
 */
@Composable
fun NeoLightOverlay(light: Boolean, accent: Color, strength: Float, modifier: Modifier = Modifier) {
    if (strength <= 0.01f) return
    // Round 11: this is a full-screen shader pass, and it used to be re-evaluated on every display frame
    // (60 or 120 times a second) for a sweep that takes two minutes to cross the screen. It is now driven
    // by a 30 fps clock of its own, which is indistinguishable for a light that moves this slowly, and it
    // stops asking for frames at all when a page covers the library.
    val moving = LocalBackdropAnimated.current
    var sweep by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(moving) {
        if (!moving) return@LaunchedEffect
        val started = android.os.SystemClock.uptimeMillis()
        var frame = 0L
        while (true) {
            withFrameNanos { }
            // Only move the light on every other frame: 30 updates a second is plenty here.
            frame++
            if (frame % 2L == 0L) {
                sweep = ((android.os.SystemClock.uptimeMillis() - started) % 120_000L) / 120_000f
            }
        }
    }
    val time = if (moving) sweep * 120f else 0f
    // Round 10: at 100% the pass used to paint a bright veil right over the look, and Aurora, Metro and
    // Technozen -- the palest of the eight -- came out looking like plain Classic. The light now grows on
    // a curve (a quarter of the way at 50%, a bit over a half at 100%) and it is *added* to the picture
    // with a Screen blend instead of being laid on top of it, so the look keeps its own colour.
    val lit = (strength.coerceIn(0f, 1f) * strength.coerceIn(0f, 1f) * 0.62f)
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val gpu = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            NeoLightGpu.paint(this, w, h, time, accent, light, lit)
        if (!gpu) drawNeoLight(w, h, time, accent, light, lit)
    }
}

/**
 * The GPU half: one AGSL program. Only touched on Android 13+; a driver that rejects it returns
 * false and the canvas version is drawn instead.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal object NeoLightGpu {
    private var shader: android.graphics.RuntimeShader? = null
    private var paint: Paint? = null
    private var unusable = false

    fun paint(into: DrawScope, width: Float, height: Float, time: Float, accent: Color, light: Boolean, strength: Float): Boolean {
        if (unusable) return false
        val program = shader ?: runCatching { android.graphics.RuntimeShader(NEO_LIGHT_PROGRAM) }
            .onFailure { unusable = true }
            .getOrNull()
            ?: return false
        shader = program
        val brush = paint ?: Paint(Paint.ANTI_ALIAS_FLAG).also {
            // Light, not paint: Screen adds the pass to what is under it, so the look's own colours stay.
            runCatching { it.blendMode = android.graphics.BlendMode.SCREEN }
            paint = it
        }
        return runCatching {
            program.setFloatUniform("uSize", width, height)
            program.setFloatUniform("uTime", time)
            program.setFloatUniform("uLight", if (light) 1f else 0f)
            program.setFloatUniform("uStrength", strength.coerceIn(0f, 1f))
            program.setColorUniform("uAccent", accent.toArgb())
            brush.shader = program
            into.drawIntoCanvas { canvas -> canvas.nativeCanvas.drawRect(0f, 0f, width, height, brush) }
            true
        }.getOrDefault(false)
    }
}

/**
 * AGSL: three shafts of light, a caustic lattice and one specular band. Everything is added light
 * with its own alpha, so the look underneath shows through untouched.
 */
private const val NEO_LIGHT_PROGRAM = """
uniform float2 uSize;
uniform float uTime;
uniform float uLight;
uniform float uStrength;
uniform float4 uAccent;

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(uSize, float2(1.0, 1.0));
    float t = uTime;

    // Three wide shafts sweeping across the glass at their own pace.
    float shafts = 0.0;
    for (int i = 0; i < 3; i++) {
        float fi = float(i);
        float x = 0.5 + 0.40 * sin(t * 0.21 + fi * 2.1);
        float lean = 0.30 * sin(t * 0.13 + fi * 1.3);
        float d = abs(uv.x - (x + lean * (uv.y - 0.5)));
        float pulse = 0.55 + 0.45 * sin(t * 0.55 + fi * 1.7);
        shafts += exp(-d * d * 26.0) * pulse;
    }

    // A caustic lattice, like sunlight through rippling water.
    float ripple = sin(uv.x * 8.0 + uv.y * 6.5 + sin(uv.y * 10.0 + t * 0.8) * 1.5 + t * 0.45);
    float caustic = smoothstep(0.82, 1.0, ripple) * 0.30;

    // One wide specular band gliding over the surface, top left to bottom right.
    float bandPos = fract(t * 0.045) * 1.9 - 0.45;
    float band = exp(-pow((uv.x + uv.y * 0.55 - bandPos) * 5.0, 2.0));

    float glow = shafts * 0.45 + caustic + band * 0.22;
    float3 tint = mix(uAccent.rgb, float3(1.0, 0.98, 0.94), 0.35 + 0.30 * uLight);
    float alpha = clamp(glow * uStrength * (0.40 + 0.28 * uLight), 0.0, 0.55);
    return half4(half3(tint * glow), alpha);
}
"""

/**
 * The same light on the canvas, for Android 10 to 12 (and any driver that rejects the shader):
 * gradient shafts, a few caustic arcs and one soft diagonal band. Cheap -- it is a handful of
 * gradient rectangles and arcs, not a per-pixel pass.
 */
private fun DrawScope.drawNeoLight(w: Float, h: Float, time: Float, accent: Color, light: Boolean, strength: Float) {
    val glow = accent
    val band = Color.White
    // Shafts: three long soft wedges, each leaning a little and breathing on its own.
    for (i in 0 until 3) {
        val phase = time * 0.21f + i * 2.1f
        val x = (0.5f + 0.40f * kotlin.math.sin(phase)) * w
        val pulse = (0.55f + 0.45f * kotlin.math.sin(time * 0.55f + i * 1.7f)).coerceIn(0f, 1f)
        val width = w * (0.16f + 0.05f * i)
        val lean = 0.30f * kotlin.math.sin(time * 0.13f + i * 1.3f)
        rotate(lean * 12f, pivot = Offset(x, h * 0.5f)) {
            drawRect(
                Brush.horizontalGradient(
                    0f to Color.Transparent,
                    0.5f to glow.copy(alpha = 0.22f * pulse * strength),
                    1f to Color.Transparent,
                    startX = x - width,
                    endX = x + width,
                ),
                topLeft = Offset(x - width, -h * 0.2f),
                size = Size(width * 2f, h * 1.4f),
            )
        }
    }
    // Caustics: two families of thin arcs drifting against each other.
    val caustic = 0.10f * strength
    for (k in 0 until 7) {
        val x = ((k / 7f) * 1.3f - 0.15f + 0.05f * kotlin.math.sin(time * 0.3f + k)) * w
        val y = ((k % 3) / 3f + 0.1f) * h
        drawArc(
            band.copy(alpha = caustic),
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(x - w * 0.22f, y - w * 0.22f),
            size = Size(w * 0.44f, w * 0.44f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6f * density),
        )
    }
    // The specular band, gliding across the screen.
    val travel = ((time * 0.045f) % 1f) * 1.9f - 0.45f
    val cx = travel * w
    drawRect(
        Brush.linearGradient(
            0f to Color.Transparent,
            0.5f to band.copy(alpha = 0.10f * strength),
            1f to Color.Transparent,
            start = Offset(cx - w * 0.55f, h),
            end = Offset(cx + w * 0.55f, 0f),
        ),
        topLeft = Offset(0f, 0f),
        size = Size(w, h),
    )
}
