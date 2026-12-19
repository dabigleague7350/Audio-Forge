package com.biasnil.audioforge.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** One YouTube search result used by the in-app wallpaper/showcase finder. */
data class ShowcaseVideo(
    val videoId: String,
    val title: String,
    val channel: String,
    val thumbnailUrl: String?,
    val duration: String,
) {
    /** The length in seconds, read from "m:ss" or "h:mm:ss"; null when the result had no length. */
    val seconds: Int? get() {
        val parts = duration.split(':').map { it.trim().toIntOrNull() ?: return null }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> null
        }
    }
    val watchUrl: String get() = "https://www.youtube.com/watch?v=$videoId"
    val embedUrl: String get() = "https://www.youtube.com/embed/$videoId?autoplay=1&playsinline=1"
}

/**
 * No-key search for publicly indexed YouTube videos. Results are parsed and displayed inside Track Fusion;
 * tapping Preview uses the app's own WebView overlay, not an external browser or YouTube app.
 */
object ShowcaseSearchRepository {
    /**
     * Tries YouTube's own results page first, then public Piped mirrors when that page is blocked, changes
     * shape or sits behind a consent screen, so one broken route no longer means "never works".
     */
    suspend fun search(query: String, limit: Int = 10): List<ShowcaseVideo> {
        val clean = query.trim()
        require(clean.isNotEmpty()) { "Enter a song or level to search for." }
        var failure: Exception? = null
        try {
            val direct = searchYoutube(clean, limit)
            if (direct.isNotEmpty()) return direct
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { failure = e }
        for (host in PIPED_HOSTS) {
            try {
                val found = searchPiped(host, clean, limit)
                if (found.isNotEmpty()) return found
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { failure = failure ?: e }
        }
        if (failure != null) throw IOException("Video search is unreachable right now (${failure.message}). Check the connection and try again.")
        return emptyList()
    }

    /** Checks each video route once, for the finder's Connect and test button. */
    suspend fun ping(): List<Pair<String, Boolean>> = withContext(Dispatchers.IO) {
        val out = ArrayList<Pair<String, Boolean>>()
        out += "YouTube" to runCatching { searchYoutube("test", 1).isNotEmpty() }.getOrDefault(false)
        out += "Piped mirrors" to PIPED_HOSTS.any { host -> runCatching { searchPiped(host, "test", 1).isNotEmpty() }.getOrDefault(false) }
        out
    }

    private val PIPED_HOSTS = listOf("https://pipedapi.kavin.rocks", "https://pipedapi.adminforge.de", "https://api.piped.private.coffee")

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
                val id = item.optString("url").substringAfter("v=", "").substringBefore('&')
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

    private suspend fun searchYoutube(clean: String, limit: Int): List<ShowcaseVideo> = withContext(Dispatchers.IO) {
        val address = "https://www.youtube.com/results?search_query=" + URLEncoder.encode(clean, "UTF-8")
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = 9_000
            readTimeout = 12_000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 Chrome/124.0 Mobile Safari/537.36")
            setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            // Skips the cookie-consent interstitial that returns a page with no results in it.
            setRequestProperty("Cookie", "CONSENT=YES+cb; SOCS=CAI")
        }
        val html = try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IOException("Video search returned HTTP $code.")
            body
        } finally {
            connection.disconnect()
        }
        val initialData = extractInitialData(html) ?: throw IOException("The video service did not return searchable results. Try again later.")
        val collected = LinkedHashMap<String, ShowcaseVideo>()
        collectVideos(initialData, collected, limit.coerceIn(1, 20))
        collected.values.toList()
    }

    private fun extractInitialData(html: String): JSONObject? {
        val markers = listOf("var ytInitialData =", "ytInitialData =", "window[\"ytInitialData\"] =")
        for (marker in markers) {
            val at = html.indexOf(marker)
            if (at < 0) continue
            val start = html.indexOf('{', at + marker.length)
            if (start < 0) continue
            val end = jsonObjectEnd(html, start)
            if (end > start) return runCatching { JSONObject(html.substring(start, end + 1)) }.getOrNull()
        }
        return null
    }

    /** Finds a balanced JSON object while ignoring braces inside quoted strings. */
    private fun jsonObjectEnd(source: String, start: Int): Int {
        var depth = 0
        var quoted = false
        var escaped = false
        for (i in start until source.length) {
            val c = source[i]
            if (quoted) {
                if (escaped) escaped = false
                else if (c == '\\') escaped = true
                else if (c == '"') quoted = false
            } else {
                when (c) {
                    '"' -> quoted = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) return i
                    }
                }
            }
        }
        return -1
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
