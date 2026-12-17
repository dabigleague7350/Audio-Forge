package com.biasnil.audioforge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.biasnil.audioforge.R
import com.biasnil.audioforge.playback.PlaybackState

/**
 * The iOS app's compact floating player: cover, title, play/pause and next,
 * with a thin progress line. Tap or swipe up for Now Playing.
 */
@Composable
fun MiniPlayerBar(state: PlaybackState, onOpenNowPlaying: () -> Unit, modifier: Modifier = Modifier) {
    val track = state.current ?: return
    val container = LocalAppContainer.current
    val playback = container.playback
    val position by rememberPlaybackPositionMs()
    // Redesigned Home (Settings -> Extras): the progress line is gold, like the golden bubble.
    val redesign by remember { container.store.settings.map { it.redesignMiniPlayer }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = false)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.35f),
        shape = RoundedCornerShape(50),
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Box(Modifier.clip(RoundedCornerShape(50)).aeroGloss(36.dp, strength = 0.6f)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenNowPlaying)
                    .pointerInput(Unit) {
                        var dragged = 0f
                        detectVerticalDragGestures(
                            onDragStart = { dragged = 0f },
                            onDragEnd = { if (dragged < -30f) onOpenNowPlaying() },
                            onVerticalDrag = { _, amount -> dragged += amount },
                        )
                    }
                    .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverImage(track, decodeSize = 40.dp, modifier = Modifier.size(40.dp))
                Spacer(Modifier.width(12.dp))
                val (title, subtitle) = nowPlayingText(track, state.liveTitle)
                Column(Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // Previous, play/pause, next: always in this order, left to right.
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = playback::previous) {
                            Icon(AppIcons.SkipPrevious, contentDescription = stringResource(R.string.previous))
                        }
                        IconButton(onClick = playback::togglePlayPause) {
                            Icon(
                                imageVector = if (state.isPlaying) AppIcons.Pause else AppIcons.Play,
                                contentDescription = stringResource(if (state.isPlaying) R.string.pause else R.string.play),
                            )
                        }
                        IconButton(onClick = playback::next) {
                            Icon(AppIcons.SkipNext, contentDescription = stringResource(R.string.next))
                        }
                    }
                }
            }
            // Thin progress line, inset from the rounded corners with round ends.
            val fraction = if (state.durationMs > 0) (position.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 30.dp, end = 30.dp, bottom = 6.dp)
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(if (redesign) androidx.compose.ui.graphics.Color(0xFF45E0D0) else MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}
