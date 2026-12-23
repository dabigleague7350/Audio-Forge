package com.biasnil.audioforge.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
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

/**
 * The intro / pause card all the bubble games share. It never scrolls: every choice is one row of four, the headings
 * keep a fixed height (so nothing shifts when a choice changes) and the buttons are always on screen. Held sideways,
 * the buttons move into a second column. The on-screen toggles (score, labels, result card) live in the minigame's
 * own menu, not here.
 */
@Composable
internal fun GameMenuCard(title: String, intro: Boolean, onStart: () -> Unit, onRestart: () -> Unit, onQuit: () -> Unit, about: String = "") {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            // Keep the game underneath from taking touches.
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .systemBarsPadding(),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val sideways = maxWidth > maxHeight
            val compact = maxHeight < 660.dp
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color(0xFF071426).copy(alpha = 0.98f),
                contentColor = Color.White,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .widthIn(max = if (sideways) 760.dp else 420.dp)
                    .fillMaxWidth(),
            ) {
                if (sideways) {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1.5f)) { MenuOptions(compact = true) }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            MenuTitle(title, about, compact = true)
                            MenuButtons(intro, onStart, onRestart, onQuit)
                        }
                    }
                } else {
                    Column(
                        Modifier.padding(horizontal = 16.dp, vertical = if (compact) 10.dp else 16.dp),
                        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        MenuTitle(title, about, compact)
                        MenuOptions(compact)
                        Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
                        MenuButtons(intro, onStart, onRestart, onQuit)
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuTitle(title: String, about: String, compact: Boolean) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, maxLines = 1)
        if (about.isNotEmpty() && !compact) {
            Text(about, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f), textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}

/** The four choices every game shares, plus the sound timing. */
@Composable
private fun MenuOptions(compact: Boolean) {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val accent = MaterialTheme.colorScheme.primary
    val cell = if (compact) 34.dp else 40.dp
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        MenuHeading("Difficulty", "combo up to ${GameOptions.maximumComboMultiplier(settings.beatDifficulty)}x")
        MenuChoices(GameOptions.difficulty, settings.beatDifficulty, accent, cell) { GameOptions.setDifficulty(container.store, it) }
        MenuHeading("Bubbles follow")
        MenuChoices(GameOptions.focus, settings.beatTuneFocus, accent, cell) { GameOptions.setFocus(container.store, it) }
        MenuHeading("Approach speed")
        MenuChoices(GameOptions.approach, settings.beatApproach, accent, cell) { GameOptions.setApproach(container.store, it) }
        MenuHeading("Note density", if (settings.beatDensity >= 3) "a bubble for every note" else "")
        MenuChoices(GameOptions.density, settings.beatDensity, accent, cell) { GameOptions.setDensity(container.store, it) }
        var sync by remember(settings.beatSyncMs) { mutableFloatStateOf(settings.beatSyncMs.toFloat()) }
        val shown = sync.toInt()
        MenuHeading("Sound timing", (if (shown > 0) "+" else "") + "$shown ms")
        Slider(
            value = sync,
            onValueChange = { sync = (it / 10f).toInt() * 10f },
            onValueChangeFinished = { container.store.update { it.copy(beatSyncMs = sync.toInt()) } },
            valueRange = -300f..300f,
            modifier = Modifier.height(if (compact) 26.dp else 34.dp),
        )
    }
}

/** A heading with an optional note on the right; always one line, so the rows below never move. */
@Composable
private fun MenuHeading(text: String, note: String = "") {
    Row(Modifier.fillMaxWidth().padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text.uppercase(),
            color = Color.White.copy(alpha = 0.70f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.2.sp,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        if (note.isNotEmpty()) Text(note, color = Color.White.copy(alpha = 0.60f), fontSize = 11.sp, maxLines = 1)
    }
}

/** One row of equal cells. */
@Composable
private fun MenuChoices(labels: List<String>, selected: Int, accent: Color, cell: Dp, onPick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            val shape = RoundedCornerShape(12.dp)
            Box(
                Modifier
                    .weight(1f)
                    .height(cell)
                    .clip(shape)
                    .background(if (on) accent.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.07f))
                    .border(if (on) 2.dp else 1.dp, if (on) accent else Color.White.copy(alpha = 0.18f), shape)
                    .clickable { AeroSounds.play(AeroSounds.Kind.Tap); onPick(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = Color.White,
                    fontSize = if (label.length > 8) 11.sp else 12.sp,
                    fontWeight = if (on) FontWeight.Black else FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/** Resume (or Start), with Restart and Quit side by side under it. */
@Composable
private fun MenuButtons(intro: Boolean, onStart: () -> Unit, onRestart: () -> Unit, onQuit: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Button(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth().height(44.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = MaterialTheme.colorScheme.onPrimary),
        ) { Text(if (intro) "Start" else "Resume", fontWeight = FontWeight.Black) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!intro) {
                OutlinedButton(
                    onClick = onRestart,
                    modifier = Modifier.weight(1f).height(40.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                ) { Text("Restart", fontWeight = FontWeight.Bold) }
            }
            OutlinedButton(
                onClick = onQuit,
                modifier = Modifier.weight(1f).height(40.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF8A9A)),
            ) { Text("Quit", fontWeight = FontWeight.Bold) }
        }
    }
}
