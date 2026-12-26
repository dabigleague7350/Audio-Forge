package com.biasnil.audioforge.ui

import androidx.compose.ui.layout.layout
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
import androidx.compose.ui.res.stringResource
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
            ) { Icon(AppIcons.Close, contentDescription = stringResource(R.string.game_quit)) }
            FilledIconButton(onClick = { pause() }, modifier = Modifier.align(Alignment.TopEnd)) {
                Icon(AppIcons.Pause, contentDescription = stringResource(R.string.game_paused))
            }
        }
        return
    }
    GameMenuCard(
        title = stringResource(R.string.game_name_beat),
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
            // Fills the width up to 420dp. It never scrolls: on a short screen the whole card shrinks to fit.
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp).fillMaxWidth().widthIn(max = 420.dp).heightIn(max = 720.dp),
        ) {
            Column(
                Modifier.shrinkToFit().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(if (intro) title else stringResource(R.string.game_paused), color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                if (intro && about.isNotEmpty()) NoDescription(about, color = Color.White.copy(alpha = 0.82f), textAlign = TextAlign.Center)
                // Round 12: the same options as the start screen's Settings tab (GameOptions), as full-width
                // grids under left-aligned headings; the old centred chip rows overflowed the card.
                val accent = Color(0xFF167CF1)
                GameOptionHeading(stringResource(R.string.game_difficulty))
                GameOptionGrid(GameOptions.difficultyLabels(), settings.beatDifficulty, accent, { GameOptions.setDifficulty(container.store, it) })
                Text(stringResource(R.string.game_combo_multiplier_ceiling, GameOptions.maximumComboMultiplier(settings.beatDifficulty)), color = Color.White.copy(alpha = 0.76f), style = MaterialTheme.typography.labelSmall)
                GameOptionHeading(stringResource(R.string.game_bubbles_follow))
                GameOptionGrid(GameOptions.focusLabels(), settings.beatTuneFocus, accent, { GameOptions.setFocus(container.store, it) })
                GameOptionHeading(stringResource(R.string.game_approach_speed))
                GameOptionGrid(GameOptions.approachLabels(), settings.beatApproach, accent, { GameOptions.setApproach(container.store, it) })
                GameOptionHeading(stringResource(R.string.game_note_density))
                GameOptionGrid(GameOptions.densityLabels(), settings.beatDensity, accent, { GameOptions.setDensity(container.store, it) })
                var syncOffset by remember(settings.beatSyncMs) { mutableFloatStateOf(settings.beatSyncMs.toFloat()) }
                Text(
                    stringResource(R.string.game_sound_timing, (if (syncOffset.toInt() > 0) "+" else "") + syncOffset.toInt()),
                    color = Color.White.copy(alpha = 0.86f),
                    style = MaterialTheme.typography.labelMedium,
                )
                Slider(
                    value = syncOffset,
                    onValueChange = { syncOffset = (it / 10f).toInt() * 10f },
                    onValueChangeFinished = { container.store.update { it.copy(beatSyncMs = syncOffset.toInt()) } },
                    valueRange = -300f..300f,
                    modifier = Modifier.fillMaxWidth().height(30.dp),
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = accent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                    ),
                )
                // Display switches live on the menu before a game, not in the pause menu.
                if (intro) {
                    Toggle(stringResource(R.string.game_toggle_score), settings.beatShowHud) { on -> container.store.update { it.copy(beatShowHud = on) } }
                    Toggle(stringResource(R.string.game_toggle_judgement), settings.beatShowJudgement) { on -> container.store.update { it.copy(beatShowJudgement = on) } }
                    Toggle(stringResource(R.string.game_toggle_result), settings.beatResultCard) { on -> container.store.update { it.copy(beatResultCard = on) } }
                }
                Button(
                    onClick = onStart,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF167CF1), contentColor = Color.White),
                ) { Text(if (intro) stringResource(R.string.game_start) else stringResource(R.string.game_resume), color = Color.White) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val outline = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.45f))
                    val ink = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    if (!intro) androidx.compose.material3.OutlinedButton(onRestart, Modifier.weight(1f), colors = ink, border = outline) { Text(stringResource(R.string.game_restart)) }
                    androidx.compose.material3.OutlinedButton(onQuit, Modifier.weight(1f), colors = ink, border = outline) { Text(stringResource(R.string.game_quit)) }
                }
            }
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

/** Lays the content out at its full height, then scales it down if the screen is shorter: no scrolling, nothing cut off. */
private fun Modifier.shrinkToFit(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
    val scale = if (placeable.height > constraints.maxHeight) constraints.maxHeight.toFloat() / placeable.height else 1f
    layout(placeable.width, (placeable.height * scale).toInt()) {
        placeable.placeWithLayer(0, 0) {
            scaleX = scale
            scaleY = scale
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
        }
    }
}
