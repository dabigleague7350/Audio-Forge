package com.biasnil.audioforge.ui

import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.biasnil.audioforge.data.VideoTrimmer
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val WALL_PREFS = "wallpaper_edit"

private fun clock(ms: Float) = "%d:%02d".format(ms.toInt() / 60000, ms.toInt() / 1000 % 60)

/** Opens after a download: pick the part, set the video's sound and speed, then save. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallpaperEditor(uri: Uri, onDone: (Uri?) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val file = remember(uri) { File(uri.path.orEmpty()) }
    val total = remember(uri) { (VideoTrimmer.durationMs(file) ?: 1L).toFloat() }
    var range by remember(uri) { mutableStateOf(0f..total) }
    var volume by remember { mutableFloatStateOf(0f) }
    var speed by remember { mutableFloatStateOf(1f) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var view by remember { mutableStateOf<VideoView?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    fun pick(start: Float, end: Float) {
        val from = start.coerceIn(0f, total)
        val to = end.coerceIn(0f, total)
        if (to - from >= 1000f) range = from..to
    }
    // The preview loops only the picked part.
    LaunchedEffect(view, range) {
        val v = view ?: return@LaunchedEffect
        v.seekTo(range.start.toInt())
        while (true) {
            delay(100)
            if (v.currentPosition >= range.endInclusive || !v.isPlaying) {
                v.seekTo(range.start.toInt())
                v.start()
            }
        }
    }
    LaunchedEffect(player, volume, speed) {
        runCatching {
            player?.let {
                it.setVolume(volume, volume)
                it.playbackParams = it.playbackParams.setSpeed(speed)
            }
        }
    }

    Dialog(onDismissRequest = { onDone(null) }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(
                Modifier.systemBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Edit wallpaper", style = MaterialTheme.typography.titleLarge)
                AndroidView(
                    factory = { c ->
                        VideoView(c).apply {
                            setAudioFocusRequest(AudioManager.AUDIOFOCUS_NONE)
                            setOnPreparedListener { player = it; it.setVolume(volume, volume); start() }
                            setVideoURI(uri)
                            view = this
                        }
                    },
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                )
                Text("Part: ${clock(range.start)} to ${clock(range.endInclusive)}")
                RangeSlider(value = range, onValueChange = { pick(it.start, it.endInclusive) }, valueRange = 0f..total)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val slot = Modifier.weight(1f)
                    TextButton({ pick(range.start - 1000f, range.endInclusive) }, slot) { Text("Start −1s") }
                    TextButton({ pick(range.start + 1000f, range.endInclusive) }, slot) { Text("Start +1s") }
                    TextButton({ pick(range.start, range.endInclusive - 1000f) }, slot) { Text("End −1s") }
                    TextButton({ pick(range.start, range.endInclusive + 1000f) }, slot) { Text("End +1s") }
                }
                Text("Video sound: ${(volume * 100).toInt()}%")
                Slider(volume, { volume = it })
                Text("Speed: ${"%.2f".format(speed)}×")
                Slider(speed, { speed = it }, valueRange = 0.5f..1.5f)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        busy = true
                        scope.launch {
                            runCatching {
                                val whole = range.start <= 0f && range.endInclusive >= total
                                // Any change gets a new file, so the wallpaper reloads with it.
                                val out = if (whole && volume == 0f && speed == 1f) uri else VideoTrimmer.saveAsWallpaper(
                                    context, file,
                                    if (whole) null else range.start.toLong() to range.endInclusive.toLong(),
                                )
                                context.getSharedPreferences(WALL_PREFS, 0).edit()
                                    .putFloat("vol:$out", volume).putFloat("speed:$out", speed).apply()
                                onDone(out)
                            }.onFailure { error = it.message ?: "Could not save."; busy = false }
                        }
                    },
                ) { Text(if (busy) "Saving…" else "Save") }
                TextButton({ onDone(null) }, Modifier.fillMaxWidth()) { Text("Keep as downloaded") }
            }
        }
    }
}
