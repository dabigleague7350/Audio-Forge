package com.biasnil.audioforge.ui

import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.Layout
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import android.graphics.Bitmap
import com.biasnil.audioforge.data.Track

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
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
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import kotlinx.coroutines.Job
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val RATES = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

/**
 * The full-screen player, laid out like the iOS app's: the cover (long-press
 * for the song menu), title, seek bar,
 * transport, volume, and a row of extras (speed, lyrics, A-B repeat,
 * sleep timer). The background is the blurred cover tinted with its colour
 * (or the song's video wallpaper), and the controls take the cover's colour.
 */
private var showOriginalShape by mutableStateOf(false)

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

    // The picture changes in one step, when the next song's cover is ready (or known to be missing).
    val settledCover = rememberSettledCover(track, decodeSize = 400.dp)
    val cover = settledCover.value.cover
    val themeColor = remember(cover) { cover?.themeColor() }

    AudioForgeTheme(darkTheme = true, style = settings.themeStyle, accent = themeColor) {
        // Read only where it's drawn (the seek bar, the lyrics), so the whole screen isn't
        // rebuilt four times a second.
        val positionState = rememberPlaybackPositionMs()
        var showLyrics by rememberSaveable { mutableStateOf(false) }
        var showVisualizer by rememberSaveable { mutableStateOf(false) }
        var showSourceLinks by rememberSaveable { mutableStateOf(false) }
        var gamePicker by rememberSaveable { mutableStateOf(false) }
        var sleepPicker by rememberSaveable { mutableStateOf(false) }
        val lyricsAvailable = lyrics is LyricsState.Plain || lyrics is LyricsState.Synced
        val lyricsMode = showLyrics && lyricsAvailable

        // Live video wallpaper: the song's own video, else the global one (see WallpaperRepository).
        val wantedVideo = if (settings.videoWallpaperEnabled) container.wallpapers.resolveVideoFor(track.uri, settings) else null
        var failedVideos by remember { mutableStateOf(setOf<String>()) }
        val videoUri = wantedVideo?.takeIf { it !in failedVideos }
        // Small blurred copy of the playing video's frames, for the backdrop.
        val backdropFrames = remember { BackdropFrames() }
        var videoShowing by remember { mutableStateOf(false) }
        // The playing video's width / height once known.
        var videoAspect by remember { mutableStateOf(0f) }
        // A new wallpaper reports its own shape; until then the card follows the cover, not the last video.
        LaunchedEffect(videoUri) { videoAspect = 0f }
        // Live wallpaper colours: while a video plays, the page's tint and accent are read off its frames
        // (the same small blurred copy that feeds the mirror backdrop), sampled about once a second and
        // eased between samples, so the background follows the video instead of the static cover.
        val videoColour by produceState<Color?>(null, backdropFrames, videoUri) {
            value = null
            while (true) {
                delay(900)
                if (videoUri != null && backdropFrames.live) {
                    backdropFrames.dominantColour()?.let { sample ->
                        // Small colour fluctuations should not keep rebuilding the playback controls.
                        val shown = value
                        if (shown == null ||
                            abs(shown.red - sample.red) + abs(shown.green - sample.green) + abs(shown.blue - sample.blue) > 0.15f
                        ) {
                            value = sample
                        }
                    }
                }
            }
        }
        val liveColour = if (videoUri != null && videoShowing && backdropFrames.live && !showVisualizer) videoColour else null
        val pageAccentFade = animateColorAsState(
            targetValue = liveColour ?: themeColor ?: MaterialTheme.colorScheme.primary,
            animationSpec = MotionTokens.ambientLongTween(),
            label = "pageAccent",
        )
        // The theme is rebuilt whenever its accent changes, so while a video plays the accent moves in
        // small steps instead of on every frame.
        val pageAccent by remember(pageAccentFade) { derivedStateOf { pageAccentFade.value.stepped() } }

        // Which way the last song change went (+1 next / auto-advance, -1 previous), so
        // the title slides the right way. It resets itself a moment later.
        var slideDir by remember { mutableStateOf(1) }
        LaunchedEffect(track.uri, slideDir) {
            if (slideDir != 1) {
                delay(MotionTokens.directionHoldMs.toLong())
                slideDir = 1
            }
        }
        // The old name leaves quickly and the new one follows it in from the side the song came from. Text is
        // only moved and faded (scaling it made it shimmer), and the two barely overlap, so no doubled words.
        val songChange: AnimatedContentTransitionScope<Track>.() -> ContentTransform = {
            val dir = slideDir.coerceIn(-1, 1)
            (fadeIn(tween(MotionTokens.contentMs, delayMillis = 90, easing = MotionTokens.softLanding)) +
                slideInHorizontally(tween(MotionTokens.stageMs, delayMillis = 60, easing = MotionTokens.softLanding)) { it * dir / 8 }) togetherWith
                (fadeOut(tween(110, easing = MotionTokens.crispExit)) +
                    slideOutHorizontally(tween(MotionTokens.microMs, easing = MotionTokens.crispExit)) { -it * dir / 12 })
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
        val waveformResult by produceState(WaveformResult(track.uri, null, false), track.uri, wantWaveform) {
            if (!wantWaveform) {
                value = WaveformResult(track.uri, null, true)
                return@produceState
            }
            val cached = Waveforms.cached(track.uri)
            if (cached != null) {
                value = WaveformResult(track.uri, cached, true)
            } else {
                // Keep the last bars up until the new ones are ready, so the waveform never goes flat.
                val hadBars = value.data != null
                // The first seconds show up almost at once; the whole song replaces them.
                val whole = Waveforms.load(context, track.uri) { firstPart -> if (!hadBars) value = WaveformResult(track.uri, firstPart, false) }
                value = WaveformResult(track.uri, whole, true)
            }
        }
        // Until the new song's answer is in, the last bars stay up (unless this song's are already at hand).
        val current = waveformResult.uri == track.uri
        val waveform = if (current) waveformResult.data else Waveforms.cached(track.uri) ?: waveformResult.data
        // Until it has loaded the bar shows low placeholder bars; if it can't be made, the slider stays.
        val showWaveform = wantWaveform && (waveform != null || !current || !waveformResult.finished)

        val extraKeys = remember(settings.nowPlayingExtras) { NowPlayingExtras.resolve(settings.nowPlayingExtras) }
        var skipPulse by remember { mutableStateOf(0) }
        var skipDirection by remember { mutableStateOf(1) }
        var skipTargetMs by remember { mutableStateOf(0L) }
        fun skip(deltaMs: Long) {
            skipDirection = if (deltaMs < 0L) -1 else 1
            val duration = playback.state.value.durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
            skipTargetMs = (playback.positionMs() + deltaMs).coerceIn(0L, duration)
            skipPulse++
            playback.seekTo(skipTargetMs)
        }

        val coverSwipe = remember { Animatable(0f) }
        // While a swipe flies the card off it keeps the picture it had; the next one is put on out of sight.
        var swipeHold by remember { mutableStateOf<SettledCover?>(null) }
        var swiping by remember { mutableStateOf(false) }
        val swipeScope = androidx.compose.runtime.rememberCoroutineScope()
        // The pull gesture outlives a change of song, so it reads these through state.
        val trackNow by rememberUpdatedState(track)
        val backNow by rememberUpdatedState(onBack)
        val openPageNow by rememberUpdatedState(onOpenPage)
        // The title opens the song editor, the artist opens the artist's page.
        fun editorFor(t: Track): (() -> Unit)? = if (t.isRadio) null else ({ onOpenPage(Page.SongEditor(t.uri)) })
        fun artistFor(t: Track): (() -> Unit)? = if (t.isRadio || t.artist.isBlank()) null else ({ onOpenPage(Page.ArtistDetail(t.artist)) })

        val queue by playback.queueState.collectAsStateWithLifecycle()
        val counter = if (track.isRadio) null else {
            val at = queue.played.size + 1
            if (queue.continuesAfter) "$at" else "$at/${at + queue.upcoming.size}"
        }
        // The transport buttons have their own row under the waveform and times.
        val controls: @Composable () -> Unit = {
            // A short or narrow screen (or a phone on its side) gets one size smaller everything, so the picture,
            // the waveform and the buttons all fit instead of the bars being squashed.
            val screen = LocalConfiguration.current
            val compact = screen.screenHeightDp < 700 || screen.screenWidthDp < 360
            Controls(
                state = state,
                onPrevious = { slideDir = -1; playback.previous() },
                onPlayPause = playback::togglePlayPause,
                onNext = { slideDir = 1; playback.next() },
                onBack5 = { skip(-3_000) },
                onForward5 = { skip(3_000) },
                // Start the track over (Round 7), now a small button under the transport (Round 8).
                onReplay = {
                    AeroSounds.play(AeroSounds.Kind.Tap)
                    playback.seekTo(0L)
                    playback.play()
                },
                onShuffle = playback::cycleShuffleMode,
                onRepeat = playback::cycleRepeatMode,
                dense = compact,
                big = !lyricsMode,
                showSecondary = lyricsMode,
            )
        }
        // The seek bar and the transport buttons keep the same order in every language:
        // previous on the left, next on the right, time played on the left.
        val transport: @Composable (Dp, @Composable () -> Unit) -> Unit = { waveHeight, header ->
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                val seekUi = rememberSeekUi()
                // Tall enough (portrait): the transport buttons are mixed into the waveform.
                val mix = showWaveform && waveHeight >= 80.dp
                Column(Modifier.fillMaxWidth()) {
                    header()
                    if (track.isRadio) {
                        LiveBadge()
                    } else {
                        ProgressBar(
                            state = state,
                            trackKey = track.uri,
                            position = positionState,
                            onSeek = playback::seekTo,
                            useWaveform = showWaveform,
                            waveform = waveform,
                            positionNow = playback::positionMs,
                            waveHeight = waveHeight,
                            seekUi = seekUi,
                            skipPulse = skipPulse,
                            skipDirection = skipDirection,
                            skipTargetMs = skipTargetMs,
                            footer = { TimeRow(state, seekUi, positionState) },
                            overlay = if (mix) controls else null,
                        )
                    }
                    if (state.isLongTrack && !track.isRadio) SkipButtons(onSkip = ::skip)
                    if (container.library.isAudiobook(track.uri)) BookBar(track, positionState.value, onOpenPage)
                    if (!mix) controls()
                }
            }
        }
        val extrasRow: @Composable () -> Unit = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Extras(
                keys = extraKeys,
                onOpenPage = onOpenPage,
                state = state,
                live = track.isRadio,
                lyricsAvailable = lyricsAvailable,
                lyricsLoading = lyrics == LyricsState.Loading,
                lyricsMode = lyricsMode,
                visualizerOn = showVisualizer,
                onToggleLyrics = { showLyrics = !showLyrics },
                onToggleVisualizer = { showVisualizer = !showVisualizer },
                wallpaperOn = settings.videoWallpaperEnabled,
                onToggleWallpaper = { container.store.update { it.copy(videoWallpaperEnabled = !it.videoWallpaperEnabled) } },
                onRate = playback::setRate,
                onVolume = playback::setVolume,
                onVolumeDone = playback::saveVolume,
                slowedReverb = settings.slowedReverb,
                openSettings = { onOpenPage(Page.SettingsSectionPage(it)) },
                landscapeOn = NowPlayingRotation.landscape,
                onToggleLandscape = { NowPlayingRotation.landscape = !NowPlayingRotation.landscape },
            )
            }
        }

        // The song's name, sliding the way you skipped. Portrait and landscape show the same block.
        val deckTitle: @Composable (Modifier) -> Unit = { mod ->
            AnimatedContent(
                targetState = track,
                contentKey = { it.uri },
                transitionSpec = songChange,
                modifier = mod.fillMaxWidth().clipToBounds(),
                label = "deckTitle",
            ) { shown ->
                val (title, subtitle) = nowPlayingText(shown, state.liveTitle)
                TitleBlock(title, subtitle, large = true, modifier = Modifier.fillMaxWidth(), onTitle = editorFor(shown), onArtist = artistFor(shown))
            }
        }
        val modeStrip: @Composable () -> Unit = {
            ModeStrip(
                state = state,
                onHold = { onOpenPage(Page.SettingsSectionPage("playback")) },
                genre = rememberGenre(track),
                loved = stats[track.uri]?.favorite == true,
                loveEnabled = !track.isRadio,
                onLove = { container.songData.toggleFavorite(track.uri) },
                onShuffle = playback::cycleShuffleMode,
                onRepeat = playback::cycleRepeatMode,
                onReplay = {
                    playback.seekTo(0L)
                    playback.play()
                },
                sleepOn = state.sleepTimer != SleepTimer.Off,
                onAddToPlaylist = { trackActions.addToPlaylist(listOf(track)) },
                onSleep = { sleepPicker = true },
                onMore = { trackActions.showMenu(track) },
            )
        }
        val bottomNav: @Composable () -> Unit = {
            BottomNav(
                albumEnabled = !track.isRadio,
                onEqualizer = { onOpenPage(Page.Equalizer) },
                onAlbum = { onOpenPage(Page.AlbumDetail(track.album)) },
                // The minigames start from the dock now (the page closes this screen when a game begins).
                gameEnabled = !track.isRadio,
                onGame = { gamePicker = true },
                onFind = { showSourceLinks = true },
            )
        }

        // The controls take the live wallpaper's colour while one plays (else the cover's, as before).
        AudioForgeTheme(darkTheme = true, style = settings.themeStyle, accent = if (liveColour != null) pageAccent else themeColor) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                // This node being hit already shields the page underneath. Nothing is consumed here:
                // consuming every movement cancelled swipes before they could start.
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent()
                    }
                }
        ) {
            // Turned on its side the screen is laid out in two halves (picture | controls, or controls | lyrics).
            val landscape = maxWidth > maxHeight
            val screenHeight = maxHeight
            // Background: a soft, blurred copy of the cover tinted with its colour. The cover is
            // shrunk to a few pixels and scaled back up, which blurs it on every Android version
            // (Compose's blur() does nothing before Android 12). While the song's video plays,
            // a blurred copy of the video fades in over it, like a mirror of the wallpaper.
            // Both change with a crossfade, never with a cut.
            val soft by produceState<ImageBitmap?>(null, cover) {
                value = cover?.let { picture -> withContext(Dispatchers.Default) { SoftBlur.fromCover(picture) } }
            }
            Crossfade(targetState = soft, animationSpec = MotionTokens.ambientTween(), label = "softCover", modifier = Modifier.fillMaxSize()) { image ->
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
            // The subtle doodle texture follows the current song backdrop too.
            CartoonDoodles()
            // A station has no cover to blur: give the page the theme's colour instead of a flat black screen.
            if (track.isRadio && cover == null) {
                val wash = MaterialTheme.colorScheme.primary
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(wash.copy(alpha = 0.50f), wash.copy(alpha = 0.14f), Color.Transparent))))
            }
            val mirror = animateFloatAsState(
                targetValue = if (backdropFrames.live && videoShowing && !lyricsMode && !showVisualizer) 0.85f else 0f,
                animationSpec = tween(700),
                label = "mirror",
            )
            // Both fades are read only while drawing: read here, they rebuilt the whole screen on every frame.
            val mirrorShowing by remember(mirror) { derivedStateOf { mirror.value > 0.01f } }
            if (mirrorShowing) {
                VideoBackdrop(backdropFrames, Modifier.fillMaxSize().graphicsLayer { alpha = mirror.value })
                Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black.copy(alpha = 0.18f * mirror.value / 0.85f)) })
            }
            val tint = animateColorAsState(
                targetValue = (liveColour ?: themeColor)?.copy(alpha = if (liveColour != null) 0.42f else 0.35f) ?: Color.Transparent,
                animationSpec = tween(900),
                label = "tint",
            )
            // Top wash in the picture's colour, and a deeper one under the deck so the controls sit on a
            // calm, matching ground instead of whatever the backdrop happens to show there.
            Box(
                Modifier.fillMaxSize().drawBehind {
                    drawRect(Brush.verticalGradient(listOf(tint.value, Color.Transparent, Color.Transparent)))
                },
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0.5f to Color.Transparent,
                        0.8f to Color.Black.copy(alpha = 0.6f),
                        1f to Color.Black.copy(alpha = 0.92f),
                    ),
                ),
            )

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
                            AnimatedContent(
                                targetState = track,
                                contentKey = { it.uri },
                                transitionSpec = songChange,
                                label = "lyricsCover",
                            ) { shown ->
                                CoverImage(shown, decodeSize = coverSize, modifier = Modifier.size(coverSize), cornerRadius = 20.dp)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                AnimatedContent(
                                    targetState = track,
                                    contentKey = { it.uri },
                                    transitionSpec = songChange,
                                    modifier = Modifier.fillMaxWidth().clipToBounds(),
                                    label = "lyricsTitle",
                                ) { shown ->
                                    val (title, subtitle) = nowPlayingText(shown, state.liveTitle)
                                    TitleBlock(title, subtitle, large = true, modifier = Modifier.fillMaxWidth(), onTitle = editorFor(shown), onArtist = artistFor(shown))
                                }
                                extrasRow()
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            transport(62.dp) {}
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
                        onBack = onBack,
                        onUpNext = { onOpenPage(Page.UpNext) },
                        onFullLyrics = { onOpenPage(Page.FullLyrics) },
                    )
                    AnimatedContent(
                        targetState = track,
                        contentKey = { it.uri },
                        transitionSpec = songChange,
                        modifier = Modifier.fillMaxWidth().clipToBounds(),
                        label = "lyricsHeader",
                    ) { shown ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CoverImage(shown, decodeSize = 56.dp, modifier = Modifier.size(56.dp))
                            Spacer(Modifier.width(12.dp))
                            val (title, subtitle) = nowPlayingText(shown, state.liveTitle)
                            TitleBlock(title, subtitle, large = false, modifier = Modifier.weight(1f), onTitle = editorFor(shown), onArtist = artistFor(shown))
                        }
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
                    transport(78.dp) {}
                    extrasRow()
                }
            } else {
                // The screen is cut in two. The upper half is only the picture: the live
                // wallpaper (or the cover, or the visualizer), edge to edge. Everything else
                // lives in the lower half.
                // A tall waveform with the transport buttons on it.
                val deckWave = (maxHeight * 0.125f).coerceIn(84.dp, 116.dp)
                // Picture size (Settings > Wallpaper): 100% makes the card as large as the stage allows; less shrinks the
                // cover, the live wallpaper or the visualizer (down to 55%), with the colours of the page around it.
                val frameScale = (0.55f + 0.45f * settings.videoWallpaperSizePercent / 100f).coerceIn(0.55f, 1f)
                // The picture sits back a little while paused. Both values are read only by its layers.
                val playScale by animateFloatAsState(
                    targetValue = if (state.isPlaying) 1f else MotionTokens.coverPausedScale,
                    animationSpec = MotionTokens.pressSpring(),
                    label = "coverPlayScale",
                )
                val cornerRadius = animateDpAsState(
                    targetValue = if (state.isPlaying) MotionTokens.coverPlayingRadius else MotionTokens.coverPausedRadius,
                    animationSpec = MotionTokens.stageTween(),
                    label = "coverCornerRadius",
                )
                val stage: @Composable (Modifier) -> Unit = { outer ->
                Box(
                    modifier = outer,
                    contentAlignment = Alignment.Center,
                ) {
                    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        // Always a 1:1 square, as large as the stage allows, whatever the cover or video shape.
                        val square = minOf(maxWidth - 56.dp, maxHeight) * frameScale
                        // Double tap swaps the square card for the picture's own shape: the video's if one is showing, else the cover's.
                        val ratio = videoAspect.takeIf { videoShowing && it > 0f }
                            ?: cover?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: 1f
                        val original = showOriginalShape && !showVisualizer
                        val fullW = (maxWidth - 24.dp) * frameScale
                        val fullH = maxHeight * frameScale
                        val boxW by animateDpAsState(if (original) minOf(fullW, fullH * ratio) else square, MotionTokens.contentTween(), label = "frameW")
                        val boxH by animateDpAsState(if (original) minOf(fullW / ratio, fullH) else square, MotionTokens.contentTween(), label = "frameH")
                        Box(
                            modifier = Modifier.size(boxW, boxH)
                                .graphicsLayer {
                                    scaleX = playScale
                                    scaleY = playScale
                                }
                                // Pull the cover down to put the player away (it follows the finger), push it up
                                // for the album.
                                .pointerInput(Unit) {
                                    var dy = 0f
                                    val speed = androidx.compose.ui.input.pointer.util.VelocityTracker()
                                    var settling: Job? = null
                                    var dragging = false
                                    fun settle(velocity: Float) {
                                        settling = swipeScope.launch {
                                            animate(PlayerPull.offset, 0f, velocity, PullSettle) { value, _ -> PlayerPull.offset = value }
                                        }
                                    }
                                    try {
                                        detectVerticalDragGestures(
                                            onDragStart = {
                                                settling?.cancel()
                                                dragging = true
                                                dy = PlayerPull.offset
                                                speed.resetTracking()
                                            },
                                            onVerticalDrag = { change, amount ->
                                                change.consume()
                                                dy += amount
                                                // The sheet moves with the finger, so the speed is taken from the distance travelled.
                                                speed.addPosition(change.uptimeMillis, Offset(0f, dy))
                                                PlayerPull.offset = dy.coerceAtLeast(0f)
                                            },
                                            onDragCancel = { dragging = false; settle(0f) },
                                            onDragEnd = {
                                                dragging = false
                                                val v = speed.calculateVelocity().y
                                                val away = if (abs(v) > 1000f) v > 0f && dy > 0f else dy > size.height * 0.2f
                                                when {
                                                    away -> backNow()
                                                    dy < -size.height * 0.2f && !trackNow.isRadio && trackNow.album.isNotBlank() ->
                                                        openPageNow(Page.AlbumDetail(trackNow.album))
                                                    else -> settle(v)
                                                }
                                            },
                                        )
                                    } finally {
                                        // Cut off mid-drag (the layout changed under the finger): nothing stays half pulled.
                                        if (dragging) PlayerPull.offset = 0f
                                    }
                                }
                                // Swipe left for the next song, right for the previous one. This sits before the
                                // moving layer, so the finger's position doesn't shift under it.
                                .pointerInput(Unit) {
                                    var start = 0f // where the card was when the finger landed
                                    var moved = 0f // how far the finger itself has travelled
                                    val speed = androidx.compose.ui.input.pointer.util.VelocityTracker()
                                    var flying: Job? = null
                                    detectHorizontalDragGestures(
                                        onDragStart = {
                                            // A second swipe takes over from one still in flight (its song has already changed).
                                            flying?.cancel()
                                            start = coverSwipe.value
                                            moved = 0f
                                            speed.resetTracking()
                                        },
                                        onHorizontalDrag = { change, amount ->
                                            change.consume()
                                            speed.addPosition(change.uptimeMillis, change.position)
                                            moved += amount
                                            val maxDrag = size.width.toFloat().coerceAtLeast(1f) * 0.9f
                                            val x = (start + moved * 0.92f).coerceIn(-maxDrag, maxDrag)
                                            swipeScope.launch { coverSwipe.snapTo(x) }
                                        },
                                        onDragCancel = { swipeScope.launch { coverSwipe.animateTo(0f, MotionTokens.feedbackTween()) } },
                                        onDragEnd = {
                                            val width = size.width.toFloat().coerceAtLeast(1f)
                                            val dx = moved
                                            val v = speed.calculateVelocity().x
                                            // A flick counts by its direction (flicking back cancels), a slow drag by its distance.
                                            val skips = if (abs(v) > 900f) v * dx > 0f else abs(dx) > width * 0.22f
                                            flying = swipeScope.launch {
                                                if (!skips) {
                                                    coverSwipe.animateTo(0f, MotionTokens.feedbackTween())
                                                    return@launch
                                                }
                                                val forward = dx < 0f
                                                val leaving = settledCover.value
                                                // The card keeps the old picture while it leaves, so the old art never slides back in.
                                                swipeHold = leaving
                                                swiping = true
                                                try {
                                                    slideDir = if (forward) 1 else -1
                                                    // At once, so the sound doesn't wait for the animation and no swipe is lost.
                                                    if (forward) playback.next() else playback.previous()
                                                    if (playback.state.value.current?.uri != leaving.track.uri) {
                                                        // The old cover leaves the screen, the new one springs in from the other side.
                                                        val outX = if (forward) -width * 1.1f else width * 1.1f
                                                        coverSwipe.animateTo(outX, tween(150, easing = MotionTokens.crispExit))
                                                        // The next cover is normally ready by now; a slow one gets a moment.
                                                        withTimeoutOrNull(700L) {
                                                            snapshotFlow { settledCover.value }.first { it.track.uri != leaving.track.uri }
                                                        }
                                                        swipeHold = null
                                                        coverSwipe.snapTo(if (forward) width * 1.1f else -width * 1.1f)
                                                    }
                                                    // Springs in. Still the same song (rewound, or the last one): the card just comes back.
                                                    coverSwipe.animateTo(0f, spring(dampingRatio = 0.76f, stiffness = 320f))
                                                } finally {
                                                    swipeHold = null
                                                    swiping = false
                                                }
                                            }
                                        },
                                    )
                                }
                                .graphicsLayer {
                                    // Follows the finger, dipping and tilting a little on the way out.
                                    val p = (abs(coverSwipe.value) / (size.width.coerceAtLeast(1f) * 0.42f)).coerceIn(0f, 1f)
                                    translationX = coverSwipe.value
                                    translationY = -p * size.height * 0.015f
                                    scaleX = 1f - p * 0.05f
                                    scaleY = scaleX
                                    alpha = 1f - p * 0.1f
                                    rotationZ = coverSwipe.value / size.width.coerceAtLeast(1f) * 5f
                                }
                                // Every picture size is the same rounded card with a soft shadow, never a faded edge.
                                .graphicsLayer {
                                    shadowElevation = 14.dp.toPx()
                                    shape = RoundedCornerShape(cornerRadius.value)
                                    clip = true
                                    ambientShadowColor = Color.Black
                                    spotShadowColor = Color.Black
                                }
                                .pointerInput(track.uri) {
                                    detectTapGestures(
                                        onDoubleTap = { showOriginalShape = !showOriginalShape },
                                        onLongPress = { if (!track.isRadio) trackActions.showMenu(track) },
                                    )
                                },
                        ) {
                    if (showVisualizer) {
                        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                            NowPlayingVisualizer(track, themeColor ?: MaterialTheme.colorScheme.primary, cover, Modifier.aspectRatio(1f))
                        }
                    } else {
                        // The cover is always underneath: it shows while a video loads, when a song has no video,
                        // and if a video can't play. Each song's picture swells in over the last one; a swipe
                        // brings its own motion, so nothing is added then.
                        AnimatedContent(
                            targetState = swipeHold ?: settledCover.value,
                            contentKey = { it.track.uri },
                            transitionSpec = {
                                if (swiping) EnterTransition.None togetherWith ExitTransition.None else coverChange(slideDir)
                            },
                            modifier = Modifier.fillMaxSize(),
                            label = "stageSong",
                        ) { shown -> StageCover(shown, state.isPlaying) }
                        WallpaperStage(
                            videoUri = videoUri,
                            playing = state.isPlaying, // don't stop the video for a moment on every seek
                            frames = backdropFrames,
                            onFailed = { failed -> failedVideos = failedVideos + failed },
                            onShowing = { videoShowing = it },
                            fit = false,
                            onAspect = { videoAspect = it },
                            // The wallpaper opacity setting: 100% is the video as it is, lower lets the cover show through.
                            modifier = Modifier.fillMaxSize().alpha(settings.videoWallpaperOpacityPercent / 100f),
                        )
                    }
                        }
                    }
                }
                }
                if (landscape) {
                    // Picture on the left; on the right the portrait player, piece for piece: close, place in the queue,
                    // Up next, the song's name, shuffle to repeat, the transport on the waveform, extras and dock.
                    stage(Modifier.align(Alignment.CenterStart).statusBarsPadding().fillMaxHeight().fillMaxWidth(0.42f))
                    // Never under 80 dp: that is what keeps the transport buttons on the waveform.
                    val waveLand = (maxHeight - 336.dp).coerceIn(84.dp, 140.dp)
                    FitHeight(
                        Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .fillMaxWidth(0.58f)
                            .systemBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            // The header shares its height with the title, to leave the waveform more room.
                            Box(Modifier.fillMaxWidth()) {
                                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(counter ?: "", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f))
                                    deckTitle(Modifier.padding(horizontal = 40.dp))
                                }
                                IconButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).size(36.dp)) {
                                    Icon(AppIcons.ChevronRight, contentDescription = stringResource(R.string.back), tint = Color.White, modifier = Modifier.size(24.dp).rotate(90f))
                                }
                                IconButton(onClick = { onOpenPage(Page.UpNext) }, modifier = Modifier.align(Alignment.TopEnd).size(36.dp)) {
                                    Icon(AppIcons.ListBullet, contentDescription = stringResource(R.string.up_next), tint = Color.White)
                                }
                            }
                            transport(waveLand) { modeStrip() }
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { extrasRow() }
                            bottomNav()
                        }
                    }
                } else {
                    // Portrait (Round 8): a slim header, the picture as a rounded card with air round it,
                    // then the song centred under it with its cover ribbon, the transport, the extra buttons
                    // and the dock. Nothing bleeds off the edges and nothing sits where it hides a control.
                    // Keep the player itself fixed to the viewport. The art receives only the flexible
                    // space left after the title, transport, extras and dock; it shrinks to fit instead
                    // of making the whole Now Playing screen scroll.
                    Column(
                        Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                            .statusBarsPadding(),
                    ) {
                        // Header: close, place in the queue, Up next.
                        Row(
                            Modifier.fillMaxWidth().height(36.dp).padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                                Icon(AppIcons.ChevronRight, contentDescription = stringResource(R.string.back), tint = Color.White, modifier = Modifier.size(24.dp).rotate(90f))
                            }
                            Text(
                                counter ?: "",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.85f),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                            IconButton(onClick = { onOpenPage(Page.UpNext) }, modifier = Modifier.size(36.dp)) {
                                Icon(AppIcons.ListBullet, contentDescription = stringResource(R.string.up_next), tint = Color.White)
                            }
                        }
                        BoxWithConstraints(
                            Modifier.fillMaxWidth().weight(1f).heightIn(min = 80.dp)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            stage(Modifier.fillMaxSize())
                        }
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            deckTitle(Modifier)
                            transport(deckWave + 56.dp) { modeStrip() }
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { extrasRow() }
                            bottomNav()
                        }
                    }
                }
            }
        }

        }

        if (sleepPicker) SleepTimerDialog { sleepPicker = false }

        if (gamePicker) {
            AlertDialog(
                onDismissRequest = { gamePicker = false },
                title = { Text("Minigames") },
                text = {
                    Column {
                        TextButton(onClick = { gamePicker = false; onOpenPage(Page.BeatGame) }) { Text("Bubbles Beat") }
                        TextButton(onClick = { gamePicker = false; onOpenPage(Page.BeatTiles) }) { Text("Tiles Bubbles") }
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
                        album = track.album,
                        autoSearch = true,
                        modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                    )
                },
                confirmButton = { TextButton(onClick = { showSourceLinks = false }) { Text("Done") } },
            )
        }

    }
}

