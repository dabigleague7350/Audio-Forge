package com.biasnil.audioforge.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** One public video search result used by the in-app wallpaper/showcase finder. */
data class ShowcaseVideo(
    val videoId: String,
    val title: String,
    val channel: String,
    val thumbnailUrl: String?,
    val duration: String,
    /** Where the result came from: [SOURCE_YOUTUBE] (YouTube or a Piped mirror) or [SOURCE_ARCHIVE] (Internet Archive). */
    val source: String = SOURCE_YOUTUBE,
) {
    val isArchive: Boolean get() = source == SOURCE_ARCHIVE
    /** The length in seconds, read from "m:ss" or "h:mm:ss"; null when the result had no length. */
    val seconds: Int? get() {
        val parts = duration.split(':').map { it.trim().toIntOrNull() ?: return null }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> null
        }
    }
    val watchUrl: String get() = if (isArchive) "https://archive.org/details/$videoId" else "https://www.youtube.com/watch?v=$videoId"
    val embedUrl: String get() = if (isArchive) "https://archive.org/embed/$videoId" else "https://www.youtube.com/embed/$videoId?autoplay=1&playsinline=1"

    companion object {
        const val SOURCE_YOUTUBE = "youtube"
        const val SOURCE_ARCHIVE = "archive"
    }
}

/**
 * No-key search across YouTube and Internet Archive. Results are parsed and displayed inside Track Fusion;
 * tapping Preview uses the app's own WebView overlay, not an external browser or YouTube app.
 */
