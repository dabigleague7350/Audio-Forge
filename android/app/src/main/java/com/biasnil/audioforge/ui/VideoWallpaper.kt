package com.biasnil.audioforge.ui

import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.biasnil.audioforge.R
import kotlinx.coroutines.delay
import kotlin.math.max


private class WallpaperLayerEntry(val id: Int, val uri: String)

/**
 * The wallpaper stage: plays [videoUri] and, when the song changes to a *different* video,
 * hands over cleanly. The new video is loaded and decoded invisibly on top of the old one,
 * and only once its first frame is really on screen does it fade in (with a tiny settle from
 * a slightly larger size) while the old one keeps playing underneath; then the old player
 * is released. Nothing ever goes black or blank in between. The same video again (the
 * global wallpaper across songs) is left alone and keeps playing without a restart.
 * When the new song has no video, the playing one fades out into whatever is behind the
 * stage (the cover). [onFailed] gets the uri that couldn't play.
 */
@Composable
fun WallpaperStage(
    videoUri: String?,
    playing: Boolean,
    frames: BackdropFrames,
    onFailed: (String) -> Unit,
    onShowing: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    /** True shows the whole picture (letterboxed inside the card); false fills the card and crops the overflow. */
    fit: Boolean = false,
    /** The front video's width / height, once known, so the card can take the picture's real shape. */
    onAspect: (Float) -> Unit = {},
) {
    var nextId by remember { mutableIntStateOf(0) }
    val layers = remember { mutableStateListOf<WallpaperLayerEntry>() }
    // Layer ids whose first frame has been drawn.
    val ready = remember { mutableStateListOf<Int>() }
    val currentOnShowing by rememberUpdatedState(onShowing)

    val fadingOut = remember { booleanArrayOf(false) }
    LaunchedEffect(videoUri) {
        val top = layers.lastOrNull()
        if (videoUri == null) {
            // Fade everything out; the layers are dropped once they are invisible.
            fadingOut[0] = true
            layers.toList().forEach { ready.remove(it.id) }
            return@LaunchedEffect
        }
        if (top == null || top.uri != videoUri || fadingOut[0]) {
            // A wallpaper still loading that nobody saw is dropped (quick skipping through songs).
            if (!fadingOut[0]) layers.removeAll { it.id !in ready }
            fadingOut[0] = false
            layers.add(WallpaperLayerEntry(nextId++, videoUri))
        }
    }

    // The newest layer that is ready is the front; everything below it can go once it's opaque.
    val frontReady = layers.lastOrNull { it.id in ready }
    val anythingShowing = frontReady != null && videoUri != null
    LaunchedEffect(anythingShowing) { currentOnShowing(anythingShowing) }
    // No wallpaper at all any more: the backdrop stops mirroring.
    LaunchedEffect(videoUri) {
        if (videoUri == null) {
            delay(700)
            if (fadingOut[0]) layers.clear()
            ready.clear()
            frames.live = false
        }
    }

    Box(modifier) {
        for (layer in layers.toList()) {
            key(layer.id) {
                val isFront = layer === layers.lastOrNull() && videoUri != null
                val isReady = layer.id in ready
                val above = layers.indexOf(layer) < layers.size - 1
                // Fading in: 0 -> 1 once ready. Fading out (no wallpaper): back to 0.
                val fade by animateFloatAsState(
                    targetValue = if (isReady && videoUri != null) 1f else 0f,
                    animationSpec = tween(durationMillis = 650, easing = SOFT_LANDING),
                    label = "wallpaperFade",
                )
                val settle by animateFloatAsState(
                    targetValue = if (isReady) 1f else 0f,
                    animationSpec = tween(durationMillis = 900, easing = SOFT_LANDING),
                    label = "wallpaperSettle",
                )
                // Once a newer layer has fully faded in, this one has done its job.
                val covered = above && layers.any { it.id > layer.id && it.id in ready }
                LaunchedEffect(covered) {
                    if (covered) {
                        delay(750)
                        layers.removeAll { it.id == layer.id }
                        ready.remove(layer.id)
                    }
                }
                // Which layer feeds the blurred mirror: the front one once it is ready, else
                // the one still showing underneath it.
                val feeds = if (frontReady != null) layer.id == frontReady.id else isFront
                WallpaperLayer(
                    videoUri = layer.uri,
                    playing = playing,
                    frames = if (feeds) frames else null,
                    onFailed = {
                        layers.removeAll { it.id == layer.id }
                        ready.remove(layer.id)
                        onFailed(layer.uri)
                    },
                    onFirstFrame = { if (layer.id !in ready) ready.add(layer.id) },
                    fit = fit,
                    onAspect = onAspect,
                    reportAspect = feeds,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            this.alpha = if (above && covered) 1f else fade
                            val scale = 1.05f - 0.05f * settle
                            scaleX = scale
                            scaleY = scale
                        },
                )
            }
        }
    }
}

