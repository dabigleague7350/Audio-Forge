package com.biasnil.audioforge.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.data.AppSettings
import com.biasnil.audioforge.data.ColourStyle
import com.biasnil.audioforge.data.Track
import com.biasnil.audioforge.ui.theme.AudioForgeTheme
import com.biasnil.audioforge.ui.theme.isDark
import com.biasnil.audioforge.ui.theme.themeStyle

/** The accent of the Aero 7 mix: the aqua of Aero on the blue of Windows 7. */
val MixAccent = Color(0xFF4FC3F7)

/**
 * Re-colours the whole app after the cover of the song that is playing: its main
 * colour replaces the accent everywhere and fades to the next one on a song change.
 * Only with the app's own colours (a Material You or custom accent chosen in
 * Settings stays as chosen), and only while something is playing.
 *
 * The glass looks (Frutiger Aero, Windows 7 and the Aero 7 mix) follow the same settings
 * as the classic one: Light / Dark / System, Pure black, the colour style and accent, and
 * "Colours follow the cover". Without a choice they keep their own accent.
 */
@Composable
fun CoverThemed(content: @Composable () -> Unit) {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val playback by container.playback.state.collectAsStateWithLifecycle()
    val track = playback.current
    val dark = isDark(settings.appearance)
    if (settings.aeroSeven) {
        CompositionLocalProvider(LocalAeroStyle provides true, LocalWin7 provides true, LocalAeroMix provides true) {
            ThemedWithCover(settings, track, dark, MixAccent, content)
        }
        return
    }
    if (settings.windows7Look) {
        // Windows 7: glass, the Aero Glass blue as the accent.
        CompositionLocalProvider(LocalAeroStyle provides true, LocalWin7 provides true) {
            ThemedWithCover(settings, track, dark, Win7Accent, content)
        }
        return
    }
    if (settings.frutigerAero) {
        // Frutiger Aero: glossy glass with an aqua accent (the sky's colour).
        CompositionLocalProvider(LocalAeroStyle provides true) {
            ThemedWithCover(settings, track, dark, AeroAccent, content)
        }
        return
    }
    ThemedWithCover(settings, track, dark, null, content)
}

/**
 * The theme with the accent [fallback] (null = the app's blue) unless the cover's colour is
 * wanted and available, or a Material You / custom colour was chosen (then the theme decides).
 */
@Composable
private fun ThemedWithCover(
    settings: AppSettings,
    track: Track?,
    dark: Boolean,
    fallback: Color?,
    content: @Composable () -> Unit,
) {
    val ownColours = settings.colourStyle == ColourStyle.AudioForge
    val useCover = ownColours && settings.coverColours && track != null && !track.isRadio
    var accent: Color? = if (ownColours) fallback else null
    if (useCover && track != null) {
        val cover by rememberCoverArt(track, decodeSize = 96.dp)
        // The last colour stays until the next cover has loaded.
        val colour = remember { arrayOfNulls<Color>(1) }
        val found = remember(cover) { cover?.themeColor() }
        if (found != null) colour[0] = found
        colour[0]?.let { accent = it }
    }
    // Not animated on purpose: fading the theme colour re-drew the whole app on every frame.
    AudioForgeTheme(
        darkTheme = dark,
        style = settings.themeStyle,
        accent = accent,
        content = content,
    )
}
