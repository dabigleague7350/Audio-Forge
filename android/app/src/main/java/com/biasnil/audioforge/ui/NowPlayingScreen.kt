package com.biasnil.audioforge.ui

import android.graphics.Bitmap
import com.biasnil.audioforge.data.Track

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.key
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.animation.AnimatedContent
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
import java.util.Locale
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import com.biasnil.audioforge.ui.theme.AudioForgeTheme
import com.biasnil.audioforge.ui.theme.isDark
import com.biasnil.audioforge.ui.theme.themeStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private val RATES = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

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

    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(settings.keepScreenOn) {
        val before = view.keepScreenOn
        if (settings.keepScreenOn) view.keepScreenOn = true
        onDispose { view.keepScreenOn = before }
    }

    val coverNow by rememberCoverArt(track, decodeSize = 400.dp)
    // The last cover stays until the next one has loaded, so nothing blanks between songs.
    val coverHold = remember { arrayOfNulls<Bitmap>(1) }
    if (coverNow != null) coverHold[0] = coverNow
    val cover = coverHold[0]
    val themeColor = remember(cover) { cover?.themeColor() }

    AudioForgeTheme(darkTheme = isDark(settings.appearance), style = settings.themeStyle, accent = themeColor) {
        // Read only where it's drawn (the seek bar, the lyrics), so the whole screen isn't
        // rebuilt four times a second.
        val positionState = rememberPlaybackPositionMs()
        var showLyrics by rememberSaveable { mutableStateOf(false) }
        var showVisualizer by rememberSaveable { mutableStateOf(false) }
        var showSourceLinks by rememberSaveable { mutableStateOf(false) }
        var gamePicker by rememberSaveable { mutableStateOf(false) }
        val lyricsAvailable = lyrics is LyricsState.Plain || lyrics is LyricsState.Synced
        val lyricsMode = showLyrics && lyricsAvailable

        // Live video wallpaper: the song's own video, else the global one (see WallpaperRepository).
        val wantedVideo = if (settings.videoWallpaperEnabled) container.wallpapers.resolveVideoFor(track.uri, settings) else null
        var failedVideos by remember { mutableStateOf(setOf<String>()) }
        val videoUri = wantedVideo?.takeIf { it !in failedVideos }
        // Small blurred copy of the playing video's frames, for the backdrop.
        val backdropFrames = remember { BackdropFrames() }
        var videoShowing by remember { mutableStateOf(false) }

        // Which way the last song change went (+1 next / auto-advance, -1 previous), so
        // the title slides the right way. It resets itself a moment later.
        var slideDir by remember { mutableStateOf(1) }
        LaunchedEffect(slideDir) {
            if (slideDir != 1) {
                delay(900)
                slideDir = 1
            }
        }
        val songChange: AnimatedContentTransitionScope<Track>.() -> ContentTransform = {
            val dir = slideDir
            // A plain slide, one layer move per frame: the new song comes in from the side it
            // is heading to and the old one leaves the other way. No fades, no zoom.
            slideInHorizontally(tween<IntOffset>(320, easing = FastOutSlowInEasing)) { (it * dir) } togetherWith
                slideOutHorizontally(tween<IntOffset>(320, easing = FastOutSlowInEasing)) { (-it * dir) }
        }

        // Warm the covers of the songs on either side of this one, once its change has
        // finished, so the next skip finds a finished cover instead of a placeholder.
        val coverLoader = container.coverArt
        val coverPx = with(LocalDensity.current) { 400.dp.roundToPx() }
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

        var editingExtras by remember { mutableStateOf(false) }
        val extraKeys = remember(settings.nowPlayingExtras) { NowPlayingExtras.resolve(settings.nowPlayingExtras) }

        val queue by playback.queueState.collectAsStateWithLifecycle()
        val counter = if (track.isRadio) null else {
            val at = queue.played.size + 1
            if (queue.continuesAfter) "$at" else "$at/${at + queue.upcoming.size}"
        }
        val loved = track.station.let { if (it != null) it.uuid in radioFavorites else stats[track.uri]?.favorite == true }
        val toggleLove = {
            val station = track.station
            if (station != null) container.radio.toggleFavorite(station) else container.songData.toggleFavorite(track.uri)
        }

        // With the waveform on, the transport buttons sit on top of it (the playhead is
        // behind the play button); otherwise they go below the slider as before.
        val controls: @Composable () -> Unit = {
            // A short screen (or a phone on its side) gets one size smaller everything, so the picture,
            // the waveform and the buttons all fit instead of the bars being squashed.
            val compact = LocalConfiguration.current.screenHeightDp < 700
            Controls(
                state = state,
                onPrevious = { slideDir = -1; playback.previous() },
                onPlayPause = playback::togglePlayPause,
                onNext = { slideDir = 1; playback.next() },
                onBack5 = { playback.skipBy(-5_000) },
                onForward5 = { playback.skipBy(5_000) },
                // Start the track over (Round 7), now a small button under the transport (Round 8).
                onReplay = {
                    AeroSounds.play(AeroSounds.Kind.Tap)
                    playback.seekTo(0L)
                    if (!playback.state.value.isPlaying) playback.togglePlayPause()
                },
                loved = loved,
                onToggleLove = toggleLove,
                onShuffle = playback::cycleShuffleMode,
                onRepeat = playback::cycleRepeatMode,
                dense = compact,
            )
        }
        // Round 8: the transport is its own block, so the buttons are never drawn on top of the waveform.
        val controlsOnWaveform = false
        // The seek bar and the transport buttons keep the same order in every language:
        // previous on the left, next on the right, time played on the left.
        val transport: @Composable (Dp) -> Unit = { waveHeight ->
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                val panel = MaterialTheme.colorScheme.primary
                val ink = MaterialTheme.colorScheme.onSurface
                Column(
                    Modifier
                        // Round 11: the wave bar and the transport are one deck now -- one rounder card,
                        // a label and a style switch at the top, the waveform taking most of the room, and
                        // the buttons sitting inside the same card instead of in a row underneath it.
                        .clip(RoundedCornerShape(34.dp))
                        .background(Brush.verticalGradient(listOf(panel.copy(alpha = 0.30f), panel.copy(alpha = 0.05f))))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.62f))
                        .border(1.dp, ink.copy(alpha = 0.14f), RoundedCornerShape(34.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (track.isRadio) "LIVE" else if (showWaveform) "WAVEFORM" else "TRACK",
                            color = ink.copy(alpha = 0.5f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.6.sp,
                        )
                        Spacer(Modifier.weight(1f))
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(ink.copy(alpha = 0.08f))
                                .clickable {
                                    AeroSounds.play(AeroSounds.Kind.Tap)
                                    container.store.update { it.copy(waveformSeekBar = !it.waveformSeekBar) }
                                }
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = if (settings.waveformSeekBar) "Bars" else "Wave",
                                color = ink.copy(alpha = 0.8f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    if (track.isRadio) {
                        LiveBadge()
                    } else {
                        ProgressBar(
                            state = state,
                            trackKey = track.uri,
                            position = positionState,
                            onSeek = playback::seekTo,
                            useWaveform = showWaveform,
                            waveform = waveformResult.data,
                            positionNow = playback::positionMs,
                            waveHeight = waveHeight,
                            overlay = if (controlsOnWaveform) controls else null,
                        )
                    }
                    if (state.isLongTrack && !track.isRadio) SkipButtons(onSkip = playback::skipBy)
                    if (container.library.isAudiobook(track.uri)) BookBar(track, positionState.value, onOpenPage)
                    if (!controlsOnWaveform) controls()
                }
            }
        }
        val extrasRow: @Composable () -> Unit = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Extras(
                keys = extraKeys,
                state = state,
                live = track.isRadio,
                lyricsAvailable = lyricsAvailable,
                lyricsLoading = lyrics == LyricsState.Loading,
                lyricsMode = lyricsMode,
                visualizerOn = showVisualizer,
                loved = loved,
                onToggleLove = toggleLove,
                onToggleLyrics = { showLyrics = !showLyrics },
                onToggleVisualizer = { showVisualizer = !showVisualizer },
                onRate = playback::setRate,
                onVolume = playback::setVolume,
                onVolumeDone = playback::saveVolume,
                onEdit = { editingExtras = true },
                counter = counter,
                slowedReverb = settings.slowedReverb,
            )
            }
        }

        val modeStrip: @Composable (Boolean) -> Unit = { showNav ->
            ModeStrip(
                state = state,
                showNav = showNav,
                onShuffle = playback::cycleShuffleMode,
                onRepeat = playback::cycleRepeatMode,
                onUpNext = { onOpenPage(Page.UpNext) },
                onBack = onBack,
                center = if (showNav) { mod ->
                    // The song's name sits in the option row itself, level with its buttons.
                    AnimatedContent(
                        targetState = track,
                        contentKey = { it.uri },
                        transitionSpec = songChange,
                        modifier = mod.clipToBounds(),
                        label = "title",
                    ) { shown ->
                        val (title, subtitle) = nowPlayingText(shown, state.liveTitle)
                        TitleBlock(title, subtitle, large = true, modifier = Modifier.fillMaxWidth())
                    }
                } else null,
            )
        }
        val bottomNav: @Composable () -> Unit = {
            BottomNav(
                editEnabled = !track.isRadio,
                albumEnabled = !track.isRadio,
                onEqualizer = { onOpenPage(Page.Equalizer) },
                onAlbum = { onOpenPage(Page.AlbumDetail(track.album)) },
                onEdit = { onOpenPage(Page.SongEditor(track.uri)) },
                // The minigames start from the dock now (the page closes this screen when a game begins).
                gameEnabled = !track.isRadio,
                onGame = { gamePicker = true },
                onFind = { showSourceLinks = true },
            )
        }

        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                // Round 11: the bubbles used to live on the library and nowhere else, so pop pop stopped
                // the moment a song was opened. They float here too, over the player, and they pop the
                // same way -- the only thing on this screen that answers a touch on empty space.
                .bubbleTaps()
                .background(MaterialTheme.colorScheme.background)
        ) {
            CompositionLocalProvider(LocalBackdropAnimated provides true) {
                BubbleField(Modifier.fillMaxSize())
            }
            // Turned on its side the screen is laid out in two halves (picture | controls, or controls | lyrics).
            val landscape = maxWidth > maxHeight
            val screenHeight = maxHeight
            // Background: a soft, blurred copy of the cover tinted with its colour. The cover is
            // shrunk to a few pixels and scaled back up, which blurs it on every Android version
            // (Compose's blur() does nothing before Android 12). While the song's video plays,
            // a blurred copy of the video fades in over it, like a mirror of the wallpaper.
            // Both change with a crossfade, never with a cut.
            val soft = remember(cover) { cover?.let { SoftBlur.fromCover(it) } }
            Crossfade(targetState = soft, animationSpec = tween(350), label = "softCover", modifier = Modifier.fillMaxSize()) { image ->
                if (image != null) {
                    Image(
                        bitmap = image,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        filterQuality = FilterQuality.Low,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.55f),
                    )
                }
            }
            val mirrorAlpha by animateFloatAsState(
                targetValue = if (backdropFrames.live && videoShowing && !lyricsMode && !showVisualizer) 0.7f else 0f,
                animationSpec = tween(700),
                label = "mirror",
            )
            if (mirrorAlpha > 0.01f) {
                VideoBackdrop(backdropFrames, Modifier.fillMaxSize().alpha(mirrorAlpha))
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f * mirrorAlpha / 0.7f)))
            }
            val tint by animateColorAsState(
                targetValue = themeColor?.copy(alpha = 0.35f) ?: Color.Transparent,
                animationSpec = tween(700),
                label = "tint",
            )
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(tint, Color.Transparent))))

            if (lyricsMode && landscape) {
                // Turned on its side with the lyrics open: the player (cover, title, transport, mode) on the left,
                // the lyrics big on the right in a calm dark panel of their own, so they stay easy to read.
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .systemBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Column(
                        Modifier.weight(0.60f).fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TopBar(
                            loved = loved,
                            onToggleLove = toggleLove,
                            onBack = onBack,
                            onUpNext = { onOpenPage(Page.UpNext) },
                            onFullLyrics = { onOpenPage(Page.FullLyrics) },
                        )
                        // The cover and the title side by side, so the left side has no empty corners.
                        Row(
                            Modifier.fillMaxWidth().weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            val coverSize = (screenHeight - 230.dp).coerceIn(90.dp, 260.dp)
                            CoverImage(track, decodeSize = coverSize, modifier = Modifier.size(coverSize), cornerRadius = 20.dp)
                            val (title, subtitle) = nowPlayingText(track, state.liveTitle)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                TitleBlock(title, subtitle, large = true, modifier = Modifier.fillMaxWidth())
                                extrasRow()
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            transport(62.dp)
                            modeStrip(false)
                        }
                    }
                    Box(
                        Modifier
                            .weight(0.40f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(28.dp))
                            .background(Color.Black.copy(alpha = 0.28f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        LyricsContent(
                            lyrics = lyrics,
                            positionMs = positionState.value,
                            offsetMs = stats[track.uri]?.lyricsOffsetMs ?: 0L,
                            onSeek = playback::seekTo,
                            modifier = Modifier.fillMaxSize(),
                            large = true,
                        )
                    }
                }
            } else if (lyricsMode) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .systemBarsPadding()
                        .padding(horizontal = 28.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    TopBar(
                        loved = loved,
                        onToggleLove = toggleLove,
                        onBack = onBack,
                        onUpNext = { onOpenPage(Page.UpNext) },
                        onFullLyrics = { onOpenPage(Page.FullLyrics) },
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CoverImage(track, decodeSize = 56.dp, modifier = Modifier.size(56.dp))
                        Spacer(Modifier.width(12.dp))
                        val (title, subtitle) = nowPlayingText(track, state.liveTitle)
                        TitleBlock(title, subtitle, large = false, modifier = Modifier.weight(1f))
                    }
                    LyricsContent(
                        lyrics = lyrics,
                        positionMs = positionState.value,
                        offsetMs = stats[track.uri]?.lyricsOffsetMs ?: 0L,
                        onSeek = playback::seekTo,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                    modeStrip(false)
                    transport(78.dp)
                    extrasRow()
                }
            } else {
                // The screen is cut in two. The upper half is only the picture: the live
                // wallpaper (or the cover, or the visualizer), edge to edge. Everything else
                // lives in the lower half.
                val roomWidth = maxWidth
                // The waveform and the art share the screen with the title, the transport and the dock:
                // both are capped, so tall phones do not get a huge picture and no room for the bars.
                // Round 11: the waveform is the thing you look at while a song plays, so it got the room: it nearly
                // doubled, and the deck it sits in grew with it.
                val deckWave = (maxHeight * 0.14f).coerceIn(76.dp, 118.dp)
                // The art/video always fills the stage. The size preference now controls only the
                // floating empty frame, which keeps the source cover's real aspect ratio.
                // Picture size (Settings > Wallpaper): 100% fills the whole stage edge to edge; less shows the cover, the
                // live wallpaper or the visualizer as a rounded card (down to 55%), with the colours of the page around it.
                val full = settings.videoWallpaperSizePercent >= 98
                val frameScale = (0.55f + 0.45f * settings.videoWallpaperSizePercent / 100f).coerceIn(0.55f, 1f)
                val frameShape = RoundedCornerShape(34.dp)
                val deckStage = (maxHeight * 0.38f).coerceIn(140.dp, 380.dp)
                val stage: @Composable (Modifier, Dp, Dp) -> Unit = { outer, roomWidth, stageHeight ->
                Box(
                    modifier = outer,
                    contentAlignment = Alignment.Center,
                ) {
                    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        val availableAspect = (maxWidth.value / maxHeight.value.coerceAtLeast(1f)).coerceAtLeast(0.1f)
                        val sourceAspect = cover?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: availableAspect
                        val frameWidth: Dp
                        val frameHeight: Dp
                        if (sourceAspect >= availableAspect) {
                            frameWidth = maxWidth * frameScale
                            frameHeight = frameWidth / sourceAspect
                        } else {
                            frameHeight = maxHeight * frameScale
                            frameWidth = frameHeight * sourceAspect
                        }
                        Box(
                            modifier = (if (full) Modifier.fillMaxSize() else Modifier
                                .size(frameWidth, frameHeight)
                                .shadow(14.dp, frameShape, clip = false, ambientColor = Color.Black, spotColor = Color.Black)
                                .clip(frameShape))
                                .pointerInput(track.uri) {
                                    detectTapGestures(onLongPress = { if (!track.isRadio) trackActions.showMenu(track) })
                                },
                        ) {
                    if (showVisualizer) {
                        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                            NowPlayingVisualizer(track, themeColor ?: MaterialTheme.colorScheme.primary, cover, Modifier.size(min(roomWidth - 60.dp, stageHeight - 110.dp) * (if (full) 1f else frameScale)))
                        }
                    } else {
                        // The cover is always underneath: it shows while a video loads, when a
                        // song has no video, and if a video can't play.
                        Crossfade(targetState = cover, animationSpec = tween(300), label = "stageCover", modifier = Modifier.fillMaxSize()) { bitmap ->
                            if (bitmap != null) {
                                val image = remember(bitmap) { bitmap.asImageBitmap() }
                                // Round 11: the artwork used to be cropped to fill the frame, so a square
                                // cover lost its top and bottom (or a tall one its sides) and the album was
                                // never seen whole. It is fitted instead -- the frame already matches the
                                // cover's own shape, and anything left over is the blurred backdrop showing
                                // through, not a cut.
                                Image(
                                    bitmap = image,
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    filterQuality = FilterQuality.Medium,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        WallpaperStage(
                            videoUri = videoUri,
                            playing = state.isPlaying,
                            frames = backdropFrames,
                            onFailed = { failed -> failedVideos = failedVideos + failed },
                            onShowing = { videoShowing = it },
                            // The wallpaper opacity setting: 100% is the video as it is, lower lets the cover show through.
                            modifier = Modifier.fillMaxSize().alpha(settings.videoWallpaperOpacityPercent / 100f),
                        )
                    }
                        }
                        // A thin light edge on the card when the picture is smaller than the stage.
                        if (!full) {
                            Box(
                                Modifier
                                    .size(frameWidth, frameHeight)
                                    .border(1.2.dp, Color.White.copy(alpha = 0.35f), frameShape),
                            )
                        }
                    }
                }
                }
                if (landscape) {
                    // Picture on the left, the whole player on the right.
                    stage(Modifier.align(Alignment.CenterStart).statusBarsPadding().fillMaxHeight().fillMaxWidth(0.42f), maxWidth * 0.42f, maxHeight)
                    val waveLand = ((maxHeight - 300.dp) * 0.72f).coerceIn(84.dp, 124.dp)
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .fillMaxWidth(0.58f)
                            .systemBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        modeStrip(true)
                        transport(waveLand)
                        extrasRow()
                        bottomNav()
                    }
                } else {
                    // Portrait (Round 8): a slim header, the picture as a rounded card with air round it,
                    // then the song centred under it with its cover ribbon, the transport, the extra buttons
                    // and the dock. Nothing bleeds off the edges and nothing sits where it hides a control.
                    val ink = MaterialTheme.colorScheme.onSurface
                    Column(Modifier.fillMaxSize().navigationBarsPadding().statusBarsPadding()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 2.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.42f))
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = onBack) {
                                Icon(AppIcons.ChevronRight, contentDescription = stringResource(R.string.back), tint = ink, modifier = Modifier.rotate(90f))
                            }
                            Text(
                                counter ?: "",
                                style = MaterialTheme.typography.labelLarge,
                                color = ink.copy(alpha = 0.7f),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { onOpenPage(Page.UpNext) }) {
                                Icon(AppIcons.ListBullet, contentDescription = stringResource(R.string.up_next), tint = ink)
                            }
                        }
                        // The picture: a card with room round it instead of a cover torn off at the edges.
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 6.dp),
                        ) {
                            stage(Modifier.fillMaxSize(), roomWidth, deckStage)
                        }
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            // The song, centred, and the album's own colours in a thin ribbon under it.
                            AnimatedContent(
                                targetState = track,
                                contentKey = { it.uri },
                                transitionSpec = songChange,
                                modifier = Modifier.fillMaxWidth().clipToBounds(),
                                label = "deckTitle",
                            ) { shown ->
                                val (title, subtitle) = nowPlayingText(shown, state.liveTitle)
                                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                    TitleBlock(title, subtitle, large = true, modifier = Modifier.fillMaxWidth())
                                    // Round 11: the five-colour ribbon read as a mistake -- five unrelated
                                    // stripes under the title. In its place, one soft bar in the cover's own
                                    // colour, fading out at both ends: a light, not a swatch card.
                                    val glow = themeColor ?: MaterialTheme.colorScheme.primary
                                    Box(
                                        Modifier
                                            .padding(top = 8.dp)
                                            .width(148.dp)
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(Color.Transparent, glow.copy(alpha = 0.9f), Color.Transparent)
                                                )
                                            ),
                                    )
                                }
                            }
                            transport(deckWave)
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { extrasRow() }
                            bottomNav()
                        }
                    }
                }
            }
        }

        if (gamePicker) {
            AlertDialog(
                onDismissRequest = { gamePicker = false },
                title = { Text("Minigames") },
                text = {
                    Column {
                        TextButton(onClick = { gamePicker = false; onOpenPage(Page.BeatGame) }) { Text("Bubbles Beat") }
                        TextButton(onClick = { gamePicker = false; onOpenPage(Page.BeatTiles) }) { Text("Tiles Beat") }
                        TextButton(onClick = { gamePicker = false; onOpenPage(Page.BeatCatch) }) { Text("Bubbles Orbit") }
                    }
                },
                confirmButton = { TextButton(onClick = { gamePicker = false }) { Text("Close") } },
            )
        }

        if (showSourceLinks) {
            AlertDialog(
                onDismissRequest = { showSourceLinks = false },
                title = { Text("Find this song on") },
                text = {
                    SourceLinkButtons(
                        artist = track.artist,
                        title = track.title,
                        modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                    )
                },
                confirmButton = { TextButton(onClick = { showSourceLinks = false }) { Text("Done") } },
            )
        }

        if (editingExtras) {
            ExtrasEditor(
                current = extraKeys,
                onDismiss = { editingExtras = false },
                onSave = { keys ->
                    editingExtras = false
                    container.store.update { it.copy(nowPlayingExtras = keys) }
                },
            )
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
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            modifier = Modifier.basicMarquee(),
        )
        Text(
            text = artist.ifEmpty { stringResource(R.string.unknown_artist) },
            style = if (large) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontStyle = if (large) FontStyle.Italic else null,
            letterSpacing = if (large) 0.6.sp else TextUnit.Unspecified,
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
    trackKey: String,
    position: State<Long>,
    onSeek: (Long) -> Unit,
    useWaveform: Boolean,
    waveform: FloatArray?,
    positionNow: () -> Long,
    waveHeight: Dp,
    overlay: (@Composable () -> Unit)? = null,
) {
    var dragPositionMs by remember { mutableStateOf<Float?>(null) }
    // Right after a seek the labels stay on the place you chose until the player reports it,
    // instead of flashing back to the old time for a moment.
    var pendingSeek by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(pendingSeek) {
        if (pendingSeek != null) {
            delay(700)
            pendingSeek = null
        }
    }
    val seek: (Long) -> Unit = {
        pendingSeek = it
        onSeek(it)
    }
    val shown = dragPositionMs?.toLong() ?: pendingSeek ?: position.value
    val duration = state.durationMs.toFloat().coerceAtLeast(1f)
    Column {
        if (useWaveform) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                WaveformSeekBar(
                    waveform = waveform,
                    trackKey = trackKey,
                    durationMs = state.durationMs,
                    isPlaying = state.isPlaying,
                    rate = state.rate,
                    positionNow = positionNow,
                    dragMs = dragPositionMs,
                    onDrag = { dragPositionMs = it },
                    onSeek = seek,
                    activeColor = MaterialTheme.colorScheme.primary,
                    inactiveColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f),
                    barAreaHeight = waveHeight,
                )
                overlay?.invoke()
            }
        } else {
            Slider(
                value = shown.toFloat().coerceIn(0f, duration),
                onValueChange = { dragPositionMs = it },
                onValueChangeFinished = {
                    dragPositionMs?.let { seek(it.toLong()) }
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
            Text(formatTime(shown), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text(
                "-" + formatTime((state.durationMs - shown).coerceAtLeast(0)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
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

/**
 * The transport row, three layers out from play: previous / next (a track), then the
 * double triangles that jump 5 seconds. Each sits in a soft circle; they're packed close to play.
 */
@Composable
private fun Controls(
    state: PlaybackState,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onBack5: () -> Unit,
    onForward5: () -> Unit,
    /** Starts the song again from its first second. */
    onReplay: () -> Unit,
    loved: Boolean,
    onToggleLove: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    /** Small screens (and phones on their side): one step smaller everywhere, so the bars fit. */
    dense: Boolean = false,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    val ghost = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)

    // A small round button: the switches that used to crowd the title now sit in one quiet row.
    @Composable
    fun Ghost(icon: ImageVector, description: String, tint: Color, onClick: () -> Unit) {
        Box(
            modifier = Modifier
                .size(if (dense) 34.dp else 38.dp)
                .clip(CircleShape)
                .background(ghost)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(if (dense) 18.dp else 20.dp))
        }
    }

    // A bigger round button for the two that step between songs.
    @Composable
    fun Round(size: Dp, icon: ImageVector, description: String, iconSize: Dp, onClick: () -> Unit) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(ghost)
                .border(1.dp, ink.copy(alpha = 0.18f), CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = description, tint = ink, modifier = Modifier.size(iconSize))
        }
    }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        // The three that move the song: previous, the big white play/pause, next. Centred, with air.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (dense) 16.dp else 26.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Round(if (dense) 44.dp else 52.dp, AppIcons.SkipPrevious, stringResource(R.string.previous), if (dense) 24.dp else 28.dp, onPrevious)
            // Round 9: the one button that matters. A white disc with a dark symbol, standing in a ring
            // of the accent colour and a soft halo, so it is the middle of the screen at a glance.
            Box(contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(if (dense) 84.dp else 96.dp)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.34f), accent.copy(alpha = 0.06f), Color.Transparent)))
                        .border(1.5.dp, accent.copy(alpha = 0.42f), CircleShape),
                )
                Box(
                    modifier = Modifier
                        .size(if (dense) 62.dp else 72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface)
                        .clickable(onClick = onPlayPause),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) AppIcons.Pause else AppIcons.Play,
                        contentDescription = stringResource(if (state.isPlaying) R.string.pause else R.string.play),
                        tint = MaterialTheme.colorScheme.background,
                        modifier = Modifier.size(if (dense) 30.dp else 36.dp),
                    )
                }
            }
            Round(if (dense) 44.dp else 52.dp, AppIcons.SkipNext, stringResource(R.string.next), if (dense) 24.dp else 28.dp, onNext)
        }
        // The switches, in one row under the transport: start over, -5 s, +5 s, shuffle, repeat, love.
        Row(
            modifier = Modifier.padding(top = if (dense) 6.dp else 9.dp),
            horizontalArrangement = Arrangement.spacedBy(if (dense) 6.dp else 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Round 9: reordered so the two modes frame the row. Shuffle on the far left and repeat next
            // to the heart; the three that touch the song itself (start over, -5 s, +5 s) sit together in
            // the middle, which is the order people reach for them in.
            Ghost(
                AppIcons.Shuffle,
                stringResource(R.string.shuffle),
                if (state.shuffleMode == ShuffleMode.Off) ink.copy(alpha = 0.5f) else accent,
                onShuffle,
            )
            Ghost(AppIcons.Replay, stringResource(R.string.replay_song), ink.copy(alpha = 0.8f), onReplay)
            Ghost(AppIcons.FastRewind, "-5 s", ink.copy(alpha = 0.8f), onBack5)
            Ghost(AppIcons.FastForward, "+5 s", ink.copy(alpha = 0.8f), onForward5)
            Ghost(
                if (state.repeatMode == RepeatMode.One) AppIcons.RepeatOne else AppIcons.Repeat,
                stringResource(R.string.repeat),
                if (state.repeatMode == RepeatMode.Off) ink.copy(alpha = 0.5f) else accent,
                onRepeat,
            )
            Ghost(
                if (loved) AppIcons.Heart else AppIcons.HeartOutline,
                stringResource(if (loved) R.string.unlove else R.string.love),
                if (loved) Color(0xFFFF2D55) else ink.copy(alpha = 0.5f),
                onToggleLove,
            )
        }
    }
}

