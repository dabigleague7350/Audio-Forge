package com.biasnil.audioforge.ui


import com.biasnil.audioforge.AppLanguage

import java.util.Locale
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import android.os.SystemClock
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.data.MetadataRepository
import com.biasnil.audioforge.AppContainer
import com.biasnil.audioforge.R
import com.biasnil.audioforge.data.ColourStyle
import com.biasnil.audioforge.data.splitTabBar
import com.biasnil.audioforge.data.LinkTarget
import com.biasnil.audioforge.linkdownload.LinkDownloadFeature
import com.biasnil.audioforge.data.TrackSort
import com.biasnil.audioforge.data.artistGroups
import com.biasnil.audioforge.data.audioPermission
import com.biasnil.audioforge.data.genreGroups
import com.biasnil.audioforge.data.tracksByArtist
import com.biasnil.audioforge.data.tracksInAlbum
import com.biasnil.audioforge.data.tracksInGenre
import com.biasnil.audioforge.playback.PlaybackError
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Screen-specific background exclusions; observed by AppBackdrop. */
internal object BackdropPolicy {
    var albumPage by androidx.compose.runtime.mutableStateOf(false)
    var nowPlayingPage by androidx.compose.runtime.mutableStateOf(false)
    var minigamePage by androidx.compose.runtime.mutableStateOf(false)
}

/** True while Tiles Beat or Bubbles Orbit is being played (set by the game pages). The host then draws no
 *  theme background and keeps nothing else running behind the game, the way Bubbles Beat's clear mode does. */
internal object MinigameRun {
    var playing by androidx.compose.runtime.mutableStateOf(false)
}

/** Quick to start moving, very gentle to stop: the "smooth" feel of the page and player transitions. */
/** How long a page takes to slide in or out. */
internal const val PAGE_MS = 280

/** How long the Now Playing sheet takes to fall away: a little quicker than it rose. */
internal const val SHEET_EXIT_MS = 240

/** How much of a song has to play before its BPM, key and genre are analysed automatically. */
internal const val AUTO_ANALYSIS_AFTER_MS = 7_000L

internal val SOFT_LANDING = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/** Albums, artists and genres open with a richer chime; Now Playing is the big sparkle. */
private fun openSoundFor(page: Page): AeroSounds.Kind = when (page) {
    is Page.AlbumDetail, is Page.ArtistDetail, is Page.GenreDetail -> AeroSounds.Kind.AlbumOpen
    Page.NowPlaying -> AeroSounds.Kind.SheetOpen
    else -> AeroSounds.Kind.PageOpen
}

private fun closeSoundFor(page: Page): AeroSounds.Kind = when (page) {
    is Page.AlbumDetail, is Page.ArtistDetail, is Page.GenreDetail -> AeroSounds.Kind.AlbumClose
    Page.NowPlaying -> AeroSounds.Kind.SheetClose
    else -> AeroSounds.Kind.PageClose
}

internal const val CURRENT_ONBOARDING_VERSION = 4

@Composable
fun AudioForgeApp(container: AppContainer) {
    CompositionLocalProvider(LocalAppContainer provides container) {
        val prefs by container.store.settings.collectAsStateWithLifecycle()
        // Read here, while composing (inside the SideEffect it was never tracked, so the sounds kept
        // thinking no music was playing and "Duck while music plays" did nothing).
        val musicPlaying by remember { container.playback.state.map { it.isPlaying }.distinctUntilChanged() }
            .collectAsStateWithLifecycle(initialValue = false)
        val uiSounds = prefs.uiSounds
        val muteWhilePlaying = prefs.uiSoundsMuteWhilePlaying
        androidx.compose.runtime.SideEffect {
            UiPrefs.apply(prefs)
            AeroSounds.enabled = uiSounds
            AeroSounds.muteWhilePlaying = muteWhilePlaying
            // Round 9: a minigame plays its own song, so it counts as music even in the half-second where
            // the player is paused between sections. That is what used to make the interface chimes jump to
            // full volume in the middle of a run, and stay quiet afterwards with nothing playing.
            AeroSounds.musicPlaying = musicPlaying || BeatBubbles.gameMode || AeroSounds.minigameActive
            // Round 10: and the live check, read by the sound engine every time it plays something, so a
            // song started from the notification or the lock screen cannot leave the taps at full volume.
            AeroSounds.playingNow = { container.playback.state.value.isPlaying || BeatBubbles.gameMode || AeroSounds.minigameActive }
            AeroBubbles.rareEnabled = prefs.rareGirlEnabled
            AeroBubbles.bubbleLook = prefs.bubbleLook
            BackdropTouch.theme = when {
                prefs.extraLook > 0 && prefs.frutigerAero && !prefs.ecoLook && !prefs.aquaLook -> 2 + prefs.extraLook // 3 Aurora, 4 Metro, 5 Dark Aero, 6 Technozen
                prefs.ecoLook -> 2
                prefs.aquaLook -> 1
                prefs.frutigerAero -> 0
                else -> -1
            }
            BeatBubbles.showJudgement = prefs.beatShowJudgement
            BeatBubbles.showResultCard = prefs.beatResultCard
            BeatBubbles.showHud = prefs.beatShowHud
            BeatBubbles.bestScore = prefs.beatBestScore
            BeatBubbles.difficulty = prefs.beatDifficulty
            BeatBubbles.approach = prefs.beatApproach
            BeatBubbles.musicOnBeat = false // the song is never silenced: the bubbles are planned from the analysed song
            BeatBubbles.syncMs = prefs.beatSyncMs
            BeatBubbles.bubbleDelayMs = prefs.beatBubbleDelayMs
            BeatBubbles.tuneFocus = prefs.beatTuneFocus
            // Note density was only applied when changed from the in-game menu; apply the saved choice too.
            com.biasnil.audioforge.audio.NoteMap.density = prefs.beatDensity.coerceIn(0, 2)
            MetadataRepository.useApple = prefs.lookupApple
            MetadataRepository.useDeezer = prefs.lookupDeezer
            MetadataRepository.useMusicBrainz = prefs.lookupMusicBrainz
            MetadataRepository.useAudioDb = prefs.lookupAudioDb
        }
        val soundContext = LocalContext.current
        LaunchedEffect(Unit) { AeroSounds.init(soundContext) }
        // The bubble counters: loaded once, saved at every pop.
        LaunchedEffect(Unit) {
            val saved = container.store.settings.value
            AeroBubbles.total = saved.bubblesPopped
            AeroBubbles.goldenCount = saved.goldenBubbles
            AeroBubbles.rareCount = saved.rareFinds
            AeroBubbles.onRareChanged = { rare -> container.store.update { it.copy(rareFinds = rare) } }
            BeatBubbles.onSessionEnded = { result ->
                // Keeps the best score, the longest combo and the best rank over all the songs.
                container.store.update {
                    it.copy(
                        beatBestScore = maxOf(it.beatBestScore, result.score),
                        beatBestCombo = maxOf(it.beatBestCombo, result.maxCombo),
                        beatBestRank = if (rankValue(result.rank) > rankValue(it.beatBestRank)) result.rank else it.beatBestRank,
                    )
                }
            }
            AeroBubbles.onCountsChanged = { total, golden ->
                container.store.update { it.copy(bubblesPopped = total, goldenBubbles = golden) }
            }
        }
        Box(Modifier.fillMaxSize()) {
            if (prefs.onboardingVersion < CURRENT_ONBOARDING_VERSION) {
                val setupContext = LocalContext.current
                FirstRunSetupWizard(
                    initialLanguage = AppLanguage.current(setupContext),
                    initialMirrorLayout = prefs.mirrorLayout,
                    initialFavorite = prefs.mascotFavorite,
                ) { choice ->
                    container.store.update { current ->
                        current.copy(
                            onboardingComplete = true,
                            onboardingVersion = CURRENT_ONBOARDING_VERSION,
                            mascotFavorite = choice.favoriteMascot,
                            mascotAutoRotate = choice.mascotAutoRotate,
                            mascotMotion = choice.mascotMotion,
                            mascotReactions = choice.mascotReactions,
                            includePhoneLibrary = choice.includePhoneLibrary,
                            homeBrowseChips = choice.homeBrowseChips,
                            homeBeatCard = choice.homeBeatCard,
                            animeMascot = choice.animeMascot,
                            uiSounds = choice.uiSounds,
                            mirrorLayout = choice.mirrorLayout,
                            crossfadeEnabled = choice.crossfadeEnabled,
                        )
                    }
                    container.store.flush()
                    val activity = hostActivity(setupContext)
                    if (activity != null && choice.languageTag != AppLanguage.current(setupContext)) {
                        AppLanguage.set(activity, choice.languageTag)
                    }
                }
            } else {
                CoverThemed { AudioForgeAppContent(container) }
                // The golden bubble's fanfare (and its girl) plays over everything and takes no touches.
                GoldenFanfareOverlay()
                // Clean screen's counters and its way back, and the golden counter after a rare pop.
                CleanScreenOverlay()
                GoldenCounterBadge()
                // The bubble transition that goes with the intro sound (once per launch).
                BubbleIntroOverlay()
                // Clean screen with a song playing: a bubble on every beat, to pop in time (like osu!).
                BeatBubbleOverlay()
                // Bubbles Beat's intro menu, pause button and pause menu.
                BeatGameMenu()
            }
        }
    }
}

