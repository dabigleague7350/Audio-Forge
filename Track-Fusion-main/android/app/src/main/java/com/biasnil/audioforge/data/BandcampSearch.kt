package com.biasnil.audioforge.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** One song found on Bandcamp. */
data class BandcampTrack(val title: String, val artist: String, val album: String, val url: String = "")

/**
 * The search Bandcamp's own website uses; no key. It is not a public API, so it can change
 * or be turned off without notice, and then the Bandcamp tab simply stays empty.
 */
object BandcampSearch {
    private const val ENDPOINT = "https://bandcamp.com/api/bcsearch_public_api/1/autocomplete_elastic"

    suspend fun search(query: String, limit: Int = 8): List<BandcampTrack> = withContext(Dispatchers.IO) {
        val connection = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 9_000
            readTimeout = 12_000
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("User-Agent", UpdateChecker.USER_AGENT)
        }
        try {
            // "t" asks for tracks only.
            val body = JSONObject().put("search_text", query).put("search_filter", "t")
                .put("full_page", false).put("fan_id", JSONObject.NULL)
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            if (connection.responseCode !in 200..299) throw IOException("Bandcamp returned HTTP ${connection.responseCode}")
            parse(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }, limit)
        } finally {
            connection.disconnect()
        }
    }

    private fun parse(json: String, limit: Int): List<BandcampTrack> {
        val results = JSONObject(json).optJSONObject("auto")?.optJSONArray("results") ?: return emptyList()
        // optString turns a JSON null into the word "null", so those are checked for first.
        fun JSONObject.text(key: String) = if (isNull(key)) "" else optString(key)
        return (0 until results.length())
            .mapNotNull { results.optJSONObject(it) }
            .map { BandcampTrack(it.text("name"), it.text("band_name"), it.text("album_name"), it.text("item_url_path")) }
            .filter { it.title.isNotBlank() }
            .take(limit)
    }
}
