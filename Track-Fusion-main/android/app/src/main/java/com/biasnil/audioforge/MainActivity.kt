package com.biasnil.audioforge

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.widget.Toast
import androidx.core.content.IntentCompat
import com.biasnil.audioforge.data.externalTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.biasnil.audioforge.data.Track
import com.biasnil.audioforge.linkdownload.LinkDownloadFeature
import com.biasnil.audioforge.playback.PlaybackService
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.biasnil.audioforge.ui.AudioForgeApp
import com.biasnil.audioforge.ui.ExternalSearch
import com.biasnil.audioforge.ui.theme.AudioForgeTheme
import com.biasnil.audioforge.ui.theme.isDark
import com.biasnil.audioforge.ui.theme.themeStyle
import com.google.common.util.concurrent.ListenableFuture

class MainActivity : ComponentActivity() {

    private val container by lazy { (application as AudioForgeApplication).container }
    private var controllerFuture: ListenableFuture<MediaController>? = null

    /** A launcher shortcut that is waiting for the library to finish loading (see [runShortcut]). */
    private val pendingShortcut = mutableStateOf<String?>(null)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.localized(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Edge-to-edge is mandatory when targeting Android 15+; the Scaffolds
        // pad content away from the status/navigation bars.
        enableEdgeToEdge(statusBarStyle = barStyle(darkTheme = true), navigationBarStyle = barStyle(darkTheme = true))
        super.onCreate(savedInstanceState)
        CrashLog.showPending(this)

        setContent {
            val settings by container.store.settings.collectAsStateWithLifecycle()
            val darkTheme = isDark(settings.appearance)

            // The app's theme is independent of the phone's, so the system bar
            // icons (clock, battery...) have to be switched to match it.
            LaunchedEffect(darkTheme) {
                enableEdgeToEdge(statusBarStyle = barStyle(darkTheme), navigationBarStyle = barStyle(darkTheme))
            }

            // Home-screen shortcuts (long-press the icon) play as soon as there are songs to play.
            val libraryTracks by container.library.tracks.collectAsStateWithLifecycle()
            val shortcut = pendingShortcut.value
            LaunchedEffect(shortcut, libraryTracks) {
                if (shortcut != null && libraryTracks.isNotEmpty()) {
                    pendingShortcut.value = null
                    runShortcut(shortcut, libraryTracks)
                }
            }

            AudioForgeTheme(darkTheme = darkTheme, style = settings.themeStyle) {
                // The app is laid out left to right unless Settings -> Appearance -> Mirror layout is on.
                // Arabic and Hebrew phones used to mirror every screen by themselves -- buttons on the
                // wrong side, chips in reverse order, numbers torn out of a sentence while the words
                // stayed English -- so the direction is now the app's own decision, language or not
                // (Round 9: Arabic is translated, and still reads left to right until this is turned on).
                val direction = if (settings.mirrorLayout) LayoutDirection.Rtl else LayoutDirection.Ltr
                // The window too, so the keyboard, the status bar and Android's own dialogs agree.
                LaunchedEffect(direction) {
                    window.decorView.layoutDirection =
                        if (direction == LayoutDirection.Rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
                }
                CompositionLocalProvider(LocalLayoutDirection provides direction) {
                    AudioForgeApp(container)
                }
            }
        }
        if (savedInstanceState == null) {
            if (!openAudio(intent)) {
                shareLink(intent)
                incomingSearch(intent)
            }
            pendingShortcut.value = shortcutOf(intent)
            notificationTap(intent)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (!openAudio(intent)) {
            shareLink(intent)
            incomingSearch(intent)
        }
        shortcutOf(intent)?.let { pendingShortcut.value = it }
        notificationTap(intent)
    }

    /**
     * Text another app sends across, put into Search: the Share sheet, "Process text", the system
     * search box (`ACTION_SEARCH`) and the assistant (`MEDIA_PLAY_FROM_SEARCH`). A shared web link is
     * left to [shareLink] (Download from link); anything else is treated as something to look up in the
     * library, so the words arrive in the search box with the matches already under them.
     */
    private fun incomingSearch(intent: Intent?) {
        if (intent == null) return
        val text = when (intent.action) {
            Intent.ACTION_SEARCH -> intent.getStringExtra(android.app.SearchManager.QUERY)
            ACTION_MEDIA_SEARCH -> intent.getStringExtra(android.app.SearchManager.QUERY)
                ?: intent.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { LINK.find(it) == null }
            Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            Intent.ACTION_VIEW -> intent.data?.getQueryParameter("q") ?: intent.data?.lastPathSegment
            else -> null
        }
        ExternalSearch.hand(text)
    }

    /** Plays audio another app opened or shared, then shows Now Playing. False if the intent holds none. */
    private fun openAudio(intent: Intent?): Boolean {
        // Reopening from Recents replays the old intent: don't restart that song.
        if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return false
        val uris: List<Uri> = when (intent.action) {
            Intent.ACTION_VIEW -> listOfNotNull(intent.data?.takeIf { it.scheme == "content" || it.scheme == "file" })
            Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE ->
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            else -> emptyList()
        }
        if (uris.isEmpty()) return false
        val app = applicationContext
        container.appScope.launch {
            // On a cold start, give the library a moment so a known song is recognised.
            val library = withTimeoutOrNull(1500) { container.library.tracks.first { it.isNotEmpty() } }.orEmpty()
            val tracks = withContext(Dispatchers.IO) { uris.mapNotNull { externalTrack(app, it, library) } }
            if (tracks.isEmpty()) {
                Toast.makeText(app, R.string.error_open_file, Toast.LENGTH_LONG).show()
            } else {
                container.playback.playQueue(tracks, 0, from = "Opened from another app")
                ExternalSearch.showNowPlaying = true
            }
        }
        return true
    }

    /** A tap on the player notification lands on Now Playing. */
    private fun notificationTap(intent: Intent?) {
        if (intent?.action != ACTION_SHOW_NOW_PLAYING) return
        // Reopening from Recents replays the old intent: stay on the screen the person left.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        ExternalSearch.showNowPlaying = true
    }

    private fun shortcutOf(intent: Intent?): String? = intent?.action?.takeIf { it in SHORTCUT_ACTIONS }

    private fun runShortcut(action: String, tracks: List<Track>) {
        val playable = tracks.filter { !it.isRadio }
        val stats = container.songData.stats.value
        val playback = container.playback
        when (action) {
            ACTION_SHUFFLE_ALL -> if (playable.isNotEmpty()) playback.playShuffled(playable, from = "Shuffle all")
            ACTION_SHUFFLE_LOVED -> playable.filter { stats[it.uri]?.favorite == true }
                .takeIf { it.isNotEmpty() }?.let { playback.playShuffled(it, from = "Loved songs") }
            ACTION_PLAY_NEWEST -> playable.sortedByDescending { it.dateAddedMs }.take(50)
                .takeIf { it.isNotEmpty() }?.let { playback.playQueue(it, 0, from = "Recently added") }
            ACTION_PLAY_MOST_PLAYED -> playable.filter { (stats[it.uri]?.playCount ?: 0) > 0 }
                .sortedByDescending { stats[it.uri]?.playCount ?: 0 }.take(50)
                .takeIf { it.isNotEmpty() }?.let { playback.playQueue(it, 0, from = "Most played songs") }
        }
    }

    /** A link shared to the app ("Share" -> AudioForge, GitHub version only) goes to Download from link. */
    private fun shareLink(intent: Intent?) {
        if (!LinkDownloadFeature.AVAILABLE || intent?.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        val link = LINK.find(text)?.value ?: return
        container.sharedLink.value = link
    }

    override fun onStart() {
        super.onStart()
        container.appVisible.value = true
        // Connecting a controller starts PlaybackService, which publishes the
        // media session (notification, lock screen, headphone buttons). The
        // UI itself talks to PlaybackManager directly, so the controller isn't
        // otherwise used.
        controllerFuture = MediaController.Builder(
            this,
            SessionToken(this, ComponentName(this, PlaybackService::class.java)),
        ).buildAsync()
    }

    override fun onResume() {
        super.onResume()
        // Music access can be granted or revoked in system settings while we're in the background.
        container.library.onAppResumed()
    }

    override fun onStop() {
        container.appVisible.value = false
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onStop()
    }

    private fun barStyle(darkTheme: Boolean): SystemBarStyle =
        if (darkTheme) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
}

internal const val ACTION_SHOW_NOW_PLAYING = "com.biasnil.audioforge.SHOW_NOW_PLAYING"
private const val ACTION_SHUFFLE_ALL = "com.biasnil.audioforge.SHUFFLE_ALL"
private const val ACTION_SHUFFLE_LOVED = "com.biasnil.audioforge.SHUFFLE_LOVED"
private const val ACTION_PLAY_NEWEST = "com.biasnil.audioforge.PLAY_NEWEST"
private const val ACTION_PLAY_MOST_PLAYED = "com.biasnil.audioforge.PLAY_MOST_PLAYED"
/** The assistant's "play <song>" intent: the words come in QUERY, like a search. */
private const val ACTION_MEDIA_SEARCH = "android.media.action.MEDIA_PLAY_FROM_SEARCH"
private val SHORTCUT_ACTIONS = setOf(ACTION_SHUFFLE_ALL, ACTION_SHUFFLE_LOVED, ACTION_PLAY_NEWEST, ACTION_PLAY_MOST_PLAYED)

/** The first web link in shared text (apps often share "Title https://..."). */
private val LINK = Regex("https?://\\S+")
