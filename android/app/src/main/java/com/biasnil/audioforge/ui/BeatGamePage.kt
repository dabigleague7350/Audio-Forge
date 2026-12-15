package com.biasnil.audioforge.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.R
import kotlinx.coroutines.launch
import com.biasnil.audioforge.audio.NoteMap
import com.biasnil.audioforge.data.MinigamePreview

/**
 * Beat Bubbles, the osu!-style minigame of Clean screen: the preview song and its cover, the best run so
 * far, and how the scoring works. "Play the preview" starts the song that ships with the app and turns
 * Clean screen on, so a bubble appears on every beat; the other button does the same with your own music.
 */
@Composable
fun BeatGamePage(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val tracks by container.library.tracks.collectAsStateWithLifecycle()
    // Every button, switch, slider and card of this page takes the main colour of the cover behind it.
    val accent = rememberStageAccent(MinigamePreview.track)

    // While this page is open it has its own background: the preview song's cover, like Colours follow the cover.
    // Leaving the page is also what stops the preview song, unless the game itself is starting: then the song
    // carries straight on into it, and only leaving the game ends it.
    val startingGame = remember { BooleanArray(1) }
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    // Listen to the preview song (and whatever is playing) now, so the first bubble is planned from the very start.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        com.biasnil.audioforge.audio.NoteMap.get(appContext, MinigamePreview.URI)
        container.playback.state.value.current?.uri?.let { com.biasnil.audioforge.audio.NoteMap.get(appContext, it) }
    }
    DisposableEffect(Unit) {
        BeatBubbles.inSection = true
        onDispose {
            BeatBubbles.inSection = false
            if (!startingGame[0] && MinigamePreview.isPreview(container.playback.state.value.current?.uri)) {
                container.playback.pause()
                container.playback.seekTo(0L)
            }
        }
    }

    /** Plays the song like any album song: no game, the page stays. */
    fun playSong() {
        AeroSounds.play(AeroSounds.Kind.Tap)
        container.playback.playQueue(listOf(MinigamePreview.track), 0, from = MinigamePreview.track.album)
    }

    fun startRun(useOwnMusic: Boolean) {
        AeroSounds.play(AeroSounds.Kind.Tap)
        if (useOwnMusic) {
            val songs = tracks.filter { !it.isRadio && it.durationMs in 30_000L..20L * 60_000L }
            // Whatever is playing keeps playing; with nothing playing, a shuffle of the library starts.
            if (container.playback.state.value.current == null || !container.playback.state.value.isPlaying) {
                if (songs.isNotEmpty()) container.playback.playShuffled(songs, from = "Beat Bubbles")
            }
        } else {
            container.playback.playQueue(listOf(MinigamePreview.track), 0, from = "Beat Bubbles")
        }
        startingGame[0] = true
        onBack()
        BeatBubbles.gameEnabled = true // the game page starts the game; Home's Clean screen button only clears the screen
        UiReveal.cleanScreen = true
    }

    // The page's own colours: switches, sliders and segmented buttons all follow the stage colour.
    val stageScheme = MaterialTheme.colorScheme.copy(
        primary = accent,
        onPrimary = Color.White,
        primaryContainer = accent.copy(alpha = 0.30f),
        secondaryContainer = accent.copy(alpha = 0.30f),
        surfaceTint = accent,
    )
    MaterialTheme(colorScheme = stageScheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
    Scaffold(topBar = { DetailTopBar("Beat Bubbles", onBack) }) { innerPadding ->
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.padding(innerPadding).fillMaxSize()) {
            val landscape = maxWidth > maxHeight
            val track = MinigamePreview.track
            // The page's sections, so portrait can stack them and landscape can lay them in two panes.
            val secHero: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
            // 1. The hero: the cover with an accent glow, the name and a one-line pitch.
            val shape = RoundedCornerShape(28.dp)
            Box(
                Modifier
                    .fillMaxWidth(0.62f)
                    .align(Alignment.CenterHorizontally)
                    .aspectRatio(1f)
                    .clip(shape)
                    .border(2.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.8f), accent.copy(alpha = 0.6f))), shape),
            ) {
                Image(
                    painter = painterResource(R.drawable.minigame_cover),
                    contentDescription = "${track.album} cover",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("MINIGAME", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("Beat Bubbles", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(
                    "The song is analysed, its catchiest notes get a bubble. Tap as the ring closes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            }
            val secBest: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
            // 2. Your best run, right under the title.
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(glassColor())
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                BestStat("Best score", if (settings.beatBestScore > 0) "%,d".format(settings.beatBestScore) else "\u2013")
                BestStat("Best combo", if (settings.beatBestCombo > 0) "${settings.beatBestCombo}x" else "\u2013")
                BestStat(
                    "Best rank",
                    settings.beatBestRank.ifEmpty { "\u2013" },
                    colour = if (settings.beatBestRank.isEmpty()) MaterialTheme.colorScheme.onSurface else rankColour(settings.beatBestRank),
                )
            }

            }
            val secSettings: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
            // 3. How hard: three cards, each showing its bubble at the real relative size. The level changes
            // only two things: how big the bubbles are and how random they are. Every catchy note gets a bubble.
            Text("Difficulty", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DifficultyCard("Easy", "Big bubbles, calm path", 54.dp, settings.beatDifficulty == 0, accent, Modifier.weight(1f)) {
                    AeroSounds.play(AeroSounds.Kind.Tap)
                    container.store.update { it.copy(beatDifficulty = 0) }
                }
                DifficultyCard("Normal", "Medium bubbles, some surprises", 40.dp, settings.beatDifficulty == 1, accent, Modifier.weight(1f)) {
                    AeroSounds.play(AeroSounds.Kind.Tap)
                    container.store.update { it.copy(beatDifficulty = 1) }
                }
                DifficultyCard("Hard", "Small bubbles, wild", 28.dp, settings.beatDifficulty == 2, accent, Modifier.weight(1f)) {
                    AeroSounds.play(AeroSounds.Kind.Tap)
                    container.store.update { it.copy(beatDifficulty = 2) }
                }
            }
            Text(
                "Difficulty only sets the bubble size and how random they are (where they appear and how much their sizes vary). Every catchy note of the song gets a bubble on every level, and the ring speed and timing are the same.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Choose which frequency region the live onset detector emphasizes.
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(glassColor())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Bubble source", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                val sources = listOf("Lead", "Backing", "Both")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    sources.forEachIndexed { index, label ->
                        SegmentedButton(
                            selected = settings.beatTuneFocus == index,
                            onClick = { container.store.update { it.copy(beatTuneFocus = index) } },
                            shape = SegmentedButtonDefaults.itemShape(index, sources.size),
                        ) { Text(label, maxLines = 1) }
                    }
                }
                Text(
                    "Lead emphasizes melody-range notes; Backing emphasizes bass and high percussion. This is frequency-band detection, not true audio stem separation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Timing: the song plays normally. It is listened to first and its catchiest notes are planned, so
            // the ring closes right on the sound. This only nudges the ring for slow speakers or Bluetooth.
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(glassColor())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("Song analysis", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "Before the first bubble, the song is listened to: its catchy notes (strong, on the beat, starting a phrase) are found and every ring is planned to close right on its sound. The music always plays normally.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                var sync by remember(settings.beatSyncMs) { mutableFloatStateOf(settings.beatSyncMs.toFloat()) }
                val shown = sync.toInt()
                Text(
                    "Sound timing: " + (if (shown > 0) "+" else "") + shown + " ms",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Slider(
                    value = sync,
                    onValueChange = { sync = (it / 10f).toInt() * 10f },
                    onValueChangeFinished = { container.store.update { it.copy(beatSyncMs = sync.toInt()) } },
                    valueRange = -300f..300f,
                )
                Text(
                    "Sound before the ring closes: move it later (+). Sound after it: move it earlier (-). Bluetooth headphones usually need a later setting.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnalyseCard(accent)

            // Find the song that is playing on other services (Spotify, KHInsider...).
            val nowTrack = container.playback.state.collectAsStateWithLifecycle().value.current ?: MinigamePreview.track
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(glassColor())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Find this song on", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "${nowTrack.title} \u00b7 ${nowTrack.artist}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SourceLinkButtons(artist = nowTrack.artist, title = nowTrack.title)
            }

            }
            val secPlay: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
            // 4. Play.
            BigButton("Play the game", filled = true, accent = accent) { startRun(useOwnMusic = false) }
            BigButton("Play with my music", filled = false, accent = accent) { startRun(useOwnMusic = true) }

            }
            val secCast: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
            // The anime list: the characters of the golden bubbles, right here in the game.
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(glassColor())
                    .padding(vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Text("Anime characters", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Every golden bubble you pop brings one of them. Six decades of anime style, from the 70s to the 2020s.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box(Modifier.padding(horizontal = 16.dp)) { AnimeRoster() }
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Art style follows the song's year", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "A 1985 song brings her in the 80s style, a 2008 song in the 2000s style. Off: each one keeps her own decade.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.animeEraStyle,
                        onCheckedChange = { on -> container.store.update { it.copy(animeEraStyle = on) } },
                    )
                }
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Rare character", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "About 1 golden bubble in ${AeroBubbles.RARE_ONE_IN} brings a rare one. Found so far: ${settings.rareFinds}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.rareGirlEnabled,
                        onCheckedChange = { on -> container.store.update { it.copy(rareGirlEnabled = on) } },
                    )
                }
            }

            }
            val secSong: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
            // 5. The preview song, like an album's track list: tap to just listen.
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(glassColor()),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { playSong() }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("1", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(28.dp))
                    Column(Modifier.weight(1f)) {
                        Text(track.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text("${track.artist} \u00B7 preview song", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    Text("0:39", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(10.dp))
                    Icon(AppIcons.Play, contentDescription = "Play", tint = accent, modifier = Modifier.size(24.dp))
                }
            }

            }
            val secHow: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
            // How the scoring works.
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(glassColor())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("How it works", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "The song is listened to first and a bubble is planned for each of its catchy notes, with a ring closing in on it right on the sound. Tap just as the ring touches it. Faster taps earn up to 50 bonus points. The source selector emphasizes lead, backing, or both using frequency bands; it does not split the audio into true stems. While the game is on, ordinary background bubbles are hidden and Colours follow the cover switches itself off.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                JudgeRow("300", Color(0xFF3FB8E0), "Right on the beat")
                JudgeRow("100", Color(0xFF55C23F), "A little early or late")
                JudgeRow("50", Color(0xFFE0A81F), "Barely made it")
                JudgeRow("Miss", Color(0xFFE0476B), "The bubble faded: your combo breaks")
                Text(
                    "Every hit adds to your combo, and a longer combo makes each hit worth more. Your rank comes from your accuracy: SS, S, A, B, C or D. Songs need at least ${BeatBubbles.MIN_NOTES} bubbles to count.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            }
            if (landscape) {
                // Landscape: the cover, your best and the play buttons on the left; the settings, the analysis
                // and the rest on the right. Each pane scrolls by itself.
                Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Column(
                        Modifier.weight(0.42f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) { secHero(); secBest(); secPlay(); secSong() }
                    Column(
                        Modifier.weight(0.58f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) { secSettings(); secCast(); secHow() }
                }
            } else {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(top = 8.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) { secHero(); secBest(); secSettings(); secPlay(); secCast(); secSong(); secHow() }
            }
        }
    }
    }
}

