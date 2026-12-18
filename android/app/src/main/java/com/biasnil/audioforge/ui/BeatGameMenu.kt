package com.biasnil.audioforge.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** What Bubbles Beat is showing on top of the game. */
internal object BubbleGameMenu {
    var intro by mutableStateOf(false)
    var paused by mutableStateOf(false)
}

/** The intro menu (settings, Start), the pause button and the pause menu. */
@Composable
fun BeatGameMenu() {
    if (!(UiReveal.cleanScreen && BeatBubbles.gameEnabled)) return
    val container = LocalAppContainer.current
    val playback = container.playback
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val playing by remember { playback.state.map { it.isPlaying }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = false)
    DisposableEffect(Unit) { onDispose { BubbleGameMenu.intro = false; BubbleGameMenu.paused = false } }
    // The song must not run behind the intro; playing it from elsewhere while paused just resumes.
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        if (BubbleGameMenu.intro) {
            playback.pause()
            playback.seekTo(0L)
        } else {
            BubbleGameMenu.paused = false
        }
    }
    fun pause() { BubbleGameMenu.paused = true; playback.pause() }
    fun resume() { BubbleGameMenu.paused = false; playback.play() }
    fun quit() {
        playback.pause()
        BeatBubbles.endSession(showCard = true)
        BeatBubbles.gameEnabled = false
        UiReveal.cleanScreen = false
        BubbleGameMenu.intro = false
        BubbleGameMenu.paused = false
    }
    fun start(fromBeginning: Boolean) {
        BubbleGameMenu.intro = false
        BubbleGameMenu.paused = false
        if (fromBeginning) playback.seekTo(0L)
        playback.play()
    }
    val intro = BubbleGameMenu.intro
    val paused = BubbleGameMenu.paused

    if (intro || paused) BackHandler { quit() }
    if (!intro && !paused) {
        BackHandler { pause() }
        Box(Modifier.fillMaxSize().statusBarsPadding().padding(12.dp)) {
            FilledIconButton(
                onClick = { quit() },
                modifier = Modifier.align(Alignment.TopStart),
            ) { Icon(AppIcons.Close, contentDescription = "Finish game") }
            FilledIconButton(onClick = { pause() }, modifier = Modifier.align(Alignment.TopEnd)) {
                Icon(AppIcons.Pause, contentDescription = "Pause")
            }
        }
        return
    }
    GameMenuCard(
        title = "Bubbles Beat",
        intro = intro,
        onStart = { if (intro) start(true) else resume() },
        onRestart = {
            BeatBubbles.endSession(showCard = false)
            BeatBubbles.startSession(playback.state.value.current?.title.orEmpty())
            start(true)
        },
        onQuit = { quit() },
    )
}

/** The intro / pause card all the bubble games share. */
@Composable
internal fun GameMenuCard(title: String, intro: Boolean, onStart: () -> Unit, onRestart: () -> Unit, onQuit: () -> Unit, about: String = "") {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .systemBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF071426).copy(alpha = 0.98f),
            contentColor = Color.White,
            modifier = Modifier.padding(20.dp).widthIn(max = 420.dp),
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(if (intro) title else "Paused", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                if (intro && about.isNotEmpty()) Text(about, color = Color.White.copy(alpha = 0.82f), textAlign = TextAlign.Center)
                Text("Difficulty", color = Color.White, style = MaterialTheme.typography.labelLarge)
                Choices(listOf("Easy", "Normal", "Hard"), settings.beatDifficulty) { i ->
                    container.store.update { it.copy(beatDifficulty = i) }
                }
                Text("Bubbles follow", color = Color.White, style = MaterialTheme.typography.labelLarge)
                Choices(listOf("Melody", "Rhythm", "Mix"), settings.beatTuneFocus) { i ->
                    container.store.update { it.copy(beatTuneFocus = i) }
                }
                Text("Approach speed", color = Color.White, style = MaterialTheme.typography.labelLarge)
                Choices(listOf("Slow", "Normal", "Fast"), settings.beatApproach) { i ->
                    container.store.update { it.copy(beatApproach = i) }
                }
                Toggle("Score display", settings.beatShowHud) { on -> container.store.update { it.copy(beatShowHud = on) } }
                Toggle("300 / 100 / 50 labels", settings.beatShowJudgement) { on -> container.store.update { it.copy(beatShowJudgement = on) } }
                Toggle("Result card", settings.beatResultCard) { on -> container.store.update { it.copy(beatResultCard = on) } }
                Button(
                    onClick = onStart,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF167CF1), contentColor = Color.White),
                ) { Text(if (intro) "Start" else "Resume", color = Color.White) }
                // Round 10: this level is the song on the player, so a showcase is a search away -- in
                // YouTube or a browser, whichever the phone has, with the song and the level already in
                // the box. Findable while the game is introduced and while it is paused, not only at the end.
                val showcaseContext = LocalContext.current
                val showcaseSong by container.playback.state.map { it.current }
                    .collectAsStateWithLifecycle(initialValue = null)
                if (showcaseSong != null) {
                    TextButton(
                        onClick = {
                            AeroSounds.play(AeroSounds.Kind.Tap)
                            openShowcaseSearch(
                                context = showcaseContext,
                                level = title,
                                songTitle = showcaseSong?.title.orEmpty(),
                                songArtist = showcaseSong?.artist.orEmpty(),
                            )
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                    ) {
                        Text(
                            "Find a showcase for this level",
                            color = Color.White.copy(alpha = 0.92f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                if (!intro) TextButton(onClick = onRestart, colors = ButtonDefaults.textButtonColors(contentColor = Color.White)) { Text("Restart song", color = Color.White) }
                TextButton(onClick = onQuit, colors = ButtonDefaults.textButtonColors(contentColor = Color.White)) { Text("Quit", color = Color.White) }
            }
        }
    }
}

@Composable
private fun Choices(labels: List<String>, selected: Int, onPick: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label ->
            FilterChip(
                selected = i == selected,
                onClick = { onPick(i) },
                label = { Text(label, color = Color.White) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Color.White.copy(alpha = 0.10f),
                    labelColor = Color.White,
                    selectedContainerColor = Color(0xFF167CF1),
                    selectedLabelColor = Color.White,
                ),
            )
        }
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = Color.White)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(0xFF167CF1),
                uncheckedThumbColor = Color.White.copy(alpha = 0.82f),
                uncheckedTrackColor = Color.White.copy(alpha = 0.24f),
            ),
        )
    }
}