/**
 * The strip right under the picture: up next and shuffle on one side, repeat and
 * "close the player" on the other. In lyrics mode the top bar already has up next and back.
 */
@Composable
private fun ModeStrip(
    state: PlaybackState,
    showNav: Boolean,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onUpNext: () -> Unit,
    onBack: () -> Unit,
    /** The song's name, between shuffle and repeat (gets the weight modifier). */
    center: (@Composable (Modifier) -> Unit)? = null,
) {
    val accent = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(Modifier.fillMaxWidth().heightIn(min = if (center != null) 60.dp else 44.dp), verticalAlignment = Alignment.CenterVertically) {
            if (showNav) {
                IconButton(onClick = onUpNext) {
                    Icon(AppIcons.ListBullet, contentDescription = stringResource(R.string.up_next), tint = muted)
                }
            }
            val shuffleLabel = stringResource(
                when (state.shuffleMode) {
                    ShuffleMode.Off -> R.string.mode_off
                    ShuffleMode.Random -> R.string.shuffle_random
                    ShuffleMode.Smart -> R.string.shuffle_smart
                }
            )
            val shuffleColor = if (state.shuffleMode == ShuffleMode.Off) muted else accent
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onShuffle)
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(AppIcons.Shuffle, contentDescription = stringResource(R.string.shuffle) + ": " + shuffleLabel, tint = shuffleColor, modifier = Modifier.size(22.dp))
                Text(shuffleLabel, style = MaterialTheme.typography.labelSmall, color = shuffleColor)
            }
            if (center != null) center(Modifier.weight(1f).padding(horizontal = 6.dp)) else Spacer(Modifier.weight(1f))
            val repeatLabel = stringResource(
                when (state.repeatMode) {
                    RepeatMode.Off -> R.string.mode_off
                    RepeatMode.All -> R.string.repeat_all
                    RepeatMode.One -> R.string.repeat_one
                }
            )
            val repeatColor = if (state.repeatMode == RepeatMode.Off) muted else accent
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onRepeat)
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = if (state.repeatMode == RepeatMode.One) AppIcons.RepeatOne else AppIcons.Repeat,
                    contentDescription = stringResource(R.string.repeat) + ": " + repeatLabel,
                    tint = repeatColor,
                    modifier = Modifier.size(22.dp),
                )
                Text(repeatLabel, style = MaterialTheme.typography.labelSmall, color = repeatColor)
            }
            if (showNav) {
                IconButton(onClick = onBack) {
                    // The collapse arrow: points down, like closing a sheet.
                    Icon(AppIcons.ChevronRight, contentDescription = stringResource(R.string.back), tint = muted, modifier = Modifier.rotate(90f))
                }
            }
        }
    }
}

