package com.biasnil.audioforge.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.biasnil.audioforge.R

/**
 * The Win7-style icon pack. Every [AppIcons] vector has a matching coloured bitmap
 * (real Windows 7 icons where one fits, glossy "Aero" renders of the old glyphs otherwise).
 * These `Icon` overloads live in the same package as the screens, so every existing
 * `Icon(AppIcons.X, ...)` call picks the new artwork up without being touched.
 */
private val packed: Map<String, Int> = mapOf(
        "Play" to R.drawable.w7_play,
        "Pause" to R.drawable.w7_pause,
        "SkipNext" to R.drawable.w7_skip_next,
        "SkipPrevious" to R.drawable.w7_skip_previous,
        "Shuffle" to R.drawable.w7_shuffle,
        "Repeat" to R.drawable.w7_repeat,
        "RepeatOne" to R.drawable.w7_repeat_one,
        "Back" to R.drawable.w7_back,
        "Close" to R.drawable.w7_close,
        "Add" to R.drawable.w7_add,
        "Book" to R.drawable.w7_book,
        "Bookmark" to R.drawable.w7_bookmark,
        "Check" to R.drawable.w7_check,
        "Language" to R.drawable.w7_language,
        "Palette" to R.drawable.w7_palette,
        "Info" to R.drawable.w7_info,
        "LibraryMusic" to R.drawable.w7_library_music,
        "Tab" to R.drawable.w7_tab,
        "SurroundSound" to R.drawable.w7_surround_sound,
        "QueueMusic" to R.drawable.w7_queue_music,
        "MoreVert" to R.drawable.w7_more_vert,
        "DragHandle" to R.drawable.w7_drag_handle,
        "Album" to R.drawable.w7_album,
        "Mic" to R.drawable.w7_mic,
        "Genre" to R.drawable.w7_genre,
        "Home" to R.drawable.w7_home,
        "MoreHoriz" to R.drawable.w7_more_horiz,
        "Folder" to R.drawable.w7_folder,
        "Equalizer" to R.drawable.w7_equalizer,
        "Movie" to R.drawable.w7_movie,
        "Settings" to R.drawable.w7_settings,
        "Heart" to R.drawable.w7_heart,
        "HeartOutline" to R.drawable.w7_heart_outline,
        "ListBullet" to R.drawable.w7_list_bullet,
        "Lyrics" to R.drawable.w7_lyrics,
        "Waveform" to R.drawable.w7_waveform,
        "Moon" to R.drawable.w7_moon,
        "FastForward" to R.drawable.w7_fast_forward,
        "FastRewind" to R.drawable.w7_fast_rewind,
        "Replay" to R.drawable.w7_replay,
        "Forward" to R.drawable.w7_forward,
        "Speaker" to R.drawable.w7_speaker,
        "Sort" to R.drawable.w7_sort,
        "CheckCircle" to R.drawable.w7_check_circle,
        "Circle" to R.drawable.w7_circle,
        "Flame" to R.drawable.w7_flame,
        "History" to R.drawable.w7_history,
        "AddCircle" to R.drawable.w7_add_circle,
        "Sparkle" to R.drawable.w7_sparkle,
        "Tune" to R.drawable.w7_tune,
        "Fullscreen" to R.drawable.w7_fullscreen,
        "ChevronRight" to R.drawable.w7_chevron_right,
        "ChevronLeft" to R.drawable.w7_chevron_left,
        "Search" to R.drawable.w7_search,
        "Refresh" to R.drawable.w7_refresh,
        "Download" to R.drawable.w7_download,
        "Radio" to R.drawable.w7_radio,
        "Share" to R.drawable.w7_share,
        "MusicNote" to R.drawable.w7_music_note,
        "Podcast" to R.drawable.w7_podcast,
        "Feedback" to R.drawable.w7_feedback,
        "Code" to R.drawable.w7_code,
        "Description" to R.drawable.w7_description,
        "PanTool" to R.drawable.w7_pan_tool,
        "Cut" to R.drawable.w7_cut,
        "Trim" to R.drawable.w7_trim,
        "Undo" to R.drawable.w7_undo,
        "Redo" to R.drawable.w7_redo,
        "ZoomIn" to R.drawable.w7_zoom_in,
        "ZoomOut" to R.drawable.w7_zoom_out,
        "GridLarge" to R.drawable.w7_grid_large,
        "GridSmall" to R.drawable.w7_grid_small,
        "ViewList" to R.drawable.w7_view_list,
        "TrendingUp" to R.drawable.w7_trending_up,
        "Bell" to R.drawable.w7_bell,
        "BellOutline" to R.drawable.w7_bell_outline,
        "OpenInNew" to R.drawable.w7_open_in_new,
        "Swap" to R.drawable.w7_swap,
    )

@Composable
fun Icon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    val res = packed[imageVector.name]
    if (res != null) {
        // The artwork is already coloured; the tint only contributes its transparency, so
        // disabled or dimmed icons still look disabled or dimmed.
        Image(
            painter = painterResource(res),
            contentDescription = contentDescription,
            modifier = modifier.size(24.dp).alpha(if (tint.alpha < 1f) tint.alpha else 1f),
        )
    } else {
        androidx.compose.material3.Icon(imageVector, contentDescription, modifier, tint)
    }
}

@Composable
fun Icon(
    painter: Painter,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) = androidx.compose.material3.Icon(painter, contentDescription, modifier, tint)

@Composable
fun Icon(
    bitmap: ImageBitmap,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) = androidx.compose.material3.Icon(bitmap, contentDescription, modifier, tint)
