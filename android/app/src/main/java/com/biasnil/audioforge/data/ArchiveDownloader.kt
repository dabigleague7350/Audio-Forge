package com.biasnil.audioforge.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Downloads one video from the Internet Archive as a plain file: no yt-dlp and no FFmpeg, so it works in every
 * build and cannot be blocked the way a YouTube download can. The item's own MP4 is used, the biggest one that
 * is still a practical size for a wallpaper.
 */
object ArchiveDownloader {
    private const val MAX_BYTES = 200L * 1024 * 1024

    /** The item's MP4 address, for previewing and cutting without downloading all of it. */
    suspend fun streamUrl(identifier: String): String = withContext(Dispatchers.IO) {
        require(identifier.matches(Regex("[A-Za-z0-9._-]{1,200}"))) { "That is not a valid Internet Archive item." }
        val name = pickFile(identifier) ?: throw IOException("This item has no MP4 that can be used. Try another result.")
        "https://archive.org/download/$identifier/" + name.split('/').joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
    }

    suspend fun download(identifier: String, workDir: File, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        require(identifier.matches(Regex("[A-Za-z0-9._-]{1,200}"))) { "That is not a valid Internet Archive item." }
        workDir.deleteRecursively()
        workDir.mkdirs()
        val name = pickFile(identifier) ?: throw IOException("This item has no MP4 under 200 MB (the Archive often keeps only huge or non-MP4 copies). Try another result.")
        val address = "https://archive.org/download/$identifier/" + name.split('/').joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        val target = File(workDir, "archive.mp4")
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "TrackFusion/1.0")
        }
        try {
            if (connection.responseCode !in 200..299) throw IOException("Internet Archive returned HTTP ${connection.responseCode}")
            val total = connection.contentLengthLong
            if (total > MAX_BYTES) throw IOException("That video is too large for a wallpaper.")
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        if (done > MAX_BYTES) throw IOException("That video is too large for a wallpaper.")
                        if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
        if (target.length() == 0L) throw IOException("The download was empty.")
        target
    }

    /** The item's file list, then the biggest MP4 under the size cap. */
    private fun pickFile(identifier: String): String? {
        val connection = (URL("https://archive.org/metadata/$identifier").openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 12_000
            setRequestProperty("User-Agent", "TrackFusion/1.0")
        }
        try {
            if (connection.responseCode !in 200..299) throw IOException("Internet Archive returned HTTP ${connection.responseCode}")
            val files = JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }).optJSONArray("files") ?: return null
            var best: String? = null
            var bestSize = 0L
            for (i in 0 until files.length()) {
                val file = files.optJSONObject(i) ?: continue
                val fileName = file.optString("name")
                if (!fileName.endsWith(".mp4", ignoreCase = true)) continue
                val size = file.optString("size").toLongOrNull() ?: continue
                if (size in 1..MAX_BYTES && size > bestSize) {
                    best = fileName
                    bestSize = size
                }
            }
            return best
        } finally {
            connection.disconnect()
        }
    }
}
