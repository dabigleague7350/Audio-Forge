package com.biasnil.audioforge.ui

import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.biasnil.audioforge.AppContainer
import com.biasnil.audioforge.R
import com.biasnil.audioforge.data.Track
import com.biasnil.audioforge.data.formatTime
import kotlinx.coroutines.delay
import androidx.compose.ui.geometry.Offset

val LocalAppContainer = staticCompositionLocalOf<AppContainer> { error("AppContainer not provided") }

/** "3 tracks" / "1 track". */
@Composable
fun trackCountText(count: Int): String =
    LocalContext.current.resources.getQuantityString(R.plurals.track_count, count, count)

/**
 * What's playing, as a title and a second line. A radio station: the song it
 * announces over the station, or the station over "Live radio".
 */
@Composable
fun nowPlayingText(track: Track, liveTitle: String?): Pair<String, String> {
    val station = track.station
    return when {
        station != null && liveTitle != null -> liveTitle to station.name
        station != null -> station.name to stringResource(R.string.radio_live)
        else -> cleanTrackTitle(track.title, track.trackNumber) to track.artist.ifEmpty { stringResource(R.string.unknown_artist) }
    }
}


private val LEADING_TRACK_NUMBER = Regex("^\\s*(?:\\d{1,3}\\s*[-._):]+\\s*|0\\d\\s+)")

/** A number with only a space after it ("10 Nocturne"), which is not always a track number. */
private val LEADING_BARE_NUMBER = Regex("^\\s*(\\d{1,3})\\s+")

/**
 * A song's name without a track number in front ("01 - Intro", "02. Intro",
 * "03 Intro" -> "Intro"). A bare number ("10 Intro") is only dropped when it is
 * the song's own: [trackNumber] as tagged (disc * 1000 + track), or [albumNumber],
 * its place on the album page. So "99 Luftballons" and "1999" are normally kept,
 * and so is the whole name if nothing would be left.
 */
fun cleanTrackTitle(title: String, trackNumber: Int = 0, albumNumber: Int? = null): String {
    if (!UiPrefs.stripNumbers) return title
    val prefix = LEADING_TRACK_NUMBER.find(title)
        ?: LEADING_BARE_NUMBER.find(title)?.takeIf {
            val number = it.groupValues[1].toInt()
            number > 0 && (number == trackNumber % 1000 || number == albumNumber)
        }
    val cleaned = title.substring(prefix?.value?.length ?: 0).trim()
    return cleaned.ifEmpty { title }
}

/** The see-through fill used for buttons, tiles and chips: a light veil over whatever is behind. */
@Composable
fun glassColor(strength: Float = 0.08f): Color =
    // The see-through fill takes a share of the current colour (the cover's, or the theme's), so tiles, chips and
    // buttons on Home and elsewhere change colour with the song instead of staying a neutral grey.
    androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.primary, 0.5f).copy(alpha = (strength * 1.3f).coerceAtMost(0.5f))

/** "Artist  •  Album", with the desktop's "Unknown Artist" fallback. */
@Composable
fun trackSubtitle(track: Track): String {
    val artist = track.artist.ifEmpty { stringResource(R.string.unknown_artist) }
    return if (track.album.isEmpty()) artist else "$artist  •  ${track.album}"
}

/**
 * One song in a list, like the iOS app's SongRow: cover, title, artist, a
 * lyrics mark if it has a lyrics file, and the length (or [trailing]).
 * Long-press opens the song menu wherever [onLongClick] is given.
 * [containerColor] + [shape] make it part of a grouped card (Up next).
 */