/** A plain muted, looping video (the visualizer's custom media uses it). */
@OptIn(UnstableApi::class)
@Composable
fun VideoWallpaper(
    videoUri: String,
    opacity: Float,
    onFailed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.alpha(opacity)) {
        WallpaperLayer(
            videoUri = videoUri,
            playing = true,
            frames = null,
            onFailed = onFailed,
            onFirstFrame = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** One wallpaper player: muted, looping, never takes audio focus. Pauses with the music. */
@OptIn(UnstableApi::class)
@Composable
private fun WallpaperLayer(
    videoUri: String,
    playing: Boolean,
    frames: BackdropFrames?,
    onFailed: () -> Unit,
    onFirstFrame: () -> Unit,
    modifier: Modifier = Modifier,
    fit: Boolean = false,
    onAspect: (Float) -> Unit = {},
    reportAspect: Boolean = false,
) {
    val context = LocalContext.current
    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ONE
            trackSelectionParameters = trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                .build()
        }
    }
    val currentOnFailed by rememberUpdatedState(onFailed)
    val currentOnFirstFrame by rememberUpdatedState(onFirstFrame)
    val shouldPlay by rememberUpdatedState(playing)
    var firstFrameShown by remember { mutableStateOf(false) }
    var aspect by remember { mutableStateOf(0f) }
    val currentOnAspect by rememberUpdatedState(onAspect)
    var playerView by remember { mutableStateOf<PlayerView?>(null) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) = currentOnFailed()
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                val w = videoSize.width
                val h = videoSize.height
                if (w > 0 && h > 0) {
                    var shape = w * videoSize.pixelWidthHeightRatio / h
                    if (videoSize.unappliedRotationDegrees == 90 || videoSize.unappliedRotationDegrees == 270) shape = 1f / shape
                    aspect = shape
                }
            }
            override fun onRenderedFirstFrame() {
                firstFrameShown = true
                currentOnFirstFrame()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(aspect, reportAspect) {
        if (reportAspect && aspect > 0f) currentOnAspect(aspect)
    }

    LaunchedEffect(videoUri) {
        player.setMediaItem(MediaItem.fromUri(videoUri))
        val edit = context.getSharedPreferences(WALL_PREFS, 0)
        player.volume = edit.getFloat("vol:$videoUri", 0f)
        player.setPlaybackSpeed(edit.getFloat("speed:$videoUri", 1f))
        player.prepare()
        player.playWhenReady = shouldPlay
    }
    LaunchedEffect(playing) {
        if (playing) player.play() else player.pause()
    }

    // Pause in the background, resume when the app comes back.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (shouldPlay) player.play()
                Lifecycle.Event.ON_STOP -> player.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Feeds the soft "mirror" backdrop: a tiny copy of the current frame, about 12 times a second.
    if (frames != null) {
        LaunchedEffect(frames, playerView, firstFrameShown) {
            val view = playerView ?: return@LaunchedEffect
            if (!firstFrameShown) return@LaunchedEffect
            while (true) {
                delay(80)
                val texture = view.videoSurfaceView as? TextureView ?: continue
                val size = player.videoSize
                if (!texture.isAvailable || size.width <= 0 || size.height <= 0) continue
                // While paused, one copy is enough: the picture isn't changing. (The first
                // copies after a hand-over still run, so the backdrop can blend across.)
                if (!player.isPlaying && frames.live && frames.settled >= SETTLE_FRAMES) continue
                frames.ensureSize(size.width, size.height)
                frames.capture(texture)
                frames.live = true
                frames.tick++
                frames.settled++
            }
        }
        LaunchedEffect(frames, videoUri) { frames.settled = 0 }
    }

    AndroidView(
        factory = { viewContext ->
            (LayoutInflater.from(viewContext).inflate(R.layout.video_wallpaper, null) as PlayerView).also {
                it.player = player
                playerView = it
            }
        },
        modifier = modifier,
        update = { view ->
            view.resizeMode = if (fit) AspectRatioFrameLayout.RESIZE_MODE_FIT else AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        },
    )
}