object ShowcaseSearchRepository {
    /**
     * Searches YouTube and Internet Archive together. Results are balanced so Archive stays visible even when
     * YouTube works; the Piped and Invidious mirrors are used only to fill gaps when the primary sources return
     * too few matches.
     */
    suspend fun search(query: String, limit: Int = 20): List<ShowcaseVideo> = coroutineScope {
        val clean = query.trim()
        require(clean.isNotEmpty()) { "Enter a song or level to search for." }
        val wanted = limit.coerceIn(1, 20)
        val fetchLimit = maxOf(wanted, 15)
        val youtubeJob = async {
            try { Result.success(searchYoutube(clean, 20)) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { Result.failure(e) }
        }
        val archiveJob = async {
            try { Result.success(searchArchive(clean, fetchLimit)) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { Result.failure(e) }
        }
        val youtubeResult = youtubeJob.await()
        val archiveResult = archiveJob.await()
        val failures = ArrayList<Throwable>(2)
        val youtubeRaw = youtubeResult.getOrElse { failures += it; emptyList() }
        val archiveRaw = archiveResult.getOrElse { failures += it; emptyList() }
        val youtubeRanked = (rankForQuery(clean, youtubeRaw, 20) + youtubeRaw).distinctBy { it.videoId }
        val archiveRanked = (rankForQuery(clean, archiveRaw, 20) + archiveRaw).distinctBy { it.videoId }
        val results = LinkedHashMap<String, ShowcaseVideo>()
        fun addAll(items: List<ShowcaseVideo>) {
            for (item in items) {
                if (results.size >= wanted) break
                results.putIfAbsent("${item.source}:${item.videoId}", item)
            }
        }

        // Keep the results visually mixed: about half from each main source when both have matches.
        val youtubeShare = (wanted + 1) / 2
        addAll(youtubeRanked.take(youtubeShare))
        addAll(archiveRanked)
        addAll(youtubeRanked)

        // Mirrors are fallback sources for YouTube; source + ID dedupes the same video across mirrors.
        for (host in PIPED_HOSTS) {
            if (results.size >= wanted) break
            try {
                addAll(rankForQuery(clean, searchPiped(host, clean, fetchLimit), wanted))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                failures += e
            }
        }
        for (host in INVIDIOUS_HOSTS) {
            if (results.size >= wanted) break
            try {
                addAll(rankForQuery(clean, searchInvidious(host, clean, fetchLimit), wanted))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                failures += e
            }
        }
        if (results.isEmpty() && failures.isNotEmpty()) {
            throw IOException("Video search is unreachable right now (${failures.first().message}). Check the connection and try again.")
        }
        results.values.take(wanted)
    }

    /** Prefer titles that contain the searched game/song words; drop obvious unrelated results. */
    private fun rankForQuery(query: String, results: List<ShowcaseVideo>, limit: Int): List<ShowcaseVideo> {
        val ignored = setOf("gameplay", "playthrough", "video", "videos", "full", "official", "music", "soundtrack", "ost", "trailer", "hd", "4k", "the", "and")
        val wanted = query.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .split(Regex("\\s+" )).filter { it.length > 1 && it !in ignored }.toSet()
        if (wanted.isEmpty()) return results.take(limit.coerceIn(1, 20))
        return results.mapIndexedNotNull { index, video ->
            val title = video.title.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ")
                .split(Regex("\\s+" )).filter { it.isNotBlank() }.toSet()
            val matches = wanted.intersect(title).size
            // Most of what was asked for has to be in the title (a long query used to pass on two words, so a
            // toy-brick trailer matched "super mario 64").
            val required = when {
                wanted.size <= 2 -> 1
                else -> kotlin.math.ceil(wanted.size * 0.6).toInt()
            }
            // Things that are almost never what is wanted behind a song or a level, unless they were asked for.
            val unwanted = setOf("lego", "reaction", "reacts", "review", "unboxing", "toy", "toys", "tutorial", "react", "meme", "memes")
            val noise = title.count { it in unwanted && it !in query.lowercase() }
            if (matches < required) null
            else {
                val phraseBonus = if (video.title.lowercase().contains(query.lowercase())) 35 else 0
                Triple(video, (matches * 100 / wanted.size) + phraseBonus - noise * 60, index)
            }
        }.sortedWith(compareByDescending<Triple<ShowcaseVideo, Int, Int>> { it.second }.thenBy { it.third })
            .take(limit.coerceIn(1, 20)).map { it.first }
    }

    /** Checks each video route once, for the finder's Connect and test button. */
    suspend fun ping(): List<Pair<String, Boolean>> = withContext(Dispatchers.IO) {
        val out = ArrayList<Pair<String, Boolean>>()
        out += "Internet Archive" to runCatching { searchArchive("music", 1).isNotEmpty() }.getOrDefault(false)
        out += "YouTube" to runCatching { searchYoutube("test", 1).isNotEmpty() }.getOrDefault(false)
        out += "Piped mirrors" to PIPED_HOSTS.any { host -> runCatching { searchPiped(host, "test", 1).isNotEmpty() }.getOrDefault(false) }
        out += "Invidious mirrors" to INVIDIOUS_HOSTS.any { host -> runCatching { searchInvidious(host, "test", 1).isNotEmpty() }.getOrDefault(false) }
        out
    }

    /** Internet Archive video search: public, no key. Only items that are videos are asked for. */
    private suspend fun searchArchive(clean: String, limit: Int): List<ShowcaseVideo> = withContext(Dispatchers.IO) {
        val query = "(" + clean.replace("\"", " ") + ") AND mediatype:movies"
        val address = "https://archive.org/advancedsearch.php?q=" + URLEncoder.encode(query, "UTF-8") +
            "&fl%5B%5D=identifier&fl%5B%5D=title&fl%5B%5D=creator&fl%5B%5D=runtime&rows=" +
            limit.coerceIn(1, 20) + "&output=json"
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 12_000
            setRequestProperty("User-Agent", "TrackFusion/1.0")
        }
        try {
            if (connection.responseCode !in 200..299) throw IOException("Internet Archive returned HTTP ${connection.responseCode}")
            val docs = JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
                .optJSONObject("response")?.optJSONArray("docs") ?: return@withContext emptyList()
            val out = ArrayList<ShowcaseVideo>()
            for (i in 0 until docs.length()) {
                val item = docs.optJSONObject(i) ?: continue
                val id = item.optString("identifier")
                if (id.isBlank()) continue
                // title and creator are sometimes a list; runtime is "m:ss", "h:mm:ss" or a number of seconds.
                fun text(key: String): String = item.optJSONArray(key)?.optString(0) ?: item.optString(key)
                out += ShowcaseVideo(
                    videoId = id,
                    title = text("title").ifBlank { id },
                    channel = text("creator"),
                    thumbnailUrl = "https://archive.org/services/img/$id",
                    duration = archiveLength(text("runtime")),
                    source = ShowcaseVideo.SOURCE_ARCHIVE,
                )
            }
            out
        } finally {
            connection.disconnect()
        }
    }

    private fun archiveLength(raw: String): String {
        val value = raw.trim()
        if (value.isEmpty()) return ""
        value.toDoubleOrNull()?.let { total -> return "%d:%02d".format(total.toInt() / 60, total.toInt() % 60) }
        val parts = value.split(':').map { it.trim().toDoubleOrNull()?.toInt() ?: return "" }
        return when (parts.size) {
            2 -> "%d:%02d".format(parts[0], parts[1])
            3 -> "%d:%02d:%02d".format(parts[0], parts[1], parts[2])
            else -> ""
        }
    }

    private val PIPED_HOSTS = listOf("https://pipedapi.kavin.rocks", "https://pipedapi.adminforge.de", "https://api.piped.private.coffee")
    private val INVIDIOUS_HOSTS = listOf("https://inv.nadeko.net", "https://yewtu.be", "https://invidious.nerdvpn.de")

    private suspend fun searchInvidious(host: String, clean: String, limit: Int): List<ShowcaseVideo> = withContext(Dispatchers.IO) {
        val address = "$host/api/v1/search?q=" + URLEncoder.encode(clean, "UTF-8") + "&type=video"
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = 7_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", "TrackFusion/1.0 (Android)")
        }
        try {
            if (connection.responseCode !in 200..299) throw IOException("HTTP ${connection.responseCode}")
            val items = JSONArray(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
            val out = ArrayList<ShowcaseVideo>()
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                if (item.optString("type") != "video") continue
                val id = item.optString("videoId")
                if (id.isBlank()) continue
                val thumbs = item.optJSONArray("videoThumbnails")
                val thumb = thumbs?.optJSONObject(thumbs.length().coerceAtLeast(1) - 1)?.optString("url")
                    ?.takeIf { it.isNotBlank() }
                val seconds = item.optInt("lengthSeconds", 0).coerceAtLeast(0)
                val duration = if (seconds > 0) "%d:%02d".format(seconds / 60, seconds % 60) else ""
                out += ShowcaseVideo(id, item.optString("title"), item.optString("author"), thumb, duration)
                if (out.size >= limit.coerceIn(1, 20)) break
            }
            out
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun searchPiped(host: String, clean: String, limit: Int): List<ShowcaseVideo> = withContext(Dispatchers.IO) {
        val connection = (URL("$host/search?q=" + URLEncoder.encode(clean, "UTF-8") + "&filter=videos").openConnection() as HttpURLConnection).apply {
            connectTimeout = 7_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", "TrackFusion/1.0")
        }
        try {
            if (connection.responseCode !in 200..299) throw IOException("HTTP ${connection.responseCode}")
            val items = JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }).optJSONArray("items") ?: return@withContext emptyList()
            val out = ArrayList<ShowcaseVideo>()
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                val rawUrl = item.optString("url")
                val id = if (rawUrl.contains("v=")) rawUrl.substringAfter("v=").substringBefore('&')
                    else rawUrl.substringAfterLast('/').substringBefore('?').trim()
                if (id.isBlank()) continue
                val seconds = item.optLong("duration", -1)
                val length = if (seconds >= 0) "%d:%02d".format(seconds / 60, seconds % 60) else ""
                out += ShowcaseVideo(id, item.optString("title"), item.optString("uploaderName"), item.optString("thumbnail").takeIf { it.isNotBlank() }, length)
                if (out.size >= limit.coerceIn(1, 20)) break
            }
            out
        } finally {
            connection.disconnect()
        }
    }

    /** YouTube's JSON search, the one its website calls: no key and no page to scrape. Also used by the song search. */
    suspend fun searchYoutube(clean: String, limit: Int): List<ShowcaseVideo> = withContext(Dispatchers.IO) {
        val connection = (URL("https://www.youtube.com/youtubei/v1/search?prettyPrint=false").openConnection() as HttpURLConnection).apply {
            connectTimeout = 9_000
            readTimeout = 12_000
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124.0 Safari/537.36")
        }
        try {
            val client = JSONObject().put("clientName", "WEB").put("clientVersion", "2.20250101.00.00").put("hl", "en")
            val body = JSONObject().put("context", JSONObject().put("client", client)).put("query", clean)
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            if (connection.responseCode !in 200..299) throw IOException("YouTube returned HTTP ${connection.responseCode}")
            val reply = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val collected = LinkedHashMap<String, ShowcaseVideo>()
            collectVideos(JSONObject(reply), collected, limit.coerceIn(1, 20))
            collected.values.toList()
        } finally {
            connection.disconnect()
        }
    }

    private fun collectVideos(value: Any?, output: LinkedHashMap<String, ShowcaseVideo>, limit: Int) {
        if (output.size >= limit) return
        when (value) {
            is JSONObject -> {
                val renderer = value.optJSONObject("videoRenderer")
                if (renderer != null) parseVideo(renderer)?.let { output.putIfAbsent(it.videoId, it) }
                val keys = value.keys()
                while (keys.hasNext() && output.size < limit) collectVideos(value.opt(keys.next()), output, limit)
            }
            is JSONArray -> for (i in 0 until value.length()) {
                if (output.size >= limit) break
                collectVideos(value.opt(i), output, limit)
            }
        }
    }

    private fun parseVideo(video: JSONObject): ShowcaseVideo? {
        val id = video.optString("videoId").takeIf { it.matches(Regex("[A-Za-z0-9_-]{6,20}")) } ?: return null
        val title = textValue(video.optJSONObject("title")).ifBlank { "Untitled video" }
        val channel = textValue(video.optJSONObject("ownerText"))
            .ifBlank { textValue(video.optJSONObject("shortBylineText")) }
        val thumbnails = video.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        val thumbnail = thumbnails?.optJSONObject((thumbnails.length() - 1).coerceAtLeast(0))?.optString("url")?.ifBlank { null }
        val duration = textValue(video.optJSONObject("lengthText"))
        return ShowcaseVideo(id, title, channel, thumbnail, duration)
    }

    private fun textValue(value: JSONObject?): String {
        if (value == null) return ""
        value.optString("simpleText").takeIf { it.isNotBlank() }?.let { return it }
        val runs = value.optJSONArray("runs") ?: return ""
        return buildString {
            for (i in 0 until runs.length()) append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
    }
}
