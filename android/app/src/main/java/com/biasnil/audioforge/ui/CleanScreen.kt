package com.biasnil.audioforge.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.alpha

/**
 * The Clear button: one small circled button that follows you on every page of the app, bottom left.
 *
 * Tap it and everything else goes away -- the lists, the tab bar, the mini player, a page that is
 * open, Now Playing, even a minigame's controls -- so only the background (its bubbles, fish,
 * leaves... whatever the look puts there) is left to touch. The circle then turns into a line, and
 * tapping the line brings back exactly the page you were on. Clear mode is a button, not an option:
 * there is nothing to configure and no counter or panel of its own.
 *
 * Nothing here takes a touch except where it is drawn, so every other tap still pops a bubble.
 */
@Composable
fun CleanScreenOverlay() {
    val on = UiReveal.cleanScreen
    val accent = rememberStageAccent()
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    // The button waits for the storage prompt and the intro, then it is always available.
    val shown = settings.cleanScreenButton && !UiReveal.permissionPending && !UiReveal.introHolding
    // It keeps out of the way: above the mini player and the tab bar while those are on screen, above
    // a full page's own controls, and down in the corner once the screen is clear and there is nothing
    // left to cover.
    val clearance = when {
        on -> 18.dp
        UiReveal.fullPage -> 96.dp
        else -> 158.dp
    }
    val bottom by animateDpAsState(clearance, tween(380), label = "clearButtonY")
    val side by animateDpAsState(if (on) 16.dp else 10.dp, tween(380), label = "clearButtonX")
    Box(Modifier.fillMaxSize()) {
        // The cleared screen can be the song itself: its live wallpaper (video, or the cover drifting),
        // so Clear mode becomes a little stage for whatever is playing.
        if (on && settings.clearLiveWallpaper) ClearLiveWallpaper()
        AnimatedVisibility(
            visible = shown,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = side, bottom = bottom),
            enter = fadeIn(tween(300, delayMillis = if (on) 0 else 250)),
            exit = fadeOut(tween(150)),
        ) {
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = if (on) 0.82f else 0.46f),
                contentColor = Color.White,
                shadowElevation = if (on) 6.dp else 0.dp,
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .clickable {
                        if (on) {
                            AeroSounds.play(AeroSounds.Kind.PageClose)
                            UiReveal.cleanScreen = false
                        } else {
                            AeroSounds.play(AeroSounds.Kind.PageOpen)
                            // Clear mode is only the cleared screen: any minigame overlay steps aside first.
                            if (BeatBubbles.gameEnabled) {
                                BeatBubbles.endSession(showCard = false)
                                BeatBubbles.gameEnabled = false
                            }
                            UiReveal.cleanScreen = true
                        }
                    },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (on) {
                        // The line in the middle: the way back.
                        Box(
                            Modifier
                                .width(20.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White),
                        )
                    } else {
                        Icon(AppIcons.Fullscreen, contentDescription = "Clear mode", modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }
}

/**
 * What Clear mode shows behind its one line: the playing song's live wallpaper. A song with a video
 * (or the global one) plays it edge to edge; a song without one shows its cover, drifting slowly on
 * a glow of its own colour, with the song's bubbles still floating in front of it.
 */
@Composable
private fun ClearLiveWallpaper() {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val state by container.playback.state.collectAsStateWithLifecycle()
    val track = state.current
    val vignette = rememberStageAccent()
    if (track == null) {
        Box(Modifier.fillMaxSize().background(vignette.copy(alpha = 0.35f)))
        return
    }
    val cover by rememberCoverArt(track, decodeSize = 720.dp)
    val wantedVideo = remember(track.uri, settings.videoWallpaperEnabled) {
        if (settings.videoWallpaperEnabled) container.wallpapers.resolveVideoFor(track.uri, settings) else null
    }
    var failed by remember(track.uri) { androidx.compose.runtime.mutableStateOf<Set<String>>(emptySet()) }
    val frames = remember { BackdropFrames() }
    val drift = androidx.compose.animation.core.rememberInfiniteTransition(label = "clearWallpaper")
    val zoom by drift.animateFloat(
        initialValue = 1.04f,
        targetValue = 1.14f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(26_000, easing = androidx.compose.animation.core.LinearEasing),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "clearZoom",
    )
    Box(Modifier.fillMaxSize()) {
        val shot = cover
        if (shot != null) {
            androidx.compose.foundation.Image(
                bitmap = shot.asImageBitmap(),
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { scaleX = zoom; scaleY = zoom },
            )
        } else {
            Box(Modifier.fillMaxSize().background(vignette.copy(alpha = 0.35f)))
        }
        val video = wantedVideo?.takeIf { it !in failed }
        if (video != null) {
            WallpaperStage(
                videoUri = video,
                playing = state.isPlaying,
                frames = frames,
                onFailed = { bad -> failed = failed + bad },
                onShowing = { },
                modifier = Modifier.fillMaxSize().alpha(settings.videoWallpaperOpacityPercent / 100f),
            )
        }
        // A soft dark edge top and bottom, so the white line reads on any cover.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent, Color.Black.copy(alpha = 0.42f)),
                    )
                ),
        )
    }
}

/**
 * Whether the page on top should draw its own content. False while Clear mode is on: every page,
 * sheet and full-screen page is then cleared down to the background, and the button brings the page
 * back untouched (its scroll position and search are still there, because it is only hidden).
 */
@Composable
fun pageContentVisible(): Boolean = !UiReveal.cleanScreen