/** Equalizer, the song's album, and the song editor, in a bar along the bottom. */
@Composable
private fun BottomNav(
    editEnabled: Boolean,
    albumEnabled: Boolean,
    onEqualizer: () -> Unit,
    onAlbum: () -> Unit,
    onEdit: () -> Unit,
    gameEnabled: Boolean = true,
    onGame: () -> Unit = {},
    onFind: () -> Unit = {},
) {
    val content = MaterialTheme.colorScheme.onSurface
    @Composable
    fun Item(modifier: Modifier, icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
        val tint = if (enabled) content else content.copy(alpha = 0.35f)
        Column(
            modifier = modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(enabled = enabled, onClick = onClick)
                .padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.42f))
            .padding(horizontal = 4.dp, vertical = 1.dp),
    ) {
        Item(Modifier.weight(1f), AppIcons.Equalizer, stringResource(R.string.tab_equalizer), true, onEqualizer)
        Item(Modifier.weight(1f), AppIcons.Album, stringResource(R.string.tab_albums), albumEnabled, onAlbum)
        Item(Modifier.weight(1f), AppIcons.Cut, stringResource(R.string.editor_title), editEnabled, onEdit)
        Item(Modifier.weight(1f), AppIcons.Search, "Find", true, onFind)
        Item(Modifier.weight(1f), AppIcons.Gamepad, "Games", gameEnabled, onGame)
    }
}