private tailrec fun hostActivity(context: android.content.Context): android.app.Activity? = when (context) {
    is android.app.Activity -> context
    is android.content.ContextWrapper -> hostActivity(context.baseContext)
    else -> null
}

@Composable
private fun AudioForgeAppContent(container: AppContainer) {
    CompositionLocalProvider(LocalAppContainer provides container) {
        var stack by rememberSaveable(stateSaver = PageStackSaver) { mutableStateOf(emptyList<Page>()) }
        val openedAt = remember { longArrayOf(0L) }
        fun leaveGameOverlay() {
            if (UiReveal.cleanScreen && BeatBubbles.gameEnabled) {
                BeatBubbles.endSession(showCard = false)
                BeatBubbles.result = null
                container.playback.pause()
                BeatBubbles.gameEnabled = false
                UiReveal.cleanScreen = false
            }
        }
        val openPage: (Page) -> Unit = { page ->
            if (page != Page.BeatGame && page != Page.BeatTiles && page != Page.BeatCatch) leaveGameOverlay()
            openedAt[0] = SystemClock.uptimeMillis()
            AeroSounds.play(openSoundFor(page))
            stack = stack + page
        }
        // Bubbles Beat plays over the page stack (the page hides itself while the game runs), so when the
        // game ends -- Quit, or Done on the result card -- its page closes and you are back where you
        // started: the Song UI, like the other minigames, not Home.
        var gameWasOn by remember { mutableStateOf(false) }
        val gameOn = UiReveal.cleanScreen && BeatBubbles.gameEnabled
        LaunchedEffect(gameOn) {
            if (gameWasOn && !gameOn && stack.lastOrNull() == Page.BeatGame) stack = stack.dropLast(1)
            gameWasOn = gameOn
        }
        val closePage: () -> Unit = {
            stack.lastOrNull()?.let { AeroSounds.play(closeSoundFor(it)) }
            stack = stack.dropLast(1)
        }

        // Round 10: key and tempo analysis starts by itself once a song has been playing for seven
        // seconds -- long enough to know the song is real and not a skip, short enough that the BPM and
        // key are ready before anyone looks for them. One song at a time, in the background, and never
        // for a song that already has its numbers.
        val currentSongUri by remember { container.playback.state.map { it.current?.uri }.distinctUntilChanged() }
            .collectAsStateWithLifecycle(initialValue = null)
        val noteMapContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
        LaunchedEffect(currentSongUri) {
            val uri = currentSongUri ?: return@LaunchedEffect
            val playback = container.playback
            while (true) {
                if (playback.state.value.current?.uri != uri) return@LaunchedEffect
                if (playback.state.value.isPlaying && playback.positionMs() >= AUTO_ANALYSIS_AFTER_MS) break
                delay(500)
            }
            val track = container.library.trackFor(uri) ?: return@LaunchedEffect
            // Run the existing BPM/key analyzer and the on-device YAMNet genre detector independently.
            // Both are cached per track, so replaying the same file does not repeat completed work.
            if (container.analysis.analysisFor(track) == null) container.analyzer.start(listOf(track))
            if (container.genres.genreFor(track) == null) container.genreAnalyzer.start(listOf(track))
            // The rhythm games' note map is listened to at the same moment, so the game's intro no longer
            // waits on "Listening to the song" (the work is cached in memory and on disk).
            try { com.biasnil.audioforge.audio.NoteMap.get(noteMapContext, uri) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { }
        }

        // The app stays in portrait. Only Now Playing turns with the phone: the minigames (their pages
        // and the game played in Clean screen) are built around one upright field, and a sideways one
        // used to squeeze the ring and throw the numbers about, so they stay upright.
        val top = stack.lastOrNull()
        androidx.compose.runtime.SideEffect {
            BackdropPolicy.albumPage = top is Page.AlbumDetail
            BackdropPolicy.nowPlayingPage = top == Page.NowPlaying
            BackdropPolicy.minigamePage = top == Page.BeatGame || top == Page.BeatTiles || top == Page.BeatCatch
        }
        val rotatable = top == Page.NowPlaying && !UiReveal.cleanScreen
        androidx.compose.runtime.SideEffect { UiReveal.fullPage = top == Page.NowPlaying || top == Page.BeatGame || top == Page.BeatTiles || top == Page.BeatCatch }
        val hostContext = androidx.compose.ui.platform.LocalContext.current
        androidx.compose.runtime.DisposableEffect(rotatable) {
            hostActivity(hostContext)?.requestedOrientation = if (rotatable) {
                android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            } else {
                android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            onDispose { }
        }

        // Only the song itself (not every playback tick) matters here: it colours Now Playing's sheet.
        val currentSong by remember { container.playback.state.map { it.current }.distinctUntilChanged() }
            .collectAsStateWithLifecycle(initialValue = null)
        val requestAudioPermission = rememberAudioPermissionRequest()
        // The waveform bar of the playing song (and the next) is worked out in the background, kept for next time.
        WaveformPrewarm()
        val snackbarHostState = remember { SnackbarHostState() }
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val undoLabel = stringResource(R.string.undo)
        val trackActions = rememberTrackActions(
            onOpenPage = openPage,
            showMessage = { message -> scope.launch { snackbarHostState.showSnackbar(message) } },
            showUndoable = { message, undo ->
                scope.launch {
                    val result = snackbarHostState.showSnackbar(message, actionLabel = undoLabel, duration = SnackbarDuration.Long)
                    if (result == SnackbarResult.ActionPerformed) undo()
                }
            },
        )
        // A search handed over by another app: open the search page, with the words already in the box.
        val handedOver = ExternalSearch.pending
        LaunchedEffect(handedOver) {
            if (handedOver != null && stack.lastOrNull() != Page.Search) openPage(Page.Search)
        }
        // A link shared from another app (GitHub version): open Download from link with it.
        LaunchedEffect(Unit) {
            container.sharedLink.collect { link ->
                if (link != null) {
                    container.sharedLink.value = null
                    openPage(Page.LinkDownload(LinkTarget.Songs, link))
                }
            }
        }
        LaunchedEffect(Unit) {
            container.playback.errors.collect { error ->
                val message = when (error) {
                    is PlaybackError.Skipped -> context.getString(R.string.error_skipped, error.name)
                    is PlaybackError.Failed -> context.getString(R.string.error_cannot_play, error.name)
                }
                snackbarHostState.showSnackbar(message)
            }
        }

        CompositionLocalProvider(LocalTrackActions provides trackActions) {
            val topPage = stack.lastOrNull()
            val bubbleBackdropVisible = topPage !is Page.AlbumDetail &&
                topPage != Page.NowPlaying &&
                // Bubbles Beat is played over its own page (the page stays on the stack while the game runs),
                // and its bubbles are popped through these same touches, so they stay on while that game runs.
                (topPage != Page.BeatGame || BeatBubbles.gameMode) &&
                topPage != Page.BeatTiles &&
                topPage != Page.BeatCatch
            // Taps pass through regular pages to the shared backdrop, but never activate bubbles
            // hidden behind album art, Now Playing, or a minigame.
            Box(Modifier.fillMaxSize().bubbleTaps(enabled = bubbleBackdropVisible)) {
                // The library stays composed underneath the pages, so its tab,
                // search text and scroll position are still there on the way back.
                // While a page covers it, the library's animated background holds still.
                //
                // Round 10: and it stops taking touches. The pages are see-through, so an empty spot on
                // one of them used to be an empty spot on the library too: a tap opened the row behind the
                // page you were looking at. The library now swallows input (on the Main pass, so the page
                // above it has already had its go) for as long as anything covers it.
                val covered = stack.isNotEmpty()
                // Lag fix: once a real page has finished sliding over Home (or a game is being played),
                // Home is taken out of composition altogether, so nothing of it runs behind the page.
                // Its selected tab is kept and comes back with it. Behind the Now Playing sheet alone it
                // only stops being laid out and drawn, because that sheet leaves quickly and Home has
                // to be there, already built, underneath it.
                val onRealPage = stack.any { it != Page.NowPlaying }
                var libraryHidden by remember { mutableStateOf(false) }
                LaunchedEffect(covered) {
                    if (covered) {
                        delay(PAGE_MS + 150L)
                        libraryHidden = true
                    } else {
                        libraryHidden = false
                    }
                }
                val libraryHolder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
                val libraryInComposition = !(onRealPage && libraryHidden)
                Box(
                    Modifier
                        .fillMaxSize()
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            layout(placeable.width, placeable.height) {
                                if (!(covered && libraryHidden)) placeable.place(0, 0)
                            }
                        }
                        .then(
                            if (covered) Modifier.pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Main)
                                        event.changes.forEach { BubbleSwallow.ids.add(it.id.value); it.consume() }
                                    }
                                }
                            } else Modifier
                        )
                ) {
                if (libraryInComposition) libraryHolder.SaveableStateProvider("library") {
                    CompositionLocalProvider(LocalBackdropAnimated provides stack.isEmpty()) {
                        LibraryScreen(onOpenPage = openPage, onRequestAudioPermission = requestAudioPermission, onLeaveGameOverlay = ::leaveGameOverlay)
                    }
                }
                }
                // After the library's own back handlers (leave the More tab, end
                // a selection): the last one registered wins, and an open page
                // has to close first. A page's own handlers come later still.
                BackHandler(enabled = stack.isNotEmpty(), onBack = closePage)
                // Clean screen: back brings the buttons back.
                BackHandler(enabled = UiReveal.cleanScreen) { UiReveal.cleanScreen = false }

                // A soft dim over the library while a page is open. Its value is only read
                // while drawing, so the animation never recomposes the library underneath.
                val dim = animateFloatAsState(
                    targetValue = if (stack.isNotEmpty()) 0.28f else 0f,
                    animationSpec = tween(durationMillis = PAGE_MS, easing = FastOutSlowInEasing),
                    label = "pagesDim",
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawBehind { drawRect(androidx.compose.ui.graphics.Color.Black.copy(alpha = dim.value)) }
                )

                // Pages slide over the library from the right and leave the same way. Only the page that
                // moves is animated (a plain translation, no zoom, no fade, nothing squeezed to the
                // left), so each frame is one cheap layer move. The page underneath never moves.
                // Now Playing is not one of these pages: it is a sheet of its own (see below) that
                // rises over whatever is open without touching it, so the album page you came from
                // keeps its background and stays exactly as it was, and is already there when the
                // sheet leaves.
                // The page's background goes first: it fades in over the library (the album's own
                // blurred cover for an album, artist or genre; the main background otherwise) and
                // the page then slides over it. On the way out it fades back while the page leaves.
                val sheetOpen = stack.lastOrNull() == Page.NowPlaying
                val pageStack = if (sheetOpen) stack.dropLast(1) else stack
                val topPage = pageStack.lastOrNull()
                var shownPage by remember { mutableStateOf<Page?>(null) }
                if (topPage != null) shownPage = topPage
                // The background must be solid before the page has gone far, or the library shows
                // through the sliding page as a ghost: it comes in fast when a page opens, and on the
                // way out it stays until the page has nearly left and only then lets go.
                val backdropOn = topPage != null && topPage != Page.NowPlaying
                val backdropAlpha by animateFloatAsState(
                    targetValue = if (backdropOn) 1f else 0f,
                    animationSpec = if (backdropOn) {
                        tween(durationMillis = 110, easing = LinearEasing)
                    } else {
                        tween(durationMillis = 140, delayMillis = PAGE_MS - 90, easing = LinearEasing)
                    },
                    label = "pageBackdrop",
                )
                if (backdropAlpha > 0.001f) {
                    Box(Modifier.fillMaxSize().graphicsLayer { alpha = backdropAlpha }) {
                        val key: Any = when (val p = shownPage) {
                            is Page.AlbumDetail, is Page.ArtistDetail, is Page.GenreDetail -> p
                            else -> "main"
                        }
                        androidx.compose.animation.Crossfade(
                            targetState = key,
                            animationSpec = tween(240),
                            modifier = Modifier.fillMaxSize(),
                            label = "pageBackdropKind",
                        ) { kind -> PageBackdrop(kind as? Page) }
                    }
                }

                // True for the one pass in which a page that was opened from Now Playing closes: the
                // page then leaves over the sheet instead of under it.
                val previousSize = remember { intArrayOf(0) }
                val returningToSheet = sheetOpen && stack.size < previousSize[0]
                androidx.compose.runtime.SideEffect { previousSize[0] = stack.size }
                val pageSlide = tween<IntOffset>(PAGE_MS, easing = FastOutSlowInEasing)
                AnimatedContent(
                    targetState = pageStack,
                    transitionSpec = {
                        val opening = targetState.size > initialState.size
                        val closing = targetState.size < initialState.size
                        when {
                            opening ->
                                slideInHorizontally(pageSlide) { it } togetherWith ExitTransition.None
                            closing ->
                                (EnterTransition.None togetherWith slideOutHorizontally(pageSlide) { it })
                                    .apply { targetContentZIndex = -1f }
                            else -> // one page replaced by another: a quick cross-fade
                                fadeIn(tween<Float>(140)) togetherWith fadeOut(tween<Float>(90))
                        }
                    },
                    modifier = Modifier.fillMaxSize().zIndex(if (returningToSheet) 2f else 0f),
                    label = "pages",
                ) { pages ->
                    val page = pages.lastOrNull()
                    // Clear mode clears every page, not just the library: an open album, artist, genre or
                    // settings page is hidden (not closed) so only the background is left, and comes back
                    // exactly as it was when the line at the bottom left is tapped.
                    if (page != null && !UiReveal.cleanScreen) {
                        // A page that has just been opened starts empty and fades its content in as
                        // soon as the slide has mostly finished, so building a heavy page (a long
                        // album) never steals frames from the animation.
                        val justOpened = remember(pages) { SystemClock.uptimeMillis() - openedAt[0] < 400L }
                        var ready by remember(pages) { mutableStateOf(!justOpened) }
                        LaunchedEffect(pages) {
                            if (!ready) {
                                delay(PAGE_MS - 60L)
                                ready = true
                            }
                        }
                        val contentAlpha by animateFloatAsState(
                            targetValue = if (ready) 1f else 0f,
                            animationSpec = tween(durationMillis = if (justOpened) 160 else 0),
                            label = "pageContentAlpha",
                        )
                        // The pages are see-through: the background is the layer behind them (it
                        // fades in first, see above), so nothing slides with its own.
                        Box(Modifier.fillMaxSize()) {
                            if (ready) {
                                Box(Modifier.fillMaxSize().graphicsLayer { alpha = contentAlpha }) {
                                    SeeThroughScreens { PageContent(page, onOpenPage = openPage, onBack = closePage, onCloseAll = { }) }
                                }
                            }
                        }
                    } else {
                        Box(Modifier.fillMaxSize()) // nothing open: the library shows through
                    }
                }

                // The Now Playing sheet. It rises from the bottom over whatever is open (the page or
                // the library below is not touched, not even faded), and on the way out it leaves
                // quickly (starting slowly and speeding up, the way a thrown-away sheet falls) while
                // what is underneath is already there, fully drawn, so nothing has to be built
                // while it moves. It starts showing the song's blurred cover and the player fades in
                // on top once the sheet is mostly up.
                // When a page that was opened from Now Playing closes, the sheet is simply there
                // again with no second rise; when a page opens over it, it just steps aside.
                androidx.compose.animation.AnimatedVisibility(
                    visible = sheetOpen && !UiReveal.cleanScreen,
                    modifier = Modifier.fillMaxSize().zIndex(1f),
                    enter = if (returningToSheet) EnterTransition.None else slideInVertically(pageSlide) { it },
                    exit = if (stack.contains(Page.NowPlaying)) {
                        ExitTransition.None
                    } else {
                        slideOutVertically(tween<IntOffset>(SHEET_EXIT_MS, easing = FastOutLinearInEasing)) { it }
                    },
                ) {
                    val justOpened = remember { SystemClock.uptimeMillis() - openedAt[0] < 400L }
                    var ready by remember { mutableStateOf(!justOpened) }
                    LaunchedEffect(Unit) {
                        if (!ready) {
                            delay(PAGE_MS / 2L)
                            ready = true
                        }
                    }
                    val contentAlpha by animateFloatAsState(
                        targetValue = if (ready) 1f else 0f,
                        animationSpec = tween(durationMillis = if (justOpened) 240 else 0),
                        label = "sheetContentAlpha",
                    )
                    Box(Modifier.fillMaxSize()) {
                        CoverBackdrop(currentSong, Modifier.fillMaxSize())
                        if (ready) {
                            Box(Modifier.fillMaxSize().graphicsLayer { alpha = contentAlpha }) {
                                PageContent(Page.NowPlaying, onOpenPage = openPage, onBack = closePage)
                            }
                        }
                    }
                }

                // Websites open here, over everything, instead of in another app.
                if (InAppBrowser.url != null) Box(Modifier.fillMaxSize().zIndex(5f)) { InAppBrowserOverlay() }

                // At the top, like the iOS app's notice banner (clear of the tab bar and mini player).
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 8.dp),
                )
            }
        }
    }
}