/** Lays [content] out at its natural height, and shrinks it evenly if the screen is shorter than that. */
@Composable
private fun FitHeight(modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val placed = measurables.single().measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        val shrink = (constraints.maxHeight.toFloat() / placed.height.coerceAtLeast(1)).coerceAtMost(1f)
        layout(constraints.maxWidth, constraints.maxHeight) {
            placed.placeWithLayer(0, ((constraints.maxHeight - placed.height * shrink) / 2f).roundToInt()) {
                scaleX = shrink
                scaleY = shrink
                transformOrigin = TransformOrigin(0.5f, 0f)
            }
        }
    }
}

/** Back on the left; full-screen lyrics (in lyrics mode) and Up next on the right. */
@Composable
private fun TopBar(
    onBack: () -> Unit,
    onUpNext: () -> Unit,
    onFullLyrics: (() -> Unit)?,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(AppIcons.Back, contentDescription = stringResource(R.string.back), tint = Color.White)
        }
        Spacer(Modifier.weight(1f))
        if (onFullLyrics != null) {
            IconButton(onClick = onFullLyrics) {
                Icon(AppIcons.Fullscreen, contentDescription = stringResource(R.string.lyrics_full_screen), tint = Color.White)
            }
        }
        IconButton(onClick = onUpNext) {
            Icon(AppIcons.ListBullet, contentDescription = stringResource(R.string.up_next), tint = Color.White)
        }
    }
}

