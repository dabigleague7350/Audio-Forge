package com.biasnil.audioforge.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.R
import com.biasnil.audioforge.data.ColourStyle
import com.biasnil.audioforge.ui.theme.ACCENT_SWATCHES
import com.biasnil.audioforge.ui.theme.contrastRatio

/**
 * Settings -> Appearance, under light/dark: "Pure black" for dark mode, and
 * the colours -- the app's blue, the wallpaper's (Material You), or one of
 * [ACCENT_SWATCHES]. Tapping a swatch also picks "Your colour".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeSettings() {
    val store = LocalAppContainer.current.store
    val settings by store.settings.collectAsStateWithLifecycle()

    SettingAnchor("appearance.pure_black") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = settings.pureBlack, role = Role.Switch) { on ->
                    store.update { it.copy(pureBlack = on) }
                }
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.theme_pure_black))
            InfoButton(
                stringResource(R.string.theme_pure_black_explanation),
                title = stringResource(R.string.theme_pure_black),
            )
            Spacer(Modifier.weight(1f))
            Switch(checked = settings.pureBlack, onCheckedChange = null)
        }
    }

    SettingAnchor("appearance.colours") {
        SectionHeader(stringResource(R.string.theme_colours))
        ColourStyle.entries.forEach { style ->
            if (style == ColourStyle.MaterialYou && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@forEach
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = settings.colourStyle == style, role = Role.RadioButton) {
                        store.update { it.copy(colourStyle = style) }
                    }
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = settings.colourStyle == style, onClick = null)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(
                            when (style) {
                                ColourStyle.AudioForge -> R.string.theme_colours_app
                                ColourStyle.MaterialYou -> R.string.theme_colours_material_you
                                ColourStyle.Custom -> R.string.theme_colours_custom
                            }
                        )
                    )
                    if (style == ColourStyle.MaterialYou) {
                        NoDescription(
                            text = stringResource(R.string.theme_colours_material_you_explanation),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            themeSwatches(nativeAccentOf(settings)).forEachIndexed { index, argb ->
                val selected = settings.colourStyle == ColourStyle.Custom &&
                    (settings.accentColor and 0x00FFFFFF) == (argb and 0x00FFFFFF)
                val label = stringResource(R.string.theme_colour_number, index + 1)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .aeroGloss(24.dp, strength = 0.9f)
                        .border(
                            width = if (selected) 3.dp else 0.dp,
                            color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                            shape = CircleShape,
                        )
                        .selectable(selected = selected, role = Role.RadioButton) {
                            store.update { it.copy(colourStyle = ColourStyle.Custom, accentColor = argb) }
                        }
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        // White or black tick, whichever reads better on this colour.
                        val tick = if (contrastRatio(argb, WHITE) >= contrastRatio(argb, BLACK)) Color.White else Color.Black
                        Icon(AppIcons.Check, contentDescription = null, tint = tick)
                    }
                }
            }
        }
    }

    // -----------------------------------------------------------------------------------------
    // Round 11: a theme of your own.
    //
    // The swatches above pick one colour out of ten. These two blocks go further: six whole themes
    // (accent + look + black/soft, in one tap) and a real colour wheel for anything else, so the app
    // can look like nothing else on the phone without editing a file.
    // -----------------------------------------------------------------------------------------
    SettingAnchor("appearance.theme_packs") {
        ThemeGroupLabel("Special themes")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            THEME_PACKS.forEach { pack ->
                val picked = settings.colourStyle == ColourStyle.Custom &&
                    (settings.accentColor and 0x00FFFFFF) == (pack.accent and 0x00FFFFFF)
                Column(
                    modifier = Modifier
                        .width(104.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.linearGradient(listOf(Color(pack.accent).copy(alpha = 0.85f), Color(pack.accent).copy(alpha = 0.32f))))
                        .aeroGloss(18.dp, strength = 0.7f)
                        .border(
                            width = if (picked) 2.dp else 1.dp,
                            color = if (picked) Color.White.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(18.dp),
                        )
                        .clickable {
                            AeroSounds.play(AeroSounds.Kind.Tap)
                            store.update { settings ->
                                settings.copy(
                                    colourStyle = ColourStyle.Custom,
                                    accentColor = pack.accent,
                                    pureBlack = pack.pureBlack,
                                    frutigerAero = pack.look == 1,
                                    aquaLook = pack.look == 2,
                                    ecoLook = pack.look == 3,
                                    extraLook = pack.extraLook,
                                )
                            }
                        }
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(14.dp).clip(CircleShape).background(Color(pack.accent)))
                        Box(Modifier.size(14.dp).clip(CircleShape).background(Color(pack.second).copy(alpha = 0.9f)))
                        Box(Modifier.size(14.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.85f)))
                    }
                    Text(pack.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                }
            }
        }
        Text(
            text = "A pack sets the accent colour, the look behind the library and how dark the window is, all at once. Nothing else is touched.",
            style = MaterialTheme.typography.bodySmall,
            color = readableInk().copy(alpha = 0.78f),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
        )
    }

    SettingAnchor("appearance.custom_accent") {
        ThemeGroupLabel("Any colour")
        // Hue and opacity write the same accentColor as the swatches, so the theme uses the selected colour.
        var hsv by remember { mutableStateOf(hsvOf(settings.accentColor)) }
        var opacity by remember { mutableStateOf(android.graphics.Color.alpha(settings.accentColor) / 255f) }
        LaunchedEffect(settings.accentColor) {
            val now = hsvOf(settings.accentColor)
            if (kotlin.math.abs(now[0] - hsv[0]) > 1f || kotlin.math.abs(now[1] - hsv[1]) > 0.02f) hsv = now
            opacity = android.graphics.Color.alpha(settings.accentColor) / 255f
        }
        Column(
            // No black cover behind the colour controls any more: a faint glass panel with a hairline, so the
            // scenery shows through and the panel still has an edge on every look.
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White.copy(alpha = 0.09f))
                .border(1.dp, readableInk().copy(alpha = 0.22f), RoundedCornerShape(18.dp))
                .padding(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(Color(accentFrom(hsv, opacity)), Color(accentFrom(hsv, opacity)).copy(alpha = 0.45f))))
                        .border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = hueName(hsv[0]),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            // Hue: the whole wheel, drawn as a gradient under a plain slider.
            Box(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(
                            Brush.horizontalGradient(
                                (0..12).map { i -> Color(android.graphics.Color.HSVToColor(floatArrayOf(i * 30f, 0.78f, 0.98f))) }
                            )
                        ),
                )
                Slider(
                    value = hsv[0],
                    onValueChange = { h ->
                        hsv = floatArrayOf(h, hsv[1], hsv[2])
                        store.update { it.copy(colourStyle = ColourStyle.Custom, accentColor = accentFrom(hsv, opacity)) }
                    },
                    valueRange = 0f..360f,
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.theme_accent_transparent), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(
                    value = opacity.coerceIn(0.35f, 1f),
                    onValueChange = { value ->
                        opacity = value
                        store.update { it.copy(colourStyle = ColourStyle.Custom, accentColor = accentFrom(hsv, opacity)) }
                    },
                    valueRange = 0.35f..1f,
                    colors = SliderDefaults.colors(thumbColor = Color(accentFrom(hsv, opacity)), activeTrackColor = Color(accentFrom(hsv, opacity))),
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                )
                Text(stringResource(R.string.theme_accent_opaque), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

}

/** A small heading inside the theme block (the settings pages' own one is private to them). */
@Composable
private fun ThemeGroupLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 2.dp),
    )
}

