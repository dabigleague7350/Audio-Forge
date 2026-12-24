package com.biasnil.audioforge.linkdownload

import android.content.Context
import com.biasnil.audioforge.tags.TagFileEditor
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File

/**
 * One video or song behind a link; [playlistIndex] (1-based) when it came
 * from a playlist. [key] stays the same for this entry whatever is shown or
 * picked (a video listed twice gets two keys), for rows and selections.
 */
data class LinkEntry(
    val url: String,
    val title: String,
    val uploader: String,
    val playlistIndex: Int?,
    val key: String = url,
    /** A small picture from the listing itself, when the site gives one (nothing extra is looked up). */
    val thumbnailUrl: String? = null,
    val durationSeconds: Int? = null,
    /** Deleted or private: listed (so the numbering stays right) but can't be downloaded. */
    val unavailable: Boolean = false,
)

/** The artist and title a song is saved with, after smart title detection and any edits. */
data class SongTags(val artist: String, val title: String)

/** What's behind a link: one entry, or a playlist of several. */
data class LinkInfo(val url: String, val playlistTitle: String?, val entries: List<LinkEntry>)

/**
 * youtubedl-android (yt-dlp with its own Python, FFmpeg and QuickJS),
 * adapted from Media Downloader Toolkit's Downloader. Every call blocks:
 * run them on Dispatchers.IO. Downloads are audio only, as M4A (YouTube's
 * own AAC, not re-encoded), with the title, artist and cover inside.
 */
object YtDlp {
    private const val DOWNLOAD_ID = "download"
    private const val LIST_ID = "list"
    private const val WALLPAPER_ID = "wallpaper-video"

    @Volatile private var ready = false
    @Volatile private var updateChecked = false

    /** Unpacks Python, yt-dlp and FFmpeg the first time (a few seconds); instant afterwards. */
    @Synchronized
    fun init(context: Context) {
        if (ready) return
        YoutubeDL.getInstance().init(context.applicationContext)
        FFmpeg.getInstance().init(context.applicationContext)
        ready = true
    }

    /** Lists what's behind [url] without downloading anything (fast, even for big playlists). */
    fun list(url: String): LinkInfo {
        val request = YoutubeDLRequest(url).apply {
            addOption("--flat-playlist")
            addOption("--yes-playlist")
            // The title last: it's the only field that could hold a tab.
            addOption(
                "--print",
                "%(webpage_url,url|)s\t%(playlist_title|)s\t%(playlist_index|)s\t%(uploader,channel|)s\t%(id|)s" +
                    "\t%(thumbnails.0.url,thumbnail|)s\t%(duration|)s\t%(title|)s",
            )
        }
        val out = try {
            YoutubeDL.getInstance().execute(request, LIST_ID, null).out
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            throw IllegalStateException(cleanMessage(e.message), e)
        }
        var playlistTitle: String? = null
        val seen = HashMap<String, Int>()
        val entries = out.lines().filter { it.isNotBlank() }.map { line ->
            val parts = line.split('\t', limit = 8)
            fun part(i: Int) = parts.getOrNull(i)?.trim()?.takeIf { it.isNotEmpty() && it != "NA" }
            part(1)?.let { playlistTitle = it }
            val link = part(0).orEmpty()
            val entryUrl = if (link.startsWith("http")) link else url
            val title = part(7) ?: "?"
            // The video's id (or link), plus how many times it came before: duplicates stay apart.
            val base = part(4) ?: entryUrl
            val occurrence = seen.merge(base, 1, Int::plus)!!
            LinkEntry(
                url = entryUrl,
                title = title,
                uploader = part(3)?.removeSuffix(" - Topic").orEmpty(),
                playlistIndex = part(2)?.toIntOrNull(),
                key = if (occurrence == 1) base else "$base#$occurrence",
                thumbnailUrl = part(5)?.takeIf { it.startsWith("https://") },
                durationSeconds = part(6)?.toDoubleOrNull()?.toInt(),
                unavailable = title in UNAVAILABLE_TITLES,
            )
        }
        // A single video lists as itself, with no playlist.
        return LinkInfo(url, if (entries.size > 1) playlistTitle else null, entries)
    }

