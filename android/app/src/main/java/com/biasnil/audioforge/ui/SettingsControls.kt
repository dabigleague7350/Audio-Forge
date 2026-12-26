package com.biasnil.audioforge.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** True inside a panel or card: rows there must not draw a second card of their own. */
internal val LocalInSettingsPanel = staticCompositionLocalOf { false }

/**
 * The one card every option sits on. Still see-through, but dense enough that the scenery
 * (flowers, rings, bubbles) stops competing with the words.
 */
@Composable
internal fun settingsSurface(): Modifier {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    return Modifier
        .padding(horizontal = 12.dp, vertical = 5.dp)
        .clip(shape)
        .background(panelFill(scheme.surface))
}

/** A faint white wash on dark looks instead of a black slab; light looks keep their pale card. */
private fun panelFill(surface: androidx.compose.ui.graphics.Color) =
    if (surface.red + surface.green + surface.blue < 1.5f) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.08f)
    else surface.copy(alpha = 0.80f)

/** Related options on one card. */
@Composable
internal fun SettingsPanel(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().then(settingsSurface()).padding(vertical = 6.dp)) {
        if (title != null) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 2.dp),
            )
        }
        CompositionLocalProvider(LocalInSettingsPanel provides true) { content() }
    }
}

@Composable
internal fun SettingsRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
    )
}

/** A heading that sits on the scenery, on its own small pill so it can be read. */
@Composable
internal fun SettingsGroupLabel(text: String) {
    val scheme = MaterialTheme.colorScheme
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = scheme.onSurface,
        maxLines = 1,
        modifier = Modifier
            .padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 3.dp)
            .clip(RoundedCornerShape(50))
            .background(panelFill(scheme.surface))
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

/** Switches that stay readable when off or unavailable (no more black pills). */
@Composable
internal fun settingsSwitchColors(): SwitchColors {
    val ink = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    return SwitchDefaults.colors(
        uncheckedThumbColor = ink.copy(alpha = 0.75f),
        uncheckedTrackColor = ink.copy(alpha = 0.12f),
        uncheckedBorderColor = ink.copy(alpha = 0.45f),
        disabledCheckedThumbColor = ink.copy(alpha = 0.60f),
        disabledCheckedTrackColor = accent.copy(alpha = 0.35f),
        disabledCheckedBorderColor = Color.Transparent,
        disabledUncheckedThumbColor = ink.copy(alpha = 0.28f),
        disabledUncheckedTrackColor = Color.Transparent,
        disabledUncheckedBorderColor = ink.copy(alpha = 0.22f),
    )
}