/** The six packs: accent, second colour for the preview, the look behind the library, and the window. */
internal class ThemePack(val name: String, val accent: Int, val second: Int, val look: Int, val extraLook: Int, val pureBlack: Boolean)

internal val THEME_PACKS = listOf(
    // One pack per look, each with that look's own accent, so a pack never paints one scene in another's colour.
    ThemePack("Aero", 0xFF5FD9F0.toInt(), 0xFF63D2FF.toInt(), look = 1, extraLook = 0, pureBlack = true),
    ThemePack("Aurora", 0xFF4FD6C8.toInt(), 0xFFB48CFF.toInt(), look = 1, extraLook = 1, pureBlack = false),
    ThemePack("Metro", 0xFFE8368F.toInt(), 0xFFFFC2DE.toInt(), look = 1, extraLook = 2, pureBlack = true),
    ThemePack("Dark Aero", 0xFF3AA0FF.toInt(), 0xFFC0C8D8.toInt(), look = 1, extraLook = 3, pureBlack = true),
    ThemePack("Technozen", 0xFF9BE03A.toInt(), 0xFFF2FFD6.toInt(), look = 1, extraLook = 4, pureBlack = false),
    ThemePack("Cosmos", 0xFFB07CFF.toInt(), 0xFF5CE1E6.toInt(), look = 1, extraLook = 6, pureBlack = true),
    ThemePack("Synthwave", 0xFFFF3D9A.toInt(), 0xFF3DE3FF.toInt(), look = 1, extraLook = 7, pureBlack = true),
    ThemePack("Aqua", 0xFF2FD3E6.toInt(), 0xFFB5F3FA.toInt(), look = 2, extraLook = 0, pureBlack = true),
    ThemePack("Eco", 0xFF8DE04B.toInt(), 0xFFD9F5B0.toInt(), look = 3, extraLook = 0, pureBlack = false),
)

