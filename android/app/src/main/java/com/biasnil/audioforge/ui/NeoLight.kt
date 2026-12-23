package com.biasnil.audioforge.ui

import android.graphics.Paint
import android.os.Build
import android.os.SystemClock
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Ray tracing, the lighting option (it began life as "Neo light" and was recoded from scratch).
 *
 * A real light source moves through the room (a slow orbit that eases toward your finger whenever you touch
 * the glass) and the scene is lit from it the way a ray tracer would light it, on a phone's budget:
 *
 *  - **Volumetric rays**: shafts fan out from the light and shimmer through the haze.
 *  - **Specular reflections**: dozens of tiny glass facets, each with its own surface normal, catch the light with
 *    a real Blinn-Phong highlight, so glints flash exactly where the light, the facet and the eye line up and
 *    sweep across the screen as the light moves.
 *  - **Lens flare**: bloom, an anamorphic streak and prism-coloured ghosts along the optical axis.
 *  - **Bounce light**: the accent colour leaks in from the screen's edges, stronger on the side the light is on.
 *  - **Glass-floor reflection**: the light's mirror image in rippling water at the bottom of the screen.
 *  - **Ambient occlusion**: a soft darkening of the corners that gives the light something to push against.
 *
 * It only ever adds light with a Screen blend (plus a very faint corner shadow), so every look keeps its own colours
 * and text stays readable. Quality (Low ... Ultra) chooses how many rays, facets and ghosts are traced. Android 13+
 * runs the same model in one AGSL shader; Android 10 to 12 draw it on the canvas, and so does any phone whose driver
 * rejects the shader. Nothing here is needed for the app to work.
 */
@Composable
fun NeoLightOverlay(light: Boolean, accent: Color, strength: Float, modifier: Modifier = Modifier, quality: Int = 1) {
    if (strength <= 0.01f) return
    // The light moves slowly, so a 30 fps clock of its own is plenty; it stops when a page covers the library.
    val moving = LocalBackdropAnimated.current
    val seconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(moving) {
        if (!moving) return@LaunchedEffect
        val started = SystemClock.uptimeMillis()
        var frame = 0L
        while (true) {
            withFrameNanos { }
            frame++
            if (frame % 2L == 0L) seconds.floatValue = (SystemClock.uptimeMillis() - started) / 1000f
        }
    }
    // The light grows on a curve, and a light window needs a little more of it to show at all.
    val s = strength.coerceIn(0f, 1f)
    val lit = (s * s * 0.62f * (if (light) 1.25f else 1f)).coerceAtMost(0.7f)
    val path = remember { Path() }
    Canvas(modifier.fillMaxSize()) {
        // Read here, not in composition, so the clock redraws this canvas without recomposing anything.
        val time = if (moving) seconds.floatValue else 0f
        val w = size.width
        val h = size.height
        val source = rayLightPosition(w, h, time)
        val gpu = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            RayLightGpu.paint(this, w, h, time, accent, light, lit, quality, source)
        if (!gpu) drawRayTracedLight(w, h, time, source, accent, light, lit, quality, path)
    }
}

/** Where the light is: a slow orbit across the top of the screen, pulled toward the finger for a moment after a touch. */
private fun rayLightPosition(w: Float, h: Float, time: Float): Offset {
    val orbit = Offset(
        x = w * (0.5f + 0.34f * sin(time * 0.11f) + 0.08f * sin(time * 0.37f + 1.3f)),
        y = h * (0.15f + 0.06f * sin(time * 0.17f + 0.8f)),
    )
    val touchedAt = BackdropTouch.atMs
    if (touchedAt <= 0L) return orbit
    val age = SystemClock.uptimeMillis() - touchedAt
    if (age < 0L || age > 2600L) return orbit
    val u = 1f - age / 2600f
    val pull = u * u * (3f - 2f * u) * 0.85f
    val target = Offset(BackdropTouch.x.coerceIn(0f, w), BackdropTouch.y.coerceIn(0f, h * 0.9f))
    return Offset(orbit.x + (target.x - orbit.x) * pull, orbit.y + (target.y - orbit.y) * pull)
}

/** A tiny glass facet: where it is, which way it faces (a unit normal) and how big its flare is. */
private class Glint(val x: Float, val y: Float, val nx: Float, val ny: Float, val nz: Float, val size: Float, val warm: Boolean)

