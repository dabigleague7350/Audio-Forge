package com.biasnil.audioforge.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.playback.SleepTimer
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The sleep timer picker, opened from the bar under Now Playing (it used to be a tile on Home). */
@Composable
fun SleepTimerDialog(onDismiss: () -> Unit) {
    val playback = LocalAppContainer.current.playback
    val sleep by remember { playback.state.map { it.sleepTimer }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = SleepTimer.Off)
    val choices = listOf(
        "Off" to SleepTimer.Off,
        "15 minutes" to SleepTimer.Minutes(15),
        "30 minutes" to SleepTimer.Minutes(30),
        "45 minutes" to SleepTimer.Minutes(45),
        "60 minutes" to SleepTimer.Minutes(60),
        "90 minutes" to SleepTimer.Minutes(90),
        "End of this song" to SleepTimer.EndOfTrack,
    )
    PickerDialog(
        title = "Sleep timer",
        options = choices.map { (label, timer) -> label to { playback.setSleepTimer(timer); Unit } },
        highlighted = choices.indexOfFirst { it.second == sleep }.takeIf { it >= 0 },
        onDismiss = onDismiss,
    )
}

/** Pick a decade and a mix of its songs plays (it used to be a tile on Home). */
@Composable
fun DecadesDialog(onDismiss: () -> Unit) {
    val container = LocalAppContainer.current
    val playback = container.playback
    val context = LocalContext.current
    val tracks by container.library.tracks.collectAsStateWithLifecycle()
    val decades = remember(tracks) {
        tracks
            .filter { !it.isRadio && it.durationMs in 30_000L..20L * 60_000L && it.year in 1900..2100 }
            .groupBy { it.year / 10 * 10 }
            .filterValues { it.size >= 5 }
            .toSortedMap()
    }
    if (decades.isEmpty()) {
        LaunchedEffect(Unit) {
            android.widget.Toast.makeText(context, "Nothing here yet", android.widget.Toast.LENGTH_SHORT).show()
            onDismiss()
        }
        return
    }
    PickerDialog(
        title = "Pick a decade",
        options = decades.map { (decade, list) ->
            "${decade}s  \u00B7  ${list.size} songs" to {
                playback.playQueue(list.shuffled().take(40), 0, from = "${decade}s")
                Unit
            }
        },
        highlighted = null,
        onDismiss = onDismiss,
    )
}