/** How the player settles back after a pull on its cover: quick, with the smallest of overshoots. */
private val PullSettle = spring<Float>(dampingRatio = 0.82f, stiffness = 380f)

/** The colour rounded to a coarse grid, so a slow fade changes it a few dozen times rather than every frame. */
private fun Color.stepped(): Color =
    Color((red * 32).roundToInt() / 32f, (green * 32).roundToInt() / 32f, (blue * 32).roundToInt() / 32f, alpha)

/** The next song's picture eases in from the side it comes from, over the last one as that gives way. */
private fun coverChange(direction: Int): ContentTransform {
    val dir = direction.coerceIn(-1, 1)
    return (fadeIn(tween(MotionTokens.contentMs, easing = MotionTokens.softLanding)) +
        scaleIn(tween(MotionTokens.stageMs, easing = MotionTokens.softLanding), initialScale = 0.94f) +
        slideInHorizontally(tween(MotionTokens.stageMs, easing = MotionTokens.softLanding)) { dir * it / 8 }) togetherWith
        (scaleOut(tween(MotionTokens.stageMs, easing = MotionTokens.crispExit), targetScale = 0.96f) +
            slideOutHorizontally(tween(MotionTokens.stageMs, easing = MotionTokens.crispExit)) { -dir * it / 16 } +
            fadeOut(tween(MotionTokens.microMs, delayMillis = 160)))
}

