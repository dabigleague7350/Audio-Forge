package com.biasnil.audioforge.linkdownload

import android.content.Context
import android.content.Intent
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
import com.biasnil.audioforge.data.safeFileName
import com.biasnil.audioforge.data.saveVideoToPhoneLibrary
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
 * saves the finished file into MediaStore, and returns a URI Track Fusion can
 * immediately assign as its global or per-album video wallpaper.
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
                        val saved = importWallpaperVideo(context, requestedUrl) { value -> progress = value }
                        onSaved(saved)
                        status = "Downloaded and applied as the global Track Fusion wallpaper."
                        link = ""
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
        OutlinedButton(
            enabled = !busy,
            onClick = {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SUPPORTED_SITES_URL)))
                }.onFailure { error = "No browser is available to open the supported-sites list." }
            },
        ) { Text("Supported sites") }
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

/** Download one search result and let the caller assign it to the current album. */
@Composable
fun WallpaperVideoDownloadButton(url: String, onSaved: (Uri) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember(url) { mutableStateOf(false) }
    var progress by remember(url) { mutableStateOf(0f) }
    var error by remember(url) { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                enabled = !busy,
                onClick = {
                    busy = true
                    error = null
                    scope.launch {
                        try {
                            onSaved(importWallpaperVideo(context, url) { progress = it })
                        } catch (e: Exception) {
                            error = (e.message ?: "Download failed.").take(180)
                        } finally {
                            busy = false
                        }
                    }
                },
            ) { Text(if (busy) "Downloading…" else "Download & assign to album") }
        }
        if (busy) {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            TextButton(onClick = { YtDlp.cancelWallpaperVideo() }) { Text("Cancel") }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}

private suspend fun importWallpaperVideo(
    context: Context,
    url: String,
    onProgress: (Float) -> Unit,
): Uri = withContext(Dispatchers.IO) {
    val workDir = File(context.cacheDir, "wallpaper-video-import-${UUID.randomUUID()}")
    try {
        YtDlp.init(context)
        YtDlp.updateOnce(context)
        val video = YtDlp.downloadWallpaperVideo(url, workDir) { value, _ -> onProgress(value) }
        val extension = video.extension.lowercase(Locale.ROOT)
        val mime = when (extension) {
            "mp4" -> "video/mp4"
            "m4v" -> "video/x-m4v"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "mov" -> "video/quicktime"
            else -> throw IllegalStateException("Unsupported downloaded video format: .$extension")
        }
        val base = safeFileName(video.nameWithoutExtension).take(120).ifBlank { "Track Fusion Wallpaper" }
        saveVideoToPhoneLibrary(context, video, "$base.$extension", mime)
            ?: throw IllegalStateException("Android could not save the downloaded video to Movies/Track Fusion Wallpapers.")
    } finally {
        workDir.deleteRecursively()
    }
}

private const val SUPPORTED_SITES_URL = "https://github.com/yt-dlp/yt-dlp/blob/master/supportedsites.md"
