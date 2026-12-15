package com.biasnil.audioforge.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.net.URLEncoder

/**
 * Other places to find a song, next to Apple Music and YouTube. Each one only opens that service's own
 * search page (its app if it is installed, else the browser): nothing is sent but the artist and title,
 * and nothing is signed in to or downloaded here.
 */
enum class SourceLink(val label: String) {
    Spotify("Spotify"),
    AppleMusic("Apple Music"),
    YouTubeMusic("YouTube Music"),
    KhInsider("KHInsider"),
    Bandcamp("Bandcamp"),
    SoundCloud("SoundCloud");

    fun urlFor(artist: String, title: String): String {
        val both = URLEncoder.encode("$artist $title".trim(), "UTF-8")
        val titleOnly = URLEncoder.encode(title.trim().ifEmpty { artist.trim() }, "UTF-8")
        return when (this) {
            Spotify -> "https://open.spotify.com/search/" + both.replace("+", "%20")
            AppleMusic -> "https://music.apple.com/search?term=$both"
            YouTubeMusic -> "https://music.youtube.com/search?q=$both"
            // KHInsider is a game-soundtrack library; it searches album and song names.
            KhInsider -> "https://downloads.khinsider.com/search?search=$titleOnly"
            Bandcamp -> "https://bandcamp.com/search?q=$both"
            SoundCloud -> "https://soundcloud.com/search?q=$both"
        }
    }
}

/** The sources as small buttons, two to a row. */
@Composable
fun SourceLinkButtons(artist: String, title: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SourceLink.entries.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { source ->
                    OutlinedButton(
                        onClick = { openLink(context, source.urlFor(artist, title)) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(AppIcons.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(source.label, maxLines = 1)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
