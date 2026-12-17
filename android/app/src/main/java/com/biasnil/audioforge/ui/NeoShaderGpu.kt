package com.biasnil.audioforge.ui

import android.graphics.Paint
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb

/**
 * The GPU half of the Neo look.
 *
 * This object is the only place in the app that touches AGSL, and it is only ever loaded on Android 13
 * (API 33) and newer: the caller checks the version first, so on Android 10 the class is never
 * initialised and no shader class is ever looked up. It talks to the platform's own
 * `android.graphics.RuntimeShader` through a plain `Paint`, so it does not depend on any particular
 * Compose version either.
 *
 * Everything here is wrapped: a phone whose driver rejects the program simply returns false and the
 * canvas version of the same picture is drawn instead.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal object NeoGpu {
    private var shader: android.graphics.RuntimeShader? = null
    private var brush: Paint? = null
    private var unusable = false

    /** Draws the shader over the whole canvas. False means "use the canvas fallback instead". */
    fun paint(into: DrawScope, width: Float, height: Float, time: Float, accent: Color, light: Boolean): Boolean {
        if (unusable) return false
        val program = shader ?: runCatching { android.graphics.RuntimeShader(NEO_PROGRAM) }
            .onFailure { unusable = true }
            .getOrNull()
            ?: return false
        shader = program
        val paint = brush ?: Paint(Paint.ANTI_ALIAS_FLAG).also { brush = it }
        return runCatching {
            program.setFloatUniform("uSize", width, height)
            program.setFloatUniform("uTime", time)
            program.setFloatUniform("uLight", if (light) 1f else 0f)
            program.setColorUniform("uAccent", accent.toArgb())
            paint.shader = program
            into.drawIntoCanvas { canvas -> canvas.nativeCanvas.drawRect(0f, 0f, width, height, paint) }
            true
        }.getOrDefault(false)
    }
}

/**
 * AGSL. Three pools of the accent colour churn under liquid chrome bands; a violet bloom drifts
 * through and a vignette keeps the text readable. `uLight` switches the palette to daylight, so the
 * Light and Dark appearances share one scene.
 */
private const val NEO_PROGRAM = """
uniform float2 uSize;
uniform float uTime;
uniform float uLight;
uniform float4 uAccent;

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(uSize, float2(1.0, 1.0));
    float t = uTime;
    float light = uLight;
    float3 paper = mix(float3(0.024, 0.031, 0.070), float3(0.92, 0.95, 1.0), light);
    float3 col = paper;

    for (int i = 0; i < 3; i++) {
        float fi = float(i);
        float2 c = float2(0.5 + 0.32 * sin(t * 0.7 + fi * 2.1), 0.5 + 0.30 * cos(t * 0.5 + fi * 1.7));
        float d = length((uv - c) * float2(1.0, 1.35));
        float pulse = 0.62 + 0.38 * sin(t * 0.9 + fi * 1.3);
        col += uAccent.rgb * (0.42 - 0.18 * light) * exp(-d * 4.6) * pulse;
    }

    float fold = sin((uv.x * 7.0 + uv.y * 5.0) + sin(uv.y * 9.0 + t * 0.8) * 1.7 + t * 0.55);
    float chrome = smoothstep(0.72, 1.0, fold);
    col += mix(float3(0.55, 0.78, 1.0) * 0.16, float3(0.25, 0.35, 0.6) * 0.10, light) * chrome;

    float bx = 0.5 + 0.38 * sin(t * 0.31 + 1.7);
    float bloom = exp(-length((uv - float2(bx, 0.22)) * float2(0.9, 1.6)) * 3.4);
    col += float3(0.75, 0.32, 1.0) * 0.12 * bloom * (1.0 - 0.5 * light);

    float grain = fract(sin(dot(fragCoord, float2(12.9898, 78.233)) + t) * 43758.5453);
    col += (grain - 0.5) * 0.018;
    float v = length(uv - 0.5);
    col *= 1.0 - (0.62 - 0.30 * light) * v * v * 1.5;

    col = pow(max(col, float3(0.0, 0.0, 0.0)), float3(0.94));
    return half4(half3(col), 1.0);
}
"""