@OptIn(ExperimentalFoundationApi::class) // combinedClickable, on older Compose versions
@Composable
fun TrackRow(
    track: Track,
    isCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    containerColor: Color = Color.Unspecified,
    shape: Shape = RectangleShape,
    showDivider: Boolean = true,
    /** Multi-select: a check circle in front (null = not selecting). */
    selected: Boolean? = null,
    /** Shown under the artist (Duplicates: where the file is). */
    extraLine: String? = null,
    /** Bigger cover and text (album pages). */
    large: Boolean = false,
    /** Album pages: the song's number in front; the playing song shows an equalizer icon instead. */
    number: Int? = null,
    /** The song's place on its album, for spotting that number at the start of its name. */
    albumNumber: Int? = number,
) {
    Column(
        modifier = modifier
            .then(if (containerColor != Color.Unspecified) Modifier.background(containerColor, shape) else Modifier)
            .clip(shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = if (large) 9.dp else 8.dp, bottom = if (large) 9.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The song that is playing gets a little accent bar: quick to spot while scrolling.
            if (isCurrent && selected == null && number == null) {
                Box(
                    Modifier
                        .padding(end = 8.dp)
                        .size(width = 3.dp, height = if (large) 40.dp else 30.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
            if (selected != null) {
                Icon(
                    imageVector = if (selected) AppIcons.CheckCircle else AppIcons.Circle,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(12.dp))
            }
            if (number != null) {
                Box(Modifier.width(34.dp), contentAlignment = Alignment.Center) {
                    if (isCurrent) {
                        CurrentSongBars()
                    } else {
                        Text(
                            text = number.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
            }
            val coverSize = if (large) 62.dp else when (UiPrefs.rowSize) { 1 -> 54.dp; 2 -> 64.dp; else -> 44.dp }
            CoverImage(track, decodeSize = coverSize, modifier = Modifier.size(coverSize))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = cleanTrackTitle(track.title, track.trackNumber, albumNumber),
                    style = when {
                        large -> MaterialTheme.typography.titleMedium
                        UiPrefs.rowSize >= 1 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.bodyLarge
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = track.artist.ifEmpty { stringResource(R.string.unknown_artist) },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (extraLine != null) {
                    Text(
                        text = extraLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (track.sidecarLyricsUri != null) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = AppIcons.Lyrics,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            if (trailing != null) {
                trailing()
            } else if (track.durationMs > 0) {
                Text(
                    text = formatTime(track.durationMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (showDivider) {
            // Starts under the text, like iOS list separators.
            HorizontalDivider(
                modifier = Modifier.padding(start = 72.dp),
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )
        }
    }
}

/** The playing song's mark on an album page: bars that dance while it plays and rest when paused. */
@Composable
private fun CurrentSongBars() {
    val playback = LocalAppContainer.current.playback
    val playing by remember(playback) { playback.state.map { it.isPlaying }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = playback.state.value.isPlaying)
    PlayingBars(MaterialTheme.colorScheme.primary, playing, Modifier.height(18.dp))
}

/** Rounded top on the first row of a grouped card, rounded bottom on the last. */
fun groupedShape(index: Int, count: Int, radius: Dp = 12.dp): Shape = RoundedCornerShape(
    topStart = if (index == 0) radius else 0.dp,
    topEnd = if (index == 0) radius else 0.dp,
    bottomStart = if (index == count - 1) radius else 0.dp,
    bottomEnd = if (index == count - 1) radius else 0.dp,
)

/** A tab's large title (iOS navigation title), with an optional back arrow and actions. */
@Composable
fun TabHeader(
    title: String,
    onBack: (() -> Unit)? = null,
    /** Shown before the title (Settings' gear). */
    icon: ImageVector? = null,
    /** Puts the title in the middle of the bar (Home); the actions stay at the right edge. */
    centerTitle: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
) {
    if (centerTitle) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 4.dp)
                .heightIn(min = 48.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                    Icon(AppIcons.Back, contentDescription = stringResource(R.string.back))
                }
            }
            // The page's name in a glass pill that takes the accent colour, with a bright tick in
            // front of it and a hairline of the accent around it: every page wears the same crown.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(horizontal = 78.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.34f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                            )
                        )
                    )
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.22f))
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f), RoundedCornerShape(50))
                    .padding(start = 10.dp, end = 18.dp, top = 2.dp, bottom = 2.dp),
            ) {
                // Round 9: a page with no icon used to open with a bare 3dp bar of accent colour, which
                // read as a stray dot next to the title. The pill's own gradient and hairline already
                // say "this is a header", so it is gone.
                Icon(
                    icon ?: AppIcons.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 8.dp).size(24.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
            }
            Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) { actions() }
        }
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (onBack != null) 4.dp else 16.dp, end = 4.dp, top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(AppIcons.Back, contentDescription = stringResource(R.string.back))
            }
        }
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(start = if (onBack != null) 4.dp else 0.dp, end = 10.dp)
                    .size(30.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        actions()
    }
}

/** A grey section title above a grouped card ("History", "Now Playing"...). */
@Composable
fun GroupedHeader(text: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 32.dp, end = 20.dp, top = 20.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        action()
    }
}

/**
 * The A-Z strip down the side of the Songs list (the iOS AlphabetIndex):
 * tap or drag along it to jump.
 */