/** One difficulty: a bubble drawn at the level's real size, its name and what changes. */
@Composable
private fun DifficultyCard(
    name: String,
    line: String,
    bubble: androidx.compose.ui.unit.Dp,
    chosen: Boolean,
    accent: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .clip(shape)
            .background(if (chosen) accent.copy(alpha = 0.24f) else glassColor(0.08f))
            .border(if (chosen) 2.dp else 1.dp, if (chosen) accent else Color.White.copy(alpha = 0.22f), shape)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        androidx.compose.foundation.Canvas(Modifier.size(62.dp)) {
            val r = bubble.toPx() / 2f
            val c = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
            drawCircle(accent.copy(alpha = 0.22f), radius = r, center = c)
            drawCircle(Color.White.copy(alpha = 0.85f), radius = r, center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.45f), radius = size.width / 2f - 1.dp.toPx(), center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
        }
        Text(name, fontWeight = FontWeight.Bold, color = if (chosen) accent else MaterialTheme.colorScheme.onSurface)
        Text(
            line,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            minLines = 3,
        )
    }
}

@Composable
private fun BigButton(text: String, filled: Boolean, accent: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (filled) Modifier.background(Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.7f))))
                else Modifier.background(glassColor(0.10f)).border(1.dp, accent.copy(alpha = 0.6f), shape)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (filled) Color.White else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun BestStat(label: String, value: String, colour: Color = MaterialTheme.colorScheme.onSurface) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colour)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun JudgeRow(label: String, colour: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = colour, fontWeight = FontWeight.Black, fontSize = 18.sp, modifier = Modifier.width(56.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * The Analyse button: listens to the song that is playing (decoding it on the phone, no network) and shows
 * what a rhythm game shows for a chart: the tempo, how many catchy notes it found, how dense they are, where
 * the song is busiest and a graph of the notes along the song. The bubbles of the game are planned from this.
 */
@Composable
private fun AnalyseCard(accent: Color) {
    val container = LocalAppContainer.current
    val state by container.playback.state.collectAsStateWithLifecycle()
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val track = state.current
    val uri = track?.uri
    var busy by remember { mutableStateOf(false) }
    var failed by remember(uri) { mutableStateOf(false) }
    var result by remember(uri) { mutableStateOf(uri?.let { NoteMap.cached(it) }) }
    val chart = remember(result, settings.beatTuneFocus) {
        result?.let { notes -> notes to NoteMap.pick(notes, settings.beatTuneFocus.coerceIn(0, 2)) }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(glassColor())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Analyse the song", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            "Listens to the song that is playing and finds its tempo and its catchy notes, like the chart of a rhythm game. The game does this by itself too; this shows you what it found.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val canAnalyse = track != null && !track.isRadio
        Text(
            if (track == null) "Nothing is playing: play a song first." else if (track.isRadio) "Radio can't be analysed." else track.title + " \u00B7 " + track.artist,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        androidx.compose.material3.Button(
            onClick = {
                val target = uri ?: return@Button
                AeroSounds.play(AeroSounds.Kind.Tap)
                busy = true
                failed = false
                scope.launch {
                    val found = NoteMap.reanalyze(context, target)
                    result = found
                    failed = found == null
                    busy = false
                }
            },
            enabled = canAnalyse && !busy,
            modifier = Modifier.fillMaxWidth(),
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
        ) { Text(if (busy) "Listening to the song\u2026" else if (result != null) "Analyse again" else "Analyse current song") }
        if (busy) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth(), color = accent)
        if (failed && !busy) {
            Text(
                "This song could not be analysed (it may be too short, have no clear notes, or can't be read). The game then follows the live sound.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        val shown = chart
        if (shown != null && !busy) {
            val (notes, picked) = shown
            val seconds = (notes.durationMs / 1000f).coerceAtLeast(1f)
            val perSecond = picked.timesMs.size / seconds
            // The busiest 10 seconds.
            var bestStart = 0L
            var bestCount = 0
            var lo = 0
            for (hi in picked.timesMs.indices) {
                while (picked.timesMs[hi] - picked.timesMs[lo] > 10_000L) lo++
                if (hi - lo + 1 > bestCount) { bestCount = hi - lo + 1; bestStart = picked.timesMs[lo] }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                BestStat("Tempo", notes.bpm?.let { "%.0f BPM".format(it) } ?: "Free")
                BestStat("Catchy notes", "${picked.timesMs.size}")
                BestStat("Notes / s", "%.1f".format(perSecond))
            }
            Text(
                "Busiest part: " + clock(bestStart) + " to " + clock(bestStart + 10_000L) + " (" + bestCount + " notes in 10 s). Song length analysed: " + clock(notes.durationMs) + ".",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // Notes along the song: one bar per slice of it, the busiest slice in full colour.
            val bars = 48
            val counts = IntArray(bars)
            for (t in picked.timesMs) counts[((t.toFloat() / notes.durationMs) * bars).toInt().coerceIn(0, bars - 1)]++
            val top = (counts.maxOrNull() ?: 1).coerceAtLeast(1)
            androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(56.dp)) {
                val gap = 2.dp.toPx()
                val w = (size.width - gap * (bars - 1)) / bars
                for (i in 0 until bars) {
                    val h = size.height * (counts[i].toFloat() / top).coerceIn(0.04f, 1f)
                    drawRoundRect(
                        color = accent.copy(alpha = if (counts[i] == top) 1f else 0.45f),
                        topLeft = androidx.compose.ui.geometry.Offset(i * (w + gap), size.height - h),
                        size = androidx.compose.ui.geometry.Size(w, h),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w / 2f),
                    )
                }
            }
        }
    }
}

private fun clock(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(total / 60, total % 60)
}