/** What is behind a page: an album's own cover for album pages, otherwise the main background. */
@Composable
private fun PageBackdrop(page: Page?) {
    val container = LocalAppContainer.current
    val tracks by container.library.tracks.collectAsStateWithLifecycle()
    val group = when (page) {
        is Page.AlbumDetail -> remember(tracks, page.name) { tracksInAlbum(tracks, page.name) }
        is Page.ArtistDetail -> remember(tracks, page.name) { tracksByArtist(tracks, page.name) }
        is Page.GenreDetail -> rememberTagged(tracks).let { t -> remember(t, page.name) { tracksInGenre(t, page.name) } }
        else -> null
    }
    if (group != null) {
        CoverBackdrop(
            track = group.firstOrNull { it.folderCoverUri != null } ?: group.firstOrNull(),
            modifier = Modifier.fillMaxSize(),
        )
    } else {
        AppBackdrop(Modifier.fillMaxSize())
    }
}

/**
 * The background of every screen. While the Song UI is open it is covered by the song's own picture or video,
 * so the scenery behind it holds still instead of animating (and costing frames) where nobody can see it.
 */
@Composable
private fun AppBackdrop(modifier: Modifier = Modifier) {
    CompositionLocalProvider(LocalBackdropAnimated provides !BackdropPolicy.nowPlayingPage) {
        AppBackdropBody(modifier)
    }
}