@Composable
fun AlphabetIndex(letters: List<String>, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val rowHeight = 22.dp
    val rowPx = with(LocalDensity.current) { rowHeight.toPx() }
    val padPx = with(LocalDensity.current) { 4.dp.toPx() }
    var lastLetter by remember { mutableStateOf<String?>(null) }
    // Invisible until it is held, then fades in; the strip stays touchable either way.
    var held by remember { mutableStateOf(false) }
    val shown by androidx.compose.animation.core.animateFloatAsState(if (held) 1f else 0f, label = "indexAlpha")
    fun pick(y: Float) {
        if (letters.isEmpty()) return
        val letter = letters[((y - padPx) / rowPx).toInt().coerceIn(0, letters.lastIndex)]
        if (letter != lastLetter) {
            lastLetter = letter
            onSelect(letter)
        }
    }
    Column(
        modifier = modifier
            .graphicsLayer { alpha = shown }
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
            .padding(vertical = 4.dp)
            .pointerInput(letters) {
                detectVerticalDragGestures(
                    onDragStart = { held = true; pick(it.y) },
                    onDragEnd = { lastLetter = null; held = false },
                    onDragCancel = { lastLetter = null; held = false },
                    onVerticalDrag = { change, _ -> pick(change.position.y) },
                )
            }
            .pointerInput(letters) {
                detectTapGestures(onPress = { held = true; tryAwaitRelease(); held = false }) { pick(it.y); lastLetter = null }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        letters.forEach { letter ->
            Box(Modifier.size(width = 28.dp, height = rowHeight), contentAlignment = Alignment.Center) {
                Text(
                    text = letter,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** Cover art decoded at [decodeSize]; a music-note placeholder while loading or if there's none. */
@Composable
fun CoverImage(
    track: Track,
    decodeSize: Dp,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 6.dp,
) {
    val bitmap by rememberCoverArt(track, decodeSize)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap?.let { remember(it) { it.asImageBitmap() } }
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop, // fill and crop, like the desktop's ScaledCoverArt()
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = AppIcons.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxSize(0.4f),
            )
        }
    }
}

@Composable
fun rememberCoverArt(track: Track, decodeSize: Dp): State<Bitmap?> {
    val loader = LocalAppContainer.current.coverArt
    val sizePx = with(LocalDensity.current) { decodeSize.roundToPx() }
    val version by loader.version.collectAsStateWithLifecycle() // reload after a cover change
    return produceState(initialValue = loader.cached(track, sizePx), track.uri, sizePx, version) {
        value = loader.load(track, sizePx)
    }
}

/** The player's position, re-read 4x a second while the app is visible. */
@Composable
fun rememberPlaybackPositionMs(): State<Long> {
    val playback = LocalAppContainer.current.playback
    val lifecycleOwner = LocalLifecycleOwner.current
    return produceState(initialValue = playback.positionMs(), playback, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = playback.positionMs()
                delay(250)
            }
        }
    }
}

/**
 * The cover's most characteristic colour (saturated pixels count more),
 * toned to work as a tint on light and dark backgrounds -- the iOS app's
 * ImageTools.themeColor().
 */
fun Bitmap.themeColor(): Color? {
    val size = 32
    val small = Bitmap.createScaledBitmap(this, size, size, true)
    val pixels = IntArray(size * size)
    small.getPixels(pixels, 0, size, 0, 0, size, size)
    // Colours are grouped by hue (12 groups of 30 degrees) and the group covering most of the picture wins,
    // so a cover that is half red and half blue gives red or blue, not the muddy purple an average would.
    // The outer ring is the cover's background and counts three times, so a pink sleeve stays pink
    // even when the artwork on it has stronger reds.
    val buckets = 12
    val weight = DoubleArray(buckets)
    val hueX = DoubleArray(buckets)
    val hueY = DoubleArray(buckets)
    val satSum = DoubleArray(buckets)
    val valSum = DoubleArray(buckets)
    val hsv = FloatArray(3)
    var colourful = 0.0
    for ((index, pixel) in pixels.withIndex()) {
        android.graphics.Color.colorToHSV(pixel, hsv)
        val s = hsv[1].toDouble()
        val v = hsv[2].toDouble()
        // Near-black and near-grey pixels have no hue worth following.
        if (v < 0.15 || s < 0.18) continue
        val x = index % size
        val y = index / size
        val onEdge = x < 3 || y < 3 || x >= size - 3 || y >= size - 3
        // Saturation is not squared: that let small, vivid details outvote a large pastel background.
        val w = s * v * (if (onEdge) 3.0 else 1.0)
        val radians = Math.toRadians(hsv[0].toDouble())
        val bucket = ((hsv[0] / 30f).toInt()).coerceIn(0, buckets - 1)
        weight[bucket] += w
        hueX[bucket] += kotlin.math.cos(radians) * w
        hueY[bucket] += kotlin.math.sin(radians) * w
        satSum[bucket] += s * w
        valSum[bucket] += v * w
        colourful += s * v
    }
    // A black and white (or very faint) cover has nothing to follow: the app keeps its own accent.
    if (colourful / pixels.size < 0.03) return null
    var best = 0
    var bestScore = -1.0
    for (b in 0 until buckets) {
        val score = weight[b] + 0.5 * (weight[(b + buckets - 1) % buckets] + weight[(b + 1) % buckets])
        if (score > bestScore) {
            bestScore = score
            best = b
        }
    }
    if (weight[best] <= 0.0) return null
    var hue = Math.toDegrees(kotlin.math.atan2(hueY[best], hueX[best])).toFloat()
    if (hue < 0f) hue += 360f
    val sat = (satSum[best] / weight[best]).toFloat().coerceIn(0.45f, 0.85f)
    val value = (valSum[best] / weight[best]).toFloat().coerceIn(0.62f, 0.95f)
    return Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)))
}

