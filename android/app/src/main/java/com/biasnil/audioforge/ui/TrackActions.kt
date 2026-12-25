package com.biasnil.audioforge.ui

import androidx.compose.ui.graphics.Color
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.biasnil.audioforge.R
import com.biasnil.audioforge.data.Track
import com.biasnil.audioforge.data.folderPath
import kotlinx.coroutines.launch

/** What long-pressing a song offers, available anywhere below [AudioForgeApp]. */
class TrackActions(
    /** The long-press menu: Play next / Add to queue / Edit tags / Change cover. */
    val showMenu: (Track) -> Unit,
    /** Straight to the image picker (the tag editor's "Change cover" button). */
    val changeCover: (Track) -> Unit,
    /** Long-press menu for an album, artist or playlist: Play next / Add to queue for all of its songs. */
    val showGroupMenu: (title: String, tracks: List<Track>) -> Unit,
    /** An album's long-press menu: the song options, applied to all of its songs. */
    val showAlbumMenu: (title: String, tracks: List<Track>) -> Unit,
    /** Queues the songs (or plays them, if nothing is playing) and says so in a snackbar. */
    val playNext: (List<Track>) -> Unit,
    val addToQueue: (List<Track>) -> Unit,
    /** The app's snackbar. */
    val showMessage: (String) -> Unit,
    /** The snackbar with an Undo button; the lambda runs if it's tapped. */
    val showUndoable: (String, () -> Unit) -> Unit,
    /** Choose a playlist (or make a new one) and add the songs to it. */
    val addToPlaylist: (List<Track>) -> Unit,
    /** Asks, then deletes the songs' files (phone-library files need the system's OK too). */
    val delete: (List<Track>) -> Unit,
)

val LocalTrackActions = staticCompositionLocalOf<TrackActions> { error("TrackActions not provided") }

/**
 * The long-press menu, plus the "Change cover" flow: pick an image with the
 * system photo picker (no storage permission needed), then write it into
 * the song -- the desktop's "Change Cover..." button.
 */