/** The background of every screen: the Aero sky, the playing cover's glow, or plain. */
@Composable
private fun AppBackdropBody(modifier: Modifier = Modifier) {
    // Keep the launch canvas plain until the storage-access decision has completed. The
    // intro overlay and the library reveal are both gated by the same state.
    if (UiReveal.permissionPending) {
        Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }
    // A minigame being played: no scenery, light passes, or floating bubbles behind the play field.
    if (MinigameRun.playing || (UiReveal.cleanScreen && BeatBubbles.gameEnabled)) {
        Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val playback by container.playback.state.collectAsStateWithLifecycle()
    Box(modifier) {
        // Every look follows the user's Light / Dark / System appearance, including Aurora and Dark Aero.
        val light = !com.biasnil.audioforge.ui.theme.isDark(settings.appearance)
        val veil = glassVeil(light, settings.pureBlack)
        // With "Tint the sky" on, a custom colour, Material You or the playing cover's colour tints the
        // glass sky; the app's own blue leaves it as it is.
        val current = playback.current
        val accent = MaterialTheme.colorScheme.primary
        // Plain main background: with an own colour (custom, Material You, or the cover's) it is a soft gradient of that colour.
        val ownColour = settings.colourStyle != ColourStyle.AudioForge || (settings.coverColours && !BeatBubbles.gameMode && current != null && !current.isRadio)
        // Decorative scenery uses the same selected accent, not a hard-coded blue, whenever the look has its own colour.
        val tint: androidx.compose.ui.graphics.Color? = if (settings.skyTint || ownColour) accent else null
        when {
            settings.extraLook == 1 && settings.frutigerAero && !settings.ecoLook && !settings.aquaLook -> AuroraCurtainBackground(light = light, veil = veil, tint = tint)
            settings.extraLook == 2 && settings.frutigerAero && !settings.ecoLook && !settings.aquaLook -> MetroTilesBackground(light = light, veil = veil, tint = tint)
            settings.extraLook == 3 && settings.frutigerAero && !settings.ecoLook && !settings.aquaLook -> DarkAeroBackground(light = light, veil = veil, tint = tint)
            settings.extraLook == 4 && settings.frutigerAero && !settings.ecoLook && !settings.aquaLook -> TechnozenCircuitBackground(light = light, veil = veil, tint = tint)
            settings.extraLook == 6 && settings.frutigerAero && !settings.ecoLook && !settings.aquaLook -> CosmosBackground(light = light, veil = veil, tint = tint)
            settings.extraLook == 7 && settings.frutigerAero && !settings.ecoLook && !settings.aquaLook -> SynthwaveBackground(light = light, veil = veil, tint = tint)
            settings.ecoLook -> EcoMeadowBackground(light = light, veil = veil, tint = tint)
            settings.aquaLook -> AquaDeepBackground(light = light, veil = veil, tint = tint)
            settings.frutigerAero -> AeroGlassBackground(light = light, veil = veil, tint = tint)
            settings.colourfulBackground -> CoverBackdrop(playback.current, Modifier.fillMaxSize())
            ownColour -> ColourBackdrop(accent, light)
            else -> ClassicVinylBackground(light = light, tint = null)
        }
        // Round 9: every look has its own bubbles. The three glass looks (Aero, Aqua, Eco) and Dark Aero
        // paint the field inside their own scenery; the rest get it here, and every look gets its skin.
        // 0 Aero, 1 Aurora, 2 Metro, 3 Dark Aero, 4 Technozen, 5 Eco, 6 Aqua, 7 Classic -- the same order
        // as the looks in the when above, quirks included (Eco and Aqua win over the extras).
        val lookId = when {
            settings.ecoLook -> 5
            settings.aquaLook -> 6
            !settings.frutigerAero -> 7
            settings.extraLook == 6 -> 1 // Cosmos borrows Aurora's violet glass (skin 6 is Aqua's)
            settings.extraLook == 7 -> 3 // Synthwave borrows Dark Aero's glass
            settings.extraLook > 0 -> settings.extraLook
            else -> 0
        }
        androidx.compose.runtime.SideEffect { AeroBubbles.skin = lookId }
        // Aero, Aqua, Eco, Aurora and Dark Aero already float their field inside their own scenery.
        // Metro, Technozen and Classic never had one, so they get the same seven bubbles here.
        // Track Fusion: the redone scenes (Aero, Aqua, Eco, Aurora, Metro, Technozen, Cosmos, Synthwave, Classic) do not
        // paint a field, so they all get the shared one here. Only Dark Aero's old scene still does.
        val sceneHasBubbles = settings.frutigerAero && settings.extraLook == 3 && !settings.ecoLook && !settings.aquaLook
        if (!sceneHasBubbles && !BackdropPolicy.albumPage && !BackdropPolicy.nowPlayingPage && !BackdropPolicy.minigamePage) {
            BubbleField(Modifier.fillMaxSize())
        }
        LivingAccent(
            when {
                !settings.frutigerAero -> ThemeObjectKind.NONE
                settings.extraLook == 1 && !settings.ecoLook && !settings.aquaLook -> ThemeObjectKind.AURORA
                settings.extraLook == 2 && !settings.ecoLook && !settings.aquaLook -> ThemeObjectKind.METRO
                settings.extraLook == 3 && !settings.ecoLook && !settings.aquaLook -> ThemeObjectKind.DARK_AERO
                settings.extraLook == 4 && !settings.ecoLook && !settings.aquaLook -> ThemeObjectKind.TECHNOZEN
                settings.extraLook == 6 && !settings.ecoLook && !settings.aquaLook -> ThemeObjectKind.AURORA
                settings.extraLook == 7 && !settings.ecoLook && !settings.aquaLook -> ThemeObjectKind.DARK_AERO
                settings.ecoLook -> ThemeObjectKind.ECO
                settings.aquaLook -> ThemeObjectKind.AQUA
                else -> ThemeObjectKind.AERO
            },
        )
        // Round 8: no cover art behind a minigame or in Clear mode any more. The game keeps the look's own
        // background, so the bubbles sit on the theme and nothing loud is going on behind them.
        //
        // Neo: a lighting pass over whatever look is on -- three shafts of light, drifting caustics and one
        // gliding specular band. It never repaints the screen; it only adds light on top of it.
        NeoLightOverlay(
            light = light,
            accent = accent,
            strength = if (settings.neoLight) settings.neoLightPercent / 100f else 0f,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/**
 * Screens paint the theme's background colour first; with that colour see-through, the
 * [AppBackdrop] behind shows (and text keeps the right colour, since Scaffold picks it from the theme).
 */
@Composable
private fun SeeThroughScreens(content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val clear = remember(scheme) { scheme.copy(background = androidx.compose.ui.graphics.Color.Transparent) }
    MaterialTheme(colorScheme = clear, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        Surface(
            color = androidx.compose.ui.graphics.Color.Transparent,
            contentColor = clear.onBackground,
            modifier = Modifier.fillMaxSize(),
            content = content,
        )
    }
}

@Composable
private fun PageContent(page: Page, onOpenPage: (Page) -> Unit, onBack: () -> Unit, onCloseAll: () -> Unit = onBack) {
    val container = LocalAppContainer.current
    val tracks by container.library.tracks.collectAsStateWithLifecycle()
    when (page) {
        Page.NowPlaying -> NowPlayingScreen(onBack = onBack, onOpenPage = onOpenPage)
        Page.UpNext -> UpNextPage(onBack = onBack)
        Page.Search -> SearchPage(onBack = onBack, onOpenPage = onOpenPage)
        Page.FullLyrics -> FullLyricsPage(onBack = onBack)
        Page.Equalizer -> EqualizerPage(onBack = onBack)
        is Page.SmartPlaylistDetail -> SmartPlaylistPage(page.id, onBack = onBack, onOpenPage = onOpenPage)
        is Page.SmartPlaylistEdit -> SmartPlaylistEditorPage(page.id, onBack = onBack, onOpenPage = onOpenPage)
        Page.Duplicates -> DuplicatesPage(onBack = onBack)
        is Page.AlbumDetail -> GroupPage(
            title = page.name.ifEmpty { stringResource(R.string.unknown_album) },
            tracks = remember(tracks, page.name) { tracksInAlbum(tracks, page.name) },
            onBack = onBack,
            onOpenPage = onOpenPage,
            icon = AppIcons.Album,
        )
        is Page.ArtistDetail -> GroupPage(
            title = page.name.ifEmpty { stringResource(R.string.unknown_artist) },
            tracks = remember(tracks, page.name) { tracksByArtist(tracks, page.name) },
            onBack = onBack,
            onOpenPage = onOpenPage,
            icon = AppIcons.Mic,
        )
        is Page.GenreDetail -> GroupPage(
            title = page.name.ifEmpty { stringResource(R.string.unknown_genre) },
            tracks = rememberTagged(tracks).let { t -> remember(t, page.name) { tracksInGenre(t, page.name) } },
            onBack = onBack,
            onOpenPage = onOpenPage,
            icon = AppIcons.Genre,
        )
        is Page.PlaylistDetail -> PlaylistPage(page.id, onBack = onBack, onOpenPage = onOpenPage)
        is Page.AddTracks -> AddTracksPage(page.playlistId, onBack = onBack)
        is Page.EditTags -> TagEditorPage(page.trackUri, onBack = onBack)
        is Page.WallpaperTracks -> WallpaperTracksPage(page.entryId, page.newVideoUri, onBack = onBack)
        Page.Terms -> TermsPage(onBack = onBack)
        Page.Privacy -> PrivacyPage(onBack = onBack)
        Page.Acknowledgements -> AcknowledgementsPage(onBack = onBack, onOpenPage = onOpenPage)
        is Page.LicenseText -> LicenseTextPage(page.id, onBack = onBack)
        is Page.MediaTracks -> MediaTracksPage(page.entryId, page.newUri, onBack = onBack)
        is Page.PodcastShow -> PodcastShowPage(page.name, onBack = onBack)
        Page.Widgets -> WidgetsPage(onBack = onBack)
        Page.BeatGame -> BeatGamePage(onBack = onBack, onOpenTiles = { onOpenPage(Page.BeatTiles) }, onCloseAll = onCloseAll)
        Page.BeatTiles -> BeatCascadePage(onBack = onBack)
        Page.BeatCatch -> BubbleOrbitPage(onBack = onBack)
        Page.ListeningStats -> ListeningStatsPage(onBack = onBack)
        Page.CleanUpNames -> CleanUpNamesPage(onBack = onBack)
        Page.LeftOutByLength -> LeftOutByLengthPage(onBack = onBack)
        is Page.SettingsSectionPage -> SettingsSectionPage(page.key, page.focus, onBack = onBack, onOpenPage = onOpenPage)
        Page.HeadphonePicker -> HeadphonePickerPage(onBack = onBack)
        Page.PodcastSearch -> PodcastSearchPage(onBack = onBack, onOpenPage = onOpenPage)
        Page.PodcastChart -> PodcastChartPage(onBack = onBack, onOpenPage = onOpenPage)
        Page.FreeBookSearch -> FreeBookSearchPage(onBack = onBack, onOpenPage = onOpenPage)
        is Page.FreeBookPage -> FreeBookPage(page.id, onBack = onBack)
        is Page.LinkDownload -> LinkDownloadFeature.Page(page.target, page.link, onBack = onBack)
        is Page.SongEditor -> SongEditorPage(page.trackUri, onBack = onBack)
        Page.BookChapters -> BookChaptersPage(onBack = onBack)
        is Page.PodcastFeed -> PodcastFeedPage(page.feedUrl, page.artworkUrl, onBack = onBack)
    }
}

/**
 * The library: the iOS app's tab bar -- the four tabs chosen in Settings ->
 * Tab bar, then "More" listing the rest -- the mini player above it, and
 * each tab under its large title.
 */
@Composable
private fun LibraryScreen(onOpenPage: (Page) -> Unit, onRequestAudioPermission: () -> Unit, onLeaveGameOverlay: () -> Unit) {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val tracks by container.library.tracks.collectAsStateWithLifecycle()
    val libraryGroups by container.library.groups.collectAsStateWithLifecycle()
    val scanning by container.library.scanning.collectAsStateWithLifecycle()
    val playback by container.playback.state.collectAsStateWithLifecycle()

    val (barTabs, moreTabs) = remember(settings.tabBar, settings.hiddenTabs) {
        val (bar, more) = splitTabBar(activeTabNames(), settings.tabBar, hiddenTabNames(settings.hiddenTabs))
        bar.map(LibraryTab::valueOf) to more.map(LibraryTab::valueOf)
    }

    // Songs first, like the iOS app.
    var selectedKey by rememberSaveable { mutableStateOf(HOME_TAB_KEY) }
    /** The tab opened from the More list, if any. */
    var moreTabName by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedKeys = listOf(HOME_TAB_KEY) + barTabs.map { it.name } + if (moreTabs.isNotEmpty()) listOf(MORE_KEY) else emptyList()
    if (selectedKey !in selectedKeys) selectedKey = selectedKeys.first()
    val moreTab = moreTabs.firstOrNull { it.name == moreTabName }
    BackHandler(enabled = selectedKey == MORE_KEY && moreTab != null) {
        AeroSounds.play(AeroSounds.Kind.PageClose)
        moreTabName = null
    }

    val songsState = remember { SongsTabState() }
    val shownSongs = rememberShownSongs(songsState)
    BackHandler(enabled = songsState.selecting) { songsState.endSelecting() }

    // The screen's own parts (title + list, then the mini player, then the tab bar) sit below the screen
    // while the bubble intro plays and in Clean screen, leaving only the background; when that ends they
    // slide up from the bottom one after the other.
    val hidden = UiReveal.hidden
    val contentReveal = animateFloatAsState(
        targetValue = if (hidden) 0f else 1f,
        animationSpec = tween(durationMillis = if (hidden) 260 else 620, easing = if (hidden) FastOutSlowInEasing else SOFT_LANDING),
        label = "contentReveal",
    )
    val playerReveal = animateFloatAsState(
        targetValue = if (hidden) 0f else 1f,
        animationSpec = tween(durationMillis = if (hidden) 240 else 580, delayMillis = if (hidden) 0 else 140, easing = if (hidden) FastOutSlowInEasing else SOFT_LANDING),
        label = "playerReveal",
    )
    val tabsReveal = animateFloatAsState(
        targetValue = if (hidden) 0f else 1f,
        animationSpec = tween(durationMillis = if (hidden) 220 else 560, delayMillis = if (hidden) 0 else 260, easing = if (hidden) FastOutSlowInEasing else SOFT_LANDING),
        label = "tabsReveal",
    )

    // False once a part has fully slid away; flips only twice per animation, so nothing redraws per frame.
    val playerShown by remember(hidden) { derivedStateOf { playerReveal.value > 0.002f || !hidden } }
    val tabsShown by remember(hidden) { derivedStateOf { tabsReveal.value > 0.002f || !hidden } }

    // The playing song's cover as a soft shader behind every tab (see CoverBackdrop).
    Box(Modifier.fillMaxSize()) {
    AppBackdrop(Modifier.fillMaxSize())
    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        // A transparent container has no matching "on" colour, so without this every Text
        // that sets no colour of its own (page titles, card labels) fell back to black.
        contentColor = MaterialTheme.colorScheme.onBackground,
        bottomBar = {
            Column {
                // Once slid away (Clean screen) the mini player and the tab bar are not composed at all, so
                // nothing invisible is left under the finger to catch taps meant for the bubbles.
                if (playerShown) {
                    MiniPlayerBar(
                        state = playback,
                        onOpenNowPlaying = { onOpenPage(Page.NowPlaying) },
                        modifier = Modifier.graphicsLayer {
                            val r = playerReveal.value
                            translationY = (1f - r) * size.height * 3.2f
                            alpha = r.coerceIn(0f, 1f)
                        },
                    )
                }
                Box(
                    Modifier.graphicsLayer {
                        val r = tabsReveal.value
                        translationY = (1f - r) * size.height * 2.2f
                        alpha = r.coerceIn(0f, 1f)
                    }
                ) {
                if (tabsShown) AppTabBar(
                    items = listOf<Pair<String, LibraryTab?>>(HOME_TAB_KEY to null) + barTabs.map { it.name to it } + if (moreTabs.isNotEmpty()) listOf(MORE_KEY to null) else emptyList(),
                    selected = selectedKey,
                    onSelect = { key ->
                        if (key != selectedKey) onLeaveGameOverlay()
                        if (key == MORE_KEY && selectedKey == MORE_KEY && moreTabName != null) {
                            AeroSounds.play(AeroSounds.Kind.PageClose)
                            moreTabName = null // tap again: back to the list
                        }
                        selectedKey = key
                    },
                )
                }
            }
        },
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .graphicsLayer {
                    val r = contentReveal.value
                    translationY = (1f - r) * size.height * 1.3f
                    alpha = r.coerceIn(0f, 1f)
                }
        ) {
            if (selectedKey == HOME_TAB_KEY) {
                HomeScreen(
                    tabs = barTabs + moreTabs,
                    onOpen = { opened ->
                        onLeaveGameOverlay()
                        if (opened in barTabs) {
                            selectedKey = opened.name
                        } else {
                            moreTabName = opened.name
                            selectedKey = MORE_KEY
                        }
                    },
                    onOpenPage = onOpenPage,
                    onShuffleAll = { container.playback.playShuffled(tracks, from = null) },
                    onRequestAudioPermission = onRequestAudioPermission,
                )
                return@Column
            }
            val tab = if (selectedKey == MORE_KEY) moreTab else LibraryTab.valueOf(selectedKey)
            if (tab == null) {
                MoreList(moreTabs, onOpenPage = onOpenPage, onOpen = {
                    AeroSounds.play(AeroSounds.Kind.PageOpen)
                    moreTabName = it.name
                })
                return@Column
            }
            val selectingSongs = tab == LibraryTab.Songs && songsState.selecting
            TabHeader(
                title = if (selectingSongs) stringResource(R.string.selected_count, songsState.selection.size)
                else stringResource(tab.title),
                onBack = if (selectedKey == MORE_KEY) ({
                    AeroSounds.play(AeroSounds.Kind.PageClose)
                    moreTabName = null
                }) else null,
                // A gear next to the title, so Settings is clearly Settings.
                icon = tab.icon,
            ) {
                if (scanning) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .size(20.dp),
                        strokeWidth = 2.dp,
                    )
                }
                when (tab) {
                    LibraryTab.Songs -> SongsHeaderActions(songsState, shownSongs?.songs.orEmpty(), onOpenPage)
                    LibraryTab.Playlists -> PlaylistsHeaderActions(onOpenPage)
                    LibraryTab.Albums -> AlbumsHeaderActions()
                    LibraryTab.Charts -> ChartsHeaderActions()
                    LibraryTab.Podcasts -> PodcastsHeaderActions(onOpenPage)
                    LibraryTab.Audiobooks -> AudiobooksHeaderActions(onOpenPage)
                    else -> Unit
                }
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (tab) {
                    LibraryTab.Songs -> TracksTab(songsState, shownSongs, onRequestAudioPermission)
                    LibraryTab.Albums -> AlbumsTab(
                        onOpenAlbum = { onOpenPage(Page.AlbumDetail(it)) },
                        onRequestAudioPermission = onRequestAudioPermission,
                    )
                    LibraryTab.Artists -> GroupsTab(
                        groups = libraryGroups.artists,
                        ready = libraryGroups.ready || tracks.isEmpty(),
                        unknownName = R.string.unknown_artist,
                        onOpenGroup = { onOpenPage(Page.ArtistDetail(it)) },
                        tracksOf = { tracksByArtist(tracks, it.name) },
                        onRequestAudioPermission = onRequestAudioPermission,
                        roundArtwork = true,
                        showAlbumCount = true,
                    )
                    LibraryTab.Genres -> {
                        // Detected genres appear song by song while the analysis is still running.
                        val tagged = rememberTagged(tracks)
                        val genreList = remember(tagged) { genreGroups(tagged) }
                        GroupsTab(
                        groups = genreList,
                        ready = libraryGroups.ready || tracks.isEmpty(),
                        unknownName = R.string.unknown_genre,
                        onOpenGroup = { onOpenPage(Page.GenreDetail(it)) },
                        tracksOf = { tracksInGenre(tagged, it.name) },
                        onRequestAudioPermission = onRequestAudioPermission,
                    )
                    }
                    LibraryTab.Folders -> FoldersTab(onRequestAudioPermission)
                    LibraryTab.Playlists -> PlaylistsTab(onOpenPage)
                    LibraryTab.Equalizer -> EqualizerTab()
                    LibraryTab.Effects -> EffectsTab(onOpenPage)
                    LibraryTab.Settings -> SettingsTab(onOpenPage)
                    LibraryTab.Wallpapers -> WallpapersTab(onOpenPage)
                    LibraryTab.Podcasts -> PodcastsTab(onOpenPage)
                    LibraryTab.Audiobooks -> AudiobooksTab(onOpenPage)
                    LibraryTab.Radio -> RadioTab()
                    LibraryTab.Charts -> ChartsTab()
                }
            }
        }
    }
    }
}