/** One song's picture on the card: its cover over a soft wash of the cover's colours, or the stand-in. */
@Composable
private fun StageCover(shown: SettledCover, playing: Boolean) {
    // A cover that arrives after its song (a slow load) still fades in.
    Crossfade(
        targetState = shown.cover to shown.known,
        animationSpec = MotionTokens.contentTween(),
        label = "stageCover",
        modifier = Modifier.fillMaxSize(),
    ) { (bitmap, known) ->
        if (bitmap != null) {
            val image = remember(bitmap) { bitmap.asImageBitmap() }
            // A tiny copy, stretched over the whole card, is a soft wash of the cover's own colours.
            val wash = remember(bitmap) {
                val w = 24
                val h = (24f * bitmap.height / bitmap.width.coerceAtLeast(1)).toInt().coerceIn(8, 96)
                android.graphics.Bitmap.createScaledBitmap(bitmap, w, h, true).asImageBitmap()
            }
            // Album art is meant to be square: one that is a little off is trimmed to fill the card
            // exactly. Anything further from square is shown whole over the wash, its edges faded.
            val shape = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1)
            val fills = true
            Image(
                bitmap = wash,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.High,
                modifier = Modifier.fillMaxSize(),
            )
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = if (fills) ContentScale.Crop else ContentScale.Fit,
                    filterQuality = FilterQuality.Medium,
                    modifier = if (fills) Modifier.fillMaxSize() else Modifier.aspectRatio(shape).fadingEdges(vertical = shape > 1f),
                )
            }
        } else if (known) {
            // Radio, or a file without art: station artwork instead of a black hole.
            StageArtPlaceholder(shown.track.station?.name, playing, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun TitleBlock(
    title: String,
    artist: String,
    large: Boolean,
    modifier: Modifier = Modifier,
    onTitle: (() -> Unit)? = null,
    onArtist: (() -> Unit)? = null,
) {
    val type = MaterialTheme.typography
    Column(
        modifier,
        horizontalAlignment = if (large) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(if (large) 4.dp else 2.dp),
    ) {
        TitleButton(title, if (large) type.titleLarge else type.titleMedium, FontWeight.Bold, onTitle)
        TitleButton(
            artist.ifEmpty { stringResource(R.string.unknown_artist) },
            if (large) type.bodyLarge else type.bodyMedium,
            FontWeight.SemiBold,
            onArtist,
        )
    }
}

/** One line of the song's name; a pill when it opens something. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TitleButton(text: String, style: androidx.compose.ui.text.TextStyle, weight: FontWeight, onClick: (() -> Unit)?) {
    val pill = if (onClick == null) Modifier else Modifier
        .clip(RoundedCornerShape(50))
        .background(Color.Black.copy(alpha = 0.26f))
        .clickable(onClick = onClick)
    Row(pill.padding(horizontal = 14.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = style, fontWeight = weight, color = Color.White, maxLines = 1, modifier = Modifier.weight(1f, fill = false).basicMarquee())
    }
}

/** Fades two opposite edges of a picture out (top and bottom if [vertical]), so a fitted cover melts into the wash behind it. */
private fun Modifier.fadingEdges(vertical: Boolean, fraction: Float = 0.07f): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val stops = arrayOf(0f to Color.Transparent, fraction to Color.Black, 1f - fraction to Color.Black, 1f to Color.Transparent)
        val fade = if (vertical) Brush.verticalGradient(colorStops = stops) else Brush.horizontalGradient(colorStops = stops)
        drawRect(fade, blendMode = BlendMode.DstIn)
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
    seekUi: SeekUi,
    skipPulse: Int = 0,
    skipDirection: Int = 1,
    skipTargetMs: Long = 0L,
    overlay: (@Composable () -> Unit)? = null,
    footer: @Composable () -> Unit = {},
) {
    var dragPositionMs by seekUi::dragMs
    var pendingSeek by seekUi::pending
    val seek: (Long) -> Unit = {
        pendingSeek = it
        onSeek(it)
    }
    val shown = seekUi.shown(position.value)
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
                    inactiveColor = Color.White.copy(alpha = 0.45f),
                    barAreaHeight = waveHeight,
                    showPlayhead = overlay == null,
                    skipPulse = skipPulse,
                    skipDirection = skipDirection,
                    skipTargetMs = skipTargetMs,
                    sideInset = 10.dp,
                    overlay = overlay,
                    footer = footer,
                )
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
            footer()
        }
    }
}

