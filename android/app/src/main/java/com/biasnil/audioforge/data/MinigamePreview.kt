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
        title = "Audacity",
        artist = "Track Fusion",
        album = "Beat Bubbles",
        genre = "Minigame",
        durationMs = 39_000L,
        fileName = "minigame_preview.mp3",
    )

    fun isPreview(uri: String?): Boolean = uri == URI
}
