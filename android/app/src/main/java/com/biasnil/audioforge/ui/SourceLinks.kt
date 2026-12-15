package com.biasnil.audioforge.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
 * Direct integrations with third-party music apps. These actions are deliberately package-targeted:
 * the app opens the matching installed service, never a browser search page or an embedded website.
 * Only the song title and artist are included in the search request.
 */
enum class SourceLink(
    val label: String,
    val packageName: String,
    private val uri: (String) -> String,
) {
    Spotify("Spotify", "com.spotify.music", { q -> "spotify:search:$q" }),
    YouTubeMusic("YouTube Music", "com.google.android.apps.youtube.music", { q -> "https://music.youtube.com/search?q=$q" }),
    Deezer("Deezer", "deezer.android.app", { q -> "deezer://www.deezer.com/search/$q" }),
    SoundCloud("SoundCloud", "com.soundcloud.android", { q -> "soundcloud://search?q=$q" }),
    AppleMusic("Apple Music", "com.apple.android.music", { q -> "https://music.apple.com/search?term=$q" }),
    Bandcamp("Bandcamp", "com.bandcamp.android", { q -> "https://bandcamp.com/search?q=$q" });

    fun intentFor(artist: String, title: String): Intent {
        val query = URLEncoder.encode("$artist $title".trim(), "UTF-8").replace("+", "%20")
        return Intent(Intent.ACTION_VIEW, Uri.parse(uri(query))).setPackage(packageName)
    }

    fun isInstalled(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(packageName, 0)
    }.isSuccess
}

/** Direct app buttons, two to a row. Missing apps are omitted instead of sending the user to websites. */
@Composable
fun SourceLinkButtons(artist: String, title: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val installed = SourceLink.entries.filter { it.isInstalled(context) }
    if (installed.isEmpty()) {
        Text(
            "Install Spotify, YouTube Music, Deezer, SoundCloud, Apple Music or Bandcamp to search directly in the app.",
            modifier = modifier,
            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
        )
        return
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        installed.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { source ->
                    OutlinedButton(
                        onClick = { openThirdPartyApp(context, source, artist, title) },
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

private fun openThirdPartyApp(context: Context, source: SourceLink, artist: String, title: String) {
    try {
        context.startActivity(source.intentFor(artist, title))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "${source.label} is not installed", Toast.LENGTH_SHORT).show()
    } catch (_: SecurityException) {
        Toast.makeText(context, "Could not open ${source.label}", Toast.LENGTH_SHORT).show()
    }
}
