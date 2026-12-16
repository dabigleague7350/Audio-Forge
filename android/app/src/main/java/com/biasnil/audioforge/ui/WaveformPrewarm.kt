package com.biasnil.audioforge.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.playback.PlaybackManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Works out waveforms before Now Playing is opened: this song, the next ones, then the rest of the library. */
@Composable
fun WaveformPrewarm() {
    val container = LocalAppContainer.current
    val context = LocalContext.current.applicationContext
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val tracks by container.library.tracks.collectAsStateWithLifecycle()
    val uri by remember { container.playback.state.map { it.current?.uri }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = null)
    val wanted = settings.waveformSeekBar
    LaunchedEffect(uri, wanted, tracks) {
        if (!wanted) return@LaunchedEffect
        delay(1500) // let the app and the song start first
        val soon = listOfNotNull(container.playback.state.value.current) +
            container.playback.queueState.value.upcoming.take(5).map { it.item }
        for (track in soon.asSequence() + tracks.asSequence()) {
            if (track.isRadio || track.durationMs >= PlaybackManager.LONG_TRACK_MS) continue
            if (Waveforms.stored(context, track.uri)) continue
            Waveforms.load(context, track.uri)
            delay(600)
        }
    }
}
