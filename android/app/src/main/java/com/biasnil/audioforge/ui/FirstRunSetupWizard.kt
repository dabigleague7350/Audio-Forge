package com.biasnil.audioforge.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biasnil.audioforge.AppLanguage
import com.biasnil.audioforge.data.AppSettings
import com.biasnil.audioforge.data.Appearance
import com.biasnil.audioforge.data.ColourStyle

/** One setup row. [read] gives the current choice (-1 for none), [write] applies a new one. */
private class Opt(
    val title: String,
    val choices: List<String>,
    val read: AppSettings.() -> Int,
    val write: AppSettings.(Int) -> AppSettings,
)

private val SWITCH = listOf("Off", "On")

@Composable
private fun setupLabel(value: String): String = when (value) {
    "Language" -> stringResource(R.string.setup_language)
    "Ready" -> stringResource(R.string.setup_ready)
    "System default" -> stringResource(R.string.setup_system_default)
    "Your look" -> stringResource(R.string.setup_your_look)
    "Layout" -> stringResource(R.string.setup_layout)
    "Sound" -> stringResource(R.string.setup_sound)
    "Library and games" -> stringResource(R.string.setup_library_games)
    "Theme pack" -> stringResource(R.string.setup_theme_pack)
    "Look" -> stringResource(R.string.setup_look)
    "Day or night" -> stringResource(R.string.setup_day_night)
    "Colour" -> stringResource(R.string.setup_colour)
    "Accent" -> stringResource(R.string.setup_accent)
    "Pure black dark mode" -> stringResource(R.string.setup_pure_black)
    "Follow cover colours" -> stringResource(R.string.setup_follow_cover)
    "Colourful background" -> stringResource(R.string.setup_colourful_background)
    "Background bubbles" -> stringResource(R.string.setup_background_bubbles)
    "Ray tracing" -> stringResource(R.string.setup_ray_tracing)
    "Ray quality" -> stringResource(R.string.setup_ray_quality)
    "Light strength" -> stringResource(R.string.setup_light_strength)
    "Song rows" -> stringResource(R.string.setup_song_rows)
    "Track numbers" -> stringResource(R.string.setup_track_numbers)
    "Mirror the layout" -> stringResource(R.string.setup_mirror_layout)
    "Waveform seek bar" -> stringResource(R.string.setup_waveform_seek)
    "Video wallpapers" -> stringResource(R.string.setup_video_wallpapers)
    "Genre chips on Home" -> stringResource(R.string.setup_genre_chips)
    "Game card on Home" -> stringResource(R.string.setup_game_card)
    "Clear mode button" -> stringResource(R.string.setup_clear_mode_button)
    "Lyrics in Clear mode" -> stringResource(R.string.setup_lyrics_clear)
    "Live wallpaper in Clear mode" -> stringResource(R.string.setup_live_wallpaper_clear)
    "Crossfade" -> stringResource(R.string.setup_crossfade)
    "Crossfade length" -> stringResource(R.string.setup_crossfade_length)
    "Auto DJ" -> stringResource(R.string.setup_auto_dj)
    "ReplayGain" -> stringResource(R.string.setup_replaygain)
    "Skip silence in songs" -> stringResource(R.string.setup_skip_silence_songs)
    "Skip silence in podcasts" -> stringResource(R.string.setup_skip_silence_podcasts)
    "Loudness boost" -> stringResource(R.string.setup_loudness_boost)
    "Limiter" -> stringResource(R.string.setup_limiter)
    "Mono audio" -> stringResource(R.string.setup_mono_audio)
    "Slowed + reverb below 1x" -> stringResource(R.string.setup_slowed_reverb)
    "Interface sounds" -> stringResource(R.string.setup_interface_sounds)
    "Mute them while music plays" -> stringResource(R.string.setup_mute_ui_music)
    "Music on this device" -> stringResource(R.string.setup_device_music)
    "Game difficulty" -> stringResource(R.string.setup_game_difficulty)
    "Notes follow" -> stringResource(R.string.setup_notes_follow)
    "Hit labels" -> stringResource(R.string.setup_hit_labels)
    "Off" -> stringResource(R.string.setup_off)
    "On" -> stringResource(R.string.setup_on)
    "System" -> stringResource(R.string.setup_system)
    "Light" -> stringResource(R.string.setup_light)
    "Dark" -> stringResource(R.string.setup_dark)
    "App blue" -> stringResource(R.string.setup_app_blue)
    "Material You" -> stringResource(R.string.setup_material_you)
    "Custom" -> stringResource(R.string.setup_custom)
    "Teal" -> stringResource(R.string.setup_teal)
    "Blue" -> stringResource(R.string.setup_blue)
    "Purple" -> stringResource(R.string.setup_purple)
    "Pink" -> stringResource(R.string.setup_pink)
    "Orange" -> stringResource(R.string.setup_orange)
    "Green" -> stringResource(R.string.setup_green)
    "Calm" -> stringResource(R.string.setup_calm)
    "Classic" -> stringResource(R.string.setup_classic)
    "Low" -> stringResource(R.string.setup_low)
    "Medium" -> stringResource(R.string.setup_medium)
    "High" -> stringResource(R.string.setup_high)
    "Ultra" -> stringResource(R.string.setup_ultra)
    "Compact" -> stringResource(R.string.setup_compact)
    "Comfortable" -> stringResource(R.string.setup_comfortable)
    "Large" -> stringResource(R.string.setup_large)
    else -> value
}

