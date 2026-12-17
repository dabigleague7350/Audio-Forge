package com.biasnil.audioforge.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.remember
import com.biasnil.audioforge.ui.UiPrefs
import androidx.compose.ui.text.font.FontFamily
import android.content.Context
import android.graphics.Typeface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.biasnil.audioforge.data.AppSettings
import com.biasnil.audioforge.data.Appearance
import com.biasnil.audioforge.data.ColourStyle

// The app's own colours by default (the iOS look, the same on every phone);
// Settings -> Appearance can switch to the wallpaper's (Material You) or an accent.
private val DarkColors = darkColorScheme(
    primary = BlueDark,
    onPrimary = Color.White,
    // Blue containers (Settings' icon circles, selected chips), not Material's default purple.
    primaryContainer = Color(accentTones(AppSettings.DEFAULT_ACCENT, dark = true).container),
    onPrimaryContainer = Color(accentTones(AppSettings.DEFAULT_ACCENT, dark = true).onContainer),
    secondaryContainer = Color(accentTones(AppSettings.DEFAULT_ACCENT, dark = true).container),
    onSecondaryContainer = Color(accentTones(AppSettings.DEFAULT_ACCENT, dark = true).onContainer),
    secondary = BlueDark,
    onSecondary = Color.White,
    background = DarkWindow,
    onBackground = Color.White,
    surface = DarkWindow,
    onSurface = Color.White,
    surfaceVariant = DarkRaised,
    onSurfaceVariant = DarkMutedText,
    surfaceContainerLowest = DarkBase,
    surfaceContainerLow = DarkRaised,
    surfaceContainer = DarkRaised,
    surfaceContainerHigh = DarkRaisedHigh,
    surfaceContainerHighest = DarkRaisedHigh,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
)

private val LightColors = lightColorScheme(
    primary = BlueLight,
    onPrimary = Color.White,
    primaryContainer = Color(accentTones(AppSettings.DEFAULT_ACCENT, dark = false).container),
    onPrimaryContainer = Color(accentTones(AppSettings.DEFAULT_ACCENT, dark = false).onContainer),
    secondaryContainer = Color(accentTones(AppSettings.DEFAULT_ACCENT, dark = false).container),
    onSecondaryContainer = Color(accentTones(AppSettings.DEFAULT_ACCENT, dark = false).onContainer),
    secondary = BlueLight,
    onSecondary = Color.White,
    background = LightWindow,
    onBackground = Color.Black,
    surface = LightWindow,
    onSurface = Color.Black,
    surfaceVariant = LightRaised,
    onSurfaceVariant = LightMutedText,
    surfaceContainerLowest = LightBase,
    surfaceContainerLow = LightRaised,
    surfaceContainer = LightRaised,
    surfaceContainerHigh = LightRaisedHigh,
    surfaceContainerHighest = LightRaisedHigh,
    outline = LightOutline,
    outlineVariant = LightOutline,
)

/** Settings -> Appearance's colour choices, as the theme needs them. */
data class ThemeStyle(
    val colours: ColourStyle = ColourStyle.AudioForge,
    val accent: Int = AppSettings.DEFAULT_ACCENT,
    val pureBlack: Boolean = true,
    /** The app's own Neo theme (Appearance.Neo): ink-blue paper and a neon accent. */
    val neo: Boolean = false,
)

val AppSettings.themeStyle: ThemeStyle
    get() = ThemeStyle(colourStyle, accentColor, pureBlack, appearance == Appearance.Neo)

/** Whether [appearance] means dark right now (System follows the phone). */
@Composable
fun isDark(appearance: Appearance): Boolean = when (appearance) {
    Appearance.System -> isSystemInDarkTheme()
    Appearance.Light -> false
    Appearance.Dark -> true
    Appearance.Neo -> true
}

@Composable
fun AudioForgeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    style: ThemeStyle = ThemeStyle(),
    /** Replaces the accent (Now Playing tints its controls with the cover's colour). */
    accent: Color? = null,
    content: @Composable () -> Unit,
) {
    val scheme = colorScheme(darkTheme, style)
    val context = LocalContext.current
    val papyrus = UiPrefs.usePapyrus
    val typography = remember(context, papyrus) { if (papyrus) appTypography(context) else Typography() }
    MaterialTheme(
        colorScheme = if (accent != null) scheme.withAccent(accent, darkTheme) else scheme,
        typography = typography,
        content = content,
    )
}

/**
 * Puts [accent] (for example the playing cover's colour) on every accent role, not only
 * `primary`: the icon circles, tonal buttons and selected chips use the *container* roles,
 * which used to keep the default blue and clashed with the cover's colour.
 */
private fun ColorScheme.withAccent(accent: Color, dark: Boolean): ColorScheme {
    val argb = accent.toArgb()
    val tones = accentTones(argb, dark)
    val onAccent = if (contrastRatio(argb, 0xFFFFFFFF.toInt()) >= contrastRatio(argb, 0xFF000000.toInt())) Color.White else Color.Black
    return copy(
        primary = accent,
        onPrimary = onAccent,
        secondary = accent,
        onSecondary = onAccent,
        primaryContainer = Color(tones.container),
        onPrimaryContainer = Color(tones.onContainer),
        secondaryContainer = Color(tones.container),
        onSecondaryContainer = Color(tones.onContainer),
    )
}

