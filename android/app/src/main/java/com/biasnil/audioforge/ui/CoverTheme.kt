package com.biasnil.audioforge.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.data.ColourStyle
import com.biasnil.audioforge.ui.theme.AudioForgeTheme
import com.biasnil.audioforge.ui.theme.isDark
import com.biasnil.audioforge.ui.theme.themeStyle

/**
 * Re-colours the whole app after the cover of the song that is playing: its main
 * colour replaces the accent everywhere and fades to the next one on a song change.
 * Only with the app's own colours (a Material You or custom accent chosen in
 * Settings stays as chosen), and only while something is playing.
 */
@Composable
fun CoverThemed(content: @Composable () -> Unit) {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val playback by container.playback.state.collectAsStateWithLifecycle()
    val track = playback.current
    if (settings.windows7Look) {
        // Windows 7: dark glass, the Aero Glass blue as the accent.
        CompositionLocalProvider(LocalAeroStyle provides true, LocalWin7 provides true) {
            AudioForgeTheme(darkTheme = true, style = settings.themeStyle, accent = Win7Accent, content = content)
        }
        return
    }
    if (settings.frutigerAero) {
        // Frutiger Aero: always dark text-on-glass with an aqua accent (the sky's colour), whatever is playing.
        CompositionLocalProvider(LocalAeroStyle provides true) {
            AudioForgeTheme(darkTheme = true, style = settings.themeStyle, accent = AeroAccent, content = content)
        }
        return
    }
    if (track == null || track.isRadio || !settings.coverColours || settings.colourStyle != ColourStyle.AudioForge) {
        content()
        return
    }
    val cover by rememberCoverArt(track, decodeSize = 96.dp)
    // The last colour stays until the next cover has loaded.
    val colour = remember { arrayOfNulls<Color>(1) }
    val found = remember(cover) { cover?.themeColor() }
    if (found != null) colour[0] = found
    // Not animated on purpose: fading the theme colour re-drew the whole app on every frame.
    AudioForgeTheme(
        darkTheme = isDark(settings.appearance),
        style = settings.themeStyle,
        accent = colour[0],
        content = content,
    )
}