private fun flag(title: String, read: AppSettings.() -> Boolean, write: AppSettings.(Boolean) -> AppSettings) =
    Opt(title, SWITCH, { if (read()) 1 else 0 }) { write(it == 1) }

private val ACCENTS = listOf(0xFF2FD3E6, 0xFF3AA0FF, 0xFFB07CFF, 0xFFE8368F, 0xFFFF9A3D, 0xFF8DE04B).map { it.toInt() }
private val LOOKS = listOf("Classic" to (0 to 0)) + THEME_PACKS.map { it.name to (it.look to it.extraLook) }
private val FADES = listOf(3, 5, 8, 12)
private val LIGHT = listOf(30, 60, 90)
private val MIRROR = flag("Mirror the layout", { mirrorLayout }) { copy(mirrorLayout = it) }

private val PAGES: List<Pair<String, List<Opt>>> = listOf(
    "Your look" to listOf(
        Opt("Theme pack", THEME_PACKS.map { it.name }, { -1 }) {
            val p = THEME_PACKS[it]
            copy(
                colourStyle = ColourStyle.Custom, accentColor = p.accent, pureBlack = p.pureBlack,
                frutigerAero = p.look == 1, aquaLook = p.look == 2, ecoLook = p.look == 3, extraLook = p.extraLook,
            )
        },
        Opt("Look", LOOKS.map { it.first }, {
            val look = if (ecoLook) 3 else if (aquaLook) 2 else if (frutigerAero) 1 else 0
            LOOKS.indexOfFirst { it.second.first == look && (look != 1 || it.second.second == extraLook) }
        }) {
            val (look, extra) = LOOKS[it].second
            copy(frutigerAero = look == 1, aquaLook = look == 2, ecoLook = look == 3, extraLook = extra)
        },
        Opt("Day or night", listOf("System", "Light", "Dark"), { appearance.ordinal }) { copy(appearance = Appearance.entries[it]) },
        Opt("Colour", listOf("App blue", "Material You", "Custom"), { colourStyle.ordinal }) { copy(colourStyle = ColourStyle.entries[it]) },
        Opt("Accent", listOf("Teal", "Blue", "Purple", "Pink", "Orange", "Green"),
            { if (colourStyle == ColourStyle.Custom) ACCENTS.indexOf(accentColor) else -1 },
        ) { copy(colourStyle = ColourStyle.Custom, accentColor = ACCENTS[it]) },
        flag("Pure black dark mode", { pureBlack }) { copy(pureBlack = it) },
        flag("Follow cover colours", { coverColours }) { copy(coverColours = it) },
        flag("Colourful background", { colourfulBackground }) { copy(colourfulBackground = it) },
        Opt("Background bubbles", listOf("Off", "Calm", "Classic"), { bubbleLook }) { copy(bubbleLook = it) },
        flag("Ray tracing", { neoLight }) { copy(neoLight = it) },
        Opt("Ray quality", listOf("Low", "Medium", "High", "Ultra"), { rayQuality }) { copy(rayQuality = it) },
        Opt("Light strength", LIGHT.map { "$it%" }, { LIGHT.indexOf(neoLightPercent) }) { copy(neoLightPercent = LIGHT[it]) },
    ),
    "Layout" to listOf(
        Opt("Song rows", listOf("Compact", "Comfortable", "Large"), { rowSize }) { copy(rowSize = it) },
        flag("Track numbers", { showTrackNumbers }) { copy(showTrackNumbers = it) },
        MIRROR,
        flag("Waveform seek bar", { waveformSeekBar }) { copy(waveformSeekBar = it) },
        flag("Video wallpapers", { videoWallpaperEnabled }) { copy(videoWallpaperEnabled = it) },
        flag("Genre chips on Home", { homeBrowseChips }) { copy(homeBrowseChips = it) },
        flag("Game card on Home", { homeBeatCard }) { copy(homeBeatCard = it) },
        flag("Clear mode button", { cleanScreenButton }) { copy(cleanScreenButton = it) },
        flag("Lyrics in Clear mode", { cleanLyrics }) { copy(cleanLyrics = it) },
        flag("Live wallpaper in Clear mode", { clearLiveWallpaper }) { copy(clearLiveWallpaper = it) },
    ),
    "Sound" to listOf(
        flag("Crossfade", { crossfadeEnabled }) { copy(crossfadeEnabled = it) },
        Opt("Crossfade length", FADES.map { "$it s" }, { FADES.indexOf(crossfadeSeconds) }) { copy(crossfadeSeconds = FADES[it]) },
        flag("Auto DJ", { autoDj }) { copy(autoDj = it) },
        flag("ReplayGain", { replayGainEnabled }) { copy(replayGainEnabled = it) },
        flag("Skip silence in songs", { skipSilenceSongs }) { copy(skipSilenceSongs = it) },
        flag("Skip silence in podcasts", { skipSilencePodcasts }) { copy(skipSilencePodcasts = it) },
        flag("Loudness boost", { loudnessEnabled }) { copy(loudnessEnabled = it) },
        flag("Limiter", { limiterEnabled }) { copy(limiterEnabled = it) },
        flag("Mono audio", { monoAudio }) { copy(monoAudio = it) },
        flag("Slowed + reverb below 1x", { slowedReverb }) { copy(slowedReverb = it) },
        flag("Interface sounds", { uiSounds }) { copy(uiSounds = it) },
        flag("Mute them while music plays", { uiSoundsMuteWhilePlaying }) { copy(uiSoundsMuteWhilePlaying = it) },
    ),
    "Library and games" to listOf(
        flag("Music on this device", { includePhoneLibrary }) { copy(includePhoneLibrary = it) },
        Opt("Game difficulty", listOf("Easy", "Normal", "Hard", "Extreme"), { beatDifficulty }) { copy(beatDifficulty = it) },
        Opt("Notes follow", listOf("Melody", "Rhythm", "Mix", "Everything"), { beatTuneFocus }) { copy(beatTuneFocus = it) },
        flag("Hit labels", { beatShowJudgement }) { copy(beatShowJudgement = it) },
    ),
)