private val GLINTS: List<Glint> = run {
    val random = Random(7)
    List(72) {
        val tx = (random.nextFloat() - 0.5f) * 1.5f
        val ty = (random.nextFloat() - 0.5f) * 1.5f
        val nz = 1f / sqrt(1f + tx * tx + ty * ty)
        Glint(random.nextFloat(), random.nextFloat() * 0.94f, tx * nz, ty * nz, nz, 2.2f + random.nextFloat() * 2.8f, random.nextInt(3) == 0)
    }
}

/** Distance along the optical axis, size in dp and colour of each flare ghost. */
private val GHOSTS = listOf(
    Triple(0.45f, 24f, Color(0xFF7FE9FF)),
    Triple(0.95f, 13f, Color(0xFFFFB86B)),
    Triple(1.45f, 36f, Color(0xFFB48CFF)),
    Triple(2.00f, 17f, Color(0xFFFF7BC0)),
    Triple(2.65f, 28f, Color(0xFF8CFFC9)),
)

/** The canvas version of the pass (Android 10 to 12, and any phone whose driver rejects the shader). */
private fun DrawScope.drawRayTracedLight(
    w: Float,
    h: Float,
    time: Float,
    source: Offset,
    accent: Color,
    light: Boolean,
    lit: Float,
    quality: Int,
    path: Path,
) {
    val q = quality.coerceIn(0, 3)
    val warm = lerp(Color(0xFFFFF3D9), accent, 0.30f)
    val core = lerp(Color.White, accent, 0.22f)
    val rays = when (q) { 0 -> 10; 1 -> 18; 2 -> 28; else -> 44 }
    val glints = when (q) { 0 -> 16; 1 -> 30; 2 -> 48; else -> 72 }
    val ghosts = when (q) { 0 -> 2; 1 -> 3; 2 -> 4; else -> 5 }
    drawCornerShadow(w, h, light, lit)
    drawBounceLight(source, w, h, accent, warm, lit)
    drawRayFan(source, w, h, time, warm, lit, rays, path)
    drawBloom(source, w, core, lit)
    drawGlints(source, w, h, accent, lit, glints)
    if (q >= 1) drawGhosts(source, w, h, lit, ghosts)
    if (q >= 2) drawGlassReflection(source, w, h, warm, lit, time)
}

private fun DrawScope.drawCornerShadow(w: Float, h: Float, light: Boolean, lit: Float) {
    val k = (lit / 0.62f).coerceIn(0f, 1f)
    val edge = if (light) 0.07f else 0.22f
    drawRect(
        Brush.radialGradient(
            0f to Color.Transparent,
            0.62f to Color.Transparent,
            1f to Color.Black.copy(alpha = edge * k),
            center = Offset(w / 2f, h * 0.46f),
            radius = hypot(w, h) * 0.62f,
        ),
    )
}

private fun DrawScope.drawBounceLight(l: Offset, w: Float, h: Float, accent: Color, warm: Color, lit: Float) {
    val k = (lit / 0.62f).coerceIn(0f, 1f)
    val left = (1f - l.x / w).coerceIn(0f, 1f)
    val right = (l.x / w).coerceIn(0f, 1f)
    drawRect(
        Brush.horizontalGradient(listOf(accent.copy(alpha = 0.24f * k * left), Color.Transparent), startX = 0f, endX = w * 0.34f),
        size = Size(w * 0.34f, h),
        blendMode = BlendMode.Screen,
    )
    drawRect(
        Brush.horizontalGradient(listOf(Color.Transparent, accent.copy(alpha = 0.24f * k * right)), startX = w * 0.66f, endX = w),
        topLeft = Offset(w * 0.66f, 0f),
        size = Size(w * 0.34f, h),
        blendMode = BlendMode.Screen,
    )
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, warm.copy(alpha = 0.14f * k)), startY = h * 0.66f, endY = h),
        topLeft = Offset(0f, h * 0.66f),
        size = Size(w, h * 0.34f),
        blendMode = BlendMode.Screen,
    )
}

