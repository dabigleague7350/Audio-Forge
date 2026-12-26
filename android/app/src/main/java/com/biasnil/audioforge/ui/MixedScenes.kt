package com.biasnil.audioforge.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color

/**
 * Special themes, old and new mixed.
 *
 * The first generation of the special themes (Aurora, Metro, Dark Aero, Technozen) had far better scenery: real
 * depth, glass, reflections, paper-cut hills, live tiles. The latest redone scenes colour-sync and behave better.
 * This brings the two together: the detailed scenes (the ones in GlassHallScene.kt and FlatScenes.kt) are drawn
 * again, and the colour sync of the new ones is laid over them, so the whole picture follows the accent, the
 * playing cover's colour or a custom colour instead of only a faint wash of it.
 *
 * Cosmos and Synthwave are new and unchanged; Aero, Aqua and Eco already blend their original artwork with the
 * newer live elements.
 */
@Composable
internal fun ColourSynced(tint: Color?, light: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .fillMaxSize()
            .drawWithContent {
                drawContent()
                // The Color blend keeps every pixel's brightness (so the detail, depth and reflections stay) and
                // moves its hue and saturation toward the accent; partial, so each scene keeps its own palette.
                if (tint != null) {
                    drawRect(tint, alpha = if (light) 0.24f else 0.30f, blendMode = BlendMode.Color)
                }
            },
    ) { content() }
}