@Composable
fun rememberTrackActions(
    onOpenPage: (Page) -> Unit,
    showMessage: (String) -> Unit,
    /** A message with an Undo button; the lambda runs if it's tapped. */
    showUndoable: (String, () -> Unit) -> Unit,
): TrackActions {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val writeFile = rememberTrackFileWriter()

    var menuTrackUri by rememberSaveable { mutableStateOf<String?>(null) }
    var coverTrackUri by rememberSaveable { mutableStateOf<String?>(null) }

    fun trackFor(uri: String): Track? =
        container.library.trackFor(uri) ?: container.playback.state.value.current?.takeIf { it.uri == uri }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { imageUri ->
        val target = coverTrackUri?.let(::trackFor)
        coverTrackUri = null
        if (imageUri == null || target == null) return@rememberLauncherForActivityResult
        scope.launch {
            val image = try {
                container.tagEditor.prepareCoverImage(imageUri)
            } catch (e: Exception) {
                showMessage(context.getString(R.string.cover_error_image))
                return@launch
            }
            writeFile(target, { container.tagEditor.writeCover(target, image) }) { error ->
                when (error) {
                    null -> showMessage(context.getString(R.string.cover_changed))
                    WriteCancelled -> Unit
                    else -> showMessage(errorMessage(context, error))
                }
            }
        }
    }
    val changeCover: (Track) -> Unit = { track ->
        coverTrackUri = track.uri
        pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    val playNext: (List<Track>) -> Unit = { tracks ->
        if (container.playback.playNext(tracks)) {
            showMessage(
                if (tracks.size == 1) context.getString(R.string.queue_playing_next_one, tracks[0].title)
                else context.resources.getQuantityString(R.plurals.queue_playing_next_many, tracks.size, tracks.size)
            )
        }
    }
    val addToQueue: (List<Track>) -> Unit = { tracks ->
        if (container.playback.addToQueue(tracks)) {
            showMessage(
                if (tracks.size == 1) context.getString(R.string.queue_added_one, tracks[0].title)
                else context.resources.getQuantityString(R.plurals.queue_added_many, tracks.size, tracks.size)
            )
        }
    }

    // --- Add to playlist -----------------------------------------------------------
    // Not saveable (song lists); after a rotation these dialogs are just gone.
    var playlistPickFor by remember { mutableStateOf<List<Track>?>(null) }
    var newPlaylistFor by remember { mutableStateOf<List<Track>?>(null) }
    playlistPickFor?.let { tracks ->
        val playlists = container.store.settings.value.playlists
        AlertDialog(
            onDismissRequest = { playlistPickFor = null },
            title = { Text(stringResource(R.string.playlist_add_to_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    playlists.forEach { playlist ->
                        TextButton(
                            onClick = {
                                playlistPickFor = null
                                container.library.addToPlaylistUnique(playlist.id, tracks.map { it.uri })
                                showMessage(
                                    context.resources.getQuantityString(
                                        R.plurals.playlist_added_songs, tracks.size, tracks.size, playlist.name,
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(playlist.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                    TextButton(
                        onClick = {
                            playlistPickFor = null
                            newPlaylistFor = tracks
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.playlist_new_ellipsis)) }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { playlistPickFor = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    newPlaylistFor?.let { tracks ->
        NewPlaylistDialog(
            onDismiss = { newPlaylistFor = null },
            onCreate = { name ->
                newPlaylistFor = null
                val id = container.library.createPlaylist(name)
                container.library.addToPlaylist(id, tracks.map { it.uri })
                showMessage(context.resources.getQuantityString(R.plurals.playlist_added_songs, tracks.size, tracks.size, name.trim()))
            },
        )
    }
    val addToPlaylist: (List<Track>) -> Unit = { tracks -> if (tracks.isNotEmpty()) playlistPickFor = tracks }

    // --- Delete ---------------------------------------------------------------------
    var pendingDelete by remember { mutableStateOf<List<Track>?>(null) }
    // Android 10 asks about one song at a time: after each OK, delete again until nothing is left to confirm.
    var deleteInProgress by remember { mutableStateOf<List<Track>>(emptyList()) }
    var nextDeletePrompt by remember { mutableStateOf<android.content.IntentSender?>(null) }
    val systemDelete = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { answer ->
        val remaining = deleteInProgress
        deleteInProgress = emptyList()
        if (answer.resultCode == android.app.Activity.RESULT_OK && remaining.isNotEmpty() && !com.biasnil.audioforge.data.MediaWriteAccess.hasBulkRequests) {
            scope.launch {
                val next = container.library.deleteTracks(remaining)
                if (next != null) {
                    deleteInProgress = remaining
                    nextDeletePrompt = next
                }
            }
        } else {
            container.library.refresh() // whatever the answer, rescan
        }
    }
    LaunchedEffect(nextDeletePrompt) {
        val prompt = nextDeletePrompt ?: return@LaunchedEffect
        nextDeletePrompt = null
        systemDelete.launch(IntentSenderRequest.Builder(prompt).build())
    }
    pendingDelete?.let { tracks ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = {
                Text(
                    if (tracks.size == 1) stringResource(R.string.delete_one_title, tracks[0].title)
                    else stringResource(R.string.delete_many_title, tracks.size)
                )
            },
            text = { Text(stringResource(R.string.delete_warning)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    // Don't keep playing a file that's about to go.
                    if (tracks.any { it.uri == container.playback.state.value.current?.uri }) container.playback.next()
                    scope.launch {
                        val request = container.library.deleteTracks(tracks)
                        if (request != null) {
                            deleteInProgress = tracks
                            systemDelete.launch(IntentSenderRequest.Builder(request).build())
                        }
                    }
                }) { Text(stringResource(R.string.playlist_delete)) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    val delete: (List<Track>) -> Unit = { tracks -> if (tracks.isNotEmpty()) pendingDelete = tracks }

    var groupMenu by remember { mutableStateOf<Pair<String, List<Track>>?>(null) }
    var groupIsAlbum by remember { mutableStateOf(false) }
    groupMenu?.let { (title, tracks) ->
        AlertDialog(
            onDismissRequest = { groupMenu = null },
            title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    QueueMenuButtons(
                        onPlayNext = {
                            groupMenu = null
                            playNext(tracks)
                        },
                        onAddToQueue = {
                            groupMenu = null
                            addToQueue(tracks)
                        },
                    )
                    if (groupIsAlbum) {
                        val data = container.songData
                        RatingRow(
                            initial = tracks.map { data.statsFor(it.uri).rating }.distinct().singleOrNull() ?: 0,
                            onRate = { stars -> tracks.forEach { data.setRating(it.uri, stars) } },
                        )
                        val loved = tracks.all { data.isFavorite(it.uri) }
                        MenuButton(stringResource(if (loved) R.string.unlove else R.string.love)) {
                            groupMenu = null
                            tracks.filter { data.isFavorite(it.uri) == loved }.forEach { data.toggleFavorite(it.uri) }
                        }
                        MenuButton(stringResource(R.string.playlist_add_to_title)) {
                            groupMenu = null
                            addToPlaylist(tracks)
                        }
                        val folder = tracks.map { it.folderKey }.distinct().singleOrNull().orEmpty()
                        if (folder.isNotEmpty()) {
                            val folderName = folderPath(folder).substringAfterLast('/')
                            MenuButton(stringResource(R.string.folder_hide, folderName)) {
                                groupMenu = null
                                container.library.setFolderHidden(folder, hidden = true)
                                showUndoable(context.getString(R.string.folder_hidden, folderName)) {
                                    container.library.setFolderHidden(folder, hidden = false)
                                }
                            }
                        }
                        MenuButton(stringResource(R.string.album_delete), MaterialTheme.colorScheme.error) {
                            groupMenu = null
                            delete(tracks)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { groupMenu = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    menuTrackUri?.let { uri ->
        val track = trackFor(uri)
        if (track == null) {
            menuTrackUri = null
        } else {
            AlertDialog(
                onDismissRequest = { menuTrackUri = null },
                title = { Text(cleanTrackTitle(track.title, track.trackNumber), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        QueueMenuButtons(
                            onPlayNext = {
                                menuTrackUri = null
                                playNext(listOf(track))
                            },
                            onAddToQueue = {
                                menuTrackUri = null
                                addToQueue(listOf(track))
                            },
                        )
                        RatingRow(
                            initial = container.songData.statsFor(track.uri).rating,
                            onRate = { container.songData.setRating(track.uri, it) },
                        )
                        val loved = container.songData.isFavorite(track.uri)
                        TextButton(
                            onClick = {
                                menuTrackUri = null
                                container.songData.toggleFavorite(track.uri)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(if (loved) R.string.unlove else R.string.love)) }
                        TextButton(
                            onClick = {
                                menuTrackUri = null
                                addToPlaylist(listOf(track))
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(R.string.playlist_add_to_title)) }
                        TextButton(
                            onClick = {
                                menuTrackUri = null
                                onOpenPage(Page.EditTags(track.uri))
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(R.string.tags_edit)) }
                        TextButton(
                            onClick = {
                                menuTrackUri = null
                                onOpenPage(Page.SongEditor(track.uri))
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(R.string.editor_open)) }
                        TextButton(
                            onClick = {
                                menuTrackUri = null
                                changeCover(track)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(R.string.cover_change)) }
                        // Phone-library songs only: hide their whole folder (WhatsApp audio, ringtones...).
                        if (track.folderKey.isNotEmpty()) {
                            val folderName = folderPath(track.folderKey).substringAfterLast('/')
                            TextButton(
                                onClick = {
                                    menuTrackUri = null
                                    container.library.setFolderHidden(track.folderKey, hidden = true)
                                    showUndoable(context.getString(R.string.folder_hidden, folderName)) {
                                        container.library.setFolderHidden(track.folderKey, hidden = false)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(stringResource(R.string.folder_hide, folderName)) }
                        }
                        TextButton(
                            onClick = {
                                menuTrackUri = null
                                delete(listOf(track))
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(R.string.delete_song), color = MaterialTheme.colorScheme.error) }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { menuTrackUri = null }) { Text(stringResource(R.string.cancel)) }
                },
            )
        }
    }

    return remember {
        TrackActions(
            showMenu = { menuTrackUri = it.uri },
            changeCover = changeCover,
            showGroupMenu = { title, tracks ->
                groupIsAlbum = false
                if (tracks.isNotEmpty()) groupMenu = title to tracks
            },
            showAlbumMenu = { title, tracks ->
                groupIsAlbum = true
                // A one-song album gets the full song menu (tags, editor, cover too).
                if (tracks.size == 1) menuTrackUri = tracks[0].uri
                else if (tracks.isNotEmpty()) groupMenu = title to tracks
            },
            playNext = playNext,
            addToQueue = addToQueue,
            showMessage = showMessage,
            showUndoable = showUndoable,
            addToPlaylist = addToPlaylist,
            delete = delete,
        )
    }
}

/** MediaMonkey-style stars: tap one to rate, tap the same one again to clear. */
@Composable
private fun RatingRow(initial: Int, onRate: (Int) -> Unit) {
    var stars by remember { mutableStateOf(initial) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (n in 1..5) {
            Text(
                text = if (n <= stars) "\u2605" else "\u2606",
                fontSize = 30.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable {
                        stars = if (stars == n) 0 else n
                        onRate(stars)
                    }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun QueueMenuButtons(onPlayNext: () -> Unit, onAddToQueue: () -> Unit) {
    TextButton(onClick = onPlayNext, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.queue_play_next))
    }
    TextButton(onClick = onAddToQueue, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.queue_add))
    }
}

@Composable
private fun MenuButton(label: String, color: Color = Color.Unspecified, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) { Text(label, color = color) }
}
