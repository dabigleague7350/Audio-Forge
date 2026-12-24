package com.biasnil.audioforge.ui

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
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

private fun clock(s: Long): String =
    if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)

/**
 * Browse the video and pick the part to use (3 seconds or more). [previewUri] may be a file or an online address.
 * Closing only hides the menu ([onCancel]).
 */
@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoCutDialog(
    durationMs: Long,
    previewUri: String,
    busy: Boolean,
    error: String?,
    hint: String? = null,
    progress: Float? = null,
    onUsePart: (startMs: Long, endMs: Long) -> Unit,
    onUseWhole: () -> Unit,
    onCancel: () -> Unit,
) {
    val total = max(1L, durationMs / 1000)
    val least = min(3L, total)
    var start by remember(previewUri) { mutableLongStateOf(if (total >= 120) 30L else 0L) }
    var end by remember(previewUri) { mutableLongStateOf(min(total, start + 30)) }
    var looping by remember(previewUri) { mutableStateOf(false) }
    val context = LocalContext.current
    val player = remember(previewUri) {
        ExoPlayer.Builder(context).build().apply {
            volume = 0f
            setMediaItem(MediaItem.fromUri(previewUri))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(player, looping, start, end) {
        if (!looping) return@LaunchedEffect
        player.seekTo(start * 1000)
        player.play()
        while (true) {
            delay(200)
            if (player.currentPosition >= end * 1000 || player.playbackState == Player.STATE_ENDED) player.seekTo(start * 1000)
        }
    }
    // Moving the start keeps the length; moving the end keeps the start unless they would cross.
    fun startAt(second: Long) {
        val length = end - start
        start = second.coerceIn(0L, total - least)
        end = min(total, start + length)
        player.seekTo(start * 1000)
    }
    fun endAt(second: Long) {
        end = second.coerceIn(least, total)
        start = min(start, end - least)
        player.seekTo(max(start, end - 2) * 1000)
    }

    Dialog(
        onDismissRequest = { if (!busy) onCancel() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        Surface(Modifier.fillMaxSize()) {
            Column(
                Modifier.systemBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Choose your part", style = MaterialTheme.typography.titleLarge)
                AndroidView(
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                    factory = { PlayerView(it).apply { resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT } },
                    update = { it.player = player },
                )
                NoDescription("Browse the video, then mark where your part starts and ends.", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ startAt(player.currentPosition / 1000) }, Modifier.weight(1f), enabled = !busy) { Text("Start here") }
                    OutlinedButton({ endAt(player.currentPosition / 1000) }, Modifier.weight(1f), enabled = !busy) { Text("End here") }
                }
                Text("${clock(start)} \u2192 ${clock(end)}  (${clock(end - start)} long)", style = MaterialTheme.typography.titleMedium)
                RangeSlider(
                    value = start.toFloat()..end.toFloat(),
                    onValueChange = {
                        val from = it.start.toLong()
                        val to = it.endInclusive.toLong()
                        if (to - from >= least) {
                            player.seekTo((if (from != start) from else to) * 1000)
                            start = from
                            end = to
                        }
                    },
                    valueRange = 0f..total.toFloat(),
                    enabled = !busy,
                )
                listOf("Start" to false, "End" to true).forEach { (label, isEnd) ->
                    Row(Modifier.fillMaxWidth()) {
                        listOf(-60L, -1L, 1L, 60L).forEach { step ->
                            val amount = (if (step > 0) "+" else "\u2212") + if (kotlin.math.abs(step) == 60L) "1m" else "1s"
                            TextButton(
                                { if (isEnd) endAt(end + step) else startAt(start + step) },
                                Modifier.weight(1f),
                                enabled = !busy,
                            ) { Text("$label $amount", maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    listOf(10L to "10 s", 30L to "30 s", 60L to "1 min", 300L to "5 min").forEach { (length, label) ->
                        TextButton({ endAt(start + length) }, Modifier.weight(1f), enabled = !busy) { Text(label) }
                    }
                }
                OutlinedButton({ looping = !looping }, Modifier.fillMaxWidth()) {
                    Text(if (looping) "Stop looping" else "Loop my part")
                }
                hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (busy) {
                    if (progress != null) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    else LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                Button({ onUsePart(start * 1000, end * 1000) }, Modifier.fillMaxWidth(), enabled = !busy) {
                    Text(if (busy) "Saving\u2026" else "Use this part")
                }
                Row {
                    if (total <= 600) TextButton(onUseWhole, enabled = !busy) { Text("Whole video") }
                    TextButton(onCancel, enabled = !busy) { Text("Close") }
                }
            }
        }
    }
}
