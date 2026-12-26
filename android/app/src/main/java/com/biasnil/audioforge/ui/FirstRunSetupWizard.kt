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
        flag("Apple lookups", { lookupApple }) { copy(lookupApple = it) },
        flag("Deezer lookups", { lookupDeezer }) { copy(lookupDeezer = it) },
        flag("MusicBrainz lookups", { lookupMusicBrainz }) { copy(lookupMusicBrainz = it) },
        flag("TheAudioDB lookups", { lookupAudioDb }) { copy(lookupAudioDb = it) },
        Opt("Game difficulty", listOf("Easy", "Normal", "Hard", "Extreme"), { beatDifficulty }) { copy(beatDifficulty = it) },
        Opt("Notes follow", listOf("Melody", "Rhythm", "Mix", "Everything"), { beatTuneFocus }) { copy(beatTuneFocus = it) },
        flag("Score bar", { beatShowHud }) { copy(beatShowHud = it) },
        flag("Hit labels", { beatShowJudgement }) { copy(beatShowJudgement = it) },
        flag("Results card", { beatResultCard }) { copy(beatResultCard = it) },
        flag("Rare golden characters", { rareGirlEnabled }) { copy(rareGirlEnabled = it) },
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
        val title = when (page) { 0 -> "Language"; last -> "Ready"; else -> PAGES[page - 1].first }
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
                        SetupChip(if (tag == "system") "System default" else AppLanguage.nativeName(tag), language == tag) {
                            language = tag
                            if (tag == "ar") picks = picks + (all.indexOf(MIRROR) to 1)
                        }
                    }
                }
                last -> {
                    val chosen = picks.toMap()
                    Text(if (chosen.isEmpty()) "Keeping your current settings." else "${chosen.size} choices to save", color = Color.White)
                    chosen.forEach { (o, i) ->
                        Text("${all[o].title}: ${all[o].choices[i]}", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                    }
                }
                else -> PAGES[page - 1].second.forEach { opt ->
                    val now = opt.read(draft)
                    fun choose(i: Int) { picks = picks + (all.indexOf(opt) to i) }
                    if (opt.choices === SWITCH) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(opt.title, Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.SemiBold)
                            Switch(checked = now == 1, onCheckedChange = { choose(if (it) 1 else 0) })
                        }
                    } else {
                        Text(opt.title, color = Color.White, fontWeight = FontWeight.SemiBold)
                        FlowRow(horizontalArrangement = gap, verticalArrangement = gap) {
                            opt.choices.forEachIndexed { i, label -> SetupChip(label, i == now) { choose(i) } }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (page > 0) TextButton(onClick = { page-- }) { Text("Back", color = Color.White) }
            Spacer(Modifier.weight(1f))
            if (page < last) TextButton(onClick = { page = last }) { Text("Skip to end", color = Color.White) }
            Button(
                onClick = {
                    if (page < last) page++
                    else onComplete(language.takeUnless { it == "system" }) { base -> withPicks(base) }
                },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF08233D)),
            ) { Text(if (page == last) "Start listening" else "Next", fontWeight = FontWeight.Black) }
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
