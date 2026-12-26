package com.biasnil.audioforge.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/** Settings -> Library -> Find missing covers, while it runs. */
data class CoverSearchProgress(val done: Int, val total: Int, val found: Int)

/**
 * Looks up missing tags and covers (see MetadataLookup.kt): Apple's iTunes
 * Search first, Deezer if Apple has nothing. Covers found (for a whole
 * album, or for one song when it has no real album) are saved in
 * files/covers/ and shown in place of the missing art (the music files
 * themselves aren't changed); [CoverArtLoader] reads them.
 */
class MetadataRepository(
    context: Context,
    private val coverArt: CoverArtLoader,
    private val scope: CoroutineScope,
) {
    private val coversDir = File(context.filesDir, COVERS_DIR)
    private var coverJob: Job? = null
    private val _coverProgress = MutableStateFlow<CoverSearchProgress?>(null)
    /** Null when no search is running. */
    val coverProgress: StateFlow<CoverSearchProgress?> = _coverProgress.asStateFlow()

    /**
     * What Apple or Deezer know about this song (title and artist are sent);
     * null if neither has a safe match. Throws IOException if neither could
     * be reached.
     */
    suspend fun findSong(title: String, artist: String): FoundInfo? = withContext(Dispatchers.IO) {
        var reached = false
        val searches = ArrayList<() -> FoundInfo?>()
        if (useApple) {
            searches += { bestSongMatch(parseItunesResults(fetch(itunesSongSearchUrl(title, artist))), title, artist) }
            // The artist tag may be spelled differently there: try the title alone, the artist still has to match.
            if (artist.isNotBlank()) searches += { bestSongMatch(parseItunesResults(fetch(itunesSongSearchUrl(title, ""))), title, artist) }
        }
        if (useDeezer) searches += { bestSongMatch(parseDeezerResults(fetch(deezerSongSearchUrl(title, artist))), title, artist) }
        if (useMusicBrainz) searches += { bestSongMatch(parseMusicBrainzResults(fetch(musicBrainzSongSearchUrl(title, artist))), title, artist) }
        if (useAudioDb) searches += { bestSongMatch(parseAudioDbResults(fetchAudioDb(audioDbSongSearchUrl(title, artist))), title, artist) }
        if (searches.isEmpty()) return@withContext null
        for (search in searches) {
            try {
                val found = search()
                reached = true
                if (found != null) return@withContext withGenre(found, title, artist)
            } catch (e: Exception) {
                Log.w(TAG, "Lookup failed", e)
            }
        }
        if (!reached) throw IOException("No lookup service could be reached")
        null
    }

    /**
     * Search the enabled catalogues and return real matches for the in-app "Find this song" tool.
     * Each provider is queried independently: one unavailable service does not hide another service's results.
     */
    /**
     * Asks the catalogues for a song, and when a strict search finds nothing (game soundtracks, "(Mega Drive Version)",
     * "01 - " numbering, files named after the game) keeps trying looser ones: the cleaned-up title with the artist,
     * then with the album, then the title alone. The first search that finds anything wins.
     */
    suspend fun searchSongs(title: String, artist: String, album: String = ""): List<FoundInfo> {
        val cleaned = cleanSongTitle(title)
        val tries = LinkedHashSet<Pair<String, String>>()
        tries += title to artist
        tries += cleaned to artist
        if (album.isNotBlank() && !album.equals(title, ignoreCase = true)) tries += "$cleaned $album" to ""
        tries += cleaned to ""
        var reachedAny = false
        var failure: IOException? = null
        for ((t, a) in tries) {
            if (t.isBlank()) continue
            try {
                val found = searchSongsOnce(t, a)
                reachedAny = true
                if (found.isNotEmpty()) return found
            } catch (e: IOException) {
                failure = e
            }
        }
        if (!reachedAny && failure != null) throw failure
        return emptyList()
    }

    /**
     * Which streaming services MusicBrainz has links to for this song (Spotify, Amazon Music,
     * SoundCloud and so on). Empty when it doesn't know, or when the artist is unknown.
     */
    suspend fun listedOn(title: String, artist: String): List<String> = withContext(Dispatchers.IO) {
        if (!useMusicBrainz || artist.isBlank()) return@withContext emptyList<String>()
        val name = cleanSongTitle(title)
        // MusicBrainz allows one request a second, and the catalogue search has only just asked.
        delay(1_100)
        val recordings = parseMusicBrainzResults(fetch(musicBrainzSongSearchUrl(name, artist)))
        val id = bestSongMatch(recordings, name, artist)?.resourceUrl?.substringAfterLast('/')
            ?: return@withContext emptyList<String>()
        delay(1_100)
        coroutineContext.ensureActive()
        parseListedServices(fetch("https://musicbrainz.org/ws/2/release?recording=$id&inc=url-rels&limit=100&fmt=json"))
    }

    /** "01 - Marble Zone (Mega Drive Version) [Remastered]" -> "Marble Zone". */
    private fun cleanSongTitle(raw: String): String = raw
        .replace(TRACK_PREFIX_REGEX, "")
        .replace(BRACKETED_REGEX, "")
        .replace(MULTI_SPACE_REGEX, " ")
        .trim()
        .ifBlank { raw.trim() }

    private suspend fun fetchProvider(label: String, block: () -> List<FoundInfo>): List<FoundInfo>? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "$label song search failed", e)
        null
    }

    private suspend fun searchSongsOnce(title: String, artist: String): List<FoundInfo> = withContext(Dispatchers.IO) {
        val batches = coroutineScope {
            val apple = if (useApple) async { fetchProvider("Apple") { parseItunesResults(fetch(itunesSongSearchUrl(title, artist))) } } else null
            val deezer = if (useDeezer) async { fetchProvider("Deezer") { parseDeezerResults(fetch(deezerSongSearchUrl(title, artist))) } } else null
            val brainz = if (useMusicBrainz) async { fetchProvider("MusicBrainz") { parseMusicBrainzResults(fetch(musicBrainzSongSearchUrl(title, artist))) } } else null
            val audioDb = if (useAudioDb) async { fetchProvider("TheAudioDB") { parseAudioDbResults(fetchAudioDb(audioDbSongSearchUrl(title, artist))) } } else null
            listOfNotNull(apple?.await(), deezer?.await(), brainz?.await(), audioDb?.await())
        }
        if (batches.isEmpty()) throw IOException("Music catalogues could not be reached. Check your connection and enabled services.")
        val results = LinkedHashMap<String, FoundInfo>()
        for (items in batches) {
            for (item in items) {
                if (item.title.isBlank()) continue
                val key = listOf(normalizeName(item.title), normalizeName(item.artist), normalizeName(item.album)).joinToString("|")
                if (key !in results) results[key] = item
            }
        }
        rankSongMatches(results.values.toList(), title, artist).take(24)
    }

    /** Whether each music service answers right now, as (name, reachable) in the order they are asked. */
    suspend fun pingServices(): List<Pair<String, Boolean>> = withContext(Dispatchers.IO) {
        listOf(
            "Apple Music" to runCatching { fetch(itunesSongSearchUrl("Yesterday", "The Beatles")) }.isSuccess,
            "Deezer" to runCatching { fetch(deezerSongSearchUrl("Yesterday", "The Beatles")) }.isSuccess,
            "MusicBrainz" to runCatching { fetch(musicBrainzSongSearchUrl("Yesterday", "The Beatles")) }.isSuccess,
            // Any answer from the server counts as reached: its free key is throttled (HTTP 429) and may say 404
            // for a song it doesn't know, which is not the same as being offline.
            "TheAudioDB" to runCatching { fetchAudioDb(audioDbSongSearchUrl("Yesterday", "The Beatles")) }
                .let { it.isSuccess || it.exceptionOrNull()?.message?.startsWith("HTTP ") == true },
        )
    }

    /**
     * A match with no genre (Deezer's and TheAudioDB's songs often have none) is given one from the other genre
     * sources: the genre of its album on Deezer, then TheAudioDB, then MusicBrainz's most voted tag. Anything
     * that fails is skipped; the match comes back unchanged when no source knows a genre.
     */
    private fun withGenre(found: FoundInfo, title: String, artist: String): FoundInfo {
        if (found.genre.isNotBlank()) return found
        val name = found.title.ifBlank { title }
        val by = found.artist.ifBlank { artist }
        val sources = ArrayList<() -> String>()
        if (useDeezer && found.albumId.isNotBlank()) sources += { parseDeezerAlbumGenre(fetch(deezerAlbumUrl(found.albumId))) }
        if (useAudioDb && found.source != "TheAudioDB") sources += { bestSongMatch(parseAudioDbResults(fetchAudioDb(audioDbSongSearchUrl(name, by))), name, by)?.genre.orEmpty() }
        if (useMusicBrainz && found.source != "MusicBrainz") sources += { bestSongMatch(parseMusicBrainzResults(fetch(musicBrainzSongSearchUrl(name, by))), name, by)?.genre.orEmpty() }
        for (source in sources) {
            val genre = runCatching { source() }.getOrDefault("")
            if (genre.isNotBlank()) return found.copy(genre = genre)
        }
        return found
    }

    /** A song's cover from Apple, else Deezer (title and artist are sent). */
    private fun findSongCover(title: String, artist: String): String? {
        val search = songSearchTitle(title, artist)
        if (useApple) {
            val apple = runCatching { bestSongMatch(parseItunesResults(fetch(itunesSongSearchUrl(search, artist))), search, artist) }
            apple.getOrNull()?.coverUrl?.let { return it }
        }
        if (!useDeezer) return if (useMusicBrainz) findBrainzCover(search, artist) else null
        val deezer = runCatching { bestSongMatch(parseDeezerResults(fetch(deezerSongSearchUrl(search, artist))), search, artist) }
        deezer.getOrNull()?.coverUrl?.let { return it }
        if (!useMusicBrainz) return null
        val brainz = runCatching { bestSongMatch(parseMusicBrainzResults(fetch(musicBrainzSongSearchUrl(search, artist))), search, artist) }
        return brainz.getOrNull()?.coverUrl
    }

    /** An album's cover from Apple, else Deezer (album name and artist are sent). */
    private fun findAlbumCover(album: String, artist: String): String? {
        if (useApple) {
            val apple = runCatching { bestAlbumMatch(parseItunesResults(fetch(itunesAlbumSearchUrl(album, artist))), album, artist) }
            apple.getOrNull()?.coverUrl?.let { return it }
        }
        if (!useDeezer) return null
        val deezer = runCatching { bestAlbumMatch(parseDeezerResults(fetch(deezerAlbumSearchUrl(album, artist))), album, artist) }
        return deezer.getOrNull()?.coverUrl
    }

    private fun findBrainzCover(title: String, artist: String): String? =
        runCatching { bestSongMatch(parseMusicBrainzResults(fetch(musicBrainzSongSearchUrl(title, artist))), title, artist) }.getOrNull()?.coverUrl

    suspend fun downloadImage(url: String): ByteArray = withContext(Dispatchers.IO) { PodcastRepository.get(url) { it.readBytes() } }

    /**
     * Goes through [tracks]' albums (by album and artist; a song without a
     * real album on its own) and, for each one with no cover at all, looks
     * one up and saves it. One search every few seconds, to stay within
     * what the free services allow.
     */
    fun findMissingCovers(tracks: List<Track>) {
        if (coverJob?.isActive == true) return
        val albums = tracks.filter { !it.isRadio && (it.album.isNotBlank() || it.title.isNotBlank()) }
            .groupBy { foundCoverKey(it) }
            .values.toList()
        coverJob = scope.launch {
            var found = 0
            _coverProgress.value = CoverSearchProgress(0, albums.size, 0)
            for ((index, songs) in albums.withIndex()) {
                if (!isActive) break
                val first = songs.first()
                // Cover already there (embedded, folder image or an earlier find)?
                if (coverArt.load(first, CHECK_SIZE_PX) == null) {
                    val url = withContext(Dispatchers.IO) {
                        if (hasRealAlbum(first)) findAlbumCover(first.album, first.artist) else findSongCover(first.title, first.artist)
                    }
                    if (url != null && save(first, url)) {
                        found++
                        songs.forEach { coverArt.invalidate(it) }
                    }
                    delay(REQUEST_SPACING_MS)
                }
                _coverProgress.value = CoverSearchProgress(index + 1, albums.size, found)
            }
            _coverProgress.value = null
        }
    }

    fun stopFindingCovers() {
        coverJob?.cancel()
        _coverProgress.value = null
    }

    private suspend fun save(track: Track, url: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val bytes = PodcastRepository.get(url) { it.readBytes() }
            coversDir.mkdirs()
            val file = coverFile(coversDir, track)
            writeAtomically(file, bytes)
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't save the cover for ${track.album}", e)
            false
        }
    }

    private fun fetch(url: String): String = PodcastRepository.get(url) { it.bufferedReader().readText() }

    /** TheAudioDB turns some app user agents away; if the first try fails, it is asked again as a browser would. */
    private fun fetchAudioDb(url: String): String = try {
        fetch(url)
    } catch (e: IOException) {
        PodcastRepository.get(url, userAgent = "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36") {
            it.bufferedReader().readText()
        }
    }

    companion object {
        private const val TAG = "MetadataRepository"
        /** Settings -> Library -> Music services: which services are asked (set from the saved settings). */
        @Volatile var useApple: Boolean = true
        @Volatile var useDeezer: Boolean = true
        @Volatile var useMusicBrainz: Boolean = true
        @Volatile var useAudioDb: Boolean = true
        const val COVERS_DIR = "covers"
        /** Apple asks for about 20 searches a minute at most. */
        private const val REQUEST_SPACING_MS = 3_000L
        private const val CHECK_SIZE_PX = 64
        private val TRACK_PREFIX_REGEX = Regex("^\\s*\\d{1,3}\\s*[-.)_:]*\\s+")
        private val BRACKETED_REGEX = Regex("\\s*[(\\[][^)\\]]*[)\\]]")
        private val MULTI_SPACE_REGEX = Regex("\\s+")

        /** Where a found cover for [track] (or its album) is kept (it may not exist). */
        fun coverFile(dir: File, track: Track): File {
            val digest = MessageDigest.getInstance("SHA-1").digest(foundCoverKey(track).toByteArray())
            return File(dir, digest.joinToString("") { "%02x".format(it) } + ".jpg")
        }
    }
}
