package com.biasnil.audioforge.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/** A shared scale for the new outlined Track Fusion glyph family; hit targets and layout stay unchanged. */
private const val ICON_SCALE = 0.92f

/**
 * Every `Icon(AppIcons.X, ...)` in the screens lands here (same package, so no screen changed).
 *
 * The icons are small, flat glyphs in the colour currently presented: the app accent, which already
 * follows the playing cover. A screen that passes its own `tint` (the Song UI, the dock, a white
 * icon on a dark scrim) keeps it; one that does not gets the accent, except on a filled accent
 * surface where the surface's own "on" colour is kept so the icon never vanishes into it.
 */
@Composable
fun Icon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
) {
    val scheme = MaterialTheme.colorScheme
    val content = LocalContentColor.current
    val colour = when {
        tint != Color.Unspecified -> tint
        content == scheme.onPrimary || content == scheme.onPrimaryContainer -> content
        else -> scheme.primary
    }
    androidx.compose.material3.Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        modifier = modifier.size(22.dp).graphicsLayer(scaleX = ICON_SCALE, scaleY = ICON_SCALE),
        tint = colour,
    )
}

@Composable
fun Icon(
    painter: Painter,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) = androidx.compose.material3.Icon(painter, contentDescription, modifier, tint)

@Composable
fun Icon(
    bitmap: ImageBitmap,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) = androidx.compose.material3.Icon(bitmap, contentDescription, modifier, tint)
