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
 * The fanfare of a golden bubble (1 in 100): a golden ring, confetti, twinkling stars, one of four
 * Vocal-synth guests (a different one each time, sharing a catchphrase) popping up where
 * the bubble was, and "Golden bubble #N", the running count. It is drawn above everything, takes no
 * touches, and plays out in about two seconds.
 */
@Composable
fun GoldenFanfareOverlay() {
    val version = AeroBubbles.goldenVersion
    val progress = remember { Animatable(1f) }
    val measurer = rememberTextMeasurer()
    val number = AeroBubbles.goldenCount
    val rare = AeroBubbles.lastWasRare
    // The cast, one after another, every golden bubble: no art-style-by-year any more.
    val who = if (rare) RARE_CHARACTER else CAST[(number - 1).coerceAtLeast(0) % CAST.size]
    val characterImage = stickerResource(who)?.let { ImageBitmap.imageResource(it) }
    val badgeLetter = remember(version) {
        measurer.measure(who.name.take(1), TextStyle(fontSize = 76.sp, fontWeight = FontWeight.Black, color = Color.White))
    }
    LaunchedEffect(version) {
        if (version > 0) {
            progress.snapTo(0f)
            val rare = AeroBubbles.lastWasRare
            progress.animateTo(1f, tween(if (rare) RARE_FANFARE_MS else FANFARE_MS, easing = LinearEasing))
        }
    }
    // The three text lines are measured once per pop, not on every frame.
    val said = remember(version) { measurer.measure(who.line, TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF3A2A4A))) }
    val label = remember(version) {
        measurer.measure(
            if (rare) "Rare find #${AeroBubbles.rareCount}!" else "Golden bubble #$number!",
            TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
        )
    }
    val sub = remember(version) {
        measurer.measure(
            if (rare) "${who.name} \u00B7 rare find \u00B7 about 1 in ${AeroBubbles.RARE_ONE_IN} golden bubbles"
            else if (characterImage == null) "${who.name} \u00B7 guest badge \u00B7 ${AeroBubbles.total} pops in all"
            else "${who.name} \u00B7 virtual singer \u00B7 ${AeroBubbles.total} pops in all",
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
        val stickerH = characterImage?.let { stickerW * it.height / it.width } ?: stickerW * 0.92f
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
                    if (characterImage != null) {
                        drawImage(
                            image = characterImage,
                            dstOffset = IntOffset((centre.x - stickerW / 2f).roundToInt(), (foot.y - stickerH).roundToInt()),
                            dstSize = IntSize(stickerW.roundToInt().coerceAtLeast(1), stickerH.roundToInt().coerceAtLeast(1)),
                            alpha = (1f - exit * exit).coerceIn(0f, 1f),
                        )
                    } else {
                        // No solo source image was supplied for Neru/Gumi: celebrate the guest with
                        // a designed initial badge rather than reusing/cropping another character's art.
                        val badgeAlpha = (1f - exit * exit).coerceIn(0f, 1f)
                        val badgeTop = foot.y - stickerH
                        drawRoundRect(
                            color = who.hair.copy(alpha = badgeAlpha),
                            topLeft = Offset(centre.x - stickerW / 2f, badgeTop),
                            size = Size(stickerW, stickerH),
                            cornerRadius = CornerRadius(28.dp.toPx(), 28.dp.toPx()),
                        )
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.72f * badgeAlpha),
                            topLeft = Offset(centre.x - stickerW / 2f + 4.dp.toPx(), badgeTop + 4.dp.toPx()),
                            size = Size(stickerW - 8.dp.toPx(), stickerH - 8.dp.toPx()),
                            cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                            style = Stroke(width = 2.dp.toPx()),
                        )
                        drawText(
                            badgeLetter,
                            topLeft = Offset(centre.x - badgeLetter.size.width / 2f, badgeTop + (stickerH - badgeLetter.size.height) / 2f),
                            shadow = Shadow(Color.Black.copy(alpha = 0.28f * badgeAlpha), Offset(0f, 3f), 8f),
                        )
                    }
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
// Shared identity data for the Vocal-synth guest cast. The palette drives guest badges and the fanfare glow;
// image resources are nullable when no individual source portrait was supplied.
// ---------------------------------------------------------------------------------------------

private data class Character(
    val name: String,
    val line: String,
    val hair: Color,
)

/** The four Vocal-synth guests, in order: Miku, Teto, Neru, then Gumi. */
private val CAST = listOf(
    Character("Miku", "Ready for a melody?", Color(0xFF35BFC2)),
    Character("Teto", "Let's make some noise!", Color(0xFFD94A55)),
    Character("Neru", "One more track?", Color(0xFFE5B84D)),
    Character("Gumi", "You've got the groove!", Color(0xFF63B94D)),
)

/** A rare Miku encore cameo, using the same guest artwork rather than an unrelated extra character. */
private val RARE_CHARACTER = Character(
    "Miku Encore", "Encore time! One more song~", Color(0xFF75D9D0),
)

private fun stickerResource(character: Character): Int? = when (character.name) {
    "Miku", "Miku Encore" -> R.drawable.vocaloid_miku
    "Teto" -> R.drawable.vocaloid_teto
    // The supplied archive has only a shared ensemble image for these guests, not solo source art.
    // Keep that group image in the gallery; use an identity badge for Home/fanfare instead.
    "Neru", "Gumi" -> null
    else -> null
}

/** Which character sits on Home as the mascot: round and round the cast, one after another. */
internal class MascotLook(
    val image: Int?,
    val name: String,
    val line: String,
    val color: Color,
)

internal fun mascotFor(index: Int): MascotLook = lookOf(CAST[index.mod(CAST.size)])

private fun lookOf(ch: Character) = MascotLook(
    image = stickerResource(ch), name = ch.name, line = ch.line, color = ch.hair,
)

/** Everybody in the guest cast, in order, for the minigame roster and Home rotation. */
internal fun castLooks(): List<MascotLook> = CAST.map { lookOf(it) }

/** The hidden Miku encore cameo. */
internal fun rareLook(): MascotLook = lookOf(RARE_CHARACTER)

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
 * The Vocal-synth guest list on the minigame page. Miku/Teto use supplied source art; Neru/Gumi use
 * identity badges because their solo portraits were not included. The Miku encore stays hidden until found.
 */
@Composable
fun AnimeRoster() {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CAST.forEachIndexed { i, ch -> RosterCard(ch, shown = true, index = i) }
        RosterCard(RARE_CHARACTER, shown = settings.rareFinds > 0, index = CAST.size)
    }
}

@Composable
private fun RosterCard(ch: Character, shown: Boolean, index: Int = 0) {
    val shape = RoundedCornerShape(18.dp)
    val paper = Color.White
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
            if (shown) "Virtual singer" else "1 in ${AeroBubbles.RARE_ONE_IN}",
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
