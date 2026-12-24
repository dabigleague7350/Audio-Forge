package com.biasnil.audioforge.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.data.VideoTrimmer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import kotlin.concurrent.thread

/** A downloaded video waiting for the person to choose which part of it to keep as a wallpaper. */
class WallpaperDraft(
    val file: File,
    /** The scratch folder that holds [file]; it is deleted with the draft. */
    val workDir: File,
    val durationMs: Long,
    /** A note on how smoothly this video should play (size and bitrate), or null. */
    val hint: String?,
    /** Applies a finished cut to the song that was playing when the download was started. */
    val onSaved: (Uri) -> Unit,
    /** Set when nothing is downloaded yet: the video is previewed and cut straight from this address. */
    val streamUrl: String? = null,
)

/**
 * Keeps the downloaded video for the whole visit to the Wallpapers tab. It lives outside any one list row, so a
 * song change, a new search or a recomposition can no longer make the cut menu vanish and force a second
 * download. The video is deleted when the person leaves the tab (or taps Delete now).
 */
object WallpaperDrafts {
    private val draftFlow = MutableStateFlow<WallpaperDraft?>(null)
    private val openFlow = MutableStateFlow(false)

    val draft: StateFlow<WallpaperDraft?> = draftFlow.asStateFlow()
    val dialogOpen: StateFlow<Boolean> = openFlow.asStateFlow()

    fun offer(next: WallpaperDraft) {
        val old = draftFlow.value
        draftFlow.value = next
        openFlow.value = true
        if (old != null && old !== next) deleteInBackground(old)
    }

    fun openDialog() {
        if (draftFlow.value != null) openFlow.value = true
    }

    /** Closes the cut menu but keeps the video. */
    fun hideDialog() {
        openFlow.value = false
    }

    /** Deletes the video. */
    fun discard() {
        val old = draftFlow.value
        draftFlow.value = null
        openFlow.value = false
        if (old != null) deleteInBackground(old)
    }

    private fun deleteInBackground(old: WallpaperDraft) {
        thread(name = "wallpaper-draft-cleanup") { runCatching { old.workDir.deleteRecursively() } }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Shows the cut menu for the downloaded video, or a small card to bring it back. Place it once in the Wallpapers
 * tab: leaving the tab deletes the video (but not when the screen is only being turned).
 */
@Composable
fun WallpaperDraftHost() {
    val context = LocalContext.current
    val draft by WallpaperDrafts.draft.collectAsStateWithLifecycle()
    val open by WallpaperDrafts.dialogOpen.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var cutError by remember { mutableStateOf<String?>(null) }
    var applied by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            if (context.findActivity()?.isChangingConfigurations != true) WallpaperDrafts.discard()
        }
    }

    val current = draft ?: return

    fun keep(range: Pair<Long, Long>?) {
        if (saving) return
        saving = true
        cutError = null
        scope.launch {
            try {
                progress = null
                val saved = current.streamUrl?.let { url ->
                    VideoTrimmer.saveFromStream(context, url, range?.first ?: 0L, range?.second ?: current.durationMs) { progress = it }
                } ?: VideoTrimmer.saveAsWallpaper(context, current.file, range)
                current.onSaved(saved)
                applied = true
                // The video stays for another cut until the tab is left.
                WallpaperDrafts.hideDialog()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                cutError = (e.message ?: "The cut failed.").take(180)
            } finally {
                saving = false
            }
        }
    }

    if (open) {
        VideoCutDialog(
            durationMs = current.durationMs,
            previewUri = current.streamUrl ?: Uri.fromFile(current.file).toString(),
            progress = progress,
            busy = saving,
            error = cutError,
            hint = current.hint,
            onUsePart = { from, to -> keep(from to to) },
            onUseWhole = { keep(null) },
            onCancel = { WallpaperDrafts.hideDialog() },
        )
    } else {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
            Text(
                if (applied) "Applied. You can pick another part until you leave this tab."
                else "Your video is ready. It stays here until you leave this tab.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { cutError = null; WallpaperDrafts.openDialog() }) { Text("Choose the part") }
                TextButton(onClick = { applied = false; WallpaperDrafts.discard() }) { Text("Dismiss") }
            }
        }
    }
}
