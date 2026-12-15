package com.biasnil.audioforge.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import kotlinx.coroutines.delay
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * What stays on screen in Clean screen (Home -> the square button): every other button, the lists
 * and the tab bar have slid away (see [UiReveal]), so these two small pills are all there is -- the
 * bubble counters at the top (bubbles popped and the golden ones) and "Show buttons" at the bottom.
 * They only take touches where they are drawn, so every other tap pops bubbles.
 */
@Composable
fun CleanScreenOverlay() {
    val on = UiReveal.cleanScreen
    val accent = rememberStageAccent()
    val playback = LocalAppContainer.current.playback
    // How far into the song the game is (the thin line under the score), read a few times a second while it is on.
    var progress by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(on) {
        while (on) {
            val duration = playback.state.value.durationMs
            progress = if (duration > 0) (playback.positionMs().toFloat() / duration).coerceIn(0f, 1f) else 0f
            delay(120)
        }
    }
    val shownScore by animateIntAsState(BeatBubbles.score, tween(350), label = "score")
    val panel = lerp(accent, Color.Black, 0.62f)
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = on,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 12.dp),
            enter = fadeIn(tween(300, delayMillis = 200)) + slideInVertically(tween(420, delayMillis = 200)) { -it * 2 },
            exit = fadeOut(tween(150)) + slideOutVertically(tween(240)) { -it * 2 },
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = panel.copy(alpha = 0.55f),
                    contentColor = Color.White,
                ) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Popped ${AeroBubbles.total}", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(14.dp))
                        Text("\u2605 ${AeroBubbles.goldenCount} golden", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFE27A))
                    }
                }
                // Beat Bubbles' score: shown once the first bubble of the run has been hit or missed.
                if (BeatBubbles.sessionActive && BeatBubbles.showHud && BeatBubbles.judged > 0) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = panel.copy(alpha = 0.62f),
                        contentColor = Color.White,
                    ) {
                        Column(Modifier.width(IntrinsicSize.Max), horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(Modifier.padding(start = 18.dp, end = 18.dp, top = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("%,d".format(shownScore), fontSize = 19.sp, fontWeight = FontWeight.Black)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    "${BeatBubbles.combo}x",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (BeatBubbles.fever) Color(0xFFFFE27A) else lerp(accent, Color.White, 0.6f),
                                )
                                Spacer(Modifier.width(12.dp))
                                Text("%.1f%%".format(BeatBubbles.accuracy * 100f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.85f))
                            }
                            // The song's progress, a thin line in the cover's colour along the bottom of the pill.
                            Box(Modifier.padding(horizontal = 18.dp, vertical = 6.dp).fillMaxWidth().height(3.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.18f))) {
                                Box(Modifier.fillMaxWidth(progress).height(3.dp).clip(RoundedCornerShape(50)).background(lerp(accent, Color.White, 0.45f)))
                            }
                        }
                    }
                }
            }
        }
        // The Options panel (the Beat Bubbles options, and play the song from the start) and the two pills under it.
        var optionsOpen by remember { androidx.compose.runtime.mutableStateOf(false) }
        LaunchedEffect(on) { if (!on) optionsOpen = false }
        AnimatedVisibility(
            visible = on,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp),
            enter = fadeIn(tween(300, delayMillis = 300)) + slideInVertically(tween(420, delayMillis = 300)) { it * 2 },
            exit = fadeOut(tween(150)) + slideOutVertically(tween(240)) { it * 2 },
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AnimatedVisibility(visible = optionsOpen, enter = fadeIn(tween(160)), exit = fadeOut(tween(120))) {
                    CleanOptionsPanel(accent, panel)
                }
                if (optionsOpen) Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (optionsOpen) accent.copy(alpha = 0.85f) else accent.copy(alpha = 0.55f),
                        contentColor = Color.White,
                        modifier = Modifier.clickable {
                            AeroSounds.play(AeroSounds.Kind.Tap)
                            optionsOpen = !optionsOpen
                        },
                    ) {
                        Text(
                            "Options",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 11.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accent.copy(alpha = 0.55f),
                        contentColor = Color.White,
                        modifier = Modifier.clickable {
                            AeroSounds.play(AeroSounds.Kind.PageClose)
                            UiReveal.cleanScreen = false
                        },
                    ) {
                        Text(
                            "Show buttons",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 11.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * The options of Clean screen: whether the bubble game runs, how hard it is, what it follows, how to line it up
 * with the sound, whether the score shows, and a button that plays the song again from the very start.
 * Everything here is also on the game's page; the game's settings are the same ones.
 */
@Composable
private fun CleanOptionsPanel(accent: Color, panel: Color) {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val playback = container.playback
    val gameOn = BeatBubbles.gameEnabled
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = panel.copy(alpha = 0.86f),
        contentColor = Color.White,
        modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth(0.92f).heightIn(max = 340.dp),
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
        ) {
            // Play the song from its start (and, in a game, start the run over with it).
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accent.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth().clickable {
                    AeroSounds.play(AeroSounds.Kind.Tap)
                    playback.seekTo(0L)
                    if (!playback.state.value.isPlaying) playback.play()
                    if (BeatBubbles.gameEnabled) {
                        BeatBubbles.endSession(showCard = false)
                        BeatBubbles.startSession(playback.state.value.current?.title.orEmpty())
                    }
                },
            ) {
                Text("Play the song from the start", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(14.dp))
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Bubble game", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (gameOn) "On: a bubble for every catchy note." else "Off: the screen is only cleared.",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.75f),
                    )
                }
                androidx.compose.material3.Switch(
                    checked = gameOn,
                    onCheckedChange = { on ->
                        BeatBubbles.gameEnabled = on
                        if (!on) BeatBubbles.clear()
                    },
                )
            }

            OptionLabel("Difficulty (bubble size and randomness)")
            OptionChips(listOf("Easy", "Normal", "Hard"), settings.beatDifficulty, accent) { i ->
                container.store.update { it.copy(beatDifficulty = i) }
            }
            OptionLabel("Bubbles follow")
            OptionChips(listOf("Melody", "Backing", "Both"), settings.beatTuneFocus, accent) { i ->
                container.store.update { it.copy(beatTuneFocus = i) }
            }
            Text(
                "Turned on its side, the left half plays the melody and the right half the backing, each with its own bubbles.",
                fontSize = 11.sp,
                color = Color.White.copy(alpha = 0.7f),
            )

            val shown = settings.beatSyncMs
            OptionLabel("Sound timing: " + (if (shown > 0) "+" else "") + shown + " ms")
            var sync by remember(settings.beatSyncMs) { mutableFloatStateOf(settings.beatSyncMs.toFloat()) }
            androidx.compose.material3.Slider(
                value = sync,
                onValueChange = { sync = (it / 10f).toInt() * 10f },
                onValueChangeFinished = { container.store.update { it.copy(beatSyncMs = sync.toInt()) } },
                valueRange = -300f..300f,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Show the score", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                androidx.compose.material3.Switch(
                    checked = settings.beatShowHud,
                    onCheckedChange = { on -> container.store.update { it.copy(beatShowHud = on) } },
                )
            }
        }
    }
}

@Composable
private fun OptionLabel(text: String) {
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.85f))
}

/** A row of equal chips; the chosen one is filled with the accent. */
@Composable
private fun OptionChips(labels: List<String>, selected: Int, accent: Color, onPick: (Int) -> Unit) {
    Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label ->
            Surface(
                shape = RoundedCornerShape(50),
                color = if (i == selected) accent.copy(alpha = 0.95f) else Color.White.copy(alpha = 0.14f),
                contentColor = Color.White,
                modifier = Modifier.weight(1f).clickable {
                    AeroSounds.play(AeroSounds.Kind.Tap)
                    onPick(i)
                },
            ) {
                Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 9.dp).fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}