private const val SETTLE_FRAMES = 12

/**
 * A small, blurred, constantly refreshed copy of the playing video (see
 * [VideoWallpaper]'s `frames`). [VideoBackdrop] draws it scaled up behind Now
 * Playing, which looks like a clean frosted-glass copy of the wallpaper.
 */
class BackdropFrames {
    private var raw: Bitmap = Bitmap.createBitmap(54, 96, Bitmap.Config.ARGB_8888)
    private var pixels = IntArray(54 * 96)
    private var scratch = IntArray(54 * 96)

    private var shown: Bitmap = Bitmap.createBitmap(54, 96, Bitmap.Config.ARGB_8888)
    private var shownPixels = IntArray(54 * 96)
    private var hasShown = false

    /** The blurred picture that gets drawn. */
    var image: ImageBitmap = shown.asImageBitmap()
        private set

    /** Changes with every new frame, so the backdrop redraws. */
    var tick by mutableIntStateOf(0)

    /** True while real video frames are coming in. */
    var live by mutableStateOf(false)

    /** Frames copied since the current wallpaper took over; while it's low, a paused video still feeds the blend. */
    var settled by mutableIntStateOf(0)

    /** Same shape as the video, so nothing is squashed. */
    fun ensureSize(videoWidth: Int, videoHeight: Int) {
        val (w, h) = SoftBlur.smallSize(videoWidth, videoHeight)
        if (raw.width == w && raw.height == h) return
        raw = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        shown = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        image = shown.asImageBitmap()
        pixels = IntArray(w * h)
        scratch = IntArray(w * h)
        shownPixels = IntArray(w * h)
        hasShown = false
    }

    /** Copies the video's current frame, small, then blurs it. */
    fun capture(texture: TextureView) {
        texture.getBitmap(raw)
        val w = raw.width
        val h = raw.height
        raw.getPixels(pixels, 0, w, 0, 0, w, h)
        SoftBlur.blur(pixels, scratch, w, h)
        // Each new frame is mixed into the one on screen instead of replacing it. Within a
        // video that just smooths the flicker; when one wallpaper hands over to another, the
        // backdrop melts from the old colours to the new ones in about half a second.
        if (!hasShown) {
            System.arraycopy(pixels, 0, shownPixels, 0, pixels.size)
            hasShown = true
        } else {
            for (i in pixels.indices) {
                val a = shownPixels[i]
                val b = pixels[i]
                val r = ((a shr 16) and 255) + ((((b shr 16) and 255) - ((a shr 16) and 255)) * MIX shr 8)
                val g = ((a shr 8) and 255) + ((((b shr 8) and 255) - ((a shr 8) and 255)) * MIX shr 8)
                val bl = (a and 255) + (((b and 255) - (a and 255)) * MIX shr 8)
                shownPixels[i] = (0xFF shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or bl.coerceIn(0, 255)
            }
        }
        shown.setPixels(shownPixels, 0, w, 0, 0, w, h)
    }

    /**
     * The video's most characteristic colour right now, read off the small blurred frame (the same
     * hue-bucketed pick the covers use, see Bitmap.themeColor), or null before any frame arrived.
     */
    fun dominantColour(): androidx.compose.ui.graphics.Color? = if (!hasShown) null else try {
        shown.themeColor()
    } catch (_: Exception) {
        null
    }

    private companion object {
        /** How much of each new frame is mixed in, out of 256. */
        const val MIX = 80
    }
}

/** Fills its space with the [BackdropFrames] picture, cropped like a wallpaper, softly scaled up. */
@Composable
fun VideoBackdrop(frames: BackdropFrames, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        @Suppress("UNUSED_VARIABLE")
        val redrawOnNewFrame = frames.tick
        val picture = frames.image
        val scale = max(size.width / picture.width, size.height / picture.height)
        val drawWidth = (picture.width * scale).toInt()
        val drawHeight = (picture.height * scale).toInt()
        drawImage(
            image = picture,
            dstOffset = IntOffset(((size.width - drawWidth) / 2f).toInt(), ((size.height - drawHeight) / 2f).toInt()),
            dstSize = IntSize(drawWidth, drawHeight),
            filterQuality = FilterQuality.Low,
        )
    }
}
