package com.biasnil.audioforge.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb

/**
 * The album's own identity (Settings > Appearance > Album vibe). Instead of every album handing the
 * app the same blue-grey accent, each one gets a small signature worked out from its cover and its
 * name: a hue, an energy (how bright and saturated the cover is) and one of six motifs. The accent is
 * nudged around the colour wheel by the motif, so two albums with similar covers still look like two
 * different places, and the app can show the signature as a two-word chip.
 */
object AlbumVibe {
    /** Motifs: 0 rings, 1 waves, 2 petals, 3 sparks, 4 grid, 5 fish. */
    var motif by mutableIntStateOf(0)
        private set
    /** 0 calm .. 1 wild: how bright the cover is. */
    var energy by mutableFloatStateOf(0.45f)
        private set
    /** The album the signature belongs to (empty when nothing is playing). */
    var album by mutableStateOf("")
        private set
    /** The name of the hue family, e.g. "Rose" or "Azure". */
    var hueName by mutableStateOf("")
        private set
    /** Bumped whenever the signature changes, so anything drawing with it redraws. */
    var version by mutableIntStateOf(0)
        private set

    /** The colour the app should use for this album (the cover's, nudged by its motif). */
    var accent by mutableStateOf<Color?>(null)
        private set

    /** "Amber · Lively" — the signature as a chip. */
    val label: String
        get() = if (album.isEmpty()) energyWord() else "$hueName · ${energyWord()}"

    val hasSignature: Boolean get() = album.isNotEmpty()

    /**
     * Works out the signature from a cover's colour and the album's name. A greyscale cover keeps the
     * app's accent and only the energy/motif move, so black-and-white albums still get their own chip.
     */
    fun update(colour: Color?, albumName: String) {
        if (albumName.isEmpty()) {
            if (album.isEmpty() && accent == null) return
            album = ""
            accent = null
            version++
            return
        }
        // Nothing changed: do not touch the state (this runs after every frame the theme composes).
        if (albumName == album && colour == accent && hueName.isNotEmpty()) return
        val hsv = FloatArray(3)
        val argb = (colour ?: Color(0xFF5A9BD8)).toArgb()
        android.graphics.Color.colorToHSV(argb, hsv)
        album = albumName
        hueName = hueWord(hsv[0])
        energy = (hsv[1] * 0.55f + hsv[2] * 0.45f).coerceIn(0.15f, 1f)
        // The album's name picks the motif, steadily, so the same album always looks the same.
        motif = motifOf(albumName)
        accent = colour?.let { nudge(it, motif) }
        version++
    }

    /** The motif an album name earns (0..5), the same on every visit. */
    fun motifOf(albumName: String): Int {
        val h = albumName.hashCode()
        return (if (h < 0) -h else h) % 6
    }

    /** The album's accent, worked out without touching the shared state (safe to read in composition). */
    fun accentFor(colour: Color?, albumName: String): Color? =
        colour?.let { nudge(it, motifOf(albumName)) }

    /** Rotates the hue a little (by motif) and brightens lively covers, keeping the album recognisable. */
    private fun nudge(colour: Color, motif: Int): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(colour.toArgb(), hsv)
        hsv[0] = (hsv[0] + 8f + motif * 11f) % 360f
        hsv[1] = (hsv[1] * 0.96f + 0.06f).coerceIn(0f, 1f)
        hsv[2] = (hsv[2] * 0.94f + 0.10f).coerceIn(0f, 1f)
        val nudged = Color(android.graphics.Color.HSVToColor(hsv))
        // Never stray too far from the cover: half way at most.
        return lerp(colour, nudged, 0.55f)
    }

    private fun energyWord(): String = when {
        energy >= 0.72f -> "Wild"
        energy >= 0.5f -> "Lively"
        energy >= 0.32f -> "Warm"
        else -> "Calm"
    }

    private fun hueWord(hue: Float): String = when {
        hue < 15f || hue >= 345f -> "Rose"
        hue < 45f -> "Amber"
        hue < 70f -> "Lime"
        hue < 150f -> "Emerald"
        hue < 190f -> "Aqua"
        hue < 250f -> "Azure"
        hue < 290f -> "Violet"
        else -> "Magenta"
    }
}
