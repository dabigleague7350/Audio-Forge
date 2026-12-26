package com.biasnil.audioforge.ui

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.data.Track
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

/** How long a change of song waits for the new cover before showing the stand-in instead. */
private const val COVER_PATIENCE_MS = 450L

/** A song together with its cover, once that is known. */
internal class SettledCover(
    val track: Track,
    val cover: Bitmap?,
    /** False only until the first answer: [cover] is null because nobody knows yet, not because there is none. */
    val known: Boolean,
)

/**
 * The cover to show for [track], changing in one step: the previous song's stays until the new one's
 * has loaded (or turned out not to exist), so a skip is a single change of picture. Without this the
 * old art lingered under the new title, or the card blanked and then jumped. A slow cover (a station's
 * logo off the web) is given up on after [COVER_PATIENCE_MS] and put on when it arrives.
 */
@Composable
internal fun rememberSettledCover(track: Track, decodeSize: Dp): State<SettledCover> {
    val loader = LocalAppContainer.current.coverArt
    val sizePx = with(LocalDensity.current) { decodeSize.roundToPx() }
    val version by loader.version.collectAsStateWithLifecycle() // reload after a cover change
    val settled = remember {
        val first = loader.cached(track, sizePx)
        mutableStateOf(SettledCover(track, first, known = first != null))
    }
    LaunchedEffect(track.uri, sizePx, version) {
        val ready = loader.cached(track, sizePx)
        if (ready != null) {
            settled.value = SettledCover(track, ready, known = true)
            return@LaunchedEffect
        }
        coroutineScope {
            val loading = async { loader.load(track, sizePx) }
            val inTime = withTimeoutOrNull(COVER_PATIENCE_MS) { loading.join() } != null
            if (!inTime && settled.value.track.uri != track.uri) {
                settled.value = SettledCover(track, null, known = true)
            }
            settled.value = SettledCover(track, loading.await(), known = true)
        }
    }
    return settled
}