/** The volumetric shafts: thin wedges fanned from the light toward the middle of the screen, each shimmering on its own. */
private fun DrawScope.drawRayFan(l: Offset, w: Float, h: Float, time: Float, colour: Color, lit: Float, count: Int, path: Path) {
    val reach = hypot(w, h) * 1.15f
    val brush = Brush.radialGradient(
        0f to colour.copy(alpha = 1f),
        0.5f to colour.copy(alpha = 0.38f),
        1f to Color.Transparent,
        center = l,
        radius = reach,
    )
    val axis = atan2(h * 0.5f - l.y, w * 0.5f - l.x)
    val spread = 1.15f
    val k = (lit / 0.62f).coerceIn(0f, 1f)
    for (i in 0 until count) {
        val f = (i + 0.5f) / count
        val seed = ((i * 7919) % 101) / 101f
        val theta = axis + (f - 0.5f) * 2f * spread + 0.05f * sin(time * 0.23f + i * 1.7f)
        val half = (0.010f + 0.020f * seed) * (0.9f + 0.1f * sin(time * 0.4f + i))
        val edge = sin(PI.toFloat() * f).coerceAtLeast(0f).pow(0.6f)
        val flicker = 0.55f + 0.45f * sin(time * (0.5f + 0.4f * seed) + i * 2.3f)
        val a = (0.55f * edge * flicker * (0.4f + 0.6f * seed) * k).coerceIn(0f, 0.9f)
        if (a < 0.012f) continue
        path.reset()
        path.moveTo(l.x, l.y)
        path.lineTo(l.x + cos(theta - half) * reach, l.y + sin(theta - half) * reach)
        path.lineTo(l.x + cos(theta + half) * reach, l.y + sin(theta + half) * reach)
        path.close()
        drawPath(path, brush = brush, alpha = a * 0.55f, blendMode = BlendMode.Screen)
    }
}

/** The glow around the source and a thin anamorphic streak through it. */
private fun DrawScope.drawBloom(l: Offset, w: Float, colour: Color, lit: Float) {
    val k = (lit / 0.62f).coerceIn(0f, 1f)
    val r = w * 0.62f
    drawCircle(
        brush = Brush.radialGradient(
            0f to colour.copy(alpha = 0.95f * k),
            0.18f to colour.copy(alpha = 0.50f * k),
            0.55f to colour.copy(alpha = 0.12f * k),
            1f to Color.Transparent,
            center = l,
            radius = r,
        ),
        radius = r,
        center = l,
        blendMode = BlendMode.Screen,
    )
    val half = w * 0.75f
    drawRect(
        Brush.horizontalGradient(
            0f to Color.Transparent,
            0.5f to colour.copy(alpha = 0.55f * k),
            1f to Color.Transparent,
            startX = l.x - half,
            endX = l.x + half,
        ),
        topLeft = Offset(l.x - half, l.y - 1.2.dp.toPx()),
        size = Size(half * 2f, 2.4.dp.toPx()),
        blendMode = BlendMode.Screen,
    )
}

/**
 * The reflections. Every facet has a surface normal; the half vector between the direction to the light and the
 * direction to the eye decides how brightly it catches the light (Blinn-Phong, shininess 120), so a glint flashes
 * only while the geometry lines up, and then sweeps on to the next facet.
 */
private fun DrawScope.drawGlints(l: Offset, w: Float, h: Float, accent: Color, lit: Float, count: Int) {
    val k = (lit / 0.62f).coerceIn(0f, 1.2f)
    val lz = h * 0.5f
    for (i in 0 until count.coerceAtMost(GLINTS.size)) {
        val g = GLINTS[i]
        val px = g.x * w
        val py = g.y * h
        val lx = l.x - px
        val ly = l.y - py
        val ll = sqrt(lx * lx + ly * ly + lz * lz)
        val hx = lx / ll
        val hy = ly / ll
        val hz = lz / ll + 1f
        val hl = sqrt(hx * hx + hy * hy + hz * hz)
        val nDotH = (g.nx * hx + g.ny * hy + g.nz * hz) / hl
        if (nDotH <= 0.9f) continue
        val a = (nDotH.pow(120f) * 2.2f * k).coerceIn(0f, 1f)
        if (a < 0.05f) continue
        val r = g.size.dp.toPx() * (0.7f + 0.9f * a)
        val c = if (g.warm) lerp(Color(0xFFFFE2A8), accent, 0.25f) else lerp(Color.White, accent, 0.3f)
        val centre = Offset(px, py)
        drawLine(c.copy(alpha = a * 0.85f), Offset(px - r * 1.8f, py), Offset(px + r * 1.8f, py), strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round, blendMode = BlendMode.Screen)
        drawLine(c.copy(alpha = a * 0.85f), Offset(px, py - r * 1.8f), Offset(px, py + r * 1.8f), strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round, blendMode = BlendMode.Screen)
        drawCircle(Color.White.copy(alpha = a), radius = r * 0.45f, center = centre, blendMode = BlendMode.Screen)
        drawCircle(
            brush = Brush.radialGradient(0f to c.copy(alpha = 0.55f * a), 1f to Color.Transparent, center = centre, radius = r * 3f),
            radius = r * 3f,
            center = centre,
            blendMode = BlendMode.Screen,
        )
    }
}