/** Where the seek bar is while you drag it, or just after you let go, so the times never flash back to the old place. */
private class SeekUi {
    var dragMs by mutableStateOf<Float?>(null)
    var pending by mutableStateOf<Long?>(null)
    fun shown(position: Long): Long = dragMs?.toLong() ?: pending ?: position
}

@Composable
private fun rememberSeekUi(): SeekUi {
    val ui = remember { SeekUi() }
    LaunchedEffect(ui.pending) {
        if (ui.pending != null) {
            delay(700)
            ui.pending = null
        }
    }
    return ui
}

/** Elapsed and remaining time, right under the bars inside the deck card. */
@Composable
private fun TimeRow(state: PlaybackState, seekUi: SeekUi, position: State<Long>) {
    val shown = seekUi.shown(position.value)
    val pill = Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.65f)).padding(horizontal = 12.dp, vertical = 2.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(formatTime(shown), modifier = pill, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = Color.White)
        Text(
            "-" + formatTime((state.durationMs - shown).coerceAtLeast(0)),
            modifier = pill,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
        )
    }
}

/** What the waveform loader found for the playing song: [finished] = it stopped trying, [data] null = no waveform. */
private class WaveformResult(val uri: String, val data: FloatArray?, val finished: Boolean)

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
            Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(32.dp))
            Text("3", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** The playback buttons and their icons are drawn at this share of their base size (6% under the old 0.95). */
private const val CONTROL_SCALE = 0.893f

/**
 * One transport button: a flat, see-through black disc. It sinks while it is held (a
 * spring, so it overshoots on the way back) and [nudge] makes the icon hop toward where the button takes you.
 */
@Composable
private fun TransportButton(
    size: Dp,
    onClick: () -> Unit,
    nudge: Dp = 0.dp,
    strong: Boolean = false,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressState = animateFloatAsState(if (pressed) 0.92f else 1f, MotionTokens.pressSpring(), label = "transportPress")
    var kicked by remember { mutableStateOf(false) }
    val hopState = animateDpAsState(
        targetValue = if (kicked) nudge else 0.dp,
        animationSpec = MotionTokens.transportSpring(),
        label = "transportHop",
        finishedListener = { kicked = false },
    )
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                val s = pressState.value
                scaleX = s
                scaleY = s
            }
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = if (strong) 0.90f else 0.80f))
            .clickable(interactionSource = interaction, indication = null) {
                if (nudge != 0.dp) kicked = true
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.graphicsLayer { translationX = hopState.value.toPx() },
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

/** What stands in for a cover when there is none: a station's broadcast rings, or a plain note for a file. */
@Composable
private fun StageArtPlaceholder(station: String?, playing: Boolean, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val phaseState = if (playing && station != null) {
        rememberInfiniteTransition(label = "stationRings").animateFloat(
            0f,
            1f,
            infiniteRepeatable(tween(2600, easing = LinearEasing)),
            label = "stationPhase",
        )
    } else {
        null
    }
    val gradient = remember(accent) {
        Brush.verticalGradient(listOf(lerp(accent, Color.White, 0.10f), lerp(accent, Color.Black, 0.60f)))
    }
    Box(
        modifier.background(gradient),
        contentAlignment = Alignment.Center,
    ) {
        if (station != null) {
            Canvas(Modifier.fillMaxSize()) {
                val reach = size.minDimension * 0.47f
                val inner = size.minDimension * 0.17f
                val phase = phaseState?.value
                for (i in 0 until 3) {
                    val p = if (phase != null) (phase + i / 3f) % 1f else (i + 1) / 3.6f
                    drawCircle(Color.White.copy(alpha = (1f - p) * 0.45f), radius = inner + (reach - inner) * p, style = Stroke(2.dp.toPx()))
                }
            }
        }
        Icon(
            if (station != null) AppIcons.Radio else AppIcons.MusicNote,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(72.dp),
        )
        if (station != null) {
            Text(
                station,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }
    }
}

/**
 * The transport row, three layers out from play: previous / next (a track), then the
 * double triangles that jump 3 seconds. Each sits in a glass disc; they're packed close to play.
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
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    /** The waveform overlay only carries the main transport; secondary modes live above it. */
    showSecondary: Boolean = true,
    /** Small screens (and phones on their side): one step smaller everywhere, so the bars fit. */
    dense: Boolean = false,
    /** Large discs, for over the waveform. Off in lyrics mode, where the words need the room. */
    big: Boolean = true,
) {
    val accent = MaterialTheme.colorScheme.primary
    val ghost = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)

    // A small round button: the switches that used to crowd the title now sit in one quiet row.
    @Composable
    fun Ghost(icon: ImageVector, description: String, tint: Color, onClick: () -> Unit) {
        Box(
            modifier = Modifier
                .size((if (dense) 36.dp else 40.dp) * CONTROL_SCALE)
                .clip(CircleShape)
                .background(ghost)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size((if (dense) 21.dp else 24.dp) * CONTROL_SCALE))
        }
    }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        // Five primary transport actions, left to right: -3 s, previous song, play/pause, next song, +3 s.
        // Glass discs that read clearly over the waveform: they sink while held and spring back, the skips hop in the
        // direction they go and play turns into pause with a little pop. Big discs, small icons, no captions: the
        // song skips are a step bigger than the 3-second jumps, and play stays the biggest.
        // A live station has nothing to jump around in, so the 3-second jumps are left out there.
        val live = state.current?.isRadio == true
        val outer = (if (!big) { if (dense) 38.dp else 40.dp } else if (dense) 46.dp else 50.dp) * CONTROL_SCALE
        val inner = (if (!big) { if (dense) 42.dp else 48.dp } else if (dense) 54.dp else 60.dp) * CONTROL_SCALE
        val playSize = (if (!big) { if (dense) 53.dp else 62.dp } else if (dense) 70.dp else 78.dp) * CONTROL_SCALE
        val jumpIcon = (if (dense) 20.dp else 22.dp) * CONTROL_SCALE
        val skipIcon = (if (dense) 25.dp else 28.dp) * CONTROL_SCALE
        val playIcon = (if (dense) 30.dp else 35.dp) * CONTROL_SCALE
        val gap = if (!big) { if (dense) 4.dp else 6.dp } else if (dense) 2.dp else 4.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!live) {
                TransportButton(outer, onBack5, nudge = (-4).dp) {
                    Icon(AppIcons.FastRewind, contentDescription = "-3 s", tint = Color.White, modifier = Modifier.size(jumpIcon))
                }
            }
            TransportButton(inner, onPrevious, nudge = (-6).dp) {
                Icon(AppIcons.SkipPrevious, contentDescription = stringResource(R.string.previous), tint = Color.White, modifier = Modifier.size(skipIcon))
            }
            TransportButton(playSize, onPlayPause, strong = true) {
                AnimatedContent(
                    targetState = state.isPlaying,
                    transitionSpec = {
                        (scaleIn(MotionTokens.pressSpring(), initialScale = 0.72f) + fadeIn(MotionTokens.quickTween())) togetherWith
                            (scaleOut(MotionTokens.quickTween(), targetScale = 0.88f) + fadeOut(MotionTokens.quickTween()))
                    },
                    label = "playPause",
                ) { playing ->
                    Icon(
                        imageVector = if (playing) AppIcons.Pause else AppIcons.Play,
                        contentDescription = stringResource(if (playing) R.string.pause else R.string.play),
                        tint = Color.White,
                        // The play triangle is nudged right so it looks centred.
                        modifier = Modifier.size(playIcon).offset(x = if (playing) 0.dp else 2.dp),
                    )
                }
            }
            TransportButton(inner, onNext, nudge = 6.dp) {
                Icon(AppIcons.SkipNext, contentDescription = stringResource(R.string.next), tint = Color.White, modifier = Modifier.size(skipIcon))
            }
            if (!live) {
                TransportButton(outer, onForward5, nudge = 4.dp) {
                    Icon(AppIcons.FastForward, contentDescription = "+3 s", tint = Color.White, modifier = Modifier.size(jumpIcon))
                }
            }
        }
        if (showSecondary) Row(
            modifier = Modifier.padding(top = if (dense) 6.dp else 9.dp),
            horizontalArrangement = Arrangement.spacedBy(if (dense) 14.dp else 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Ghost(
                AppIcons.Shuffle,
                stringResource(R.string.shuffle),
                if (state.shuffleMode == ShuffleMode.Off) Color.White.copy(alpha = 0.55f) else accent,
                onShuffle,
            )
            Ghost(AppIcons.Replay, stringResource(R.string.replay_song), Color.White.copy(alpha = 0.9f), onReplay)
            Ghost(
                if (state.repeatMode == RepeatMode.One) AppIcons.RepeatOne else AppIcons.Repeat,
                stringResource(R.string.repeat),
                if (state.repeatMode == RepeatMode.Off) Color.White.copy(alpha = 0.55f) else accent,
                onRepeat,
            )
        }
    }
}

