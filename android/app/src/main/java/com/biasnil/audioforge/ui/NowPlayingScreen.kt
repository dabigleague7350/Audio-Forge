package com.biasnil.audioforge.ui

import android.graphics.Bitmap
import com.biasnil.audioforge.data.Track

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.R
import com.biasnil.audioforge.data.AppSettings
import com.biasnil.audioforge.data.formatTime
import com.biasnil.audioforge.lyrics.LyricsState
import com.biasnil.audioforge.lyrics.SyncedLyricLine
import com.biasnil.audioforge.lyrics.currentLyricIndex
import com.biasnil.audioforge.playback.AbRepeat
import com.biasnil.audioforge.playback.PlaybackState
import com.biasnil.audioforge.playback.RepeatMode
import com.biasnil.audioforge.playback.ShuffleMode
import com.biasnil.audioforge.playback.SleepTimer
import com.biasnil.audioforge.ui.theme.AudioForgeTheme
import com.biasnil.audioforge.ui.theme.isDark
import com.biasnil.audioforge.ui.theme.themeStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private val RATES = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
private val SLEEP_MINUTES = listOf(15, 30, 45, 60)

/**
 * The full-screen player, laid out like the iOS app's: Love and Up next
 * on top, the cover (long-press for the song menu), title, seek bar,
 * transport, volume, and a row of extras (speed, lyrics, A-B repeat,
 * sleep timer). The background is the blurred cover tinted with its colour
 * (or the song's video wallpaper), and the controls take the cover's colour.
 */
