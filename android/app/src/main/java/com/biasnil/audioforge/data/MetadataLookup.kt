package com.biasnil.audioforge.data

import org.json.JSONObject
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Locale

// Missing tags and covers from two free services that need no account or key:
// Apple's iTunes Search API first, Deezer's public API, then MusicBrainz (with the Cover Art Archive).
// What's sent: the song's title and artist, or the album's name and artist.
// Plain Kotlin, tested on the JVM; MetadataRepository does the requests.

/** What a service knows about a song or album; empty / 0 = it didn't say. */
data class FoundInfo(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val albumArtist: String = "",
    val year: Int = 0,
    val genre: String = "",
    val trackNumber: Int = 0,
    /** A large version of the cover (600 px or more), if there is one. */
    val coverUrl: String? = null,
    /** "Apple", "Deezer" or "MusicBrainz", shown next to what was found. */
    val source: String = "",
    /** Service-specific result page. Opened inside Track Fusion, never by launching another app. */
    val resourceUrl: String? = null,
    /** The service's own id for the song's album, when its song results carry one (Deezer: used to ask for the genre). */
    val albumId: String = "",
)

fun itunesSongSearchUrl(title: String, artist: String): String =
    "https://itunes.apple.com/search?media=music&entity=song&limit=15&term=" + encode("$artist $title")

fun itunesAlbumSearchUrl(album: String, artist: String): String =
    "https://itunes.apple.com/search?media=music&entity=album&limit=15&term=" + encode("$artist $album")

fun deezerSongSearchUrl(title: String, artist: String): String =
    "https://api.deezer.com/search?limit=15&q=" + encode(if (artist.isBlank()) title else "artist:\"$artist\" track:\"$title\"")

fun deezerAlbumSearchUrl(album: String, artist: String): String =
    "https://api.deezer.com/search/album?limit=15&q=" + encode(if (artist.isBlank()) album else "artist:\"$artist\" album:\"$album\"")

/** MusicBrainz asks for a real User-Agent (the app sends its own) and no more than about one search a second. */
fun musicBrainzSongSearchUrl(title: String, artist: String): String {
    val t = title.replace("\"", " ").trim()
    val a = artist.replace("\"", " ").trim()
    val query = if (a.isBlank()) "recording:\"$t\"" else "recording:\"$t\" AND artist:\"$a\""
    return "https://musicbrainz.org/ws/2/recording?fmt=json&limit=10&query=" + encode(query)
}

/** MusicBrainz recordings: title, artist, the first release (album, year) and its cover from the Cover Art Archive. */
fun parseMusicBrainzResults(json: String): List<FoundInfo> {
    val recordings = JSONObject(json).optJSONArray("recordings") ?: return emptyList()
    return (0 until recordings.length()).mapNotNull { i ->
        val obj = recordings.optJSONObject(i) ?: return@mapNotNull null
        val credit = obj.optJSONArray("artist-credit")
        val artist = if (credit != null && credit.length() > 0) credit.optJSONObject(0)?.optString("name").orEmpty() else ""
        val release = obj.optJSONArray("releases")?.optJSONObject(0)
        val date = release?.optString("date").orEmpty().ifEmpty { obj.optString("first-release-date") }
        val releaseId = release?.optString("id").orEmpty()
        FoundInfo(
            title = obj.optString("title"),
            artist = artist,
            album = release?.optString("title").orEmpty(),
            year = date.take(4).toIntOrNull() ?: 0,
            // Community tags are the closest MusicBrainz has to a genre: the most voted one is offered.
            genre = topTag(obj.optJSONArray("tags")),
            coverUrl = if (releaseId.isNotEmpty()) "https://coverartarchive.org/release/$releaseId/front-500" else null,
            source = "MusicBrainz",
            resourceUrl = if (obj.optString("id").isNotEmpty()) "https://musicbrainz.org/recording/${obj.optString("id")}" else null,
        )
    }
}

private fun encode(text: String) = URLEncoder.encode(text.trim(), "UTF-8")

/** The most voted tag of a MusicBrainz result ("rock", "synth-pop"), written with a capital; "" when it has none. */
private fun topTag(tags: org.json.JSONArray?): String {
    if (tags == null) return ""
    var best = ""
    var bestCount = Int.MIN_VALUE
    for (i in 0 until tags.length()) {
        val tag = tags.optJSONObject(i) ?: continue
        val name = tag.optString("name").trim()
        val count = tag.optInt("count", 0)
        if (name.isNotEmpty() && count > bestCount) {
            best = name
            bestCount = count
        }
    }
    return best.replaceFirstChar { it.titlecase(Locale.ROOT) }
}