/** The row over the waveform: shuffle and love, the genre, replay and repeat. */
@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun ModeStrip(
    state: PlaybackState,
    loved: Boolean,
    loveEnabled: Boolean,
    onLove: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onReplay: () -> Unit,
    /** A sleep timer is running (its button takes the accent colour). */
    sleepOn: Boolean,
    onAddToPlaylist: () -> Unit,
    onSleep: () -> Unit,
    /** The song menu, the same one a long press on the picture opens. */
    onMore: () -> Unit,
    /** Null while it is still being read. */
    genre: String? = "",
    onHold: () -> Unit = {},
) {
    val accent = MaterialTheme.colorScheme.primary
    val muted = Color.White.copy(alpha = 0.85f)
    // Every button here is the same 48 dp target with an icon and no caption, so the heart lines up with the rest.
    @Composable
    fun ModeIcon(icon: ImageVector, description: String, tint: Color, modifier: Modifier, enabled: Boolean = true, onClick: () -> Unit) {
        Box(
            modifier.clip(CircleShape)
                .combinedClickable(enabled = enabled, onClick = onClick, onLongClick = onHold),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(27.dp * CONTROL_SCALE)) }
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Equal targets: evenly spread, and they still fit a narrow phone.
            val slot = Modifier.size(44.dp * 0.95f)
            val shuffleLabel = stringResource(
                when (state.shuffleMode) {
                    ShuffleMode.Off -> R.string.mode_off
                    ShuffleMode.Random -> R.string.shuffle_random
                    ShuffleMode.Smart -> R.string.shuffle_smart
                }
            )
            ModeIcon(
                AppIcons.Shuffle,
                stringResource(R.string.shuffle) + ": " + shuffleLabel,
                if (state.shuffleMode == ShuffleMode.Off) muted else accent,
                slot,
                onClick = onShuffle,
            )
            ModeIcon(
                if (loved) AppIcons.Heart else AppIcons.HeartOutline,
                stringResource(if (loved) R.string.unlove else R.string.love),
                if (loved) accent else muted.copy(alpha = if (loveEnabled) 0.85f else 0.4f),
                slot,
                enabled = loveEnabled,
                onClick = onLove,
            )
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                // Nothing while the next song's tag is read, then the name fades in.
                Crossfade(
                    targetState = genre?.ifBlank { "Unknown genre" }.orEmpty(),
                    animationSpec = MotionTokens.contentTween(),
                    modifier = Modifier.fillMaxWidth(),
                    label = "genre",
                ) { name ->
                    Text(
                        name,
                        modifier = Modifier.fillMaxWidth(),
                        color = muted,
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            ModeIcon(AppIcons.Replay, stringResource(R.string.replay_song), muted, slot, onClick = onReplay)
            val repeatLabel = stringResource(
                when (state.repeatMode) {
                    RepeatMode.Off -> R.string.mode_off
                    RepeatMode.All -> R.string.repeat_all
                    RepeatMode.One -> R.string.repeat_one
                }
            )
            ModeIcon(
                if (state.repeatMode == RepeatMode.One) AppIcons.RepeatOne else AppIcons.Repeat,
                stringResource(R.string.repeat) + ": " + repeatLabel,
                if (state.repeatMode == RepeatMode.Off) muted else accent,
                slot,
                onClick = onRepeat,
            )
        }
    }
}