@OptIn(ExperimentalFoundationApi::class) // basicMarquee, combinedClickable on older Compose versions
@Composable
fun NowPlayingScreen(onBack: () -> Unit, onOpenPage: (Page) -> Unit) {
    val container = LocalAppContainer.current
    val playback = container.playback
    val trackActions = LocalTrackActions.current
    val state by playback.state.collectAsStateWithLifecycle()
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val stats by container.songData.stats.collectAsStateWithLifecycle()
    val lyrics by container.lyrics.state.collectAsStateWithLifecycle()
    val radioFavorites by container.radio.favoriteIds.collectAsStateWithLifecycle()
    val track = state.current
    if (track == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    val cover by rememberCoverArt(track, decodeSize = 300.dp)
    val themeColor = remember(cover) { cover?.themeColor() }

    AudioForgeTheme(darkTheme = isDark(settings.appearance), style = settings.themeStyle, accent = themeColor) {
        val position by rememberPlaybackPositionMs()
        var showLyrics by rememberSaveable { mutableStateOf(false) }
        var showVisualizer by rememberSaveable { mutableStateOf(false) }
        val lyricsAvailable = lyrics is LyricsState.Plain || lyrics is LyricsState.Synced
        val lyricsMode = showLyrics && lyricsAvailable

        // Live video wallpaper: the song's own video, else the global one (see WallpaperRepository).
        val videoUri = if (settings.videoWallpaperEnabled) container.wallpapers.resolveVideoFor(track.uri, settings) else null
        var videoFailed by remember(videoUri) { mutableStateOf(false) }
        // Small blurred copy of the playing video's frames, for the backdrop.
        val backdropFrames = remember { BackdropFrames() }
        // The video lives in one place above the sliding covers, so a song change doesn't restart it
        // (the same wallpaper keeps playing). It only nudges sideways, in the direction of the change.
        var videoReady by remember(videoUri) { mutableStateOf(false) }
        val lastVideo = remember { arrayOfNulls<String>(1) }
        if (videoUri != null) lastVideo[0] = videoUri

        // Which way the last song change went (+1 next / auto-advance, -1 previous), so
        // the cover and title slide the right way. It resets itself a moment later.
        var slideDir by remember { mutableStateOf(1) }
        LaunchedEffect(slideDir) {
            if (slideDir != 1) {
                delay(900)
                slideDir = 1
            }
        }
        val songChange: AnimatedContentTransitionScope<Track>.() -> ContentTransform = {
            val dir = slideDir
            // Slides about two thirds of the width, with a long soft landing; the old
            // one fades out quickly so the two never look doubled up.
            (slideInHorizontally(tween<IntOffset>(520, easing = SOFT_LANDING)) { (it * 0.7f * dir).toInt() } +
                fadeIn(tween<Float>(360, delayMillis = 40, easing = LinearOutSlowInEasing))) togetherWith
                (slideOutHorizontally(tween<IntOffset>(520, easing = SOFT_LANDING)) { (-it * 0.7f * dir).toInt() } +
                    fadeOut(tween<Float>(240, easing = LinearOutSlowInEasing)))
        }

        val nudge = remember { Animatable(1f) }
        var nudgeDir by remember { mutableStateOf(1) }
        var firstSong by remember { mutableStateOf(true) }
        LaunchedEffect(track.uri) {
            if (firstSong) {
                firstSong = false
                return@LaunchedEffect
            }
            nudgeDir = slideDir
            nudge.snapTo(0f)
            nudge.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow))
        }

        // Warm the covers of the songs on either side of this one, once its slide has
        // finished, so the next skip slides in a finished cover instead of a placeholder.
        val coverLoader = container.coverArt
        val coverPx = with(LocalDensity.current) { 300.dp.roundToPx() }
        LaunchedEffect(track.uri) {
            delay(900)
            val queue = playback.queueState.value
            val neighbours = queue.upcoming.take(2).map { it.item } + queue.played.takeLast(1).map { it.item }
            for (other in neighbours) {
                try {
                    coverLoader.load(other, coverPx)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // a cover that won't load just stays a placeholder
                }
            }
        }

        // Waveform seek bar: worked out once per local song, in the background.
        val context = LocalContext.current
        val wantWaveform = settings.waveformSeekBar && !track.isRadio && !state.isLongTrack
        val waveformResult by produceState(WaveformResult(null, false), track.uri, wantWaveform) {
            if (!wantWaveform) {
                value = WaveformResult(null, true)
                return@produceState
            }
            val cached = Waveforms.cached(track.uri)
            value = WaveformResult(cached, cached != null)
            if (cached == null) {
                // The first seconds show up almost at once; the whole song replaces them.
                val whole = Waveforms.load(context, track.uri) { firstPart -> value = WaveformResult(firstPart, false) }
                value = WaveformResult(whole, true)
            }
        }
        // Until it has loaded the bar shows low placeholder bars; if it can't be made, the slider stays.
        val showWaveform = wantWaveform && (waveformResult.data != null || !waveformResult.finished)

        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Background: a soft, blurred copy of the cover tinted with its colour. The cover is
            // shrunk to a few pixels and scaled back up, which blurs it on every Android version
            // (Compose's blur() does nothing before Android 12). While the song's video plays,
            // a blurred copy of the video fades in over it, like a mirror of the wallpaper.
            cover?.let { bitmap ->
                val soft = remember(bitmap) { SoftBlur.fromCover(bitmap) }
                Image(
                    bitmap = soft,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Low,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.55f),
                )
            }
            val mirrorAlpha by animateFloatAsState(
                targetValue = if (backdropFrames.live && !lyricsMode && !showVisualizer) 0.7f else 0f,
                animationSpec = tween(600),
                label = "mirror",
            )
            if (mirrorAlpha > 0.01f) {
                VideoBackdrop(backdropFrames, Modifier.fillMaxSize().alpha(mirrorAlpha))
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f * mirrorAlpha / 0.7f)))
            }
            if (themeColor != null) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(themeColor.copy(alpha = 0.35f), Color.Transparent)))
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(horizontal = 28.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // A station's heart is its place in the Radio tab's Favorites.
                val station = track.station
                TopBar(
                    loved = if (station != null) station.uuid in radioFavorites else stats[track.uri]?.favorite == true,
                    onToggleLove = {
                        if (station != null) container.radio.toggleFavorite(station) else container.songData.toggleFavorite(track.uri)
                    },
                    onBack = onBack,
                    onUpNext = { onOpenPage(Page.UpNext) },
                    onFullLyrics = if (lyricsMode) ({ onOpenPage(Page.FullLyrics) }) else null,
                )

                if (lyricsMode) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CoverImage(track, decodeSize = 56.dp, modifier = Modifier.size(56.dp))
                        Spacer(Modifier.width(12.dp))
                        val (title, subtitle) = nowPlayingText(track, state.liveTitle)
                        TitleBlock(title, subtitle, large = false, modifier = Modifier.weight(1f))
                    }
                    LyricsContent(
                        lyrics = lyrics,
                        positionMs = position,
                        offsetMs = stats[track.uri]?.lyricsOffsetMs ?: 0L,
                        onSeek = playback::seekTo,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                } else {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        val side: Dp = min(min(maxWidth, maxHeight), 340.dp)
                        val roomWidth = maxWidth
                        val roomHeight = maxHeight
                        if (showVisualizer) {
                            NowPlayingVisualizer(track, themeColor ?: MaterialTheme.colorScheme.primary, cover, Modifier.size(side))
                        } else {
                            AnimatedContent(
                                targetState = track,
                                contentKey = { it.uri },
                                transitionSpec = songChange,
                                label = "cover",
                            ) { shown ->
                                // A song with a video gets a bigger card: the "Video size" setting runs
                                // from the cover's square (0) to filling the room the layout has (100).
                                val shownVideo = if (settings.videoWallpaperEnabled) container.wallpapers.resolveVideoFor(shown.uri, settings) else null
                                val hasVideo = shownVideo != null && !(shown.uri == track.uri && videoFailed)
                                val grow = if (hasVideo) settings.videoWallpaperSizePercent / 100f else 0f
                                val cardWidth = side + (roomWidth - side) * grow
                                val cardHeight = side + (roomHeight - side) * grow
                                Box(
                                    modifier = Modifier
                                        .size(cardWidth, cardHeight)
                                        .then(
                                            if (hasVideo && videoReady) Modifier
                                            else Modifier.shadow(24.dp, RoundedCornerShape(10.dp), spotColor = themeColor ?: Color.Black)
                                        )
                                        .clip(RoundedCornerShape(10.dp))
                                        .combinedClickable(onClick = {}, onLongClick = { if (!shown.isRadio) trackActions.showMenu(shown) }),
                                ) {
                                    // The cover stays underneath: it shows while the video loads,
                                    // and on its own if the video can't play. Once the video is up it
                                    // is hidden, so a song change doesn't show covers sliding behind it.
                                    CoverImage(
                                        track = shown,
                                        decodeSize = 300.dp,
                                        cornerRadius = 10.dp,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .alpha(if (hasVideo && videoReady) 0f else 1f),
                                    )
                                }
                            }
                            // The video: one player for the song that is playing, not recreated on song
                            // changes. It pauses with the music.
                            AnimatedVisibility(
                                visible = videoUri != null && !videoFailed,
                                enter = fadeIn(tween(350)),
                                exit = fadeOut(tween(350)),
                            ) {
                                val grow = settings.videoWallpaperSizePercent / 100f
                                val videoAlpha by animateFloatAsState(
                                    targetValue = if (videoReady) 1f else 0f,
                                    animationSpec = tween(300),
                                    label = "videoAlpha",
                                )
                                Box(
                                    modifier = Modifier
                                        .size(side + (roomWidth - side) * grow, side + (roomHeight - side) * grow)
                                        .graphicsLayer {
                                            val p = nudge.value
                                            val scale = 0.94f + 0.06f * p
                                            scaleX = scale
                                            scaleY = scale
                                            translationX = (1f - p) * 36.dp.toPx() * nudgeDir
                                            alpha = videoAlpha
                                        }
                                        .shadow(24.dp, RoundedCornerShape(10.dp), spotColor = themeColor ?: Color.Black)
                                        .clip(RoundedCornerShape(10.dp))
                                        .combinedClickable(onClick = {}, onLongClick = { if (!track.isRadio) trackActions.showMenu(track) }),
                                ) {
                                    lastVideo[0]?.let { videoToPlay ->
                                        VideoWallpaper(
                                            videoUri = videoToPlay,
                                            opacity = 1f,
                                            onFailed = { videoFailed = true },
                                            modifier = Modifier.fillMaxSize(),
                                            frames = backdropFrames,
                                            playing = state.isPlaying,
                                            onFirstFrame = { videoReady = true },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    AnimatedContent(
                        targetState = track,
                        contentKey = { it.uri },
                        transitionSpec = songChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = "title",
                    ) { shown ->
                        val (title, subtitle) = nowPlayingText(shown, state.liveTitle)
                        TitleBlock(title, subtitle, large = true, modifier = Modifier.fillMaxWidth())
                    }
                }

                // With the waveform on, the transport buttons sit on top of it (the playhead is
                // behind the play button); otherwise they go below the slider as before.
                val controls: @Composable () -> Unit = {
                    Controls(state, playback::cycleShuffleMode, { slideDir = -1; playback.previous() }, playback::togglePlayPause, { slideDir = 1; playback.next() }, playback::cycleRepeatMode)
                }
                val controlsOnWaveform = showWaveform && !track.isRadio
                if (track.isRadio) {
                    LiveBadge()
                } else {
                    ProgressBar(
                        state = state,
                        position = position,
                        onSeek = playback::seekTo,
                        useWaveform = showWaveform,
                        waveform = waveformResult.data,
                        positionNow = playback::positionMs,
                        overlay = if (controlsOnWaveform) controls else null,
                    )
                }
                if (state.isLongTrack && !track.isRadio) SkipButtons(onSkip = playback::skipBy)
                if (container.library.isAudiobook(track.uri)) BookBar(track, position, onOpenPage)
                if (!controlsOnWaveform) controls()
                VolumeRow(state.volumePercent, playback::setVolume, playback::saveVolume)
                Extras(
                    state = state,
                    live = track.isRadio,
                    lyricsAvailable = lyricsAvailable,
                    lyricsLoading = lyrics == LyricsState.Loading,
                    lyricsMode = lyricsMode,
                    onToggleLyrics = { showLyrics = !showLyrics },
                    visualizerOn = showVisualizer,
                    onToggleVisualizer = { showVisualizer = !showVisualizer },
                    onRate = playback::setRate,
                    onAbRepeat = playback::cycleAbRepeat,
                    onSleepTimer = playback::setSleepTimer,
                )
            }
        }
    }
}

/** Back and Love on the left; full-screen lyrics (in lyrics mode) and Up next on the right. */
@Composable
private fun TopBar(
    loved: Boolean,
    onToggleLove: () -> Unit,
    onBack: () -> Unit,
    onUpNext: () -> Unit,
    onFullLyrics: (() -> Unit)?,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(AppIcons.Back, contentDescription = stringResource(R.string.back))
        }
        IconButton(onClick = onToggleLove) {
            Icon(
                imageVector = if (loved) AppIcons.Heart else AppIcons.HeartOutline,
                contentDescription = stringResource(if (loved) R.string.unlove else R.string.love),
                tint = if (loved) Color(0xFFFF2D55) else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.weight(1f))
        if (onFullLyrics != null) {
            IconButton(onClick = onFullLyrics) {
                Icon(AppIcons.Fullscreen, contentDescription = stringResource(R.string.lyrics_full_screen))
            }
        }
        IconButton(onClick = onUpNext) {
            Icon(AppIcons.ListBullet, contentDescription = stringResource(R.string.up_next))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TitleBlock(title: String, artist: String, large: Boolean, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = if (large) Alignment.CenterHorizontally else Alignment.Start) {
        // Long titles scroll instead of wrapping (the desktop's title marquee).
        Text(
            text = title,
            style = if (large) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.basicMarquee(),
        )
        Text(
            text = artist.ifEmpty { stringResource(R.string.unknown_artist) },
            style = if (large) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/** Radio in place of the seek bar: a live stream has no position to show. */
@Composable
private fun LiveBadge() {
    Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.radio_live_badge),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color(0xFFE53935))
                .padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}

/**
 * Seek bar with elapsed and "-remaining" times; it seeks once, when you let go.
 * Either the plain slider or (setting on, local songs under 10 minutes) the
 * Poweramp-style waveform that fills as the song plays.
 */
@Composable
private fun ProgressBar(
    state: PlaybackState,
    position: Long,
    onSeek: (Long) -> Unit,
    useWaveform: Boolean,
    waveform: FloatArray?,
    positionNow: () -> Long,
    overlay: (@Composable () -> Unit)? = null,
) {
    var dragPositionMs by remember { mutableStateOf<Float?>(null) }
    val shown = dragPositionMs?.toLong() ?: position
    val duration = state.durationMs.toFloat().coerceAtLeast(1f)
    Column {
        if (useWaveform) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                WaveformSeekBar(
                    waveform = waveform,
                    durationMs = state.durationMs,
                    isPlaying = state.isPlaying,
                    positionMs = position,
                    positionNow = positionNow,
                    dragMs = dragPositionMs,
                    onDrag = { dragPositionMs = it },
                    onSeek = onSeek,
                    activeColor = MaterialTheme.colorScheme.primary,
                    inactiveColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f),
                    barAreaHeight = if (overlay != null) 104.dp else 44.dp,
                )
                overlay?.invoke()
            }
        } else {
            Slider(
                value = shown.toFloat().coerceIn(0f, duration),
                onValueChange = { dragPositionMs = it },
                onValueChangeFinished = {
                    dragPositionMs?.let { onSeek(it.toLong()) }
                    dragPositionMs = null
                },
                valueRange = 0f..duration,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
                ),
                modifier = Modifier.height(28.dp),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(shown), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "-" + formatTime((state.durationMs - shown).coerceAtLeast(0)),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** What the waveform loader found for the playing song: [finished] = it stopped trying, [data] null = no waveform. */
private class WaveformResult(val data: FloatArray?, val finished: Boolean)

/** ±15 s for long tracks (audiobooks, mixes). */
@Composable
private fun SkipButtons(onSkip: (Long) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(48.dp, Alignment.CenterHorizontally)) {
        SkipButton(AppIcons.Replay, stringResource(R.string.back_15)) { onSkip(-15_000) }
        SkipButton(AppIcons.Forward, stringResource(R.string.forward_15)) { onSkip(15_000) }
    }
}

@Composable
private fun SkipButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, modifier = Modifier.size(32.dp))
            Text("15", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun Controls(
    state: PlaybackState,
    onShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onRepeat: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val shuffleLabel = stringResource(
            when (state.shuffleMode) {
                ShuffleMode.Off -> R.string.mode_off
                ShuffleMode.Random -> R.string.shuffle_random
                ShuffleMode.Smart -> R.string.shuffle_smart
            }
        )
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onShuffle)
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val color = if (state.shuffleMode == ShuffleMode.Off) muted else accent
            Icon(AppIcons.Shuffle, contentDescription = stringResource(R.string.shuffle) + ": " + shuffleLabel, tint = color)
            Text(shuffleLabel, style = MaterialTheme.typography.labelSmall, color = color)
        }
        IconButton(onClick = onPrevious, modifier = Modifier.size(56.dp)) {
            Icon(AppIcons.FastRewind, stringResource(R.string.previous), Modifier.size(40.dp))
        }
        // White circle with a dark symbol, like play.circle.fill.
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface)
                .clickable(onClick = onPlayPause),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (state.isPlaying) AppIcons.Pause else AppIcons.Play,
                contentDescription = stringResource(if (state.isPlaying) R.string.pause else R.string.play),
                tint = MaterialTheme.colorScheme.background,
                modifier = Modifier.size(40.dp),
            )
        }
        IconButton(onClick = onNext, modifier = Modifier.size(56.dp)) {
            Icon(AppIcons.FastForward, stringResource(R.string.next), Modifier.size(40.dp))
        }
        val repeatLabel = stringResource(
            when (state.repeatMode) {
                RepeatMode.Off -> R.string.mode_off
                RepeatMode.All -> R.string.repeat_all
                RepeatMode.One -> R.string.repeat_one
            }
        )
        IconButton(onClick = onRepeat) {
            Icon(
                imageVector = if (state.repeatMode == RepeatMode.One) AppIcons.RepeatOne else AppIcons.Repeat,
                contentDescription = stringResource(R.string.repeat) + ": " + repeatLabel,
                tint = if (state.repeatMode == RepeatMode.Off) muted else accent,
            )
        }
    }
}

