package com.biasnil.audioforge.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlin.math.max
import kotlin.math.min

/**
 * Asks which part of a downloaded video to keep as the wallpaper: where the cut starts and how long it is
 * (from 3 seconds up to the whole video). "Whole video" keeps all of it. [onUsePart] gets the start and end in
 * milliseconds. Tapping outside or pressing back only closes the menu ([onCancel]); the video itself is kept.
 */
@Composable
fun VideoCutDialog(
    durationMs: Long,
    previewUri: String,
    busy: Boolean,
    error: String?,
    hint: String? = null,
    onUsePart: (startMs: Long, endMs: Long) -> Unit,
    onUseWhole: () -> Unit,
    onCancel: () -> Unit,
) {
    val totalSec = max(1f, durationMs / 1000f)
    val minLength = min(3f, totalSec)
    val maxLength = totalSec
    var length by remember(durationMs) { mutableFloatStateOf(min(60f, maxLength)) }
    var start by remember(durationMs) { mutableFloatStateOf(if (totalSec >= 120f) 30f else 0f) }
    val startMax = max(0f, totalSec - length)
    val shownStart = min(start, startMax)
    fun clock(seconds: Float): String {
        val s = seconds.toInt()
        return "%d:%02d".format(s / 60, s % 60)
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onCancel() },
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text("Choose the part to use") },
        text = {
            Column(
                Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Preview the full video before choosing your cut.", style = MaterialTheme.typography.labelMedium)
                LocalVideoPreview(previewUri, Modifier.fillMaxWidth().height(176.dp))
                Text(
                    "The video is ${clock(totalSec)} long. Pick where the cut starts and how long it lasts; the part you pick loops as the wallpaper.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("${clock(shownStart)} \u2192 ${clock(shownStart + length)}  (${length.toInt()} s)", style = MaterialTheme.typography.titleMedium)
                Text("Starts at", style = MaterialTheme.typography.labelMedium)
                Slider(value = shownStart, onValueChange = { start = it }, valueRange = 0f..max(startMax, 0.01f), enabled = !busy && startMax > 0.5f)
                Text("Length", style = MaterialTheme.typography.labelMedium)
                Slider(value = length, onValueChange = { length = it }, valueRange = minLength..max(maxLength, minLength + 0.01f), enabled = !busy && maxLength > minLength + 0.5f)
                hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
                Text(
                    "The cut begins at the nearest keyframe, which can be a second or two earlier.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = { onUsePart((shownStart * 1000).toLong(), ((shownStart + length) * 1000).toLong()) }) { Text("Use this part") }
        },
        dismissButton = {
            Row {
                TextButton(enabled = !busy, onClick = onUseWhole) { Text("Whole video") }
                TextButton(enabled = !busy, onClick = onCancel) { Text("Cancel") }
            }
        },
    )
}


/** Plays the downloaded file in-place, muted, so the user can inspect the footage before trimming it. */
@OptIn(UnstableApi::class)
@Composable
private fun LocalVideoPreview(uri: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ONE
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            PlayerView(viewContext).apply {
                useController = true
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                this.player = player
            }
        },
        update = { it.player = player },
    )
}