/** Equalizer, the song's album, and the song editor, in a bar along the bottom. */
@Composable
private fun BottomNav(
    albumEnabled: Boolean,
    onEqualizer: () -> Unit,
    onAlbum: () -> Unit,
    gameEnabled: Boolean = true,
    onGame: () -> Unit = {},
    onFind: () -> Unit = {},
) {
    val content = Color.White.copy(alpha = 0.92f)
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
            .background(Color.Black.copy(alpha = 0.6f))
            .padding(horizontal = 4.dp, vertical = 1.dp),
    ) {
        Item(Modifier.weight(1f), AppIcons.Equalizer, stringResource(R.string.tab_equalizer), true, onEqualizer)
        Item(Modifier.weight(1f), AppIcons.Album, stringResource(R.string.tab_albums), albumEnabled, onAlbum)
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

/** Now Playing's rotate button: the page only lies on its side while this is on. */
internal object NowPlayingRotation {
    var landscape by mutableStateOf(false)
}

/** The buttons that can sit in the row under the controls, and which ones do by default. */
object NowPlayingExtras {
    // Kept only to migrate saved layouts from older versions; Love is no longer a player extra.
    const val LOVE = "love"
    const val SPEED = "speed"
    const val LYRICS = "lyrics"
    const val VISUALIZER = "visualizer"
    const val VOLUME = "volume"
    const val WALLPAPER = "wallpaper"
    const val ROTATE = "rotate"

    val all = listOf(SPEED, LYRICS, VISUALIZER, WALLPAPER, ROTATE, VOLUME)
    val default = all

    /** Migrate the old Love slot to Volume, preserve the remaining order, and discard unknown entries. */
    fun resolve(saved: List<String>?): List<String> {
        if (saved == null) return default
        val migrated = saved.map { if (it == LOVE) VOLUME else it }.filter { it in all }.distinct()
        // Layouts saved by older versions gain any button they don't list yet.
        return (migrated + all).distinct()
    }
}

/** One slot of the row. The old long-press customizer has been removed. */
@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun ExtraSlot(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
    onHold: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    // A round dark-glass button, centred in its share of the row.
    Box(modifier.height(40.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f))
                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                .combinedClickable(enabled = enabled, onClick = onClick, onLongClick = onHold),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

/**
 * The row under the controls. Its order is retained for existing saved preferences;
 * the removed Customize Buttons dialog is no longer exposed.
 */
@Composable
private fun Extras(
    keys: List<String>,
    onOpenPage: (Page) -> Unit,
    state: PlaybackState,
    /** Radio: no speed or A-B repeat (a live stream). */
    live: Boolean,
    lyricsAvailable: Boolean,
    lyricsLoading: Boolean,
    lyricsMode: Boolean,
    visualizerOn: Boolean,
    onToggleLyrics: () -> Unit,
    onToggleVisualizer: () -> Unit,
    wallpaperOn: Boolean = true,
    onToggleWallpaper: () -> Unit = {},
    landscapeOn: Boolean = false,
    onToggleLandscape: () -> Unit = {},
    onRate: (Float) -> Unit,
    onVolume: (Int) -> Unit,
    onVolumeDone: () -> Unit,
    /** "Slowed + reverb" is on (the speed label says so below 1x). */
    slowedReverb: Boolean = false,
    openSettings: (String) -> Unit = {},
) {
    val accent = MaterialTheme.colorScheme.primary
    val normal = Color.White
    val visible = keys.filter { key -> key in NowPlayingExtras.all && (key != NowPlayingExtras.SPEED || !live) }
    // One tidy glass panel holds everything: speed on the left, the round buttons evenly spaced on the right.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(Color.Black.copy(alpha = 0.6f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (item in visible) key(item) {
            val slot = Modifier.weight(1f)
            when (item) {
                NowPlayingExtras.SPEED -> {
                    var open by remember { mutableStateOf(false) }
                    ExtraSlot(slot, onHold = { openSettings("playback") }, onClick = { open = true }) {
                        Text(rateText(state.rate), color = if (state.rate == 1f) normal else accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                        GlassMenu(expanded = open, onDismissRequest = { open = false }) {
                            Row(Modifier.width(260.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Slider(value = state.rate.coerceIn(0.25f, 4f), onValueChange = { onRate(it) }, valueRange = 0.25f..4f, modifier = Modifier.weight(1f))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    rateText(state.rate),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .width(56.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(accent.copy(alpha = 0.18f))
                                        .clickable { onRate(1f) }
                                        .padding(vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
                NowPlayingExtras.LYRICS -> ExtraSlot(slot, onHold = { onOpenPage(Page.FullLyrics) }, enabled = lyricsAvailable, onClick = onToggleLyrics) {
                    Icon(
                        imageVector = AppIcons.Lyrics,
                        modifier = Modifier.size(20.dp),
                        contentDescription = stringResource(R.string.show_lyrics),
                        tint = when {
                            lyricsMode -> accent
                            lyricsAvailable -> normal
                            lyricsLoading -> normal.copy(alpha = 0.6f)
                            else -> normal.copy(alpha = 0.3f)
                        },
                    )
                }
                NowPlayingExtras.VISUALIZER -> ExtraSlot(slot, onHold = { onOpenPage(Page.Visualizers) }, enabled = !lyricsMode, onClick = onToggleVisualizer) {
                    Icon(
                        imageVector = AppIcons.Waveform,
                        modifier = Modifier.size(20.dp),
                        contentDescription = stringResource(R.string.visualizer),
                        tint = when {
                            lyricsMode -> normal.copy(alpha = 0.3f)
                            visualizerOn -> accent
                            else -> normal
                        },
                    )
                }
                NowPlayingExtras.WALLPAPER -> ExtraSlot(slot, onHold = { onOpenPage(Page.Wallpapers) }, onClick = onToggleWallpaper) {
                    Icon(
                        imageVector = AppIcons.Movie,
                        modifier = Modifier.size(20.dp),
                        contentDescription = "Wallpaper on or off",
                        tint = if (wallpaperOn) accent else normal.copy(alpha = 0.55f),
                    )
                }
                NowPlayingExtras.ROTATE -> ExtraSlot(slot, onHold = { onOpenPage(Page.SettingsSectionPage("wallpaper")) }, onClick = onToggleLandscape) {
                    Icon(
                        imageVector = AppIcons.Rotate,
                        modifier = Modifier.size(20.dp),
                        contentDescription = "Landscape on or off",
                        tint = if (landscapeOn) accent else normal,
                    )
                }
                NowPlayingExtras.VOLUME -> {
                    var menu by remember { mutableStateOf(false) }
                    ExtraSlot(slot, onHold = { onOpenPage(Page.Effects) }, onClick = { menu = true }) {
                        Icon(
                            AppIcons.Speaker,
                            contentDescription = stringResource(R.string.volume),
                            modifier = Modifier.size(20.dp),
                            tint = if (state.volumePercent > 100) Color(0xFFFF9500) else normal,
                        )
                        GlassMenu(expanded = menu, onDismissRequest = { menu = false; onVolumeDone() }) {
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
                                // The number is a button: tap it to put the sound back to 100%.
                                Text(
                                    text = "${state.volumePercent}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .width(56.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(accent.copy(alpha = 0.18f))
                                        .clickable { onVolume(if (state.volumePercent == 100) 0 else 100); onVolumeDone() }
                                        .padding(vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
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


/**
 * The song's genre: from the library, else the file's own tag, else detected from the audio.
 * Null while the tag is still being read.
 */
@Composable
private fun rememberGenre(track: Track): String? {
    val context = LocalContext.current
    val container = LocalAppContainer.current
    val detected by container.genres.genres.collectAsStateWithLifecycle()
    // Keyed by the song, so the one before can never show for a moment.
    var tagged by remember(track.uri, track.genre) {
        mutableStateOf(track.genre.takeIf { it.isNotBlank() || track.isRadio })
    }
    LaunchedEffect(track.uri, track.genre) {
        if (tagged != null) return@LaunchedEffect
        val read = withContext(Dispatchers.IO) {
            runCatching { com.biasnil.audioforge.data.readTags(context, track).genre }.getOrDefault("")
        }
        tagged = read
    }
    return tagged?.ifBlank {
        detected[track.uri]?.let { container.genres.genreFor(track) }
            ?.takeIf { it.status == com.biasnil.audioforge.data.DetectedGenre.Status.OK }?.broad.orEmpty()
    }
}