/** The equalizer on its own page, opened from the bottom bar of Now Playing. */
@Composable
fun EqualizerPage(onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(AppIcons.Back, contentDescription = stringResource(R.string.back)) }
            Text(stringResource(R.string.tab_equalizer), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.weight(1f)) { EqualizerTab() }
    }
}

/** The buttons that can sit in the row under the controls, and which ones do by default. */
object NowPlayingExtras {
    const val LOVE = "love"
    const val SPEED = "speed"
    const val LYRICS = "lyrics"
    const val VISUALIZER = "visualizer"
    const val VOLUME = "volume"

    val all = listOf(LOVE, SPEED, LYRICS, VISUALIZER, VOLUME)
    val default = listOf(LOVE, SPEED, LYRICS, VISUALIZER)

    /** The saved choice (unknown names dropped, no repeats), or the default set. */
    fun resolve(saved: List<String>?): List<String> =
        saved?.filter { it in all }?.distinct()?.takeIf { it.isNotEmpty() } ?: default
}

/** One slot of the row: tap = the button, long-press = customize the row. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExtraSlot(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .height(42.dp)
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(21.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.45f))
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f), RoundedCornerShape(21.dp))
            .combinedClickable(enabled = enabled, onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/**
 * The row under the controls: the buttons you picked, in the order you picked
 * (long-press any of them to change that). Back, love and up next live here now that the
 * top bar is gone.
 */