/** Averages a 24x24 downscale, darkened so white text stays readable -- the desktop's AverageColor(). */
fun Bitmap.averageColor(): Color {
    val size = 24
    val small = Bitmap.createScaledBitmap(this, size, size, false)
    val pixels = IntArray(size * size)
    small.getPixels(pixels, 0, size, 0, 0, size, size)
    var red = 0L
    var green = 0L
    var blue = 0L
    for (pixel in pixels) {
        red += (pixel shr 16) and 0xFF
        green += (pixel shr 8) and 0xFF
        blue += pixel and 0xFF
    }
    val count = pixels.size
    return Color(
        red = (red / count * 0.55).toInt(),
        green = (green / count * 0.55).toInt(),
        blue = (blue / count * 0.55).toInt(),
    )
}

/**
 * Shown instead of an empty list: scanning, missing permission, or no music
 * found -- each with the one action that fixes it.
 */
@Composable
fun LibraryEmptyState(onRequestAudioPermission: () -> Unit, modifier: Modifier = Modifier) {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val hasPermission by container.library.hasAudioPermission.collectAsStateWithLifecycle()
    val scanning by container.library.scanning.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when {
            scanning -> {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                CenteredText(stringResource(R.string.library_scanning))
            }
            settings.includePhoneLibrary && !hasPermission -> {
                CenteredText(stringResource(R.string.library_needs_permission))
                Spacer(Modifier.height(16.dp))
                Button(onClick = onRequestAudioPermission) { Text(stringResource(R.string.allow_access)) }
            }
            else -> {
                CenteredText(stringResource(R.string.library_empty))
                Spacer(Modifier.height(16.dp))
                OutlinedButton(onClick = container.library::refresh) { Text(stringResource(R.string.refresh_library)) }
            }
        }
    }
}

@Composable
fun CenteredText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, info: String? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // A short accent tick in front of every section title: the same mark on Home, Songs, Artists,
        // Genres, Playlists and Settings, so the pages read as one app.
        Box(
            Modifier
                .padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
                .size(width = 3.dp, height = 15.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.primary),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.3.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
            modifier = Modifier.padding(end = if (info != null) 0.dp else 16.dp, top = 12.dp, bottom = 12.dp),
        )
        if (info != null) InfoButton(info, title = text)
    }
}

/**
 * The banner at the top of a library page: the page's name, a line about what is in it, its icon in
 * a glass medallion and two bubbles drifting behind, all on a card of the accent colour. It gives
 * every list a head of its own instead of starting straight into rows.
 */
@Composable
fun PageHero(title: String, subtitle: String, icon: ImageVector, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurface
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(
                androidx.compose.ui.graphics.Brush.horizontalGradient(
                    listOf(accent.copy(alpha = 0.55f), accent.copy(alpha = 0.18f), accent.copy(alpha = 0.05f)),
                )
            )
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.30f))
            .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(26.dp))
            .height(96.dp),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(Color.White.copy(alpha = 0.10f), radius = h * 0.62f, center = Offset(w * 0.90f, h * 0.10f))
            drawCircle(Color.White.copy(alpha = 0.07f), radius = h * 0.34f, center = Offset(w * 0.72f, h * 0.98f))
            drawCircle(accent.copy(alpha = 0.30f), radius = h * 0.26f, center = Offset(w * 0.83f, h * 0.76f))
        }
        Row(
            Modifier
                .fillMaxSize()
                .padding(start = 18.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                NoDescription(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ink.copy(alpha = 0.72f),
                    maxLines = 2,
                )
            }
            Box(
                Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
            }
        }
    }
}

