package com.biasnil.audioforge.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.net.URLEncoder

/**
 * Connections to third-party music services and their websites. A service that is installed opens in its own
 * app; one that is not opens its website's search in the browser instead, so every button always works. Only the
 * song's title and artist are sent, and only when a button is tapped.
 */
enum class SourceLink(
    val label: String,
    val packageName: String,
    private val appUri: ((String) -> String)?,
    private val webUri: (String) -> String,
) {
    Spotify("Spotify", "com.spotify.music", { q -> "spotify:search:$q" }, { q -> "https://open.spotify.com/search/$q" }),
    YouTubeMusic("YouTube Music", "com.google.android.apps.youtube.music", null, { q -> "https://music.youtube.com/search?q=$q" }),
    YouTube("YouTube", "com.google.android.youtube", null, { q -> "https://www.youtube.com/results?search_query=$q" }),
    AppleMusic("Apple Music", "com.apple.android.music", null, { q -> "https://music.apple.com/search?term=$q" }),
    Deezer("Deezer", "deezer.android.app", { q -> "deezer://www.deezer.com/search/$q" }, { q -> "https://www.deezer.com/search/$q" }),
    SoundCloud("SoundCloud", "com.soundcloud.android", { q -> "soundcloud://search?q=$q" }, { q -> "https://soundcloud.com/search?q=$q" }),
    Bandcamp("Bandcamp", "com.bandcamp.android", null, { q -> "https://bandcamp.com/search?q=$q" }),
    Tidal("TIDAL", "com.aspiro.tidal", null, { q -> "https://tidal.com/search?q=$q" }),
    AmazonMusic("Amazon Music", "com.amazon.mp3", null, { q -> "https://music.amazon.com/search/$q" }),
    Genius("Genius (lyrics)", "com.genius.android", null, { q -> "https://genius.com/search?q=$q" }),
    LastFm("Last.fm", "fm.last.android", null, { q -> "https://www.last.fm/search?q=$q" }),
    Discogs("Discogs", "com.discogs.app", null, { q -> "https://www.discogs.com/search/?q=$q&type=all" });

    private fun query(artist: String, title: String): String =
        URLEncoder.encode("$artist $title".trim(), "UTF-8").replace("+", "%20")

    /** The website's search for this song. */
    fun pageFor(artist: String, title: String): String = webUri(query(artist, title))

    fun isInstalled(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(packageName, 0)
    }.isSuccess
}

/** Buttons for every service, two to a row. Each opens its website inside the app. */
@Composable
fun SourceLinkButtons(artist: String, title: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SourceLink.entries.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { source ->
                    OutlinedButton(onClick = { openLink(context, source.pageFor(artist, title)) }, modifier = Modifier.weight(1f)) {
                        Text(source.label, maxLines = 1)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