/** The app's own volume, up to 200% (above 100% boosts, and the bar turns orange). */
@Composable
private fun VolumeRow(volumePercent: Int, onVolume: (Int) -> Unit, onDone: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(AppIcons.Speaker, contentDescription = stringResource(R.string.volume), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(10.dp))
        Slider(
            value = volumePercent.toFloat(),
            onValueChange = { onVolume(it.roundToInt()) },
            onValueChangeFinished = onDone,
            valueRange = 0f..AppSettings.MAX_VOLUME_PERCENT.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = if (volumePercent > 100) Color(0xFFFF9500) else MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
            ),
            modifier = Modifier
                .weight(1f)
                .height(28.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = "$volumePercent%",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.width(44.dp),
        )
    }
}

/** Speed, lyrics, A-B repeat, sleep timer. */
@Composable
private fun Extras(
    state: PlaybackState,
    /** Radio: no speed or A-B repeat (a live stream). */
    live: Boolean,
    lyricsAvailable: Boolean,
    lyricsLoading: Boolean,
    lyricsMode: Boolean,
    onToggleLyrics: () -> Unit,
    visualizerOn: Boolean,
    onToggleVisualizer: () -> Unit,
    onRate: (Float) -> Unit,
    onAbRepeat: () -> Unit,
    onSleepTimer: (SleepTimer) -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val normal = MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Speed
        var speedMenu by remember { mutableStateOf(false) }
        if (!live) Box {
            Text(
                text = rateText(state.rate),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
                    .clickable { speedMenu = true }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
            DropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                RATES.forEach { rate ->
                    DropdownMenuItem(
                        text = { Text(rateText(rate), color = if (rate == state.rate) accent else Color.Unspecified) },
                        onClick = {
                            speedMenu = false
                            onRate(rate)
                        },
                    )
                }
            }
        }

        // Lyrics
        IconButton(onClick = onToggleLyrics, enabled = lyricsAvailable) {
            Icon(
                imageVector = AppIcons.Lyrics,
                contentDescription = stringResource(R.string.show_lyrics),
                tint = when {
                    lyricsMode -> accent
                    lyricsAvailable -> normal
                    lyricsLoading -> normal.copy(alpha = 0.6f)
                    else -> normal.copy(alpha = 0.3f)
                },
            )
        }

        // Visualizer (instead of the cover; not in lyrics mode)
        IconButton(onClick = onToggleVisualizer, enabled = !lyricsMode) {
            Icon(
                imageVector = AppIcons.Waveform,
                contentDescription = stringResource(R.string.visualizer),
                tint = when {
                    lyricsMode -> normal.copy(alpha = 0.3f)
                    visualizerOn -> accent
                    else -> normal
                },
            )
        }

        // A-B repeat
        val ab = state.abRepeat
        if (!live) Text(
            text = if (ab is AbRepeat.ASet) "A–" else "A–B",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = when (ab) {
                AbRepeat.Off -> normal
                is AbRepeat.ASet -> accent
                is AbRepeat.Looping -> Color.White
            },
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .then(if (ab is AbRepeat.Looping) Modifier.background(accent) else Modifier)
                .clickable(onClick = onAbRepeat)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        )

        // Sleep timer
        var sleepMenu by remember { mutableStateOf(false) }
        Box {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { sleepMenu = true }
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val on = state.sleepTimer != SleepTimer.Off
                Icon(
                    imageVector = AppIcons.Moon,
                    contentDescription = stringResource(R.string.sleep_timer),
                    tint = if (on) accent else normal,
                )
                state.sleepEndsAtMs?.let { end ->
                    Spacer(Modifier.width(4.dp))
                    SleepCountdown(end)
                }
            }
            DropdownMenu(expanded = sleepMenu, onDismissRequest = { sleepMenu = false }) {
                val pick: (SleepTimer) -> Unit = {
                    sleepMenu = false
                    onSleepTimer(it)
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.mode_off), color = if (state.sleepTimer == SleepTimer.Off) accent else Color.Unspecified) },
                    onClick = { pick(SleepTimer.Off) },
                )
                SLEEP_MINUTES.forEach { minutes ->
                    val selected = state.sleepTimer == SleepTimer.Minutes(minutes)
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.sleep_minutes, minutes), color = if (selected) accent else Color.Unspecified) },
                        onClick = { pick(SleepTimer.Minutes(minutes)) },
                    )
                }
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(R.string.sleep_end_of_song),
                            color = if (state.sleepTimer == SleepTimer.EndOfTrack) accent else Color.Unspecified,
                        )
                    },
                    onClick = { pick(SleepTimer.EndOfTrack) },
                )
            }
        }
    }
}

/** "12:34" left on the sleep timer, ticking. */
@Composable
private fun SleepCountdown(endsAtMs: Long) {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(endsAtMs) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    Text(
        text = formatTime(endsAtMs - now),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

private fun rateText(rate: Float): String =
    (if (rate == rate.toInt().toFloat()) rate.toInt().toString() else rate.toString().trimEnd('0')) + "×"

/**
 * The visualizer in place of the cover: the song's own GIF / video (or the
 * global one) if it has one, else the style chosen in Settings, in the
 * cover's colour. Its own composable, so ~30 frames a second only redraw this.
 */
@Composable
private fun NowPlayingVisualizer(track: Track, color: Color, cover: Bitmap?, modifier: Modifier = Modifier) {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val frame by rememberVisualizerFrame(active = true)
    val media = container.customMedia.resolveFor(track.uri, settings)
    var mediaFailed by remember(media?.uri) { mutableStateOf(false) }
    if (media != null && !mediaFailed) {
        CustomMediaView(media, frame.spinDegrees, onFailed = { mediaFailed = true }, modifier = modifier)
    } else {
        val image = remember(cover) { cover?.asImageBitmap() }
        VisualizerView(settings.visualizerStyle, frame, color, image, modifier)
    }
}