private const val MORE_KEY = "More"

/**
 * The More tab: the tabs that don't fit in the bar, plus the four pages people look for most.
 * Round 9 turned it into a page of its own, with a header that fills the space above the mini-player.
 */
@Composable
private fun MoreList(tabs: List<LibraryTab>, onOpen: (LibraryTab) -> Unit, onOpenPage: (Page) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val container = LocalAppContainer.current
    val library by container.library.tracks.collectAsStateWithLifecycle()
    val moreLabel = stringResource(R.string.tab_more)
    var pageFilter by rememberSaveable { mutableStateOf("") }
    val filter = pageFilter.trim().lowercase(Locale.getDefault())
    // Round 11, third design of this page. Round 9 made it a header and a dump of two-column tiles;
    // Round 10 gave every tile a colour and a caption and it became a mosaic; this one is a *shelf*:
    // a card at the top that is about your library (how much, one tap to shuffle it) and four big
    // shortcuts, then the pages themselves in one readable column, grouped by what they are for.
    // Fewer things to read at once, and every one of them says what is inside it.
    val quick = listOf(
        Triple("Stats", AppIcons.TrendingUp, Page.ListeningStats),
        Triple("Widgets", AppIcons.Home, Page.Widgets),
        Triple("Duplicates", AppIcons.Album, Page.Duplicates),
        Triple("Games", AppIcons.SurroundSound, Page.BeatGame),
    )
    val groups = listOf(
        "Your library" to listOf(LibraryTab.Songs, LibraryTab.Albums, LibraryTab.Artists, LibraryTab.Genres, LibraryTab.Folders, LibraryTab.Playlists),
        "Listening" to listOf(LibraryTab.Podcasts, LibraryTab.Audiobooks, LibraryTab.Radio, LibraryTab.Charts),
        "Sound" to listOf(LibraryTab.Equalizer, LibraryTab.Effects),
        "Look and extras" to listOf(LibraryTab.Wallpapers, LibraryTab.Settings),
    ).map { (name, wanted) -> name to wanted.filter { it in tabs } }.filter { it.second.isNotEmpty() }
    val shown = groups.flatMap { it.second }.toSet()
    val others = tabs.filterNot { it in shown }
    val visibleGroups = if (filter.isBlank()) groups else groups.mapNotNull { (name, members) ->
        val groupMatches = name.lowercase(Locale.getDefault()).contains(filter)
        val matched = if (groupMatches) members else members.filter { it.name.replace('_', ' ').lowercase(Locale.getDefault()).contains(filter) }
        (name to matched).takeIf { matched.isNotEmpty() }
    }
    val visibleOthers = if (filter.isBlank()) others else others.filter {
        it.name.replace('_', ' ').lowercase(Locale.getDefault()).contains(filter)
    }
    val palette = listOf(
        Color(0xFF4C8DFF), Color(0xFFB45BFF), Color(0xFF2FBF8F), Color(0xFFFF9F43),
        Color(0xFF00B3C6), Color(0xFFFF6B9A), Color(0xFF7C6BFF), Color(0xFF3DB2FF),
        Color(0xFFFFC247), Color(0xFFEF5D6B), Color(0xFF39C08A), Color(0xFF9C7BFF),
    )
    Column(Modifier.fillMaxSize()) {
        TabHeader(stringResource(R.string.tab_more), icon = AppIcons.MoreHoriz)
        OutlinedTextField(
            value = pageFilter,
            onValueChange = { pageFilter = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            placeholder = { Text("Find a page or tool") },
            leadingIcon = { Icon(AppIcons.Search, contentDescription = null) },
            singleLine = true,
        )
        androidx.compose.foundation.lazy.LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        ) {
            if (filter.isBlank()) item(key = "card") {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(26.dp))
                        .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.42f), MaterialTheme.colorScheme.surface.copy(alpha = 0.14f))))
                        .aeroGloss(26.dp, strength = 0.65f)
                        .padding(16.dp),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                ) {
                    Text("EVERYTHING ELSE", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.66f), fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    Text(
                        text = "${library.size} songs  \u00B7  ${tabs.size} pages",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.92f))
                            .clickable {
                                if (library.isNotEmpty()) {
                                    AeroSounds.play(AeroSounds.Kind.Tap)
                                    container.playback.playShuffled(library, from = moreLabel)
                                }
                            }
                            .padding(vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                    ) {
                        Icon(AppIcons.Shuffle, contentDescription = null, tint = Color(0xFF11151C), modifier = Modifier.size(17.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Shuffle everything", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF11151C))
                    }
                    Text(
                        "QUICK ACCESS",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.5.sp,
                    )
                    // Four shortcuts in one row: icon over label, each a full-height tap target.
                    Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                        quick.forEachIndexed { index, (label, icon, page) ->
                            val tint = palette[index % palette.size]
                            Column(
                                Modifier
                                    .weight(1f)
                                    .heightIn(min = 76.dp)
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                                    .background(Color.White.copy(alpha = 0.13f))
                                    .clickable(onClickLabel = label) { AeroSounds.play(AeroSounds.Kind.Tap); onOpenPage(page) }
                                    .padding(horizontal = 4.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                            ) {
                                Box(
                                    Modifier.size(38.dp)
                                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                        .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.96f), tint.copy(alpha = 0.44f)))),
                                    contentAlignment = Alignment.Center,
                                ) { Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                                Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface, maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            visibleGroups.forEach { (name, members) ->
                item(key = "head-$name") { MoreSectionHeader(name, members.size) }
                // One grouped card per section (rows divided by hairlines) instead of a stack of
                // separate floating cards: the sections read as sections and the page is shorter.
                item(key = "group-$name") {
                    MoreGroupCard(members) { index, tab ->
                        MoreRow(tab, palette[(index + name.length) % palette.size], onClick = { AeroSounds.play(AeroSounds.Kind.Tap); onOpen(tab) })
                    }
                }
            }
            if (filter.isNotBlank() && visibleGroups.isEmpty() && visibleOthers.isEmpty()) {
                item(key = "no-page-results") {
                    Text("No matching pages. Try a shorter search.", color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(24.dp))
                }
            }
            if (visibleOthers.isNotEmpty()) {
                item(key = "head-other") { MoreSectionHeader("Other", visibleOthers.size) }
                item(key = "group-other") {
                    MoreGroupCard(visibleOthers) { index, tab ->
                        MoreRow(tab, palette[index % palette.size], onClick = { AeroSounds.play(AeroSounds.Kind.Tap); onOpen(tab) })
                    }
                }
            }
        }
    }
}