    /**
     * Downloads one video from any URL handled by yt-dlp. This is kept in the
     * GitHub flavor alongside the existing link downloader; it does not fetch
     * playlists and caps video height at 1080p to keep wallpaper files practical.
     * The caller must save the returned file and delete [workDir] afterwards.
     */
    @Synchronized
    fun downloadWallpaperVideo(
        url: String,
        workDir: File,
        /** Only this stretch of the video, in seconds from the start (null = all of it). */
        section: Pair<Int, Int>? = null,
        onProgress: (Float, String) -> Unit,
    ): File {
        val cleaned = url.trim()
        require(cleaned.length <= 2048) { "The video link is too long." }
        val parsed = android.net.Uri.parse(cleaned)
        require(parsed.scheme == "https" || parsed.scheme == "http") { "Enter an http or https video link." }
        require(!parsed.host.isNullOrBlank()) { "The video link does not contain a valid host." }

        workDir.deleteRecursively()
        workDir.mkdirs()
        val request = YoutubeDLRequest(cleaned).apply {
            addOption("--no-playlist")
            addOption("-o", "${workDir.absolutePath}/%(title).120B.%(ext)s")
            // A single ready-made file first (nothing to merge), so this works even when FFmpeg is not found.
            addOption(
                "-f",
                "b[height<=720][ext=mp4]/b[height<=720]/bv*[height<=720][ext=mp4]+ba[ext=m4a]/b[height<=1080]",
            )
            addOption("--merge-output-format", "mp4/mkv")
            addOption("--max-filesize", "350M")
            addOption("--windows-filenames")
            addOption("--no-overwrites")
            // "--download-sections" needs FFmpeg to cut the video, and failed with "ffmpeg is not installed", so the
            // whole (small, 720p at most) file is downloaded instead; [section] is kept for callers but not used.
        }
        try {
            YoutubeDL.getInstance().execute(request, WALLPAPER_ID) { percent, _, line ->
                onProgress((percent / 100f).coerceIn(0f, 1f), line)
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            throw IllegalStateException(cleanMessage(e.message), e)
        }
        val supported = setOf("mp4", "m4v", "mkv", "webm", "mov")
        val file = workDir.listFiles()
            ?.filter { it.isFile && it.length() > 0L && it.extension.lowercase() in supported }
            ?.maxByOrNull { it.lastModified() }
            ?: throw IllegalStateException("The source did not produce a supported video file.")
        return file
    }

    /** The length in seconds and a direct MP4 address for [url]; nothing is downloaded. */
    fun streamOf(url: String): Pair<Long, String> {
        val request = YoutubeDLRequest(url.trim()).apply {
            addOption("--no-playlist")
            addOption("-f", "b[height<=720][ext=mp4][protocol^=http]/b[ext=mp4][protocol^=http]")
            addOption("--print", "%(duration)s|%(url)s")
        }
        val line = try {
            YoutubeDL.getInstance().execute(request, WALLPAPER_ID) { _, _, _ -> }.out
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            throw IllegalStateException(cleanMessage(e.message), e)
        }.lines().firstOrNull { "|http" in it } ?: throw IllegalStateException("This video can't be previewed. Try another result.")
        val seconds = line.substringBefore('|').toDoubleOrNull()?.toLong()
            ?: throw IllegalStateException("This video's length is unknown (a live stream?). Try another result.")
        return seconds to line.substringAfter('|').trim()
    }

    fun cancelWallpaperVideo() {
        YoutubeDL.getInstance().destroyProcessById(WALLPAPER_ID)
    }

    /**
     * Downloads [entry] as audio into [workDir] (emptied first) and returns
     * the file. A song gets "Artist - Title" split and "(Official Video)"-
     * style extras taken out of its title. An audiobook keeps the video's
     * chapters; when [book] is a playlist's title, every part is filed under
     * it (album) with its number in the playlist (track), so the parts make
     * one book. With [tags] (smart title detection, reviewed on the page),
     * a song is saved with exactly that artist and title instead.
     */
    fun download(
        info: LinkInfo,
        entry: LinkEntry,
        audiobook: Boolean,
        book: String?,
        workDir: File,
        tags: SongTags? = null,
        onProgress: (Float, String) -> Unit,
    ): File {
        workDir.deleteRecursively()
        workDir.mkdirs()
        // A playlist item is downloaded through the playlist, so its playlist title and number are known.
        val fromPlaylist = book != null && entry.playlistIndex != null
        val request = YoutubeDLRequest(if (fromPlaylist) info.url else entry.url).apply {
            if (fromPlaylist) {
                addOption("--yes-playlist")
                addOption("--playlist-items", entry.playlistIndex.toString())
            } else {
                addOption("--no-playlist")
            }
            addOption("-o", "${workDir.absolutePath}/%(title).150B.%(ext)s")
            addOption("-f", "bestaudio[ext=m4a]/bestaudio")
            addOption("-x")
            addOption("--audio-format", "m4a")
            addOption("--embed-metadata")
            addOption("--embed-thumbnail")
            addOption("--convert-thumbnails", "jpg") // YouTube serves .webp, which players ignore as cover art
            addOption("--windows-filenames") // swaps out characters some phones reject in file names
            // Three-value options go in as plain arguments (addOption takes one value).
            addCommands(listOf("--replace-in-metadata", "uploader,channel,artist", " - Topic$", ""))
            if (audiobook) {
                addOption("--embed-chapters")
                addOption("--parse-metadata", "%(uploader,channel|)s:%(artist)s")
                addOption("--parse-metadata", "%(genre|Audiobook)s:%(genre)s")
                if (fromPlaylist) {
                    addOption("--parse-metadata", "playlist_title:%(album)s")
                    addOption("--parse-metadata", "playlist_index:%(track_number)s")
                } else {
                    addOption("--parse-metadata", "title:%(album)s")
                }
            } else if (tags == null) {
                // Smart title detection off: the cleanup this always did.
                addCommands(listOf("--replace-in-metadata", "title", EXTRAS, ""))
                // "Artist - Title" (most music uploads) -> artist and title.
                addOption("--parse-metadata", "title:(?P<artist>.+?) - (?P<title>.+)")
            }
        }
        YoutubeDL.getInstance().execute(request, DOWNLOAD_ID) { progress, _, line -> onProgress(progress / 100f, line) }
        val file = workDir.listFiles { f -> f.extension.equals("m4a", true) }?.firstOrNull()
            ?: throw IllegalStateException("Download finished but no .m4a file was produced")
        // A tag write that fails still leaves the song (with yt-dlp's own tags) rather than nothing.
        if (tags != null && !audiobook) runCatching { writeTags(file, tags) }
        return file
    }

    /** The reviewed artist and title, written into the file (what the page showed is what's saved). */
    private fun writeTags(file: File, tags: SongTags) {
        val current = TagFileEditor.read(file).values
        val edited = LinkedHashMap(current)
        if (tags.title.isNotBlank()) edited["TITLE"] = tags.title
        edited["ARTIST"] = tags.artist
        TagFileEditor.write(file, current, edited)
    }

    fun cancel() {
        YoutubeDL.getInstance().destroyProcessById(LIST_ID)
        YoutubeDL.getInstance().destroyProcessById(DOWNLOAD_ID)
    }

    /** YouTube changes often and old yt-dlp versions stop working, so a newer one is fetched once per launch. */
    fun updateOnce(context: Context) {
        if (updateChecked) return
        // Only a finished update counts: if it failed (no connection, GitHub busy) the next download tries again,
        // so yt-dlp never stays months old just because the first attempt failed.
        if (runCatching { YoutubeDL.getInstance().updateYoutubeDL(context.applicationContext) }.isSuccess) updateChecked = true
    }

    /**
     * yt-dlp writes warnings (such as "your version is older than 90 days") on the same stream as its errors.
     * Only the error says why a download failed, so that is what is shown: the last ERROR line, or, with none,
     * whatever is left once the warnings are taken out.
     */
    fun cleanMessage(raw: String?): String {
        val lines = (raw ?: "").lines().map { it.trim() }.filter { it.isNotEmpty() }
        val errors = lines.filter { it.startsWith("ERROR:") }
        val rest = lines.filterNot {
            it.startsWith("WARNING:") || it.startsWith("It is strongly recommended") || it.startsWith("Run \"yt-dlp")
        }
        val picked = (if (errors.isNotEmpty()) listOf(errors.last()) else rest).joinToString(" ")
            .removePrefix("ERROR:").replace(Regex("^\\[[^]]+] "), "").trim()
        val outdated = lines.any { it.contains("older than") }
        val base = picked.ifEmpty { "The video could not be downloaded." }
        return if (outdated) "$base (yt-dlp is out of date; it updates itself when the phone is online, then try again.)" else base
    }

    /** "2026.10.21"; null until yt-dlp has been unpacked (the first look-up). */
    fun version(context: Context): String? =
        runCatching { YoutubeDL.getInstance().versionName(context) }.getOrNull()?.removePrefix("yt-dlp")?.trim()?.ifEmpty { null }

    /** What yt-dlp lists for playlist entries that are gone. */
    private val UNAVAILABLE_TITLES = setOf("[Deleted video]", "[Private video]", "[Unavailable video]")

    /** "(Official Video)", "[Lyrics]", "【MV】" and the like, with the space before them. */
    private const val EXTRAS =
        """\s*[(\[【](?:[^)\]】]*?)(?i:official|lyric|video|audio|visuali[sz]er|mv|hd|4k|explicit)(?:[^)\]】]*)[)\]】]"""
}
