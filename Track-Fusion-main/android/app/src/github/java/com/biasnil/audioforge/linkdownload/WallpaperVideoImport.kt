package com.biasnil.audioforge.linkdownload

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.biasnil.audioforge.ui.SectionHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

/**
 * In-app video importer for the GitHub build. It uses the existing bundled
 * yt-dlp/FFmpeg stack, accepts any supported extractor URL (not just YouTube),
 * keeps the finished video in app-private storage, and returns a URI Track Fusion
 * can immediately assign as its global or per-album video wallpaper.
 */
@Composable
fun WallpaperVideoImporter(onSaved: (Uri) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var link by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }

    SectionHeader("Download a video wallpaper")
    Text(
        "Paste a video URL from YouTube or another yt-dlp-supported site. The downloaded clip is saved on your device and applied inside Track Fusion.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
    OutlinedTextField(
        value = link,
        onValueChange = { link = it; error = null; status = null },
        label = { Text("Video link") },
        placeholder = { Text("https://…") },
        singleLine = true,
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            enabled = !busy && link.isNotBlank(),
            onClick = {
                busy = true
                progress = 0f
                error = null
                status = null
                val requestedUrl = link.trim()
                scope.launch {
                    try {
                        val saved = importWallpaperVideo(context, requestedUrl, durationSeconds = null, limitToFootage = false) { value -> progress = value }
                        onSaved(saved)
                        status = "Downloaded and applied as the global Track Fusion wallpaper."
                        link = ""
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = (e.message ?: "The video could not be downloaded.").take(240)
                    } finally {
                        busy = false
                    }
                }
            },
        ) {
            Text(if (busy) "Downloading…" else "Download & apply")
        }
    }
    if (busy) {
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Downloading and preparing the video…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            TextButton(onClick = { YtDlp.cancelWallpaperVideo() }) { Text("Cancel") }
        }
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) }
    status?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) }
    Text(
        "Only download videos you own or have permission to use. Availability depends on the source site's extractor and access rules.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
    )
}

/**
 * Download one search result, then let the person choose which part of it to keep (3 seconds up to the whole
 * video). The downloaded video is handed to [com.biasnil.audioforge.ui.WallpaperDrafts], which keeps it (even when
 * the song changes) until the Wallpapers tab is left, and the cut menu is shown by the tab itself. The cut is made on
 * the phone, so it needs no FFmpeg.
 */
@Composable
fun WallpaperVideoDownloadButton(url: String, durationSeconds: Int?, onSaved: (Uri) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember(url) { mutableStateOf(false) }
    var error by remember(url) { mutableStateOf<String?>(null) }
    val tooShort = durationSeconds != null && durationSeconds < MIN_FOOTAGE_SECONDS
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        OutlinedButton(
            enabled = !busy && !tooShort,
            onClick = {
                busy = true
                error = null
                scope.launch {
                    try {
                        val (seconds, stream) = withContext(Dispatchers.IO) {
                            YtDlp.init(context)
                            YtDlp.updateOnce(context)
                            YtDlp.streamOf(url)
                        }
                        if (seconds < MIN_FOOTAGE_SECONDS) {
                            throw IllegalStateException("That video only has $seconds seconds of footage; a wallpaper needs at least $MIN_FOOTAGE_SECONDS.")
                        }
                        val work = File(context.cacheDir, "wallpaper-video-import-${UUID.randomUUID()}")
                        com.biasnil.audioforge.ui.WallpaperDrafts.offer(
                            com.biasnil.audioforge.ui.WallpaperDraft(work, work, seconds * 1000, null, onSaved, stream),
                        )
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = (e.message ?: "Preview failed.").take(180)
                    } finally {
                        busy = false
                    }
                }
            },
        ) { Text(if (busy) "Loading preview\u2026" else if (tooShort) "Under $MIN_FOOTAGE_SECONDS s: too short" else "Preview & pick a part") }
        if (busy) TextButton(onClick = { YtDlp.cancelWallpaperVideo() }) { Text("Cancel") }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}

private const val MIN_FOOTAGE_SECONDS = 3
private const val MAX_FOOTAGE_SECONDS = 60

/** Which stretch to download: all of a short video, else 60 s (starting 30 s in, past the intro, when it is long enough). */
private fun footageSection(durationSeconds: Int?): Pair<Int, Int>? {
    val total = durationSeconds ?: return 0 to MAX_FOOTAGE_SECONDS
    if (total <= MAX_FOOTAGE_SECONDS) return null
    val start = if (total >= 120) 30 else 0
    return start to (start + MAX_FOOTAGE_SECONDS)
}

/**
 * Downloads the video into a scratch folder, checks it, and keeps one copy in the app's own storage (so it is not
 * in the gallery). The scratch folder, which holds the original download, is always deleted afterwards.
 */
private suspend fun importWallpaperVideo(
    context: Context,
    url: String,
    durationSeconds: Int?,
    limitToFootage: Boolean,
    onProgress: (Float) -> Unit,
): Uri = withContext(Dispatchers.IO) {
    val workDir = File(context.cacheDir, "wallpaper-video-import-${UUID.randomUUID()}")
    try {
        YtDlp.init(context)
        YtDlp.updateOnce(context)
        val section = if (limitToFootage) footageSection(durationSeconds) else null
        val video = YtDlp.downloadWallpaperVideo(url, workDir, section) { value, _ -> onProgress(value) }
        val extension = video.extension.lowercase(Locale.ROOT)
        if (extension !in setOf("mp4", "m4v", "mkv", "webm", "mov")) {
            throw IllegalStateException("Unsupported downloaded video format: .$extension")
        }
        val millis = runCatching {
            val retriever = android.media.MediaMetadataRetriever()
            try {
                retriever.setDataSource(video.absolutePath)
                retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            } finally {
                retriever.release()
            }
        }.getOrNull()
        if (millis != null && millis < MIN_FOOTAGE_SECONDS * 1000L - 500L) {
            throw IllegalStateException("That video only has ${millis / 1000} seconds of footage; a wallpaper needs at least $MIN_FOOTAGE_SECONDS.")
        }
        val folder = File(context.filesDir, "wallpapers").apply { mkdirs() }
        val kept = File(folder, "${UUID.randomUUID()}.$extension")
        video.copyTo(kept, overwrite = true)
        Uri.fromFile(kept)
    } finally {
        workDir.deleteRecursively()
    }
}