/** A section title on More: the name, and how many pages are in it. */
@Composable
private fun MoreSectionHeader(name: String, count: Int) {
    Row(
        Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 14.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name.uppercase(),
            color = MaterialTheme.colorScheme.primary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.6.sp,
            modifier = Modifier.weight(1f),
        )
        Text("$count", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

/** The rows of one More section on a single glass card, separated by hairlines. */
@Composable
private fun MoreGroupCard(members: List<LibraryTab>, row: @Composable (Int, LibraryTab) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        members.chunked(2).forEachIndexed { line, pair ->
            if (line > 0) Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                pair.forEachIndexed { column, tab ->
                    if (column > 0) Spacer(Modifier.size(10.dp))
                    Box(Modifier.weight(1f)) { row(line * 2 + column, tab) }
                }
            }
        }
    }
}

/** One page on the More shelf: icon, name, what is inside it, and a chevron. */
@Composable
private fun MoreRow(tab: LibraryTab, tint: Color, onClick: () -> Unit) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 132.dp)
            .clip(shape)
            .background(glassColor())
            .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.28f), Color.Transparent)))
            .aeroGloss(24.dp, strength = 0.65f)
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Box(
            Modifier
                .size(50.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(Brush.verticalGradient(listOf(tint, tint.copy(alpha = 0.55f)))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(tab.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(stringResource(tab.title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        val caption = moreCaption(tab)
        if (caption.isNotEmpty()) {
            Text(
                caption,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
    }
}

/** A line under each page's name on More: what is actually in there. Empty when there is nothing honest to say. */
private fun moreCaption(tab: LibraryTab): String = when (tab) {
    LibraryTab.Songs -> "Everything you own, A to Z"
    LibraryTab.Albums -> "By record, covers and all"
    LibraryTab.Artists -> "Everyone in the library"
    LibraryTab.Genres -> "Rock, jazz, everything between"
    LibraryTab.Folders -> "The way the files are filed"
    LibraryTab.Playlists -> "Mixes you made yourself"
    LibraryTab.Podcasts -> "Episodes you follow"
    LibraryTab.Audiobooks -> "Long listens, chapter by chapter"
    LibraryTab.Radio -> "Stations from the internet"
    LibraryTab.Charts -> "What is big right now"
    LibraryTab.Equalizer -> "Ten bands, and the presets"
    LibraryTab.Effects -> "Reverb, bass, the room"
    LibraryTab.Wallpapers -> "What the app looks like"
    LibraryTab.Settings -> "Every switch in the app"
}

/**
 * Asks for [audioPermission] (READ_MEDIA_AUDIO, or storage on Android 12). Asked once at startup if the phone library is
 * on and access isn't granted yet; after that, only from the "Allow access"
 * buttons (Android itself stops showing the prompt after two refusals).
 */
@Composable
private fun rememberAudioPermissionRequest(): () -> Unit {
    val library = LocalAppContainer.current.library
    val settings = LocalAppContainer.current.store.settings
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        library.onAppResumed() // rescans if access changed
        UiReveal.permissionPending = false
        AeroSounds.openIntroGate()
    }
    val request = remember(launcher) { { launcher.launch(audioPermission) } }
    var askedAtStartup by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val needsPermission = settings.value.includePhoneLibrary && !library.hasAudioPermission.value
        if (needsPermission) {
            // Keep the launch gated across a configuration change while the OS prompt is open.
            UiReveal.permissionPending = true
            if (!askedAtStartup) {
                askedAtStartup = true
                request()
            }
        } else {
            // No OS prompt is needed: begin the normal intro/reveal flow immediately.
            UiReveal.permissionPending = false
            AeroSounds.openIntroGate()
        }
    }
    return request
}

@Composable
private fun rememberTagged(tracks: List<com.biasnil.audioforge.data.Track>): List<com.biasnil.audioforge.data.Track> {
    val store = LocalAppContainer.current.genres
    val detected by store.genres.collectAsStateWithLifecycle()
    return remember(tracks, detected) { com.biasnil.audioforge.data.withDetectedGenres(tracks, store) }
}