/** TheAudioDB's free search (the public test key "2": no account, a modest number of searches a minute). */
fun audioDbSongSearchUrl(title: String, artist: String): String =
    "https://www.theaudiodb.com/api/v1/json/2/searchtrack.php?s=" + encode(artist) + "&t=" + encode(title)

/** TheAudioDB tracks: title, artist, album, genre (or its style when no genre is given) and track number. */
fun parseAudioDbResults(json: String): List<FoundInfo> {
    val tracks = JSONObject(json).optJSONArray("track") ?: return emptyList()
    return (0 until tracks.length()).mapNotNull { i ->
        val obj = tracks.optJSONObject(i) ?: return@mapNotNull null
        FoundInfo(
            title = obj.optString("strTrack"),
            artist = obj.optString("strArtist"),
            album = obj.optString("strAlbum"),
            genre = obj.optString("strGenre").takeIf { it.isNotBlank() && it != "null" }
                ?: obj.optString("strStyle").takeIf { it.isNotBlank() && it != "null" }.orEmpty(),
            trackNumber = obj.optString("intTrackNumber").toIntOrNull() ?: 0,
            source = "TheAudioDB",
        )
    }
}

/** Deezer's album page lists the album's genres; the first one. */
fun deezerAlbumUrl(albumId: String): String = "https://api.deezer.com/album/" + encode(albumId)

fun parseDeezerAlbumGenre(json: String): String =
    JSONObject(json).optJSONObject("genres")?.optJSONArray("data")?.optJSONObject(0)?.optString("name").orEmpty()

/** iTunes song (or album) results. Covers come at 100 px; the same URL serves 600 px. */
fun parseItunesResults(json: String): List<FoundInfo> {
    val results = JSONObject(json).optJSONArray("results") ?: return emptyList()
    return (0 until results.length()).mapNotNull { i ->
        val obj = results.optJSONObject(i) ?: return@mapNotNull null
        FoundInfo(
            title = obj.optString("trackName"),
            artist = obj.optString("artistName"),
            album = obj.optString("collectionName"),
            albumArtist = obj.optString("collectionArtistName").ifEmpty {
                if (obj.optString("wrapperType") == "collection") obj.optString("artistName") else ""
            },
            year = obj.optString("releaseDate").take(4).toIntOrNull() ?: 0,
            genre = obj.optString("primaryGenreName"),
            trackNumber = obj.optInt("trackNumber", 0),
            coverUrl = obj.optString("artworkUrl100").ifEmpty { null }?.replace("100x100bb", "600x600bb"),
            source = "Apple",
            resourceUrl = obj.optString("trackViewUrl").ifEmpty { null },
        )
    }
}

/** Deezer track results (no year, genre or track number in a search) or album results. */
fun parseDeezerResults(json: String): List<FoundInfo> {
    val data = JSONObject(json).optJSONArray("data") ?: return emptyList()
    return (0 until data.length()).mapNotNull { i ->
        val obj = data.optJSONObject(i) ?: return@mapNotNull null
        val artist = obj.optJSONObject("artist")?.optString("name").orEmpty()
        val albumObj = obj.optJSONObject("album")
        if (albumObj != null) {
            FoundInfo(
                title = obj.optString("title"),
                artist = artist,
                album = albumObj.optString("title"),
                coverUrl = albumObj.optString("cover_xl").ifEmpty { albumObj.optString("cover_big") }.ifEmpty { null },
                source = "Deezer",
                resourceUrl = obj.optString("link").ifEmpty { null },
                albumId = albumObj.optString("id"),
            )
        } else {
            FoundInfo(
                album = obj.optString("title"),
                artist = artist,
                albumArtist = artist,
                coverUrl = obj.optString("cover_xl").ifEmpty { obj.optString("cover_big") }.ifEmpty { null },
                source = "Deezer",
            )
        }
    }
}

/**
 * For comparing names: lower case, no accents, no "(feat. ...)" /
 * "[Remastered]" / " - Remastered 2011" extras, punctuation as spaces.
 */
fun normalizeName(text: String): String {
    var s = Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
    s = s.lowercase(Locale.ROOT)
    s = s.replace(Regex("[(\\[][^)\\]]*[)\\]]"), " ")
    s = s.replace(Regex("\\s[-–]\\s.*(remaster|version|edit|mix|live|mono|stereo).*$"), " ")
    s = s.replace("&", " and ")
    s = s.replace(Regex("['’`]"), "") // "Don't" = "Dont"
    s = s.replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
    return s
}