/** Prism-coloured ghosts along the line from the light through the middle of the screen, like a lens. */
private fun DrawScope.drawGhosts(l: Offset, w: Float, h: Float, lit: Float, count: Int) {
    val k = (lit / 0.62f).coerceIn(0f, 1f)
    val centre = Offset(w / 2f, h / 2f)
    for (i in 0 until count.coerceAtMost(GHOSTS.size)) {
        val (t, radiusDp, colour) = GHOSTS[i]
        val p = Offset(l.x + (centre.x - l.x) * t, l.y + (centre.y - l.y) * t)
        val r = radiusDp.dp.toPx()
        drawCircle(
            brush = Brush.radialGradient(
                0f to Color.Transparent,
                0.65f to colour.copy(alpha = 0.10f * k),
                1f to colour.copy(alpha = 0.26f * k),
                center = p,
                radius = r,
            ),
            radius = r,
            center = p,
            blendMode = BlendMode.Screen,
        )
        drawCircle(colour.copy(alpha = 0.20f * k), radius = r, center = p, style = Stroke(width = 1.2.dp.toPx()), blendMode = BlendMode.Screen)
    }
}

/** The light's reflection on a glass floor: a pool of light and a few broken ripples of its mirror image. */
private fun DrawScope.drawGlassReflection(l: Offset, w: Float, h: Float, colour: Color, lit: Float, time: Float) {
    val k = (lit / 0.62f).coerceIn(0f, 1f)
    val baseY = h * 0.935f
    val halfW = w * 0.11f
    drawOval(
        brush = Brush.radialGradient(0f to colour.copy(alpha = 0.42f * k), 1f to Color.Transparent, center = Offset(l.x, baseY), radius = halfW * 1.6f),
        topLeft = Offset(l.x - halfW * 1.6f, baseY - h * 0.03f),
        size = Size(halfW * 3.2f, h * 0.06f),
        blendMode = BlendMode.Screen,
    )
    for (i in 0 until 6) {
        val y = baseY + (i - 2) * h * 0.0075f
        val sway = sin(time * 1.3f + i * 1.9f) * w * 0.012f
        val len = halfW * (1.2f - i * 0.12f)
        drawLine(
            colour.copy(alpha = ((0.34f - i * 0.045f) * k).coerceAtLeast(0f)),
            Offset(l.x - len + sway, y),
            Offset(l.x + len + sway, y),
            strokeWidth = 1.5.dp.toPx(),
            cap = StrokeCap.Round,
            blendMode = BlendMode.Screen,
        )
    }
}

/**
 * The GPU half: one AGSL program. Only touched on Android 13+; a driver that rejects it returns false and the
 * canvas version is drawn instead.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal object RayLightGpu {
    private var shader: android.graphics.RuntimeShader? = null
    private var paint: Paint? = null
    private var unusable = false

    fun paint(
        into: DrawScope,
        width: Float,
        height: Float,
        time: Float,
        accent: Color,
        light: Boolean,
        strength: Float,
        quality: Int,
        source: Offset,
    ): Boolean {
        if (unusable) return false
        val program = shader ?: runCatching { android.graphics.RuntimeShader(RAY_LIGHT_PROGRAM) }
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
            program.setFloatUniform("uQuality", quality.coerceIn(0, 3).toFloat())
            program.setFloatUniform("uLightPos", source.x, source.y)
            program.setColorUniform("uAccent", accent.toArgb())
            brush.shader = program
            into.drawIntoCanvas { canvas -> canvas.nativeCanvas.drawRect(0f, 0f, width, height, brush) }
            true
        }.getOrDefault(false)
    }
}

/**
 * AGSL: the same light model per pixel. Volumetric rays by angle around the light, Blinn-Phong glints on a grid of
 * facets that each hash to their own normal, bloom, a glass-floor reflection and bounce light. Everything is added
 * light with its own alpha (premultiplied), so the look underneath shows through untouched.
 */
