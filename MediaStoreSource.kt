package com.biasnil.audioforge.data

import android.content.ContentResolver
import android.content.ContentUris
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * The phone's own music index (needs [audioPermission]). Fast: no file is opened.
 * Includes what Android files as podcasts (e.g. anything in a Podcasts folder);
 * those go to the Podcasts tab (Track.systemPodcast) -- and audiobooks, which go
 * to the Audiobooks tab (Track.systemAudiobook).
 */
class MediaStoreSource(private val resolver: ContentResolver) {

    suspend fun queryMusic(): List<Track> {
        val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        // GENRE and BITRATE columns were added in Android 11 (API 30); asking
        // for them on Android 10 makes the query throw.
        val hasGenreAndBitrate = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        val projection = listOfNotNull(
            MediaStore.Audio.Media._ID,
            MediaStore.MediaColumns.TITLE,
            MediaStore.Audio.AudioColumns.ARTIST,
            MediaStore.Audio.AudioColumns.ALBUM,
            if (hasGenreAndBitrate) MediaStore.Audio.AudioColumns.GENRE else null,
            MediaStore.Audio.AudioColumns.YEAR,
            MediaStore.Audio.AudioColumns.TRACK,
            MediaStore.MediaColumns.DURATION,
            if (hasGenreAndBitrate) MediaStore.MediaColumns.BITRATE else null,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.VOLUME_NAME,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.Audio.AudioColumns.IS_PODCAST,
            MediaStore.Audio.AudioColumns.IS_AUDIOBOOK,
        ).toTypedArray()
        val tracks = ArrayList<Track>()
        val selection = "${MediaStore.Audio.AudioColumns.IS_MUSIC} != 0 OR ${MediaStore.Audio.AudioColumns.IS_PODCAST} != 0" +
            " OR ${MediaStore.Audio.AudioColumns.IS_AUDIOBOOK} != 0"
        resolver.query(collection, projection, selection, null, null)?.use { cursor ->
            val id = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val title = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.TITLE)
            val artist = cursor.getColumnIndexOrThrow(MediaStore.Audio.AudioColumns.ARTIST)
            val album = cursor.getColumnIndexOrThrow(MediaStore.Audio.AudioColumns.ALBUM)
            val genre = if (hasGenreAndBitrate) cursor.getColumnIndexOrThrow(MediaStore.Audio.AudioColumns.GENRE) else -1
            val year = cursor.getColumnIndexOrThrow(MediaStore.Audio.AudioColumns.YEAR)
            val track = cursor.getColumnIndexOrThrow(MediaStore.Audio.AudioColumns.TRACK)
            val duration = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DURATION)
            val bitrate = if (hasGenreAndBitrate) cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.BITRATE) else -1
            val name = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val size = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            val relativePath = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
            val volume = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.VOLUME_NAME)
            val dateAdded = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
            val podcast = cursor.getColumnIndexOrThrow(MediaStore.Audio.AudioColumns.IS_PODCAST)
            val audiobook = cursor.getColumnIndexOrThrow(MediaStore.Audio.AudioColumns.IS_AUDIOBOOK)

            while (cursor.moveToNext()) {
                currentCoroutineContext().ensureActive()
                val fileName = cursor.getString(name).orEmpty()
                tracks += Track(
                    uri = ContentUris.withAppendedId(collection, cursor.getLong(id)).toString(),
                    title = cursor.getString(title).cleanTag().ifEmpty { fileName.substringBeforeLast('.') },
                    artist = cursor.getString(artist).cleanTag(),
                    album = cursor.getString(album).cleanTag(),
                    genre = if (genre >= 0) cursor.getString(genre).cleanTag() else "",
                    year = cursor.getInt(year),
                    trackNumber = cursor.getInt(track),
                    durationMs = cursor.getLong(duration),
                    bitrateKbps = if (bitrate >= 0) (cursor.getLong(bitrate) / 1000).toInt() else 0,
                    fileName = fileName,
                    sizeBytes = cursor.getLong(size),
                    folderKey = folderKey(cursor.getString(volume), cursor.getString(relativePath)),
                    dateAddedMs = cursor.getLong(dateAdded) * 1000, // MediaStore stores seconds
                    systemPodcast = cursor.getInt(podcast) != 0,
                    systemAudiobook = cursor.getInt(audiobook) != 0,
                )
            }
        }
        return tracks
    }
}

/** "<volume>|<relative path>/" -- see Track.folderKey. */
private fun folderKey(volume: String?, relativePath: String?): String {
    val path = relativePath?.trim().orEmpty()
    if (path.isEmpty()) return ""
    return volume.orEmpty() + "|" + if (path.endsWith('/')) path else "$path/"
}

/** MediaStore reports missing tags as "<unknown>"; treat that as empty. */
private fun String?.cleanTag(): String =
    this?.trim()?.takeUnless { it == MediaStore.UNKNOWN_STRING }.orEmpty()