private fun nameScore(found: String, wanted: String): Int {
    val a = normalizeName(found)
    val b = normalizeName(wanted)
    if (a.isEmpty() || b.isEmpty()) return 0
    return when {
        a == b -> 3
        a.startsWith(b) || b.startsWith(a) -> 2
        a.contains(b) || b.contains(a) -> 1
        else -> if (sharedWords(a, b)) 1 else 0
    }
}

/** Mostly the same words in another order or with one extra: "love me tender elvis" / "elvis love me tender". */
private fun sharedWords(a: String, b: String): Boolean {
    val x = a.split(' ').filter { it.isNotEmpty() }.toSet()
    val y = b.split(' ').filter { it.isNotEmpty() }.toSet()
    if (x.isEmpty() || y.isEmpty()) return false
    val common = x.intersect(y).size
    return common >= 2 && common.toFloat() / minOf(x.size, y.size) >= 0.6f
}

/**
 * The result that is really this song: the title must match, and the
 * artist too when we know it. The closest match wins; ties keep the
 * service's own order. Null = none is a safe match.
 */
fun bestSongMatch(results: List<FoundInfo>, title: String, artist: String): FoundInfo? =
    results.mapNotNull { found ->
        val titleScore = nameScore(found.title, title)
        val artistScore = if (artist.isBlank()) 1 else nameScore(found.artist, artist)
        if (titleScore == 0 || artistScore == 0) null else found to titleScore * 2 + artistScore
    }.maxByOrNull { it.second }?.first

/**
 * Search-page ranking: discard unrelated titles, then put the requested artist first.
 * Other artists remain visible as possible covers or alternate recordings, but never outrank
 * a close title + artist match merely because their provider returned them earlier.
 */
fun rankSongMatches(results: List<FoundInfo>, title: String, artist: String): List<FoundInfo> =
    results.mapIndexedNotNull { index, found ->
        val titleScore = nameScore(found.title, title)
        if (titleScore == 0) return@mapIndexedNotNull null
        val artistScore = if (artist.isBlank()) 1 else nameScore(found.artist, artist)
        val rank = titleScore * 10 + artistScore * 12
        Triple(found, rank, index)
    }.sortedWith(compareByDescending<Triple<FoundInfo, Int, Int>> { it.second }.thenBy { it.third })
        .map { it.first }

/**
 * What Find missing info searches with. [title] / [artist] are the tags
 * cleaned up -- "NSYNC - Bye Bye Bye (Lyrics)" by the channel "7clouds"
 * becomes Bye Bye Bye by NSYNC -- or the tags as they were when cleaning
 * isn't clearly right ([cleaned] false). [searches] are (title, artist)
 * pairs to try in order: the best guess, the same without any bracketed
 * extras, and the other reading.
 */
data class LookupNames(
    val title: String,
    val artist: String,
    val cleaned: Boolean,
    val searches: List<Pair<String, String>>,
)

private val BRACKETED = Regex("""\s*[(\[{（【「『][^)\]}）】」』]*[)\]}）】」』]""")
/** " - Remastered 2011" is version information, not a title after an artist. */
private val VERSION_WORDS = Regex("""(?i)\b(remaster\w*|version|edit|mix|live|mono|stereo|demo|acoustic|instrumental|bonus)\b""")

fun lookupNames(title: String, artist: String, rules: TitleRules): LookupNames {
    val typedTitle = title.trim()
    val typedArtist = artist.trim()
    val suggestion = TitleCleaner.suggest(typedTitle, typedArtist, rules.copy(enabled = true))
    // Split into a different artist (not just extras taken out of the title).
    val split = normalizeName(suggestion.artist) != normalizeName(typedArtist)
    // A tagged song's title isn't taken apart on a guess: only when the artist field is
    // empty, or the name was clearly a video's ("(Lyrics)" came out), and the part
    // left as the title isn't version information.
    val trusted = suggestion.changed && suggestion.title.isNotBlank() && !VERSION_WORDS.containsMatchIn(suggestion.title.replace(BRACKETED, "")) &&
        (!split || typedArtist.isEmpty() || suggestion.removed.isNotEmpty())
    val best = if (trusted) suggestion.title to suggestion.artist else typedTitle to typedArtist
    val other = if (trusted) typedTitle to typedArtist else suggestion.title to suggestion.artist
    val searches = listOf(best, best.first.replace(BRACKETED, "").trim() to best.second, other)
        .filter { it.first.isNotBlank() }
        .distinctBy { (it.first + "|" + it.second).lowercase(Locale.ROOT) }
    return LookupNames(best.first, best.second, trusted, searches)
}

