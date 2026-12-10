package com.biasnil.audioforge.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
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
    if (track == null || track.isRadio || !settings.coverColours || settings.colourStyle != ColourStyle.AudioForge) {
        content()
        return
    }
    val cover by rememberCoverArt(track, decodeSize = 96.dp)
    // The last colour stays until the next cover has loaded.
    val colour = remember { arrayOfNulls<Color>(1) }
    val found = remember(cover) { cover?.themeColor() }
    if (found != null) colour[0] = found
    val animated by animateColorAsState(colour[0] ?: Color.Transparent, tween(700), label = "coverAccent")
    AudioForgeTheme(
        darkTheme = isDark(settings.appearance),
        style = settings.themeStyle,
        accent = animated.takeIf { colour[0] != null },
        content = content,
    )
}