/**
 * A small (i) next to a setting: tapping it shows the longer explanation
 * ([text], under [title]) in a box, so the screen itself stays short.
 */
@Composable
fun InfoButton(text: String, title: String? = null, modifier: Modifier = Modifier) {
    if (true) return
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }, modifier = modifier.size(40.dp)) {
        Icon(
            AppIcons.Info,
            contentDescription = stringResource(R.string.info_about),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = title?.let { { Text(it) } },
            text = { Text(text, modifier = Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.info_got_it)) } },
        )
    }
}

/**
 * Spotify-style Play / Shuffle under a cover: a round shuffle button and one big round Play button.
 * The colours are set here instead of coming from the tonal-button defaults, which kept the
 * default blue family and did not match the cover's colour (a dull, wrong-coloured shuffle icon).
 */
@Composable
fun PlayShuffleButtons(
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onQueue: (() -> Unit)? = null,
    loved: Boolean = false,
    onLove: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val veil = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(
        containerColor = colors.onSurface.copy(alpha = 0.08f),
        contentColor = colors.onSurface,
    )
    // With the outer buttons the row can hold five, so it shares out the width instead of using fixed gaps.
    val spread = onLove != null || onAddToPlaylist != null
    Row(
        modifier = if (spread) Modifier.widthIn(max = 420.dp).fillMaxWidth() else Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (spread) Arrangement.SpaceEvenly else Arrangement.Center,
    ) {
        if (onLove != null) {
            androidx.compose.material3.FilledIconButton(onClick = onLove, modifier = Modifier.size(48.dp), colors = veil) {
                Icon(
                    if (loved) AppIcons.Heart else AppIcons.HeartOutline,
                    contentDescription = stringResource(if (loved) R.string.unlove else R.string.love),
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        androidx.compose.material3.FilledIconButton(onClick = onShuffle, modifier = Modifier.size(56.dp), colors = veil) {
            Icon(AppIcons.Shuffle, contentDescription = stringResource(R.string.shuffle), modifier = Modifier.size(28.dp))
        }
        if (!spread) Spacer(Modifier.width(24.dp))
        // Play: no fill, a ring in the accent colour.
        androidx.compose.material3.FilledIconButton(
            onClick = onPlay,
            modifier = Modifier
                .size(76.dp)
                .border(2.5.dp, colors.primary, CircleShape),
            colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(
                containerColor = Color.Transparent,
                contentColor = colors.primary,
            ),
        ) {
            Icon(AppIcons.Play, contentDescription = stringResource(R.string.play), modifier = Modifier.size(40.dp))
        }
        if (onQueue != null) {
            if (!spread) Spacer(Modifier.width(24.dp))
            androidx.compose.material3.FilledIconButton(onClick = onQueue, modifier = Modifier.size(56.dp), colors = veil) {
                Icon(AppIcons.QueueMusic, contentDescription = stringResource(R.string.queue_add), modifier = Modifier.size(28.dp))
            }
        }
        if (onAddToPlaylist != null) {
            androidx.compose.material3.FilledIconButton(onClick = onAddToPlaylist, modifier = Modifier.size(48.dp), colors = veil) {
                Icon(AppIcons.PlaylistAdd, contentDescription = stringResource(R.string.playlist_add_to_title), modifier = Modifier.size(24.dp))
            }
        }
    }
}

/**
 * [compute] on a background thread each time [keys] change -- after
 * [debounceMs], to let typing pause -- so sorting or searching thousands of
 * songs never holds up the screen. The previous result stays shown in the
 * meantime; null until the first one is ready.
 */
@Composable
fun <T : Any> rememberInBackground(vararg keys: Any?, debounceMs: Long = 0, compute: () -> T): T? {
    val result = remember { mutableStateOf<T?>(null) }
    val latest = rememberUpdatedState(compute)
    LaunchedEffect(*keys) {
        if (debounceMs > 0 && result.value != null) delay(debounceMs)
        result.value = withContext(Dispatchers.Default) { latest.value() }
    }
    return result.value
}
