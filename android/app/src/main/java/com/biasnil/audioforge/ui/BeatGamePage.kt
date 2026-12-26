package com.biasnil.audioforge.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.audio.NoteMap
import com.biasnil.audioforge.data.MinigamePreview

/**
 * Beat Bubbles's start page (the osu!-style game of Clear mode). It is the same screen Tiles Bubbles opens on
 * ([GameStartScreen]): the song, the difficulty, what the analysis found, your best, the options, and the test
 * song at the end. Play starts the song (yours, or a shuffle of your library when nothing plays) and the game;
 * the test button does the same with Audacity.
 */
@Composable
fun BeatGamePage(onBack: () -> Unit, onOpenTiles: () -> Unit, onCloseAll: () -> Unit = onBack) {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val tracks by container.library.tracks.collectAsStateWithLifecycle()
    val playState by container.playback.state.collectAsStateWithLifecycle()
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val accent = rememberStageAccent(MinigamePreview.track)

    // Leaving the page stops the preview song, unless the game itself is starting.
    val startingGame = remember { BooleanArray(1) }
    DisposableEffect(Unit) {
        BeatBubbles.inSection = true
        AeroSounds.minigameActive = true
        onDispose {
            BeatBubbles.inSection = false
            AeroSounds.minigameActive = false
            if (!startingGame[0] && MinigamePreview.isPreview(container.playback.state.value.current?.uri)) {
                container.playback.clearPlayer()
            }
        }
    }

    val current = playState.current
    val playable = current != null && !current.isRadio && current.durationMs >= 20_000L
    val shown = if (playable) current else null
    var notes by remember(shown?.uri) { mutableStateOf(shown?.let { NoteMap.cached(it.uri) }) }
    var analysisFinished by remember(shown?.uri) { mutableStateOf(shown == null || shown.let { NoteMap.cached(it.uri) } != null) }
    LaunchedEffect(shown?.uri) {
        if (shown != null && notes == null) notes = NoteMap.get(appContext, shown.uri)
        analysisFinished = true
        NoteMap.get(appContext, MinigamePreview.URI)
    }
    val status = remember(notes, settings.beatTuneFocus, settings.beatDensity) {
        notes?.let { found ->
            val picked = NoteMap.pick(found, settings.beatTuneFocus.coerceIn(0, 3))
            val tempo = found.bpm?.let { " \u00B7 %.0f BPM".format(it) } ?: ""
            "${picked.timesMs.size} bubbles$tempo"
        } ?: if (shown != null) "This song can't be analysed: the game follows the live sound." else ""
    }

    fun begin(useOwnMusic: Boolean) {
        AeroSounds.play(AeroSounds.Kind.Tap)
        if (useOwnMusic) {
            // The song you are on is the song of the game; with nothing playable, a shuffle of the library is used.
            val now = container.playback.state.value.current
            if (now == null || now.isRadio) {
                val songs = tracks.filter { !it.isRadio && it.durationMs in 30_000L..20L * 60_000L }
                if (songs.isNotEmpty()) container.playback.playShuffled(songs, from = "Beat Bubbles")
            }
        } else {
            container.playback.playQueue(listOf(MinigamePreview.track), 0, from = "Beat Bubbles")
        }
        // The song waits at 0:00 behind the intro menu (settings, Start); Start plays it from the very beginning.
        container.playback.pause()
        container.playback.seekTo(0L)
        BubbleGameMenu.paused = false
        BubbleGameMenu.intro = true
        startingGame[0] = true
        // The page stack stays as it is (the game hides the page while it runs), so leaving the game
        // returns to the screen it was started from.
        BeatBubbles.gameEnabled = true // this page starts the game; the Clear button on its own only clears the screen
        UiReveal.cleanScreen = true
    }

    Box(Modifier.fillMaxSize()) {
        GameStartScreen(
            mode = 0,
            accent = accent,
            songTitle = shown?.title.orEmpty(),
            songArtist = shown?.artist.orEmpty(),
            playable = playable,
            status = if (shown != null && analysisFinished && notes == null) context.getString(R.string.game_analysis_test_fallback) else status,
            analysing = shown != null && !analysisFinished,
            startEnabled = notes != null,
            onPlay = { begin(useOwnMusic = true) },
            onTest = { begin(useOwnMusic = false) },
            onBack = onBack,
        )
    }
}
