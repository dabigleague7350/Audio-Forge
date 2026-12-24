package com.biasnil.audioforge.data

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.util.UUID

/**
 * Cuts a stretch out of a downloaded video with Android's own MediaExtractor and MediaMuxer: no FFmpeg, and no
 * re-encoding (so it is quick). A cut starts at the nearest keyframe before the chosen start, which can be a
 * second or two early. Works for the usual MP4 (H.264 / H.265 / AAC) files.
 */
object VideoTrimmer {
    /** The length of [file] in milliseconds, or null when it cannot be read. */
    fun durationMs(file: File): Long? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } finally {
            retriever.release()
        }
    }.getOrNull()

    /**
     * A one-line note on how well [file] should play as a looping wallpaper. Length does not matter (the video is
     * streamed from storage); picture size and bitrate do.
     */
    fun smoothnessNote(file: File): String? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val bits = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
            val rate = "%.0f".format(bits / 1_000_000.0)
            val big = maxOf(w, h)
            if (big >= 3000 || bits > 40_000_000L) {
                "Heavy video: ${w}x${h}, about $rate Mbit/s. It may stutter on some phones; the picture size and bitrate matter, not the length."
            } else if (big > 0) {
                "${w}x${h}: should play smoothly at any length, because the wallpaper streams from storage."
            } else {
                null
            }
        } finally {
            retriever.release()
        }
    }.getOrNull()

    /** [source] is a file path or an http(s) address; only the needed part of an address is fetched. */
    fun trim(source: String, target: File, startMs: Long, endMs: Long, onProgress: (Float) -> Unit = {}) {
        require(endMs > startMs) { "The end of the cut must come after its start." }
        val rotation = runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(source)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            } finally {
                retriever.release()
            }
        }.getOrDefault(0)
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var started = false
        try {
            extractor.setDataSource(source)
            muxer = MediaMuxer(target.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val outputTrack = HashMap<Int, Int>()
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") || mime == "audio/mp4a-latm") {
                    extractor.selectTrack(i)
                    outputTrack[i] = muxer.addTrack(format)
                }
            }
            if (outputTrack.isEmpty()) throw IOException("This video has nothing that can be cut.")
            muxer.setOrientationHint(rotation)
            muxer.start()
            started = true
            extractor.seekTo(startMs * 1000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            var buffer = ByteBuffer.allocate(1 shl 20)
            val info = MediaCodec.BufferInfo()
            var baseUs = -1L
            val endUs = endMs * 1000L
            while (true) {
                val track = extractor.sampleTrackIndex
                if (track < 0) break
                val time = extractor.sampleTime
                if (time > endUs) break
                val size = extractor.sampleSize.toInt()
                if (size > buffer.capacity()) buffer = ByteBuffer.allocate(size + (size shr 1))
                buffer.clear()
                val read = extractor.readSampleData(buffer, 0)
                if (read < 0) break
                if (baseUs < 0) baseUs = time
                val flags = if (extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                info.set(0, read, (time - baseUs).coerceAtLeast(0L), flags)
                muxer.writeSampleData(outputTrack.getValue(track), buffer, info)
                onProgress(((time - startMs * 1000L).toFloat() / (endUs - startMs * 1000L)).coerceIn(0f, 1f))
                extractor.advance()
            }
        } finally {
            extractor.release()
            try {
                if (started) muxer?.stop()
            } catch (_: Exception) {
            }
            runCatching { muxer?.release() }
        }
        if (!target.exists() || target.length() == 0L) throw IOException("The cut came out empty.")
    }

    /**
     * Keeps [source] (or just [rangeMs], start to end, of it) in the app's own storage, so it is not in the gallery,
     * and returns its URI. The caller deletes the scratch folder [source] came from.
     */
    suspend fun saveAsWallpaper(context: Context, source: File, rangeMs: Pair<Long, Long>?): Uri = withContext(Dispatchers.IO) {
        val folder = File(context.filesDir, "wallpapers").apply { mkdirs() }
        if (rangeMs == null) {
            val kept = File(folder, UUID.randomUUID().toString() + "." + source.extension.ifBlank { "mp4" })
            source.copyTo(kept, overwrite = true)
            Uri.fromFile(kept)
        } else {
            val kept = File(folder, UUID.randomUUID().toString() + ".mp4")
            try {
                trim(source.absolutePath, kept, rangeMs.first, rangeMs.second)
            } catch (e: Exception) {
                kept.delete()
                throw IOException("This video's format can't be cut here. Use the whole video instead.")
            }
            Uri.fromFile(kept)
        }
    }

    fun remoteDurationMs(url: String): Long? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(url, HashMap<String, String>())
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } finally {
            retriever.release()
        }
    }.getOrNull()

    /** Saves just [startMs]..[endMs] of an online video, without downloading the rest. */
    suspend fun saveFromStream(context: Context, url: String, startMs: Long, endMs: Long, onProgress: (Float) -> Unit): Uri =
        withContext(Dispatchers.IO) {
            val folder = File(context.filesDir, "wallpapers").apply { mkdirs() }
            val kept = File(folder, UUID.randomUUID().toString() + ".mp4")
            try {
                trim(url, kept, startMs, endMs, onProgress)
            } catch (e: Exception) {
                kept.delete()
                throw IOException("Couldn't fetch that part. Check your connection, or try another result.")
            }
            Uri.fromFile(kept)
        }
}
