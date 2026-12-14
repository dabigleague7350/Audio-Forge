package com.biasnil.audioforge.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.data.MinigamePreview
import com.biasnil.audioforge.data.Track

/**
 * The colour of the minigame's stage: the main colour of the cover that is blurred behind it (the preview
 * song's cover on the game's page, the playing song's cover while the game runs). Every button, switch,
 * slider, pill and card of the minigame takes this colour, so they always match the background.
 * It fades from one colour to the next, and without a cover it is the app's own accent.
 */
@Composable
fun rememberStageAccent(): Color {
    val container = LocalAppContainer.current
    val playback by container.playback.state.collectAsStateWithLifecycle()
    val track: Track? = when {
        BeatBubbles.inSection -> MinigamePreview.track
        else -> playback.current
    }
    return rememberStageAccent(track)
}

@Composable
fun rememberStageAccent(track: Track?): Color {
    val fallback = MaterialTheme.colorScheme.primary
    var found: Color? = null
    if (track != null && !track.isRadio) {
        val cover by rememberCoverArt(track, decodeSize = 96.dp)
        val loaded = cover
        found = remember(loaded) { loaded?.themeColor() }
    }
    var target = found ?: fallback
    // White text sits on this colour: a very light cover colour is toned down so it stays readable.
    if (target.luminance() > 0.55f) target = lerp(target, Color.Black, 0.35f)
    val shown by animateColorAsState(target, tween(500), label = "stageAccent")
    return shown
}