private const val RAY_LIGHT_PROGRAM = """
uniform float2 uSize;
uniform float uTime;
uniform float uLight;
uniform float uStrength;
uniform float uQuality;
uniform float2 uLightPos;
layout(color) uniform half4 uAccent;

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

half4 main(float2 fragCoord) {
    float2 size = max(uSize, float2(1.0, 1.0));
    float aspect = size.x / size.y;
    float2 uv = fragCoord / size;
    float2 lp = uLightPos / size;
    float2 d = (uv - lp) * float2(aspect, 1.0);
    float dist = length(d);
    float3 accent = float3(uAccent.rgb);
    float3 warm = mix(float3(1.0, 0.95, 0.84), accent, 0.30);

    // Bloom around the source.
    float bloom = exp(-dist * 3.2) * 0.85 + exp(-dist * 9.0) * 0.6;

    // Volumetric rays: angular streaks that shimmer, fanned toward the middle of the screen.
    float ang = atan(d.y, d.x);
    float streak = 0.0;
    for (int i = 0; i < 3; i++) {
        float fi = float(i);
        float a = ang * (9.0 + fi * 7.0) + uTime * (0.10 + 0.05 * fi) + fi * 1.7;
        float s = 0.5 + 0.5 * sin(a) * sin(a * 0.37 + uTime * 0.21);
        streak += pow(max(s, 0.0), 6.0) * (1.0 - fi * 0.22);
    }
    float2 axis = normalize((float2(0.5, 0.5) - lp) * float2(aspect, 1.0) + float2(0.0001, 0.0));
    float fan = smoothstep(0.25, 0.85, dot(normalize(d + float2(0.0001, 0.0)), axis));
    float rays = streak * fan * exp(-dist * 1.35) * (0.6 + 0.2 * uQuality);

    // Glints: every cell is a facet with its own normal; Blinn-Phong decides when it catches the light.
    float2 cells = float2(18.0 * aspect, 18.0);
    float2 cuv = uv * cells;
    float2 cid = floor(cuv);
    float2 cf = fract(cuv) - 0.5;
    float2 tilt = (float2(hash21(cid), hash21(cid + 17.7)) - 0.5) * 1.3;
    float3 n = normalize(float3(tilt, 1.0));
    float2 cc = (cid + 0.5) / cells;
    float2 toL = (lp - cc) * float2(aspect, 1.0);
    float3 ldir = normalize(float3(toL, 0.55));
    float3 hv = normalize(ldir + float3(0.0, 0.0, 1.0));
    float spec = pow(max(dot(n, hv), 0.0), 110.0);
    float present = step(0.55 - 0.08 * uQuality, hash21(cid + 3.1));
    float glint = spec * present * (1.0 - smoothstep(0.0, 0.34, length(cf)));

    // The light's reflection on the glass floor.
    float2 rd = float2((uv.x - lp.x) * aspect * 2.6, (uv.y - 0.93) * 7.0);
    float refl = exp(-dot(rd, rd)) * (0.55 + 0.45 * sin(uv.y * 160.0 + uTime * 2.0));

    // Bounce light from the sides.
    float bounce = (1.0 - smoothstep(0.0, 0.34, uv.x)) * (1.0 - lp.x) + smoothstep(0.66, 1.0, uv.x) * lp.x;

    float3 col = warm * (bloom * 0.9 + rays * 0.55)
        + mix(warm, float3(1.0), 0.5) * glint * 2.4
        + accent * (refl * 0.35 + bounce * 0.10);
    float k = uStrength * 1.6 * mix(1.0, 0.8, uLight);
    float3 rgb = clamp(col, 0.0, 1.0) * k;
    float a = clamp(max(rgb.r, max(rgb.g, rgb.b)), 0.0, 1.0);
    return half4(half3(rgb), half(a));
}
"""
