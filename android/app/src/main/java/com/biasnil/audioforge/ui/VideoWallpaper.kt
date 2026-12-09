package com.biasnil.audioforge.ui

import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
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
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.biasnil.audioforge.R
import kotlinx.coroutines.delay
import kotlin.math.max

/**
 * A muted, looping video filling the space behind Now Playing (the
 * desktop's live wallpaper). Its own small player -- separate from the
 * music, never takes audio focus, doesn't even decode the video's sound --
 * and it pauses while the app is in the background, like the desktop
 * pausing on minimize. [onFailed] is called if the video can't play
 * (deleted, unsupported), so the screen can fall back to its cover-tinted
 * background.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoWallpaper(
    videoUri: String,
    opacity: Float,
    onFailed: () -> Unit,
    modifier: Modifier = Modifier,
    frames: BackdropFrames? = null,
    playing: Boolean = true,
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
    val wantPlaying by rememberUpdatedState(playing)
    var firstFrameShown by remember(videoUri) { mutableStateOf(false) }
    var playerView by remember { mutableStateOf<PlayerView?>(null) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) = currentOnFailed()
            override fun onRenderedFirstFrame() {
                firstFrameShown = true
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(videoUri) {
        player.setMediaItem(MediaItem.fromUri(videoUri))
        player.prepare()
        if (wantPlaying) player.play()
    }

    // The wallpaper freezes when the song is paused and moves again when it resumes.
    LaunchedEffect(playing) {
        if (playing) player.play() else player.pause()
    }

    // Pause in the background, resume when the app comes back.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (wantPlaying) player.play()
                Lifecycle.Event.ON_STOP -> player.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Feeds the soft "mirror" backdrop: a tiny copy of the current frame, about 12 times a
    // second. Copying a few thousand pixels is cheap; blurring the whole screen is not,
    // and Compose's blur only exists on Android 12+ anyway.
    if (frames != null) {
        LaunchedEffect(frames, playerView, firstFrameShown) {
            val view = playerView ?: return@LaunchedEffect
            if (!firstFrameShown) return@LaunchedEffect
            val token = Any()
            frames.owner = token
            try {
                while (true) {
                    delay(110)
                    val texture = view.videoSurfaceView as? TextureView ?: continue
                    val size = player.videoSize
                    if (!texture.isAvailable || !player.isPlaying || size.width <= 0 || size.height <= 0) continue
                    frames.ensureSize(size.width, size.height)
                    texture.getBitmap(frames.bitmap)
                    frames.live = true
                    frames.tick++
                }
            } finally {
                if (frames.owner === token) frames.live = false
            }
        }
    }

    AndroidView(
        factory = { viewContext ->
            (LayoutInflater.from(viewContext).inflate(R.layout.video_wallpaper, null) as PlayerView).also {
                it.player = player
                playerView = it
            }
        },
        modifier = modifier.alpha(opacity),
    )
}

/**
 * A tiny, constantly refreshed copy of the playing video (see [VideoWallpaper]'s
 * `frames`). [VideoBackdrop] draws it blown up behind Now Playing, which looks like
 * a blurred copy of the wallpaper.
 */
class BackdropFrames {
    var bitmap: Bitmap = Bitmap.createBitmap(32, 56, Bitmap.Config.ARGB_8888)
        private set
    var image: ImageBitmap = bitmap.asImageBitmap()
        private set

    /** Changes with every new frame, so the backdrop redraws. */
    var tick by mutableIntStateOf(0)

    /** True while real video frames are coming in. */
    var live by mutableStateOf(false)

    /** Which video player is feeding this right now. */
    var owner: Any? = null

    /** Same shape as the video (longest side 56 px) so nothing is squashed. */
    fun ensureSize(videoWidth: Int, videoHeight: Int) {
        val longest = 56
        val w = if (videoWidth >= videoHeight) longest else max(1, longest * videoWidth / videoHeight)
        val h = if (videoHeight >= videoWidth) longest else max(1, longest * videoHeight / videoWidth)
        if (bitmap.width == w && bitmap.height == h) return
        bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        image = bitmap.asImageBitmap()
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
            filterQuality = FilterQuality.Medium,
        )
    }
}