/** Pick one of a few: equal pills in one track. Used for the page tabs and short choices. */
@Composable
internal fun SettingsSegments(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val onAccent = if (scheme.primary.luminance() > 0.4f) Color.Black else Color.White
    val pill = RoundedCornerShape(50)
    val glass = LocalAeroStyle.current
    Row(
        modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(pill)
            .background(scheme.surface.copy(alpha = 0.70f))
            .border(1.dp, scheme.onSurface.copy(alpha = 0.14f), pill)
            .selectableGroup()
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 40.dp)
                    .clip(pill)
                    .background(if (on) scheme.primary.copy(alpha = if (enabled) 1f else 0.30f) else Color.Transparent)
                    // The glass looks keep their shine and tap sound.
                    .then(if (on) Modifier.aeroGloss(20.dp, strength = 0.8f) else Modifier)
                    .selectable(selected = on, enabled = enabled, role = Role.RadioButton) {
                        if (glass) AeroSounds.play(AeroSounds.Kind.Tap)
                        onSelect(i)
                    }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = when {
                        !enabled -> scheme.onSurface.copy(alpha = 0.45f)
                        on -> onAccent
                        else -> scheme.onSurface
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** [look]: 0 Classic, 1 Aero, 2 Aqua, 3 Eco. [extra]: the Aero sub-look number, 0 for none. */
private enum class LookTile(val label: String, val look: Int, val extra: Int) {
    Classic("Classic", 0, 0),
    Aero("Aero", 1, 0),
    Aqua("Aqua", 2, 0),
    Eco("Eco", 3, 0),
    Aurora("Aurora", 1, 1),
    Metro("Metro", 1, 2),
    DarkAero("Dark Aero", 1, 3),
    Technozen("Technozen", 1, 4),
    Cosmos("Cosmos", 1, 6),
    Synthwave("Synthwave", 1, 7),
}

/** Every look at once, each with a small picture of its scenery. Nothing scrolls out of sight. */
@Composable
internal fun LookPicker(lookIndex: Int, extraLook: Int, onPick: (look: Int, extra: Int) -> Unit) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
        val columns = if (maxWidth / fontScale >= 300.dp) 5 else 4
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LookTile.entries.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { tile ->
                        val picked = extraLook == tile.extra && (tile.extra != 0 || lookIndex == tile.look)
                        LookThumb(tile, picked, Modifier.weight(1f)) { onPick(tile.look, tile.extra) }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun LookThumb(tile: LookTile, picked: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    Column(
        modifier.selectable(selected = picked, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .border(2.5.dp, if (picked) ink else Color.Transparent, RoundedCornerShape(18.dp))
                .padding(4.dp)
                .clip(RoundedCornerShape(14.dp)),
        ) {
            Canvas(Modifier.fillMaxSize()) { drawLook(tile) }
        }
        Text(
            text = tile.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (picked) FontWeight.Bold else FontWeight.Medium,
            color = ink.copy(alpha = if (picked) 1f else 0.76f),
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

private fun DrawScope.sky(top: Long, bottom: Long) {
    drawRect(Brush.verticalGradient(listOf(Color(top), Color(bottom))))
}

private fun DrawScope.glassBubble(x: Float, y: Float, r: Float) {
    val c = Offset(size.width * x, size.height * y)
    val radius = size.width * r
    drawCircle(Color.White.copy(alpha = 0.28f), radius, c)
    drawCircle(Color.White.copy(alpha = 0.80f), radius, c, style = Stroke(size.width * 0.025f))
    drawCircle(Color.White, radius * 0.22f, Offset(c.x - radius * 0.38f, c.y - radius * 0.38f))
}

private fun DrawScope.drawLook(tile: LookTile) {
    val w = size.width
    val h = size.height
    when (tile) {
        LookTile.Classic -> {
            sky(0xFF2A2F38, 0xFF121418)
            repeat(3) { i ->
                drawRoundRect(
                    color = Color.White.copy(alpha = if (i == 0) 0.90f else 0.35f),
                    topLeft = Offset(w * 0.18f, h * (0.24f + 0.21f * i)),
                    size = Size(w * 0.64f, h * 0.10f),
                    cornerRadius = CornerRadius(h * 0.05f),
                )
            }
        }
        LookTile.Aero -> {
            sky(0xFF7FDBFF, 0xFF1D6FB8)
            glassBubble(0.62f, 0.40f, 0.24f)
            glassBubble(0.28f, 0.72f, 0.14f)
        }
        LookTile.Aqua -> {
            sky(0xFF4BE3E6, 0xFF06506E)
            repeat(3) { i ->
                drawLine(
                    color = Color.White.copy(alpha = 0.25f),
                    start = Offset(w * (0.28f + 0.26f * i), 0f),
                    end = Offset(w * (0.06f + 0.26f * i), h),
                    strokeWidth = w * 0.09f,
                )
            }
            glassBubble(0.68f, 0.68f, 0.14f)
        }
        LookTile.Eco -> {
            sky(0xFF8FD8FF, 0xFFE9FBD0)
            drawCircle(Color(0xFFFFE867), w * 0.12f, Offset(w * 0.74f, h * 0.26f))
            drawCircle(Color(0xFF55A82C), w * 0.72f, Offset(w * 0.18f, h * 1.34f))
            drawCircle(Color(0xFF8DD145), w * 0.62f, Offset(w * 0.96f, h * 1.34f))
        }
        LookTile.Aurora -> {
            sky(0xFF081029, 0xFF1A2E4D)
            val green = Path().apply {
                moveTo(0f, h * 0.60f)
                cubicTo(w * 0.30f, h * 0.15f, w * 0.65f, h * 0.75f, w, h * 0.28f)
            }
            val violet = Path().apply {
                moveTo(0f, h * 0.82f)
                cubicTo(w * 0.35f, h * 0.45f, w * 0.65f, h * 0.95f, w, h * 0.55f)
            }
            drawPath(green, Color(0xFF4FD6C8), style = Stroke(w * 0.15f, cap = StrokeCap.Round))
            drawPath(violet, Color(0xFFB48CFF).copy(alpha = 0.85f), style = Stroke(w * 0.09f, cap = StrokeCap.Round))
        }
        LookTile.Metro -> {
            drawRect(Color(0xFF1A0A12))
            val cell = Size(w * 0.34f, h * 0.34f)
            drawRect(Color(0xFFE8368F), Offset(w * 0.13f, h * 0.13f), cell)
            drawRect(Color(0xFFFFC2DE), Offset(w * 0.53f, h * 0.13f), cell)
            drawRect(Color(0xFF9C1753), Offset(w * 0.13f, h * 0.53f), cell)
            drawRect(Color(0xFFE8368F), Offset(w * 0.53f, h * 0.53f), cell)
        }
        LookTile.DarkAero -> {
            sky(0xFF25324A, 0xFF05070D)
            drawRoundRect(
                color = Color(0xFF3AA0FF).copy(alpha = 0.75f),
                topLeft = Offset(w * 0.16f, h * 0.46f),
                size = Size(w * 0.68f, h * 0.30f),
                cornerRadius = CornerRadius(h * 0.10f),
            )
            val shine = Path().apply {
                moveTo(0f, 0f)
                lineTo(w * 0.72f, 0f)
                lineTo(0f, h * 0.72f)
                close()
            }
            drawPath(shine, Color.White.copy(alpha = 0.16f))
        }
        LookTile.Technozen -> {
            sky(0xFFF2FFD6, 0xFFA9E052)
            repeat(3) { i ->
                drawCircle(Color(0xFF4E8A17), w * 0.13f * (i + 1), Offset(w * 0.5f, h * 0.5f), style = Stroke(w * 0.035f))
            }
        }
        LookTile.Cosmos -> {
            sky(0xFF231048, 0xFF05030F)
            drawCircle(Color(0xFFB07CFF).copy(alpha = 0.55f), w * 0.28f, Offset(w * 0.62f, h * 0.58f))
            drawCircle(Color(0xFF5CE1E6).copy(alpha = 0.55f), w * 0.14f, Offset(w * 0.38f, h * 0.40f))
            listOf(0.18f to 0.20f, 0.80f to 0.16f, 0.24f to 0.78f, 0.50f to 0.14f, 0.86f to 0.82f).forEach { (x, y) ->
                drawCircle(Color.White, w * 0.028f, Offset(w * x, h * y))
            }
        }
        LookTile.Synthwave -> {
            sky(0xFF3A0F62, 0xFF160829)
            drawCircle(Color(0xFFFF3D9A), w * 0.27f, Offset(w * 0.5f, h * 0.52f))
            drawRect(Color(0xFF160829), Offset(0f, h * 0.60f), Size(w, h * 0.40f))
            val line = Color(0xFF3DE3FF)
            listOf(0.62f, 0.73f, 0.89f).forEach { y ->
                drawLine(line, Offset(0f, h * y), Offset(w, h * y), strokeWidth = w * 0.022f)
            }
            listOf(-0.3f, 0.2f, 0.8f, 1.3f).forEach { x ->
                drawLine(line, Offset(w * 0.5f, h * 0.60f), Offset(w * x, h), strokeWidth = w * 0.022f)
            }
        }
    }
}