/** The accent the current look brings with it (what the app uses before any colour is chosen). */
private fun nativeAccentOf(settings: com.biasnil.audioforge.data.AppSettings): Int = when {
    settings.ecoLook -> 0xFF8DE04B.toInt()
    settings.aquaLook -> 0xFF2FD3E6.toInt()
    settings.frutigerAero && settings.extraLook == 1 -> 0xFF4FD6C8.toInt()
    settings.frutigerAero && settings.extraLook == 2 -> 0xFFE8368F.toInt()
    settings.frutigerAero && settings.extraLook == 3 -> 0xFF3AA0FF.toInt()
    settings.frutigerAero && settings.extraLook == 4 -> 0xFF9BE03A.toInt()
    settings.frutigerAero && settings.extraLook == 6 -> 0xFFB07CFF.toInt()
    settings.frutigerAero && settings.extraLook == 7 -> 0xFFFF3D9A.toInt()
    settings.frutigerAero -> 0xFF5FD9F0.toInt()
    else -> 0xFF0A84FF.toInt()
}

/** Twelve swatches that belong to the look: its own accent first, then neighbours and a contrasting few on the wheel. */
private fun themeSwatches(base: Int): List<Int> {
    val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(base, it) }
    // Twelve now: two full rows of six, instead of a second row that stopped after four.
    return listOf(0f, -25f, 25f, -50f, 50f, -80f, 80f, 110f, 140f, 180f, 220f, 260f).mapIndexed { i, shift ->
        if (i == 0) base else android.graphics.Color.HSVToColor(
            floatArrayOf((hsv[0] + shift + 360f) % 360f, hsv[1].coerceIn(0.45f, 0.9f), hsv[2].coerceIn(0.7f, 1f)),
        )
    }
}

/** A colour as hue / saturation / value, for the wheel. */
private fun hsvOf(argb: Int): FloatArray = FloatArray(3).also { android.graphics.Color.colorToHSV(argb, it) }

/** Hue + saturation + opacity to a full-brightness colour. */
private fun accentFrom(hsv: FloatArray, opacity: Float): Int =
    android.graphics.Color.HSVToColor(
        (opacity.coerceIn(0.35f, 1f) * 255).toInt(),
        floatArrayOf(hsv[0].coerceIn(0f, 360f), hsv[1].coerceIn(0f, 1f), hsv[2].coerceIn(0.55f, 1f)),
    )

/** What to call the hue you are on, so the wheel is not just a number. */
private fun hueName(hue: Float): String = when (((hue % 360f) + 360f) % 360f) {
    in 0f..20f, in 340f..360f -> "Red"
    in 20f..45f -> "Amber"
    in 45f..70f -> "Yellow"
    in 70f..160f -> "Green"
    in 160f..200f -> "Teal"
    in 200f..250f -> "Blue"
    in 250f..290f -> "Indigo"
    in 290f..340f -> "Magenta"
    else -> "Colour"
}


private const val WHITE = 0xFFFFFFFF.toInt()
private const val BLACK = 0xFF000000.toInt()
