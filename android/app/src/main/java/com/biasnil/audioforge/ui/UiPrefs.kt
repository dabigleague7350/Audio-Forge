package com.biasnil.audioforge.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.biasnil.audioforge.data.AppSettings

/**
 * The look-and-feel switches from Settings -> Appearance, kept as Compose state so
 * plain helpers (song names, the font) can read them and every screen using them redraws.
 * Copied from the saved settings once per change (see AudioForgeApp).
 */
object UiPrefs {
    var stripNumbers by mutableStateOf(true)
    var showTrackNumbers by mutableStateOf(true)
    var usePapyrus by mutableStateOf(true)
    /** 0 = compact, 1 = comfortable, 2 = large song rows. */
    var rowSize by mutableStateOf(1)

    fun apply(s: AppSettings) {
        stripNumbers = s.stripTrackNumbers
        showTrackNumbers = s.showTrackNumbers
        usePapyrus = s.usePapyrus
        rowSize = s.rowSize
    }
}