/** Like [bestSongMatch], for an album by name (and artist when known), with a cover. */
fun bestAlbumMatch(results: List<FoundInfo>, album: String, artist: String): FoundInfo? =
    results.filter { it.coverUrl != null }.mapNotNull { found ->
        val albumScore = nameScore(found.album, album)
        val artistScore = if (artist.isBlank()) 1 else maxOf(nameScore(found.artist, artist), nameScore(found.albumArtist, artist))
        if (albumScore == 0 || artistScore == 0) null else found to albumScore * 2 + artistScore
    }.maxByOrNull { it.second }?.first

/**
 * Tag-editor fields (jaudiotagger key -> value) with the empty ones among
 * ALBUM, ALBUM_ARTIST, YEAR, GENRE and TRACK filled from [found]; fields
 * that already have a value are never changed. Returns which keys it filled.
 */
fun fillEmptyFields(fields: List<Pair<String, String>>, found: FoundInfo): Pair<List<Pair<String, String>>, Set<String>> {
    val offered = mapOf(
        "ALBUM" to found.album,
        "ALBUM_ARTIST" to found.albumArtist,
        "YEAR" to if (found.year > 0) found.year.toString() else "",
        "GENRE" to found.genre,
        "TRACK" to if (found.trackNumber > 0) found.trackNumber.toString() else "",
    ).filterValues { it.isNotBlank() }
    val filled = HashSet<String>()
    val updated = fields.map { (key, value) ->
        val new = offered[key]
        if (value.isBlank() && new != null) {
            filled += key
            key to new
        } else key to value
    }
    return updated to filled
}

/** "album|artist", normalized: the key a found cover is saved under (see MetadataRepository). */
fun albumCoverKey(album: String, artist: String): String = normalizeName(album) + "|" + normalizeName(artist)

/**
 * Whether [track]'s album name is a real tag. Android names an untagged
 * song's album after its folder ("Music"), which isn't an album to look up.
 */
fun hasRealAlbum(track: Track): Boolean {
    val album = normalizeName(track.album)
    if (album.isEmpty() || album == "unknown") return false
    val folder = track.folderKey.substringAfter('|').trimEnd('/').substringAfterLast('/')
    return album != normalizeName(folder)
}

/**
 * The key a found cover for [track] is saved under: its album's
 * ([albumCoverKey]), or the song's own when it has no real album.
 */
fun foundCoverKey(track: Track): String =
    if (hasRealAlbum(track)) albumCoverKey(track.album, track.artist)
    else "song|" + normalizeName(track.title) + "|" + normalizeName(track.artist)

/**
 * A downloaded song's title as a search term: no "[Official Music Video]"-
 * style extras, and no "Artist - " in front when that's the song's artist.
 */
fun songSearchTitle(title: String, artist: String): String {
    var s = title.replace(Regex("[(\\[【][^)\\]】]*[)\\]】]"), " ").replace(Regex("\\s+"), " ").trim()
    val dash = s.indexOf(" - ")
    if (dash > 0 && artist.isNotBlank() && normalizeName(s.substring(0, dash)) == normalizeName(artist)) {
        s = s.substring(dash + 3).trim()
    }
    return s.ifEmpty { title }
}

private val SERVICE_ORDER =
    listOf("Spotify", "Apple Music", "YouTube Music", "Amazon Music", "Deezer", "SoundCloud", "Bandcamp", "TIDAL")

/** The streaming services linked from MusicBrainz releases (a browse reply asked with inc=url-rels). */
fun parseListedServices(json: String): List<String> {
    val releases = JSONObject(json).optJSONArray("releases") ?: return emptyList()
    val found = HashSet<String>()
    for (i in 0 until releases.length()) {
        val links = releases.optJSONObject(i)?.optJSONArray("relations") ?: continue
        for (j in 0 until links.length()) {
            val link = links.optJSONObject(j)?.optJSONObject("url")?.optString("resource").orEmpty()
            serviceOfLink(link)?.let { found.add(it) }
        }
    }
    return SERVICE_ORDER.filter { it in found }
}

private fun serviceOfLink(link: String): String? {
    val host = link.substringAfter("://").substringBefore('/').lowercase()
    return when {
        host == "open.spotify.com" -> "Spotify"
        host == "music.apple.com" -> "Apple Music"
        host == "music.youtube.com" -> "YouTube Music"
        host.startsWith("music.amazon.") -> "Amazon Music"
        host == "deezer.com" || host.endsWith(".deezer.com") -> "Deezer"
        host == "soundcloud.com" -> "SoundCloud"
        host.endsWith(".bandcamp.com") -> "Bandcamp"
        host == "tidal.com" || host.endsWith(".tidal.com") -> "TIDAL"
        else -> null
    }
}
