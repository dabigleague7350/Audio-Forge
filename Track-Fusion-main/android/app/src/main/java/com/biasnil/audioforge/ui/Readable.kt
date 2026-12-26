package com.biasnil.audioforge.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * The colour for text and icons that sit straight on the scenery: page titles, tab labels, back arrows.
 *
 * The screens are see-through, so the brightness of the window decides: white on a dark window, the theme's
 * normal ink on a light one. These used to take the accent colour, and on the teal Aqua look an aqua label on
 * an aqua sky simply could not be read.
 */
@Composable
internal fun readableInk(): Color {
    val scheme = MaterialTheme.colorScheme
    return if (scheme.surface.luminance() < 0.5f) Color.White else scheme.onSurface
}