/**
 * Text is always plain white on a dark theme and plain black on a light one (whatever the
 * accent or Material You colours), with the secondary text a softer version of the same.
 */
/**
 * Neo: the app's own dark theme. Deep ink-blue paper with raised glass rows, a lavender accent and
 * text in cool white; the accent the user picked (or the cover's colour) still wins.
 */
private fun neoScheme(style: ThemeStyle): ColorScheme {
    val argb = if (style.colours == ColourStyle.AudioForge) 0xFF7C8CFF.toInt() else style.accent
    val tones = accentTones(argb, dark = true)
    val accent = Color(if (style.colours == ColourStyle.AudioForge) 0xFF7C8CFF.toInt() else argb)
    return darkColorScheme(
        primary = accent,
        onPrimary = Color.White,
        primaryContainer = Color(tones.container),
        onPrimaryContainer = Color(tones.onContainer),
        secondary = accent,
        onSecondary = Color.White,
        secondaryContainer = Color(tones.container),
        onSecondaryContainer = Color(tones.onContainer),
        background = NeoWindow,
        onBackground = Color(0xFFEAF0FF),
        surface = NeoWindow,
        onSurface = Color(0xFFEAF0FF),
        surfaceVariant = NeoRaised,
        onSurfaceVariant = NeoMutedText,
        surfaceContainerLowest = NeoWindow,
        surfaceContainerLow = NeoRaised,
        surfaceContainer = NeoRaised,
        surfaceContainerHigh = NeoRaisedHigh,
        surfaceContainerHighest = NeoRaisedHigh,
        outline = NeoOutline,
        outlineVariant = NeoOutline,
    )
}

private fun ColorScheme.withReadableText(dark: Boolean): ColorScheme {
    val text = if (dark) Color.White else Color.Black
    return copy(
        onBackground = text,
        onSurface = text,
        onSurfaceVariant = text.copy(alpha = if (dark) 0.72f else 0.62f),
    )
}

/**
 * The app's text styles in Papyrus. Papyrus is a commercial font that can't be
 * bundled here: put your own copy at app/src/main/assets/fonts/papyrus.ttf
 * and it is used everywhere; without the file the normal font stays.
 */
private fun appTypography(context: Context): Typography {
    val family = try {
        FontFamily(Typeface.createFromAsset(context.assets, "fonts/papyrus.ttf"))
    } catch (e: Exception) {
        return Typography()
    }
    val t = Typography()
    return t.copy(
        displayLarge = t.displayLarge.copy(fontFamily = family),
        displayMedium = t.displayMedium.copy(fontFamily = family),
        displaySmall = t.displaySmall.copy(fontFamily = family),
        headlineLarge = t.headlineLarge.copy(fontFamily = family),
        headlineMedium = t.headlineMedium.copy(fontFamily = family),
        headlineSmall = t.headlineSmall.copy(fontFamily = family),
        titleLarge = t.titleLarge.copy(fontFamily = family),
        titleMedium = t.titleMedium.copy(fontFamily = family),
        titleSmall = t.titleSmall.copy(fontFamily = family),
        bodyLarge = t.bodyLarge.copy(fontFamily = family),
        bodyMedium = t.bodyMedium.copy(fontFamily = family),
        bodySmall = t.bodySmall.copy(fontFamily = family),
        labelLarge = t.labelLarge.copy(fontFamily = family),
        labelMedium = t.labelMedium.copy(fontFamily = family),
        labelSmall = t.labelSmall.copy(fontFamily = family),
    )
}

@Composable
private fun colorScheme(dark: Boolean, style: ThemeStyle): ColorScheme {
    if (dark && style.neo) return neoScheme(style)
    val base = when (style.colours) {
        ColourStyle.AudioForge -> if (dark) DarkColors else LightColors
        // Dynamic colour needs Android 12+; older versions use the app's own colours.
        ColourStyle.MaterialYou -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val context = LocalContext.current
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            if (dark) DarkColors else LightColors
        }
        ColourStyle.Custom -> {
            val tones = accentTones(style.accent, dark)
            val primary = Color(tones.primary)
            val onPrimary = Color(tones.onPrimary)
            (if (dark) DarkColors else LightColors).copy(
                primary = primary,
                onPrimary = onPrimary,
                secondary = primary,
                onSecondary = onPrimary,
                primaryContainer = Color(tones.container),
                onPrimaryContainer = Color(tones.onContainer),
                secondaryContainer = Color(tones.container),
                onSecondaryContainer = Color(tones.onContainer),
            )
        }
    }
    if (!dark) return base.withReadableText(dark = false)
    // Dark: true black (OLED), or a soft grey with slightly lighter raised rows.
    val window = Color(darkBackground(style.pureBlack))
    val readable = base.withReadableText(dark = true)
    return if (style.pureBlack) {
        readable.copy(background = window, surface = window, surfaceContainerLowest = window)
    } else {
        readable.copy(
            background = window,
            surface = window,
            surfaceContainerLowest = window,
            surfaceVariant = SoftDarkRaised,
            surfaceContainerLow = SoftDarkRaised,
            surfaceContainer = SoftDarkRaised,
            surfaceContainerHigh = SoftDarkRaisedHigh,
            surfaceContainerHighest = SoftDarkRaisedHigh,
        )
    }
}
