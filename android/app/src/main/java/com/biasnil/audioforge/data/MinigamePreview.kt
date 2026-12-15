package com.biasnil.audioforge.data

/**
 * The song that ships inside the app as the preview of the Beat Bubbles minigame (the osu!-style one
 * in Clean screen). It plays from the app's own resources, so it needs no permission and no file; its
 * cover is the picture in res/drawable-nodpi/minigame_cover.webp (see CoverArtLoader).
 */
object MinigamePreview {
    const val URI = "android.resource://com.biasnil.audioforge/raw/minigame_preview"

    val track: Track = Track(
        uri = URI,
        title = "Test track",
        artist = "Track Fusion",
        // Filed like any album song (Now Playing, the queue and the media notification show it the same way):
        // a one-track album of its own, track 1.
        album = "Test track",
        genre = "Electronic",
        trackNumber = 1,
        durationMs = 39_000L,
        fileName = "minigame_preview.mp3",
    )

    /** What the album page shows: it is a single, so one song. */
    const val ALBUM_KIND = "Single"

    fun isPreview(uri: String?): Boolean = uri == URI
}
