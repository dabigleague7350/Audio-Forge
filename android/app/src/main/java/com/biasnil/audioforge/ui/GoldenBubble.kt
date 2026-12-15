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
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import com.biasnil.audioforge.R
import kotlin.math.roundToInt
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle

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
    val container = LocalAppContainer.current
    // The style of the song's year, fixed for this pop (the song may change while she is on screen).
    val era = remember(version) {
        if (container.store.settings.value.animeEraStyle) eraOf(container.playback.state.value.current?.year ?: 0) else null
    }
    val number = AeroBubbles.goldenCount
    val rare = AeroBubbles.lastWasRare
    val who = if (rare) RARE_CHARACTER else if (era != null) CAST.firstOrNull { it.home == era } ?: CAST[(number - 1).coerceAtLeast(0) % CAST.size]
        else CAST[(number - 1).coerceAtLeast(0) % CAST.size]
    val characterImage = ImageBitmap.imageResource(stickerResource(who))
    LaunchedEffect(version) {
        if (version > 0) {
            progress.snapTo(0f)
            val rare = AeroBubbles.lastWasRare
            progress.animateTo(1f, tween(if (rare) RARE_FANFARE_MS else FANFARE_MS, easing = LinearEasing))
        }
    }
    // The three texts are measured once per pop, not on every frame.
    val said = remember(version) { measurer.measure(who.line, TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF3A2A4A))) }
    val label = remember(version) {
        measurer.measure(
            if (rare) "Rare find #${AeroBubbles.rareCount}!" else "Golden bubble #$number!",
            TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
        )
    }
    val sub = remember(version) {
        measurer.measure(
            if (rare) "${who.name} \u00B7 ${(era ?: who.home).label} \u00B7 about 1 in ${AeroBubbles.RARE_ONE_IN} golden bubbles" else "${who.name} \u00B7 ${(era ?: who.home).label} \u00B7 ${AeroBubbles.total} pops in all",
            TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
        )
    }
    val p = progress.value
    if (p >= 1f) return
    Canvas(Modifier.fillMaxSize()) {
        // The fanfare plays at the top of the screen, in the middle, whatever the screen's shape (a little
        // smaller when it is turned on its side).
        val landscape = size.width > size.height
        val centre = Offset(size.width / 2f, (if (landscape) 62.dp else 78.dp).toPx())
        drawFanfare(centre, p)
        if (rare) drawRareBurst(centre, p)

        // --- Her animation, in four moves: she bursts out of the bubble (stretching tall, then settling with a
        // little overshoot), bounces on the spot with a squash on every landing and a sway, with sparkles
        // orbiting her and music notes drifting up, then squashes down, spins up and away in a puff of stars.
        val total = if (rare) RARE_FANFARE_MS else FANFARE_MS
        val ms = p * total
        val enter = (ms / 420f).coerceIn(0f, 1f)
        val exit = ((ms - (total - 380f)) / 380f).coerceIn(0f, 1f)
        val settled = enter >= 1f && exit <= 0f
        val stickerW = (if (landscape) 128.dp else 176.dp).toPx()
        val stickerH = stickerW * characterImage.height / characterImage.width
        val top = centre.y - 36.dp.toPx()
        val sizeMul = (easeOutBack(enter) * (1f - exit)).coerceAtLeast(0f)
        // Starts low, inside the bubble, and rises as she grows.
        val burstY = (1f - enter) * (1f - enter) * 70.dp.toPx()
        val idleT = ((ms - 420f) / 1000f).coerceAtLeast(0f)
        val hopPhase = (idleT * 2.2f) % 1f
        val hop = if (settled) sin(PI * hopPhase).toFloat() else 0f
        val hopY = hop * 16.dp.toPx()
        // Squashes flat as she lands, stretches tall as she leaves the bubble.
        val land = (1f - hop).let { it * it * it * it }
        val squash = if (settled) land else 0f
        val burstStretch = sin(PI * enter).toFloat()
        val sx = (1f - 0.12f * burstStretch) * (1f + 0.07f * squash)
        val sy = (1f + 0.22f * burstStretch) * (1f - 0.08f * squash)
        val sway = if (enter >= 1f) 3.5f * sin(idleT * 5.6f) else -14f * (1f - enter)
        val rot = sway + 360f * exit * exit
        val lift = 50.dp.toPx() * exit
        val foot = Offset(centre.x, top + stickerH + burstY - hopY - lift)
        val body = Offset(centre.x, foot.y - stickerH * 0.5f)
        val tint = if (rare) Color.hsv((p * 720f) % 360f, 0.45f, 1f) else who.hair

        // A soft glow in her colour behind her.
        if (sizeMul > 0.02f) {
            val glow = 125.dp.toPx() * sizeMul
            drawCircle(
                Brush.radialGradient(listOf(tint.copy(alpha = 0.42f * (1f - exit)), Color.Transparent), center = body, radius = glow),
                radius = glow,
                center = body,
            )
        }
        // Music notes drifting up from her sides.
        if (enter > 0.5f) {
            for (k in 0 until 4) {
                val ph = ((ms / 1500f) + k * 0.25f) % 1f
                val nx = body.x + (k - 1.5f) * 52.dp.toPx() + sin(ph * 6.2831855f + k) * 9.dp.toPx()
                val ny = foot.y - stickerH * 0.55f - ph * 100.dp.toPx()
                val a = sin(PI * ph).toFloat() * (1f - exit)
                val col = (if (rare) tint else Color.White).copy(alpha = 0.9f * a)
                drawOval(col, topLeft = Offset(nx - 5.dp.toPx(), ny - 3.5.dp.toPx()), size = Size(10.dp.toPx(), 7.dp.toPx()))
                drawLine(col, Offset(nx + 4.5.dp.toPx(), ny), Offset(nx + 4.5.dp.toPx(), ny - 17.dp.toPx()), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
                drawLine(col, Offset(nx + 4.5.dp.toPx(), ny - 17.dp.toPx()), Offset(nx + 11.dp.toPx(), ny - 12.dp.toPx()), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        // She, with the squash, stretch, sway and spin, all about her feet so she stays on the ground.
        if (sizeMul > 0.01f) {
            rotate(degrees = rot, pivot = foot) {
                scale(scaleX = sx * sizeMul, scaleY = sy * sizeMul, pivot = foot) {
                    drawImage(
                        image = characterImage,
                        dstOffset = IntOffset((centre.x - stickerW / 2f).roundToInt(), (foot.y - stickerH).roundToInt()),
                        dstSize = IntSize(stickerW.roundToInt().coerceAtLeast(1), stickerH.roundToInt().coerceAtLeast(1)),
                        alpha = (1f - exit * exit).coerceIn(0f, 1f),
                    )
                }
            }
        }
        // Sparkles orbiting her.
        if (sizeMul > 0.05f) {
            for (k in 0 until 6) {
                val a = idleT * 2.2f + k * (PI / 3.0)
                val at = Offset(body.x + cos(a).toFloat() * 96.dp.toPx() * sizeMul, body.y + sin(a).toFloat() * 62.dp.toPx() * sizeMul)
                val twinkle = abs(sin(a * 2.0 + k)).toFloat()
                drawSparkle(at, (3f + 6f * twinkle).dp.toPx() * sizeMul, Color(0xFFFFF3B0).copy(alpha = 0.95f * (1f - exit)))
            }
        }
        // The puff of stars as she leaves.
        if (exit > 0f) {
            for (k in 0 until 8) {
                val a = k * (PI / 4.0) + exit
                val d = 30.dp.toPx() + 95.dp.toPx() * exit
                drawSparkle(Offset(body.x + cos(a).toFloat() * d, body.y + sin(a).toFloat() * d), (5f + 7f * (1f - exit)).dp.toPx(), Color.White.copy(alpha = 0.9f * (1f - exit)))
            }
        }
        // The catchphrase pops out of a speech bubble above her head and follows her hops.
        val speechSize = easeOutBack(((ms - 300f) / 260f).coerceIn(0f, 1f)) * (1f - exit)
        if (speechSize > 0.05f) {
            drawSpeech(Offset(centre.x + 34.dp.toPx(), top + 16.dp.toPx() + burstY - hopY - lift), said, speechSize)
        }
        // The counter and who it is, popping in under her.
        val textT = ((ms - 180f) / 300f).coerceIn(0f, 1f)
        val textAlpha = (textT * (1f - exit)).coerceIn(0f, 1f)
        if (textAlpha > 0.01f) {
            val labelY = top + stickerH + 8.dp.toPx()
            scale(easeOutBack(textT).coerceAtLeast(0.01f), pivot = Offset(centre.x, labelY + 12.dp.toPx())) {
                // The rare find's counter changes colour as it plays.
                val labelColour = if (rare) Color.hsv((p * 720f) % 360f, 0.45f, 1f) else Color(0xFFFFE27A)
                drawText(
                    label,
                    color = labelColour.copy(alpha = textAlpha),
                    topLeft = Offset(centre.x - label.size.width / 2f, labelY),
                    shadow = Shadow(Color.Black.copy(alpha = 0.6f * textAlpha), Offset(0f, 3f), 8f),
                )
                drawText(
                    sub,
                    color = Color.White.copy(alpha = 0.9f * textAlpha),
                    topLeft = Offset(centre.x - sub.size.width / 2f, labelY + label.size.height + 2.dp.toPx()),
                    shadow = Shadow(Color.Black.copy(alpha = 0.55f * textAlpha), Offset(0f, 2f), 6f),
                )
            }
        }
    }
}

/** Overshoots its end a little and settles: 0 at 0, 1 at 1. */
private fun easeOutBack(t: Float): Float {
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val u = t - 1f
    return 1f + c3 * u * u * u + c1 * u * u
}

/** A four-point twinkle: a cross of two lines with a bright dot at its heart. */
private fun DrawScope.drawSparkle(at: Offset, s: Float, colour: Color) {
    drawLine(colour, Offset(at.x - s, at.y), Offset(at.x + s, at.y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(colour, Offset(at.x, at.y - s), Offset(at.x, at.y + s), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawCircle(Color.White.copy(alpha = colour.alpha), radius = s * 0.3f, center = at)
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

/** What her hands are doing, as in the decade chart: a peace sign, a wave, fists by the chin, a tip of the hat. */
private enum class Pose { None, Clasp, PeaceLeft, PeaceBoth, HatTip, HeadphoneWave, Paw, Wave }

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
    /** A different colour for the right eye, if she has one. */
    val eyes2: Color? = null,
    /** The decade she comes from: how she is drawn in the roster and when the song has no year. */
    val home: Era = Era.E20,
    val pose: Pose = Pose.None,
    /** Winks with the eye on the viewer's right. */
    val winkRight: Boolean = false,
)

/** The six of the decade chart, oldest first: golden bubble #1 is Hikari, #2 Aoi, and so on, round and round. */
private val CAST = listOf(
    Character(
        "Hikari", "Pop pop pop!", Color(0xFFF59A23), Color(0xFFC8433F), Color(0xFFF8F0E6), Color(0xFFD9453F), Color(0xFFEE6F8E),
        Hair.TwinTails, Gear.Bow, home = Era.E70, pose = Pose.Clasp,
    ),
    Character(
        "Aoi", "Nice pop!", Color(0xFF1F2E55), Color(0xFF3A7BC8), Color(0xFF22305A), Color(0xFF2C3E70), Color(0xFFD93A3A),
        Hair.Long, Gear.Hairpin, home = Era.E80, pose = Pose.PeaceLeft, winkRight = true,
    ),
    Character(
        "Mizuki", "Magic!", Color(0xFF6B3FB0), Color(0xFFE0A93A), Color(0xFF2A2433), Color(0xFFF0C23A), Color(0xFFF0C23A),
        Hair.Long, Gear.WitchHat, home = Era.E90, pose = Pose.HatTip,
    ),
    Character(
        "Yuki", "Beat drop!", Color(0xFFBCD0EC), Color(0xFF4A86D8), Color(0xFF8DB5EC), Color(0xFF6FA2E6), Color(0xFF5E8FE0),
        Hair.Long, Gear.Headphones, home = Era.E00, pose = Pose.HeadphoneWave,
    ),
    Character(
        "Akari", "Kon kon!", Color(0xFFD83A56), Color(0xFFD9A63B), Color(0xFFF6F6F8), Color(0xFF24305C), Color(0xFFD2384C),
        Hair.Bob, Gear.Beret, home = Era.E10, pose = Pose.PeaceBoth, winkRight = true,
    ),
    Character(
        "Rin", "Nyaa~!", Color(0xFF3A2B2B), Color(0xFF4DB87A), Color(0xFFF2B6C8), Color(0xFFE88AA9), Color(0xFFE56A8F),
        Hair.Ponytail, Gear.CatEars, home = Era.E20, pose = Pose.Paw, winkRight = true,
    ),
)

/** The rare find: one golden bubble in [AeroBubbles.RARE_ONE_IN] brings her instead of the six above. */
private val RARE_CHARACTER = Character(
    "Hoshi", "You found me~!",
    Color(0xFFB69CFF), Color(0xFFFFD54F), Color(0xFF1B1F4B), Color(0xFFFFE27A), Color(0xFFFF7BD5),
    Hair.Long, Gear.Halo, holo = true, home = Era.E20, pose = Pose.Wave,
)

private fun stickerResource(character: Character): Int = when (character.name) {
    "Hikari" -> R.drawable.anime_hikari
    "Aoi" -> R.drawable.anime_aoi
    "Mizuki" -> R.drawable.anime_mizuki
    "Yuki" -> R.drawable.anime_yuki
    "Akari" -> R.drawable.anime_akari
    "Rin" -> R.drawable.anime_rin
    else -> R.drawable.anime_hoshi
}

/** Which character sits on Home as the mascot: the song's decade when it has a year, else round and round by [index]. */
internal class MascotLook(
    val image: Int,
    val name: String,
    val line: String,
    val decade: String,
    /** The colours of the lower body that is drawn under the sticker (skirt, hem trim, socks, shoes, her hair for the sparkles). */
    val skirt: Color = Color(0xFF24305C),
    val trim: Color = Color(0xFFD2384C),
    val shoe: Color = Color(0xFF3A2A2A),
    val hair: Color = Color(0xFFD83A56),
)

internal fun mascotFor(year: Int, followYear: Boolean, index: Int): MascotLook {
    val ch = if (followYear && year > 0) CAST.firstOrNull { it.home == eraOf(year) } ?: CAST[0] else CAST[index.mod(CAST.size)]
    return lookOf(ch)
}

private fun lookOf(ch: Character) = MascotLook(
    image = stickerResource(ch), name = ch.name, line = ch.line, decade = ch.home.label,
    skirt = darker(ch.trim, 0.9f), trim = ch.ribbon, shoe = darker(ch.hair, 0.55f), hair = ch.hair,
)

/** Everybody of the cast, in order, for the minigame's roster and the Home mascot's visits. */
internal fun castLooks(): List<MascotLook> = CAST.map { lookOf(it) }

/** The rare one. */
internal fun rareLook(): MascotLook = lookOf(RARE_CHARACTER)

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

/** The character decade selected from the year of the song that is playing. */
private enum class Era(val label: String) {
    E70("1970s"), E80("1980s"), E90("1990s"), E00("2000s"), E10("2010s"), E20("2020s")
}

/** Years 1–1979 use the earliest character; unknown years and anything from 2020 on use Rin. */
private fun eraOf(year: Int): Era = when {
    year in 1..1979 -> Era.E70
    year in 1980..1989 -> Era.E80
    year in 1990..1999 -> Era.E90
    year in 2000..2009 -> Era.E00
    year in 2010..2019 -> Era.E10
    else -> Era.E20
}

/**
 * What changes with the decade, as on the chart: the 70s have soft rounded faces, warm brown line art and
 * round eyes full of star sparkles; the 80s bold dark outlines, thick lashes and bold hair streaks; the 90s
 * sharp hair, tall eyes and a wide grin; the 2000s big glossy eyes, pale skin and long glassy hair; the
 * 2010s clean cel shading with a crisp band of light in the hair; the 2020s fine thin lines, big bright
 * eyes and a double sheen.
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
    /** Star-shaped sparkles in the eyes (the 70s). */
    val sparkle: Boolean = false,
)

private fun styleOf(era: Era) = when (era) {
    Era.E70 -> EraStyle(Color(0xFFFFE8D6), Color(0xFFF2C8AE), 0.020f, Color(0xFF8A3B2E), 1.08f, 1.14f, 0.024f, 0.018f, 0.50f, false, false, false, true, sparkle = true)
    Era.E80 -> EraStyle(Color(0xFFF8D9BC), Color(0xFFE7B895), 0.030f, Color(0xFF1E2238), 0.96f, 1.05f, 0.040f, 0.026f, 0.22f, false, false, false, true)
    Era.E90 -> EraStyle(Color(0xFFFBDDBF), Color(0xFFE8B896), 0.024f, Color(0xFF3A2A33), 0.95f, 1.12f, 0.034f, 0.022f, 0.14f, false, false, false, true)
    Era.E00 -> EraStyle(Color(0xFFFFEEE4), Color(0xFFF3CFC0), 0.016f, Color(0xFF4A3A55), 1.12f, 1.22f, 0.040f, 0.016f, 0.40f, false, true, false, true)
    Era.E10 -> EraStyle(Color(0xFFFFEFE6), Color(0xFFF6D3C4), 0.014f, Color(0xFF5A3A3A), 1.08f, 1.12f, 0.032f, 0.016f, 0.30f, false, true, false, true)
    Era.E20 -> EraStyle(Color(0xFFFFF0E8), Color(0xFFF7D6C8), 0.010f, Color(0xFF4A3A3A), 1.12f, 1.18f, 0.030f, 0.014f, 0.34f, false, true, false, true)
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
private fun DrawScope.drawCharacter(c: Offset, s: Float, ch: Character, t: Float, scratch: Path, era: Era = Era.E20) {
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

    val inkLine = st.outlineColour
    val line = st.outline * 2f + 0.010f
    fun deg(d: Float) = d * (PI / 180f).toFloat()
    fun tip(b: Offset, rad: Float, len: Float) = Offset(b.x + sin(rad) * len * s, b.y - cos(rad) * len * s)

    /** Fingers: all the outlines first, then all the fills, so they read as one hand. */
    fun fingers(list: List<Pair<Offset, Offset>>, w: Float) {
        for ((a, b) in list) drawLine(inkLine, a, b, strokeWidth = (w + line) * s, cap = StrokeCap.Round)
        for ((a, b) in list) drawLine(skin, a, b, strokeWidth = w * s, cap = StrokeCap.Round)
    }
    fun palm(centre: Offset, r: Float, fill: Color = skin) {
        drawCircle(inkLine, radius = (r + line / 2f) * s, center = centre)
        drawCircle(fill, radius = r * s, center = centre)
    }
    fun openHand(x: Float, y: Float, d: Float) {
        val b = p(x, y)
        val spread = listOf(-0.62f, -0.31f, 0f, 0.31f, 0.58f)
        val lens = listOf(0.26f, 0.32f, 0.34f, 0.31f, 0.22f)
        fingers(spread.indices.map { k -> b to tip(b, deg(d) + spread[k], lens[k]) }, 0.065f)
        palm(b, 0.15f)
    }
    fun peaceHand(x: Float, y: Float, d: Float) {
        val b = p(x, y)
        val r = deg(d)
        fingers(listOf(b to tip(b, r - 0.20f, 0.36f), b to tip(b, r + 0.20f, 0.36f), b to tip(b, r - 1.35f, 0.15f)), 0.07f)
        palm(b, 0.15f)
        drawCircle(skinShade, radius = 0.035f * s, center = tip(b, r + 0.9f, 0.08f))
    }
    fun fist(x: Float, y: Float, fill: Color = skin) {
        val b = p(x, y)
        palm(b, 0.15f, fill)
        for (k in -1..1) {
            drawLine(inkLine, Offset(b.x + k * 0.07f * s, b.y - 0.13f * s), Offset(b.x + k * 0.07f * s, b.y - 0.02f * s), strokeWidth = line * 0.6f * s, cap = StrokeCap.Round)
        }
    }
    /** A sleeve from the shoulder to the hand. */
    fun arm(hand: Offset, shoulder: Offset) {
        drawLine(inkLine, hand, shoulder, strokeWidth = (0.30f + line) * s, cap = StrokeCap.Round)
        drawLine(ch.outfit, hand, shoulder, strokeWidth = 0.30f * s, cap = StrokeCap.Round)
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
            drawLine(Color.White.copy(alpha = 0.75f), p(side * 0.66f, 1.00f), p(side * 0.14f, 1.35f), strokeWidth = 0.018f * s)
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
            if (ch.winkRight && side > 0f) {
                drawArc(ink, startAngle = 200f, sweepAngle = 140f, useCenter = false, topLeft = p(ex - 0.12f * ew, ey - 0.07f), size = Size(0.24f * ew * s, 0.14f * s), style = Stroke(0.04f * s, cap = StrokeCap.Round))
            } else if (blink) {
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
                drawCircle(Color.White, radius = (if (era == Era.E10 || era == Era.E20) 0.036f else 0.03f) * s, center = p(ex - 0.03f * ew, ey - 0.08f * eh))
                if (st.sparkle) {
                    // The 70s eye: a four-pointed sparkle in the iris.
                    val sp = p(ex + 0.035f * ew, ey - 0.02f * eh)
                    drawLine(Color.White, Offset(sp.x - 0.045f * s, sp.y), Offset(sp.x + 0.045f * s, sp.y), strokeWidth = 0.014f * s, cap = StrokeCap.Round)
                    drawLine(Color.White, Offset(sp.x, sp.y - 0.045f * s), Offset(sp.x, sp.y + 0.045f * s), strokeWidth = 0.014f * s, cap = StrokeCap.Round)
                }
                if (st.doubleHighlight) drawCircle(Color.White.copy(alpha = 0.8f), radius = 0.014f * s, center = p(ex + 0.035f * ew, ey + 0.07f * eh))
                drawArc(ink, startAngle = 195f, sweepAngle = 150f, useCenter = false, topLeft = p(ex - 0.125f * ew, ey - 0.17f * eh), size = Size(0.25f * ew * s, 0.30f * eh * s), style = Stroke(st.lash * s, cap = StrokeCap.Round))
                drawLine(ink, p(ex + side * 0.12f * ew, ey - 0.06f * eh), p(ex + side * 0.165f * ew, ey - 0.10f * eh), strokeWidth = st.lash * 0.9f * s, cap = StrokeCap.Round)
            }
            drawArc(hairDark, startAngle = 200f, sweepAngle = 110f, useCenter = false, topLeft = p(ex - 0.11f, ey - 0.30f * eh), size = Size(0.22f * s, 0.16f * s), style = Stroke(st.brow * s, cap = StrokeCap.Round))
            if (st.blush > 0f) {
                val cheek = if (era == Era.E10 || era == Era.E20) 0.13f else 0.11f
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
        // The mouth: an open smile with teeth and a tongue.
        scratch.reset()
        scratch.m(p(-0.085f, 0.425f)); scratch.cu(p(-0.04f, 0.45f), p(0.04f, 0.45f), p(0.085f, 0.425f))
        scratch.cu(p(0.07f, 0.54f), p(-0.07f, 0.54f), p(-0.085f, 0.425f)); scratch.close()
        drawPath(scratch, Color(0xFF8E2B3E))
        drawOval(Color(0xFFFF8FA3), topLeft = p(-0.040f, 0.488f), size = Size(0.08f * s, 0.040f * s))
        drawRect(Color.White, topLeft = p(-0.060f, 0.434f), size = Size(0.12f * s, 0.016f * s))

        // The fringe in pointed locks, with the sheen of the hair, and the locks that frame the face.
        scratch.reset()
        scratch.m(p(-0.47f, 0.03f)); scratch.cu(p(-0.55f, -0.70f), p(0.55f, -0.70f), p(0.47f, 0.03f))
        scratch.l(p(0.36f, 0.00f)); scratch.l(p(0.30f, 0.14f)); scratch.l(p(0.16f, -0.06f)); scratch.l(p(0.04f, 0.18f))
        scratch.l(p(-0.10f, -0.06f)); scratch.l(p(-0.24f, 0.12f)); scratch.l(p(-0.36f, -0.02f)); scratch.close()
        drawPath(scratch, hairBrush)
                outline()
        val streak = hairLight
        when (era) {
            Era.E70 -> {
                // Soft flat colour: one pale band and a few fine strands.
                drawArc(streak.copy(alpha = 0.55f), startAngle = 205f, sweepAngle = 45f, useCenter = false, topLeft = p(-0.40f, -0.54f), size = Size(0.80f * s, 0.74f * s), style = Stroke(0.05f * s, cap = StrokeCap.Round))
                for (k in 0..2) {
                    drawLine(hairDark.copy(alpha = 0.55f), p(-0.20f + 0.20f * k, -0.44f), p(-0.17f + 0.20f * k, -0.22f), strokeWidth = 0.012f * s, cap = StrokeCap.Round)
                }
            }
            Era.E80 -> for (k in 0..2) {
                // Bold streaks of light in puffy hair.
                drawArc(streak.copy(alpha = 0.9f), startAngle = 200f + k * 28f, sweepAngle = 18f, useCenter = false, topLeft = p(-0.40f + k * 0.02f, -0.54f + k * 0.03f), size = Size((0.80f - k * 0.04f) * s, (0.74f - k * 0.06f) * s), style = Stroke(0.045f * s, cap = StrokeCap.Round))
            }
            Era.E90 -> {
                for (k in 0..1) {
                    drawArc(streak.copy(alpha = 0.85f), startAngle = 205f + k * 40f, sweepAngle = 22f, useCenter = false, topLeft = p(-0.40f, -0.54f), size = Size(0.80f * s, 0.74f * s), style = Stroke(0.03f * s, cap = StrokeCap.Round))
                }
                for (k in 0..3) {
                    // Short sharp strokes through the fringe.
                    drawLine(streak.copy(alpha = 0.8f), p(-0.30f + 0.17f * k, -0.40f + (k % 2) * 0.05f), p(-0.24f + 0.17f * k, -0.28f + (k % 2) * 0.05f), strokeWidth = 0.022f * s, cap = StrokeCap.Round)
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
                // A wide crisp band of light and one round glint.
                drawArc(streak.copy(alpha = 0.55f), startAngle = 205f, sweepAngle = 50f, useCenter = false, topLeft = p(-0.40f, -0.54f), size = Size(0.80f * s, 0.74f * s), style = Stroke(0.05f * s, cap = StrokeCap.Round))
                drawCircle(Color.White.copy(alpha = 0.7f), radius = 0.022f * s, center = p(-0.22f, -0.40f))
            }
            Era.E20 -> {
                // A double sheen and a four-pointed glint.
                drawArc(streak.copy(alpha = 0.5f), startAngle = 205f, sweepAngle = 40f, useCenter = false, topLeft = p(-0.40f, -0.54f), size = Size(0.80f * s, 0.74f * s), style = Stroke(0.045f * s, cap = StrokeCap.Round))
                drawArc(streak.copy(alpha = 0.3f), startAngle = 250f, sweepAngle = 30f, useCenter = false, topLeft = p(-0.36f, -0.50f), size = Size(0.72f * s, 0.66f * s), style = Stroke(0.03f * s, cap = StrokeCap.Round))
                val gl = p(-0.22f, -0.40f)
                drawLine(Color.White.copy(alpha = 0.85f), Offset(gl.x - 0.04f * s, gl.y), Offset(gl.x + 0.04f * s, gl.y), strokeWidth = 0.012f * s, cap = StrokeCap.Round)
                drawLine(Color.White.copy(alpha = 0.85f), Offset(gl.x, gl.y - 0.04f * s), Offset(gl.x, gl.y + 0.04f * s), strokeWidth = 0.012f * s, cap = StrokeCap.Round)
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

        // The hands, as in the chart: a peace sign, a wave, fists by the chin, a tip of the hat.
        when (ch.pose) {
            Pose.None -> Unit
            Pose.Clasp -> {
                fist(-0.02f, 1.02f)
                fist(0.16f, 0.96f)
            }
            Pose.PeaceLeft -> {
                arm(p(-0.80f, 0.70f), p(-0.95f, 1.45f))
                peaceHand(-0.80f, 0.52f, -8f)
            }
            Pose.PeaceBoth -> {
                arm(p(-0.92f, 0.85f), p(-0.98f, 1.45f))
                arm(p(0.92f, 0.85f), p(0.98f, 1.45f))
                peaceHand(-0.92f, 0.70f, -18f)
                peaceHand(0.92f, 0.70f, 18f)
            }
            Pose.HatTip -> {
                val glove = darker(ch.outfit, 0.8f)
                // The left hand holds the brim; the right one a wand with a star.
                arm(p(-0.70f, -0.30f), p(-1.00f, 1.45f))
                val brim = p(-0.70f, -0.30f)
                fingers(listOf(brim to tip(brim, deg(50f), 0.20f), brim to tip(brim, deg(72f), 0.20f), brim to tip(brim, deg(94f), 0.18f)), 0.05f)
                palm(brim, 0.15f, glove)
                arm(p(0.78f, 1.18f), p(0.98f, 1.45f))
                val wand = Color(0xFFB98AFF)
                drawLine(wand, p(0.78f, 1.16f), p(1.02f, 0.62f), strokeWidth = 0.045f * s, cap = StrokeCap.Round)
                val star = p(1.02f, 0.58f)
                drawLine(Color(0xFFFFF3B0), Offset(star.x - 0.09f * s, star.y), Offset(star.x + 0.09f * s, star.y), strokeWidth = 0.025f * s, cap = StrokeCap.Round)
                drawLine(Color(0xFFFFF3B0), Offset(star.x, star.y - 0.09f * s), Offset(star.x, star.y + 0.09f * s), strokeWidth = 0.025f * s, cap = StrokeCap.Round)
                fist(0.78f, 1.18f, glove)
            }
            Pose.HeadphoneWave -> {
                arm(p(-0.80f, 0.62f), p(-0.98f, 1.45f))
                openHand(-0.80f, 0.42f, -10f)
                arm(p(0.92f, 0.95f), p(1.00f, 1.45f))
                openHand(0.92f, 0.78f, 14f)
            }
            Pose.Paw -> {
                arm(p(-0.62f, 1.05f), p(-0.98f, 1.45f))
                arm(p(0.62f, 1.05f), p(0.98f, 1.45f))
                fist(-0.62f, 1.05f)
                fist(0.62f, 1.05f)
            }
            Pose.Wave -> {
                arm(p(0.92f, 0.95f), p(1.00f, 1.45f))
                openHand(0.92f, 0.78f, 14f)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// The anime list, shown on the Beat Bubbles page.
// ---------------------------------------------------------------------------------------------

/**
 * The anime list, right in the minigame's page: the six of the decade chart, each drawn in her own decade's
 * style on a card, and the rare one as a question mark until she has been found. Each one says what she
 * shouts when her golden bubble pops. They sway and blink like they do in the game.
 */
@Composable
fun AnimeRoster() {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            time.snapTo(0f)
            time.animateTo(1f, tween(7000, easing = LinearEasing))
        }
    }
    val scratch = remember { Path() }
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CAST.forEachIndexed { i, ch -> RosterCard(ch, time.value, scratch, shown = true, index = i) }
        RosterCard(RARE_CHARACTER, time.value, scratch, shown = settings.rareFinds > 0, index = CAST.size)
    }
}

@Composable
private fun RosterCard(ch: Character, t: Float, scratch: Path, shown: Boolean, index: Int = 0) {
    val shape = RoundedCornerShape(18.dp)
    // Paper like the chart's panels: warm cream for the oldest two decades, white after.
    val paper = if (ch.home == Era.E70 || ch.home == Era.E80) Color(0xFFFBF1DE) else Color.White
    Column(
        Modifier
            .width(112.dp)
            .clip(shape)
            .background(paper)
            .border(2.dp, Color(0xFF1B1B22), shape)
            .padding(bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
            if (shown) {
                RosterFigure(lookOf(ch), index)
            } else {
                Text("?", fontSize = 56.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1B1B22).copy(alpha = 0.55f))
            }
        }
        Text(
            if (shown) ch.name else "???",
            color = Color(0xFF1B1B22),
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
        )
        Text(
            if (shown) ch.home.label else "1 in ${AeroBubbles.RARE_ONE_IN}",
            color = Color(0xFF55505E),
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
        if (shown) {
            Text(
                "\u201C${ch.line}\u201D",
                color = Color(0xFF55505E),
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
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