/** First-run setup. Only the rows a person touches are written, so a replay keeps everything else. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FirstRunSetupWizard(
    initialLanguage: String?,
    initial: AppSettings,
    onComplete: (String?, (AppSettings) -> AppSettings) -> Unit,
) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    var language by rememberSaveable { mutableStateOf(initialLanguage ?: "system") }
    var picks by rememberSaveable { mutableStateOf(listOf<Pair<Int, Int>>()) }
    val all = remember { PAGES.flatMap { it.second } }
    fun withPicks(base: AppSettings) = picks.fold(base) { s, (o, i) -> all[o].write(s, i) }
    val draft = withPicks(initial)
    val last = PAGES.size + 1
    val accent = Color(0xFF63D9D3)
    val gap = Arrangement.spacedBy(8.dp)
    BackHandler(page > 0) { page-- }

    Column(
        Modifier.fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFF061A30), Color(0xFF123D60), Color(0xFF12606B))))
            .statusBarsPadding().navigationBarsPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val title = when (page) { 0 -> stringResource(R.string.setup_language); last -> stringResource(R.string.setup_ready); else -> setupLabel(PAGES[page - 1].first) }
        Text(title, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
        LinearProgressIndicator(
            progress = { (page + 1f) / (last + 1) },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
            color = accent, trackColor = Color.White.copy(alpha = 0.16f),
        )
        val scroll = rememberScrollState()
        LaunchedEffect(page) { scroll.scrollTo(0) }
        Column(Modifier.weight(1f).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (page) {
                0 -> FlowRow(horizontalArrangement = gap, verticalArrangement = gap) {
                    (listOf("system") + AppLanguage.TAGS).forEach { tag ->
                        SetupChip(if (tag == "system") stringResource(R.string.setup_system_default) else AppLanguage.nativeName(tag), language == tag) {
                            language = tag
                            if (tag == "ar") picks = picks + (all.indexOf(MIRROR) to 1)
                        }
                    }
                }
                last -> {
                    val chosen = picks.toMap()
                    Text(if (chosen.isEmpty()) stringResource(R.string.setup_keep_current) else stringResource(R.string.setup_choices_to_save, chosen.size), color = Color.White)
                    chosen.forEach { (o, i) ->
                        Text("${setupLabel(all[o].title)}: ${setupLabel(all[o].choices[i])}", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                    }
                }
                else -> PAGES[page - 1].second.forEach { opt ->
                    val now = opt.read(draft)
                    fun choose(i: Int) { picks = picks + (all.indexOf(opt) to i) }
                    if (opt.choices === SWITCH) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(setupLabel(opt.title), Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.SemiBold)
                            Switch(checked = now == 1, onCheckedChange = { choose(if (it) 1 else 0) })
                        }
                    } else {
                        Text(setupLabel(opt.title), color = Color.White, fontWeight = FontWeight.SemiBold)
                        FlowRow(horizontalArrangement = gap, verticalArrangement = gap) {
                            opt.choices.forEachIndexed { i, label -> SetupChip(setupLabel(label), i == now) { choose(i) } }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (page > 0) TextButton(onClick = { page-- }) { Text(stringResource(R.string.setup_back), color = Color.White) }
            Spacer(Modifier.weight(1f))
            if (page < last) TextButton(onClick = { page = last }) { Text(stringResource(R.string.setup_skip_to_end), color = Color.White) }
            Button(
                onClick = {
                    if (page < last) page++
                    else onComplete(language.takeUnless { it == "system" }) { base -> withPicks(base) }
                },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF08233D)),
            ) { Text(if (page == last) stringResource(R.string.setup_start_listening) else stringResource(R.string.setup_next), fontWeight = FontWeight.Black) }
        }
    }
}

@Composable
private fun SetupChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        Modifier.clip(RoundedCornerShape(50))
            .background(if (selected) Color(0xFF63D9D3) else Color.White.copy(alpha = 0.1f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        color = if (selected) Color(0xFF08233D) else Color.White,
        fontSize = 13.sp, fontWeight = FontWeight.Bold,
    )
}
