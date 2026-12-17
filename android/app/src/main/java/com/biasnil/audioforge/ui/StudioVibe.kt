package com.biasnil.audioforge.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.data.AppSettings
import com.biasnil.audioforge.data.Track
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Redesign Studio, "Vibe follows the album" (both redesigns had it): while a song plays, the whole
 * app takes the look of that song's album. Calm, ambient and chill music gets Aqua, folk and
 * acoustic gets Eco, classical and jazz gets Aurora, hip-hop and soul gets Metro, rock and metal
 * gets Dark Aero, electronic gets Technozen and pop gets Aero. Anything else gets a look picked
 * from the album's name, so an album always has the same look.
 *
 * Nothing is saved: the look you chose in Settings -> Appearance is untouched and comes back when
 * the setting is off or nothing is playing. A look picked by hand while a song plays is held until
 * the album changes (see [StudioVibeHost]).
 */
enum class StudioLook(val label: String) {
    Aero("Aero"),
    Aqua("Aqua"),
    Eco("Eco"),
    Aurora("Aurora"),
    Metro("Metro"),
    DarkAero("Dark Aero"),
    Technozen("Technozen"),
}

object StudioVibe {
    /** The album (see [studioAlbumKey]) whose look was picked by hand: the look stays as picked until the album changes. */
    var heldAlbum: String? by mutableStateOf<String?>(null)

    /** A look was picked by hand while [track] played. */
    fun hold(track: Track?) {
        if (track != null && !track.isRadio) heldAlbum = studioAlbumKey(track)
    }
}

/** What "the same album" means: its name, or the artist's when the album has none. */
internal fun studioAlbumKey(track: Track): String = track.album.ifBlank { track.artist }.trim().lowercase()

/** The look an album gets (see [StudioLook]). */
internal fun studioLookFor(track: Track): StudioLook {
    val genre = track.genre.lowercase()
    fun has(vararg words: String): Boolean = words.any { genre.contains(it) }
    return when {
        has("ambient", "chill", "new age", "lounge", "downtempo", "relax", "sleep", "meditat", "nature") -> StudioLook.Aqua
        has("folk", "country", "acoustic", "bluegrass", "reggae", "singer", "world") -> StudioLook.Eco
        has("classical", "jazz", "soundtrack", "score", "opera", "piano", "orchestra", "instrumental", "blues") -> StudioLook.Aurora
        has("hip hop", "hip-hop", "hiphop", "rap", "r&b", "soul", "funk", "disco", "k-pop", "j-pop") -> StudioLook.Metro
        has("rock", "metal", "punk", "industrial", "goth", "grunge", "hardcore") -> StudioLook.DarkAero
        has("electro", "techno", "house", "trance", "edm", "dance", "dubstep", "synth", "drum", "idm") -> StudioLook.Technozen
        has("pop", "indie", "alternative") -> StudioLook.Aero
        else -> {
            val key = studioAlbumKey(track)
            if (key.isEmpty()) StudioLook.Aero else StudioLook.entries[key.hashCode().mod(StudioLook.entries.size)]
        }
    }
}

/** The four flags that make up the look, as one number (it changes when the look is changed in Settings). */
internal fun AppSettings.studioLookSignature(): Int =
    (if (frutigerAero) 1 else 0) + (if (aquaLook) 2 else 0) + (if (ecoLook) 4 else 0) + extraLook * 8

/** The settings with [look] switched on, exactly as the look picker in Settings -> Appearance sets them. */
internal fun AppSettings.withStudioLook(look: StudioLook): AppSettings = when (look) {
    StudioLook.Aero -> copy(extraLook = 0, frutigerAero = true, aquaLook = false, ecoLook = false)
    StudioLook.Aqua -> copy(extraLook = 0, frutigerAero = false, aquaLook = true, ecoLook = false)
    StudioLook.Eco -> copy(extraLook = 0, frutigerAero = false, aquaLook = false, ecoLook = true)
    StudioLook.Aurora -> copy(extraLook = 1, frutigerAero = true, aquaLook = false, ecoLook = false)
    StudioLook.Metro -> copy(extraLook = 2, frutigerAero = true, aquaLook = false, ecoLook = false)
    StudioLook.DarkAero -> copy(extraLook = 3, frutigerAero = true, aquaLook = false, ecoLook = false)
    StudioLook.Technozen -> copy(extraLook = 4, frutigerAero = true, aquaLook = false, ecoLook = false)
}

/**
 * The settings every look reader should use: the saved ones, unless "Vibe follows the album" is on
 * and a song is playing whose album has not been held. A copy; nothing is written anywhere.
 */
internal fun studioEffectiveSettings(raw: AppSettings, track: Track?): AppSettings {
    if (!raw.vibeFollowsAlbum || track == null || track.isRadio) return raw
    if (StudioVibe.heldAlbum == studioAlbumKey(track)) return raw
    return raw.withStudioLook(studioLookFor(track))
}

/**
 * [studioEffectiveSettings] for a screen: worked out again only when the settings, the song or the
 * held album change, so a screen that reads it doesn't redraw for nothing (with the setting off it is
 * the saved settings themselves, the very same object).
 */
@Composable
internal fun rememberStudioSettings(raw: AppSettings, track: Track?): AppSettings {
    // Read here, not inside remember, so a look picked by hand is noticed.
    val held = StudioVibe.heldAlbum
    return remember(raw, track, held) { studioEffectiveSettings(raw, track) }
}

/**
 * Lives once at the top of the app. Holds a look picked by hand for the album that is playing (and lets
 * go when the album changes), and keeps the touch scenery (the ripples, flowers and shockwaves under
 * your finger) in step with the look the app is really showing.
 */
@Composable
fun StudioVibeHost() {
    val container = LocalAppContainer.current
    val raw by container.store.settings.collectAsStateWithLifecycle()
    // Only the song matters here, not every playback change.
    val playing by remember { container.playback.state.map { it.current }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = null)
    val track: Track? = playing
    val albumKey: String? = if (track != null && !track.isRadio) studioAlbumKey(track) else null

    val signature = raw.studioLookSignature()
    val primed = remember { BooleanArray(1) }
    LaunchedEffect(signature) {
        if (!primed[0]) {
            // The first run is just the look the app started with.
            primed[0] = true
        } else if (raw.vibeFollowsAlbum && albumKey != null) {
            StudioVibe.heldAlbum = albumKey
        }
    }
    LaunchedEffect(albumKey) {
        val held = StudioVibe.heldAlbum
        if (held != null && held != albumKey) StudioVibe.heldAlbum = null
    }

    val effective = rememberStudioSettings(raw, track)
    SideEffect {
        BackdropTouch.theme = when {
            effective.extraLook > 0 && effective.frutigerAero && !effective.ecoLook && !effective.aquaLook -> 2 + effective.extraLook // 3 Aurora, 4 Metro, 5 Dark Aero, 6 Technozen
            effective.ecoLook -> 2
            effective.aquaLook -> 1
            effective.frutigerAero -> 0
            else -> -1
        }
    }
}
