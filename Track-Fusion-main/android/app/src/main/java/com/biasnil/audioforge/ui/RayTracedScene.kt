package com.biasnil.audioforge.ui

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints

/** A real per-pixel ray tracer: mirror, glass and glossy spheres on a reflective floor, lit by an orbiting lamp. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
internal fun RayTracedScene(
    shader: RuntimeShader,
    light: Boolean,
    accent: Color,
    strength: Float,
    quality: Int,
    modifier: Modifier,
) {
    val q = quality.coerceIn(0, 3)
    // Rays are traced on a smaller layer and scaled up, which keeps phones smooth.
    val scale = floatArrayOf(0.35f, 0.45f, 0.6f, 0.75f)[q]
    val animate = LocalBackdropAnimated.current
    var time by remember { mutableFloatStateOf(1.5f) }
    LaunchedEffect(animate) {
        var last = 0L
        while (animate) withFrameNanos { now ->
            if (last == 0L) last = now
            if (now - last >= 32_000_000L) { // about 30 frames a second
                time += (now - last) / 1e9f
                last = now
            }
        }
    }
    val brush = remember(shader) { ShaderBrush(shader) }
    Canvas(
        modifier.layout { measurable, c ->
            val small = measurable.measure(
                Constraints.fixed((c.maxWidth * scale).toInt(), (c.maxHeight * scale).toInt()),
            )
            layout(c.maxWidth, c.maxHeight) {
                small.placeWithLayer(0, 0) {
                    scaleX = 1f / scale
                    scaleY = 1f / scale
                    transformOrigin = TransformOrigin(0f, 0f)
                    compositingStrategy = CompositingStrategy.Offscreen
                }
            }
        },
    ) {
        shader.setFloatUniform("uSize", size.width, size.height)
        shader.setFloatUniform("uTime", time)
        shader.setFloatUniform("uAlpha", 0.25f + 0.7f * strength.coerceIn(0f, 1f))
        shader.setFloatUniform("uLight", if (light) 1f else 0f)
        shader.setFloatUniform("uBounces", floatArrayOf(2f, 3f, 4f, 6f)[q])
        shader.setColorUniform("uAccent", accent.toArgb())
        drawRect(brush)
    }
}

internal const val RAY_TRACER_PROGRAM = """
uniform float2 uSize;
uniform float uTime;
uniform float uAlpha;
uniform float uLight;
uniform float uBounces;
layout(color) uniform half4 uAccent;

float3 lamp() { return float3(3.0 * sin(uTime * 0.45), 3.6, 5.0 + 2.5 * cos(uTime * 0.45)); }

float3 centre(float id) {
    if (id < 1.5) return float3(0.0, 0.98 + 0.07 * sin(uTime), 6.5);
    if (id < 2.5) return float3(-0.9, 0.55 + 0.05 * sin(uTime * 1.4), 4.1);
    if (id < 3.5) return float3(1.5 * sin(uTime * 0.6 + 0.8), 0.45, 6.5 - 1.5 * cos(uTime * 0.6 + 0.8));
    return lamp();
}

float radius(float id) {
    if (id < 1.5) return 0.9;
    if (id < 2.5) return 0.5;
    if (id < 3.5) return 0.42;
    return 0.22;
}

// Nearest hit: x = distance, y = object (0 nothing, 1 mirror, 2 glass, 3 glossy, 4 lamp, 5 floor).
float2 trace(float3 ro, float3 rd) {
    float2 best = float2(1000.0, 0.0);
    for (int i = 1; i <= 4; i++) {
        float id = float(i);
        float3 oc = ro - centre(id);
        float b = dot(oc, rd);
        float r = radius(id);
        float h = b * b - dot(oc, oc) + r * r;
        if (h > 0.0) {
            float t = -b - sqrt(h);
            if (t > 0.001 && t < best.x) best = float2(t, id);
        }
    }
    if (rd.y < -0.0001) {
        float t = -ro.y / rd.y;
        if (t > 0.001 && t < best.x) best = float2(t, 5.0);
    }
    return best;
}

// Shadow ray toward the lamp, with a soft penumbra.
float shadow(float3 ro, float3 rd) {
    float lit = 1.0;
    for (int i = 1; i <= 3; i++) {
        float id = float(i);
        float3 oc = ro - centre(id);
        float b = dot(oc, rd);
        if (b < 0.0) {
            float r = radius(id);
            float miss = sqrt(max(dot(oc, oc) - b * b, 0.0)) - r;
            float soft = smoothstep(-0.06, 0.07, miss / -b);
            lit *= id == 2.0 ? 0.55 + 0.45 * soft : soft;
        }
    }
    return lit;
}

float3 sky(float3 rd) {
    float3 top = mix(float3(0.02, 0.02, 0.06), float3(0.75, 0.82, 0.95), uLight);
    float3 horizon = mix(float3(uAccent.rgb) * 0.55, float3(1.0), uLight * 0.6);
    float glow = pow(max(dot(rd, normalize(lamp() - float3(0.0, 1.5, 0.0))), 0.0), 60.0);
    return mix(top, horizon, pow(1.0 - min(abs(rd.y), 1.0), 4.0)) + float3(1.0, 0.9, 0.75) * glow;
}

half4 main(float2 fragCoord) {
    float2 uv = (fragCoord - float2(0.5 * uSize.x, 0.56 * uSize.y)) / uSize.x;
    float3 ro = float3(0.0, 1.5, 0.0);
    float3 rd = normalize(float3(uv.x, -uv.y, 1.4));
    float3 accent = float3(uAccent.rgb);
    float3 col = float3(0.0);
    float3 weight = float3(1.0);
    float cover = 1.0;

    for (int i = 0; i < 6; i++) {
        if (float(i) >= uBounces) break;
        float2 hit = trace(ro, rd);
        float id = hit.y;
        if (id == 0.0) {
            if (i == 0) {
                // Open sky stays see-through apart from the lamp's glow.
                float g = pow(max(dot(rd, normalize(lamp() - ro)), 0.0), 250.0) * uAlpha;
                return half4(half3(float3(1.0, 0.92, 0.78) * g), half(g));
            }
            col += weight * sky(rd);
            weight = float3(0.0);
            break;
        }
        if (id == 4.0) {
            col += weight * float3(1.5, 1.4, 1.2);
            weight = float3(0.0);
            break;
        }
        float3 p = ro + rd * hit.x;
        float3 n = id == 5.0 ? float3(0.0, 1.0, 0.0) : normalize(p - centre(id));
        if (i == 0 && id == 5.0) cover = exp(-max(hit.x - 7.0, 0.0) * 0.16);
        float3 l = normalize(lamp() - p);
        float sh = shadow(p + n * 0.003, l);
        float diff = max(dot(n, l), 0.0) * sh;
        float spec = pow(max(dot(reflect(rd, n), l), 0.0), 90.0) * sh;
        float fres = pow(1.0 - clamp(dot(n, -rd), 0.0, 1.0), 5.0);

        if (id == 2.0) {
            // Glass: bend the ray going in, cross the sphere, bend it again coming out.
            float3 inside = refract(rd, n, 0.667);
            float3 exitPoint = p + inside * (-2.0 * dot(p - centre(id), inside));
            float3 n2 = normalize(exitPoint - centre(id));
            float3 away = refract(inside, -n2, 1.5);
            if (dot(away, away) < 0.01) away = reflect(inside, -n2);
            col += weight * (float3(spec) + sky(reflect(rd, n)) * (0.04 + 0.96 * fres));
            weight *= mix(float3(1.0), accent, 0.12) * (1.0 - fres);
            ro = exitPoint + n2 * 0.003;
            rd = away;
            continue;
        }
        if (id == 1.0) {
            col += weight * spec;
            weight *= mix(0.86, 1.0, fres);
        } else if (id == 3.0) {
            col += weight * (accent * (0.12 + 0.85 * diff) + spec);
            weight *= 0.1 + 0.6 * fres;
        } else {
            float tile = mod(floor(p.x) + floor(p.z), 2.0);
            float3 base = mix(float3(0.05, 0.05, 0.08), mix(accent, float3(1.0), 0.55) * 0.6, tile);
            base = mix(base, base * 0.5 + 0.5, uLight);
            col += weight * base * (0.22 + 0.95 * diff);
            weight *= 0.18 + 0.6 * fres;
        }
        ro = p + n * 0.003;
        rd = reflect(rd, n);
    }
    col += weight * sky(rd) * 0.6;
    col = clamp(col / (1.0 + col * 0.15), 0.0, 1.0);
    float a = cover * uAlpha;
    return half4(half3(col * a), half(a));
}
"""
