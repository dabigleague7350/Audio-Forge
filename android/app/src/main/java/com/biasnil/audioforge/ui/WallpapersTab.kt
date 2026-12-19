package com.biasnil.audioforge.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.R
import com.biasnil.audioforge.data.TrackSort
import com.biasnil.audioforge.data.searchTracks
import com.biasnil.audioforge.data.sortTracks
import com.biasnil.audioforge.linkdownload.LinkDownloadFeature
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

/**
 * The desktop's Wallpapers tab: a global video used for any song without
 * its own, plus videos assigned to chosen songs. The first assignment that
 * contains a song wins; turning wallpapers off and the opacity are in
 * Settings.
 */
@Composable
fun WallpapersTab(onOpenPage: (Page) -> Unit) {
    val container = LocalAppContainer.current
    val wallpapers = container.wallpapers
    val settings by container.store.settings.collectAsStateWithLifecycle()
    var removingId by rememberSaveable { mutableStateOf<String?>(null) }

    val pickGlobal = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) wallpapers.setGlobal(uri)
    }
    // New assignment: pick the video, then the songs (the entry is only created once songs are chosen).
    val pickForSongs = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onOpenPage(Page.WallpaperTracks(entryId = null, newVideoUri = uri.toString()))
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        SectionHeader(stringResource(R.string.wallpaper_global))
        Text(
            text = stringResource(R.string.wallpaper_global_explanation),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Text(
            text = settings.globalWallpaperUri.ifEmpty { null }?.let(wallpapers::displayName)
                ?: stringResource(R.string.wallpaper_none),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Row(Modifier.padding(horizontal = 8.dp)) {
            TextButton(onClick = { pickGlobal.launch(arrayOf("video/*")) }) {
                Text(stringResource(R.string.wallpaper_choose_video))
            }
            if (settings.globalWallpaperUri.isNotEmpty()) {
                TextButton(onClick = wallpapers::clearGlobal) { Text(stringResource(R.string.wallpaper_clear)) }
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        SectionHeader(stringResource(R.string.wallpaper_per_song))
        if (settings.wallpapers.isEmpty()) {
            Text(
                text = stringResource(R.string.wallpaper_per_song_none),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        settings.wallpapers.forEach { entry ->
            ListItem(
                colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                headlineContent = {
                    Text(wallpapers.displayName(entry.videoUri), maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                supportingContent = { Text(trackCountText(entry.trackUris.size)) },
                trailingContent = {
                    Row {
                        TextButton(onClick = { onOpenPage(Page.WallpaperTracks(entryId = entry.id, newVideoUri = null)) }) {
                            Text(stringResource(R.string.wallpaper_edit_songs))
                        }
                        TextButton(onClick = { removingId = entry.id }) { Text(stringResource(R.string.remove)) }
                    }
                },
            )
        }
        Button(
            onClick = { pickForSongs.launch(arrayOf("video/*")) },
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(16.dp),
        ) {
            Icon(AppIcons.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.wallpaper_add))
        }

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        // The level showcase: one look for every song of the album (a game level, a record) that is
        // playing, found and pinned as each song's own live wallpaper.
        LevelShowcase()
    }

    removingId?.let { id ->
        AlertDialog(
            onDismissRequest = { removingId = null },
            title = { Text(stringResource(R.string.wallpaper_remove_title)) },
            text = { Text(stringResource(R.string.wallpaper_remove_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    wallpapers.removeEntry(id)
                    removingId = null
                }) { Text(stringResource(R.string.remove)) }
            },
            dismissButton = {
                TextButton(onClick = { removingId = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

/**
 * In-app level showcase finder. It searches real video results and previews them in Track Fusion's WebView.
 * The local-video import remains available for assigning a file as a Media3 live wallpaper.
 */
@Composable
private fun LevelShowcase() {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val tracks by container.library.tracks.collectAsStateWithLifecycle()
    val playback by container.playback.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val current = playback.current
    val level = current?.album.orEmpty()
    val levelTracks = remember(tracks, level) {
        if (level.isEmpty()) emptyList() else tracks.filter { it.album == level }
    }
    var results by remember(level, current?.title, current?.artist) { mutableStateOf<List<com.biasnil.audioforge.data.ShowcaseVideo>?>(null) }
    var searching by remember(level, current?.title, current?.artist) { mutableStateOf(false) }
    var searchError by remember(level, current?.title, current?.artist) { mutableStateOf<String?>(null) }
    // The search words start as the playing song itself, cleaned of track numbers and "(Original Soundtrack)"
    // style extras; the two buttons add what they look for. Once the words are edited by hand, the buttons
    // use exactly those words instead.
    val cleanTitle = remember(current?.title) { showcaseTerm(current?.title.orEmpty()) }
    val cleanGame = remember(level) { showcaseTerm(level) }
    val cleanArtist = remember(current?.artist) { showcaseTerm(current?.artist.orEmpty()) }
    val suggestedQuery = remember(cleanTitle, cleanGame, cleanArtist) {
        listOf(cleanGame, cleanTitle).filter { it.isNotBlank() }.distinct().joinToString(" ")
            .ifBlank { cleanArtist }
    }
    var query by rememberSaveable(current?.title, current?.artist, level) { mutableStateOf(suggestedQuery) }
    val edited = query.trim() != suggestedQuery.trim()
    val finder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val playing = current?.uri
        if (uri != null && playing != null) {
            container.wallpapers.assignToSong(uri, playing)
            AeroSounds.play(AeroSounds.Kind.AlbumOpen)
        }
    }

    var testing by remember { mutableStateOf(false) }
    var routes by remember { mutableStateOf<List<Pair<String, Boolean>>?>(null) }
    // Same layout as Music services (Settings -> Library): section title, one-line explanation, status ticks.
    SectionHeader("Showcase finder")
    Column(Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
        Text(
            "Finds videos for the song or level that is playing and previews them here. No account, no key: they just work.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        androidx.compose.material3.FilledTonalButton(
            onClick = {
                testing = true
                routes = null
                scope.launch {
                    routes = com.biasnil.audioforge.data.ShowcaseSearchRepository.ping()
                    testing = false
                }
            },
            enabled = !testing,
            modifier = Modifier.padding(top = 6.dp),
        ) { Text(if (testing) "Connecting\u2026" else "Connect and test") }
        if (testing) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
        routes?.forEach { (name, ok) ->
            Text(
                if (ok) "\u2713 $name is connected" else "\u2717 $name could not be reached. Check your internet connection and try again.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
    if (current == null) {
        Text("Play a song first to find a matching level showcase.", color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        return
    }
    val covered = levelTracks.count { container.wallpapers.resolveVideoFor(it.uri, settings) != null }
    Text(
        text = "${current.title} · ${current.artist} · ${levelTracks.size} level songs · $covered assigned",
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text("Search terms") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    )
    // Tries each wording in turn and shows the first that finds anything, so a too-specific first try
    // does not end in "no results".
    fun runSearch(wordings: List<String>) {
        searching = true
        searchError = null
        results = null
        scope.launch {
            try {
                var found: List<com.biasnil.audioforge.data.ShowcaseVideo> = emptyList()
                for (words in wordings.filter { it.isNotBlank() }.distinct()) {
                    found = com.biasnil.audioforge.data.ShowcaseSearchRepository.search(words, limit = 10)
                    if (found.isNotEmpty()) break
                }
                results = found
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                searchError = e.message ?: "Video search failed."
            } finally {
                searching = false
            }
        }
    }
    val gameplayWords = if (edited) listOf("$query gameplay", query)
    else listOf("$cleanGame $cleanTitle gameplay", "$cleanGame gameplay", "$cleanTitle gameplay")
    val musicWords = if (edited) listOf("$query music", query)
    else listOf("$cleanTitle $cleanArtist", "$cleanTitle music", cleanTitle)
    Text(
        "Search results come from public catalogues. Availability and downloadable formats vary by host; a search result is not a guarantee that its video can be used as a wallpaper.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
    )
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        Button(
            enabled = !searching && query.isNotBlank(),
            onClick = { runSearch(gameplayWords) },
            modifier = Modifier.weight(1f),
        ) { Text(if (searching) "Searching…" else "Search gameplay") }
        Button(
            enabled = !searching && query.isNotBlank(),
            onClick = { runSearch(musicWords) },
            modifier = Modifier.weight(1f),
        ) { Text(if (searching) "Searching…" else "Search music") }
    }
    OutlinedButton(
        onClick = { finder.launch(arrayOf("video/*")) },
        modifier = Modifier.padding(horizontal = 12.dp),
    ) { Text("Import video") }
    if (searching) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
    searchError?.let {
        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
    }
    results?.let { matches ->
        // A wallpaper needs at least 35 seconds of footage, so shorter videos are left out of the list.
        val usable = matches.filter { (it.seconds ?: Int.MAX_VALUE) >= 35 }
        if (usable.isEmpty()) {
            Text("No videos of 35 seconds or more found. Try other search words, or import a video file.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        } else {
            Text("${usable.size} video results", style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            usable.forEach { video ->
                ListItem(
                    colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                    headlineContent = { Text(video.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    supportingContent = {
                        Text(listOf(video.channel, video.duration).filter { it.isNotBlank() }.joinToString(" · "),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    trailingContent = {
                        TextButton(onClick = { InAppBrowser.open(video.embedUrl) }) { Text("Preview") }
                    },
                )
                if (video.isArchive) {
                    // Internet Archive items download as plain files (no yt-dlp, no FFmpeg), in every build.
                    ArchiveDownloadButton(video.videoId) { uri ->
                        container.wallpapers.assignToSong(uri, current.uri)
                        AeroSounds.play(AeroSounds.Kind.AlbumOpen)
                    }
                } else if (LinkDownloadFeature.AVAILABLE) {
                    // Applied straight away, to the song that is playing and to no other.
                    LinkDownloadFeature.WallpaperVideoDownloadButton(video.watchUrl, video.seconds) { uri ->
                        container.wallpapers.assignToSong(uri, current.uri)
                        AeroSounds.play(AeroSounds.Kind.AlbumOpen)
                    }
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
            }
        }
    }
    if (settings.globalWallpaperUri.isNotEmpty() && levelTracks.isNotEmpty()) {
        TextButton(onClick = {
            container.wallpapers.addEntry(Uri.parse(settings.globalWallpaperUri), levelTracks.map { it.uri })
            AeroSounds.play(AeroSounds.Kind.AlbumOpen)
        }, modifier = Modifier.padding(horizontal = 8.dp)) { Text("Assign the current global wallpaper to this level") }
    }
}

/**
 * Checkbox list of every song, for which songs a wallpaper video applies to
 * (the desktop's WallpaperTrackPickerDialog). Editing an assignment starts
 * with its songs ticked; a new one ([newVideoUri]) is created on Done.
 */
@Composable
fun WallpaperTracksPage(entryId: String?, newVideoUri: String?, onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val entry = entryId?.let { id -> settings.wallpapers.firstOrNull { it.id == id } }
    if (entry == null && newVideoUri == null) {
        LaunchedEffect(Unit) { onBack() } // assignment was removed
        return
    }
    val videoName = remember(entry, newVideoUri) {
        container.wallpapers.displayName(entry?.videoUri ?: newVideoUri.orEmpty())
    }
    SongChecklistPage(title = videoName, initial = entry?.trackUris.orEmpty(), allowNone = entry != null, onBack = onBack) { chosen ->
        if (entry != null) {
            container.wallpapers.setEntryTracks(entry.id, chosen)
        } else if (newVideoUri != null) {
            container.wallpapers.addEntry(Uri.parse(newVideoUri), chosen)
        }
    }
}

/**
 * A searchable checkbox list of every song, starting with [initial] ticked
 * (which songs a wallpaper video or visualizer GIF applies to). Done hands
 * the ticked songs, A-Z, to [onDone]; [allowNone] lets Done save none.
 */
@Composable
fun SongChecklistPage(
    title: String,
    initial: List<String>,
    allowNone: Boolean,
    onBack: () -> Unit,
    onDone: (List<String>) -> Unit,
) {
    val container = LocalAppContainer.current
    val libraryTracks by container.library.tracks.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf(initial) }
    val groups by container.library.groups.collectAsStateWithLifecycle()
    val shown = rememberInBackground(groups, query, debounceMs = if (query.isBlank()) 0 else SEARCH_DELAY_MS) {
        searchTracks(groups.byTitle, query)
    }.orEmpty()

    Scaffold(
        topBar = {
            DetailTopBar(title, onBack) {
                TextButton(
                    enabled = selected.isNotEmpty() || allowNone,
                    onClick = {
                        val chosen = selected.toSet()
                        onDone(groups.byTitle.map { it.uri }.filter { it in chosen })
                        onBack()
                    },
                ) { Text(stringResource(R.string.wallpaper_done_count, selected.size)) }
            }
        },
    ) { innerPadding ->
        Column(Modifier.padding(innerPadding)) {
            SearchField(
                query = query,
                onQueryChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
            OutlinedButton(
                onClick = {
                    val shownUris = shown.map { it.uri }
                    selected = if (shownUris.all { it in selected }) selected - shownUris.toSet() else (selected + shownUris).distinct()
                },
                modifier = Modifier.padding(horizontal = 16.dp),
            ) { Text(stringResource(R.string.wallpaper_select_all_shown)) }
            LazyColumn {
                items(shown, key = { it.uri }) { track ->
                    val checked = track.uri in selected
                    ListItem(
                        colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                        leadingContent = { Checkbox(checked = checked, onCheckedChange = null) },
                        headlineContent = { Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(trackSubtitle(track), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.clickable {
                            selected = if (checked) selected - track.uri else selected + track.uri
                        },
                    )
                }
            }
        }
    }
}

/**
 * A song, album or artist name made fit for a video search: leading track numbers, bracketed extras such as
 * "(Original Soundtrack)" or "[Remastered]", and "OST" are dropped, since they make most searches find nothing.
 */
private fun showcaseTerm(raw: String): String =
    raw.replace(Regex("""[\(\[][^\)\]]*[\)\]]"""), " ")
        .replace(Regex("""^\s*\d{1,3}\s*[-.)_]*\s+"""), "")
        .replace(Regex("""(?i)\b(original (game )?soundtrack|ost|soundtrack)\b"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()

/** Download & apply for an Internet Archive video: downloaded, then you choose which part of it to keep. */
@Composable
private fun ArchiveDownloadButton(identifier: String, onSaved: (Uri) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember(identifier) { mutableStateOf(false) }
    var saving by remember(identifier) { mutableStateOf(false) }
    var progress by remember(identifier) { mutableStateOf(0f) }
    var error by remember(identifier) { mutableStateOf<String?>(null) }
    var cutError by remember(identifier) { mutableStateOf<String?>(null) }
    var applied by remember(identifier) { mutableStateOf(false) }
    var downloaded by remember(identifier) { mutableStateOf<java.io.File?>(null) }
    var lengthMs by remember(identifier) { mutableStateOf(0L) }
    fun discard() {
        val file = downloaded
        downloaded = null
        if (file != null) scope.launch(Dispatchers.IO) { file.parentFile?.deleteRecursively() }
    }
    fun keep(range: Pair<Long, Long>?) {
        val file = downloaded ?: return
        saving = true
        cutError = null
        scope.launch {
            try {
                onSaved(com.biasnil.audioforge.data.VideoTrimmer.saveAsWallpaper(context, file, range))
                applied = true
                discard()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                cutError = (e.message ?: "The cut failed.").take(180)
            } finally {
                saving = false
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        OutlinedButton(
            enabled = !busy && downloaded == null,
            onClick = {
                busy = true
                error = null
                applied = false
                scope.launch {
                    val work = java.io.File(context.cacheDir, "archive-video-" + java.util.UUID.randomUUID())
                    try {
                        val file = com.biasnil.audioforge.data.ArchiveDownloader.download(identifier, work) { progress = it }
                        val ms = withContext(Dispatchers.IO) { com.biasnil.audioforge.data.VideoTrimmer.durationMs(file) }
                        if (ms != null && ms < 35_000L - 1_500L) {
                            withContext(Dispatchers.IO) { work.deleteRecursively() }
                            error = "That video only has ${ms / 1000} seconds of footage; a wallpaper needs at least 35."
                        } else if (ms == null) {
                            // Length unknown: keep the whole video, nothing to choose from.
                            onSaved(com.biasnil.audioforge.data.VideoTrimmer.saveAsWallpaper(context, file, null))
                            withContext(Dispatchers.IO) { work.deleteRecursively() }
                            applied = true
                        } else {
                            lengthMs = ms
                            downloaded = file
                        }
                    } catch (e: CancellationException) {
                        withContext(Dispatchers.IO + kotlinx.coroutines.NonCancellable) { work.deleteRecursively() }
                        throw e
                    } catch (e: Exception) {
                        withContext(Dispatchers.IO) { work.deleteRecursively() }
                        error = (e.message ?: "Download failed.").take(180)
                    } finally {
                        busy = false
                    }
                }
            },
        ) { Text(if (busy) "Downloading\u2026" else "Download & apply to this song") }
        if (busy) androidx.compose.material3.LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
        if (applied) Text("Applied to this song.", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
    downloaded?.let { file ->
        VideoCutDialog(
            durationMs = lengthMs,
            previewUri = Uri.fromFile(file).toString(),
            busy = saving,
            error = cutError,
            onUsePart = { from, to -> keep(from to to) },
            onUseWhole = { keep(null) },
            onCancel = { discard() },
        )
    }
}
