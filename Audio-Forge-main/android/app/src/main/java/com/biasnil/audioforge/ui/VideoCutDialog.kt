package com.biasnil.audioforge.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min

/**
 * Asks which part of a downloaded video to keep as the wallpaper: where the cut starts and how long it is
 * (35 seconds to 2 minutes). "Whole video" keeps all of it. [onUsePart] gets the start and end in milliseconds.
 */
@Composable
fun VideoCutDialog(
    durationMs: Long,
    busy: Boolean,
    error: String?,
    onUsePart: (startMs: Long, endMs: Long) -> Unit,
    onUseWhole: () -> Unit,
    onCancel: () -> Unit,
) {
    val totalSec = max(1f, durationMs / 1000f)
    val minLength = min(35f, totalSec)
    val maxLength = min(120f, totalSec)
    var length by remember { mutableFloatStateOf(min(60f, maxLength)) }
    var start by remember { mutableFloatStateOf(if (totalSec >= 120f) 30f else 0f) }
    val startMax = max(0f, totalSec - length)
    val shownStart = min(start, startMax)
    fun clock(seconds: Float): String {
        val s = seconds.toInt()
        return "%d:%02d".format(s / 60, s % 60)
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onCancel() },
        title = { Text("Choose the part to use") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
