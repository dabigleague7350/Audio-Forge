package com.biasnil.audioforge.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns

/**
 * A song another app opened or shared with Track Fusion. A song already in the
 * library (same address, or same file name and size) keeps its library entry,
 * so favorites, play counts and lyrics still apply. Null if it can't be read.
 * Reads the file: call off the main thread.
 */
fun externalTrack(context: Context, uri: Uri, library: List<Track>): Track? {
    library.firstOrNull { it.uri == uri.toString() }?.let { return it }
    val resolver = context.contentResolver
    if (runCatching { resolver.openAssetFileDescriptor(uri, "r")?.use { true } }.getOrNull() != true) return null

    var name = uri.lastPathSegment?.substringAfterLast('/').orEmpty()
    var size = 0L
    runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
            if (it.moveToFirst()) {
                it.getString(0)?.let { shown -> name = shown }
                size = it.getLong(1)
            }
        }
    }
    library.firstOrNull { size > 0 && it.sizeBytes == size && it.fileName == name }?.let { return it }

    val tags = MediaMetadataRetriever()
    val readable = runCatching { tags.setDataSource(context, uri) }.isSuccess
    fun tag(key: Int): String = if (readable) tags.extractMetadata(key)?.trim().orEmpty() else ""
    val track = Track(
        uri = uri.toString(),
        title = tag(MediaMetadataRetriever.METADATA_KEY_TITLE).ifEmpty { name.substringBeforeLast('.') },
        artist = tag(MediaMetadataRetriever.METADATA_KEY_ARTIST),
        album = tag(MediaMetadataRetriever.METADATA_KEY_ALBUM),
        genre = tag(MediaMetadataRetriever.METADATA_KEY_GENRE),
        year = tag(MediaMetadataRetriever.METADATA_KEY_YEAR).toIntOrNull() ?: 0,
        durationMs = tag(MediaMetadataRetriever.METADATA_KEY_DURATION).toLongOrNull() ?: 0L,
        fileName = name,
        sizeBytes = size,
    )
    runCatching { tags.release() }
    return track
}