@Composable
private fun Extras(
    keys: List<String>,
    state: PlaybackState,
    /** Radio: no speed or A-B repeat (a live stream). */
    live: Boolean,
    lyricsAvailable: Boolean,
    lyricsLoading: Boolean,
    lyricsMode: Boolean,
    visualizerOn: Boolean,
    loved: Boolean,
    onToggleLove: () -> Unit,
    onToggleLyrics: () -> Unit,
    onToggleVisualizer: () -> Unit,
    onRate: (Float) -> Unit,
    onVolume: (Int) -> Unit,
    onVolumeDone: () -> Unit,
    onEdit: () -> Unit,
    /** "3/25" next to the heart (null = hidden). */
    counter: String? = null,
    /** "Slowed + reverb" is on (the speed label says so below 1x). */
    slowedReverb: Boolean = false,
) {
    val accent = MaterialTheme.colorScheme.primary
    val normal = MaterialTheme.colorScheme.onSurface
    val visible = keys.filter { key -> key != NowPlayingExtras.SPEED || !live }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (item in visible) key(item) {
            val slot = Modifier.weight(1f)
            when (item) {
                NowPlayingExtras.LOVE -> ExtraSlot(Modifier.weight(if (counter != null) 1.6f else 1f), onClick = onToggleLove, onLongClick = onEdit) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (loved) AppIcons.Heart else AppIcons.HeartOutline,
                            contentDescription = stringResource(if (loved) R.string.unlove else R.string.love),
                            tint = if (loved) Color(0xFFFF2D55) else normal,
                        )
                        if (counter != null) {
                            Spacer(Modifier.width(6.dp))
                            Text(counter, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = normal, maxLines = 1)
                        }
                    }
                }
                NowPlayingExtras.SPEED -> {
                    // Any speed from 0.25× to 4×: a bar, not a list of fixed choices. Tap the number for 1×.
                    Column(Modifier.weight(2.6f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            // Round 9: just the speed. Slowing a song is not a promise of reverb, so the label says the number.
                            text = rateText(state.rate),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { onRate(1f) }
                                .padding(horizontal = 8.dp),
                        )
                        Slider(
                            value = state.rate.coerceIn(0.25f, 4f),
                            onValueChange = { onRate(it) },
                            valueRange = 0.25f..4f,
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = accent,
                                inactiveTrackColor = normal.copy(alpha = 0.2f),
                            ),
                            modifier = Modifier.height(24.dp),
                        )
                    }
                }
                NowPlayingExtras.LYRICS -> ExtraSlot(slot, enabled = lyricsAvailable, onClick = onToggleLyrics, onLongClick = onEdit) {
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
                NowPlayingExtras.VISUALIZER -> ExtraSlot(slot, enabled = !lyricsMode, onClick = onToggleVisualizer, onLongClick = onEdit) {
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
                NowPlayingExtras.VOLUME -> {
                    var menu by remember { mutableStateOf(false) }
                    ExtraSlot(slot, onClick = { menu = true }, onLongClick = onEdit) {
                        Icon(
                            AppIcons.Speaker,
                            contentDescription = stringResource(R.string.volume),
                            tint = if (state.volumePercent > 100) Color(0xFFFF9500) else normal,
                        )
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false; onVolumeDone() }) {
                            // The app's own volume, up to 200% (above 100% boosts, and the bar turns orange).
                            Row(
                                modifier = Modifier.width(260.dp).padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Slider(
                                    value = state.volumePercent.toFloat(),
                                    onValueChange = { onVolume(it.roundToInt()) },
                                    onValueChangeFinished = onVolumeDone,
                                    valueRange = 0f..AppSettings.MAX_VOLUME_PERCENT.toFloat(),
                                    colors = SliderDefaults.colors(
                                        thumbColor = Color.White,
                                        activeTrackColor = if (state.volumePercent > 100) Color(0xFFFF9500) else accent,
                                        inactiveTrackColor = normal.copy(alpha = 0.2f),
                                    ),
                                    modifier = Modifier.weight(1f).height(28.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${state.volumePercent}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.width(44.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Pick which buttons the row shows and in what order. */
@Composable
private fun ExtrasEditor(current: List<String>, onDismiss: () -> Unit, onSave: (List<String>) -> Unit) {
    // Everything, with the chosen ones first in their order, then the unused ones.
    var order by remember { mutableStateOf(current + NowPlayingExtras.all.filter { it !in current }) }
    var on by remember { mutableStateOf(current.toSet()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Customize buttons") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                order.forEachIndexed { index, key ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = key in on, onCheckedChange = { checked -> on = if (checked) on + key else on - key })
                        Text(extraLabel(key), modifier = Modifier.weight(1f))
                        IconButton(
                            enabled = index > 0,
                            onClick = { order = order.toMutableList().also { list -> list.add(index - 1, list.removeAt(index)) } },
                        ) { Icon(AppIcons.ChevronRight, contentDescription = null, modifier = Modifier.rotate(-90f)) }
                        IconButton(
                            enabled = index < order.lastIndex,
                            onClick = { order = order.toMutableList().also { list -> list.add(index + 1, list.removeAt(index)) } },
                        ) { Icon(AppIcons.ChevronRight, contentDescription = null, modifier = Modifier.rotate(90f)) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(order.filter { it in on }) }) { Text(stringResource(R.string.done)) } },
        dismissButton = {
            TextButton(onClick = {
                order = NowPlayingExtras.default + NowPlayingExtras.all.filter { it !in NowPlayingExtras.default }
                on = NowPlayingExtras.default.toSet()
            }) { Text("Reset") }
        },
    )
}

@Composable
private fun extraLabel(key: String): String = when (key) {
    NowPlayingExtras.LOVE -> stringResource(R.string.love)
    NowPlayingExtras.SPEED -> "Speed"
    NowPlayingExtras.LYRICS -> stringResource(R.string.show_lyrics)
    NowPlayingExtras.VISUALIZER -> stringResource(R.string.visualizer)
    else -> stringResource(R.string.volume)
}

private fun rateText(rate: Float): String =
    String.format(Locale.US, "%.2f", rate).trimEnd('0').trimEnd('.') + "×"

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
