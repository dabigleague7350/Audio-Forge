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

/** The accent of the Aqua look: the turquoise of shallow water. */
val AquaAccent = Color(0xFF2FD3E6)

/** The accent of the Eco look: fresh leaf green. */
val EcoAccent = Color(0xFF8DE04B)
val AuroraAccent = Color(0xFF4FD6C8)
val MetroAccent = Color(0xFFE8368F)
val DarkAeroAccent = Color(0xFF3AA0FF)
val TechnozenAccent = Color(0xFF9BE03A)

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
    // 1 Aurora, 2 Metro, 3 Dark Aero, 4 Technozen (0 = none). Aurora and Dark Aero follow
    // Light / Dark / System like the other looks; their scenery has a matching day/night palette.
    val extra = if (settings.frutigerAero && !settings.ecoLook && !settings.aquaLook) settings.extraLook else 0
    val dark = isDark(settings.appearance)
    val sceneEnabled = settings.ecoLook || settings.aquaLook || settings.frutigerAero
    val flatMetro = settings.frutigerAero && extra == 2 && !settings.ecoLook && !settings.aquaLook
    val accent = when {
        settings.ecoLook -> EcoAccent
        settings.aquaLook -> AquaAccent
        extra == 1 -> AuroraAccent
        extra == 2 -> MetroAccent
        extra == 3 -> DarkAeroAccent
        extra == 4 -> TechnozenAccent
        settings.frutigerAero -> AeroAccent
        else -> null
    }
    // Keep the same CompositionLocal tree while switching themes. Earlier Metro/Classic branches
    // removed the provider entirely, which could recreate the active Settings destination mid-click.
    // Metro still opts out of the glass panels, but it no longer changes the composition structure.
    val glassStyle = sceneEnabled && !flatMetro
    CompositionLocalProvider(
        LocalAeroStyle provides glassStyle,
        LocalWin7 provides glassStyle,
        LocalAeroMix provides glassStyle,
    ) {
        ThemedWithCover(settings, track, dark, accent, content)
    }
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
    // Switched off by itself while Beat Bubbles is on: a colour that changes with every song would
    // fight the game's own look, and the whole theme would be redrawn behind it for nothing.
    // "Album vibe" makes the whole look follow the album by itself; "Colours follow the cover" is the
    // older, narrower switch for the same thing, so either one turns it on.
    val useCover = ownColours && (settings.coverColours || settings.albumVibe) &&
        track != null && !track.isRadio && !BeatBubbles.gameMode
    var accent: Color? = if (ownColours) fallback else null
    if (useCover && track != null) {
        val cover by rememberCoverArt(track, decodeSize = 96.dp)
        // The last colour stays until the next cover has loaded.
        val colour = remember { arrayOfNulls<Color>(1) }
        val loaded = cover
        val found = remember(loaded) { loaded?.themeColor() }
        // A loaded cover with no real colour in it (black and white, or grey) falls back to the app's own accent
        // instead of keeping the last song's colour.
        if (loaded != null) colour[0] = found
        colour[0]?.let { accent = it }
        // Album vibe: the album's own signature nudges the accent round the wheel, so two albums with
        // similar covers still feel like two different places. "Colours follow the cover" keeps the
        // cover's colour exactly as it is.
        if (settings.albumVibe && !settings.coverColours && track != null) {
            AlbumVibe.accentFor(colour[0], track.album)?.let { accent = it }
        }
    }
    val vibeAlbum = if (settings.albumVibe && track != null && !track.isRadio) track.album else ""
    androidx.compose.runtime.SideEffect {
        AlbumVibe.update(if (vibeAlbum.isEmpty()) null else accent, vibeAlbum)
    }
    // The one colour the background scenery (bubbles, glow, sparkles) tints itself with, so a new
    // album changes the whole vibe at once, not just the buttons.
    AeroBubbles.vibe = accent
    // Not animated on purpose: fading the theme colour re-drew the whole app on every frame.
    AudioForgeTheme(
        darkTheme = dark,
        style = settings.themeStyle,
        accent = accent,
        content = content,
    )
}
