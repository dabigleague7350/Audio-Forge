package com.biasnil.audioforge.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.R

/**
 * The start screen both minigames share: Bubbles Beat (mode 0) and Tiles Bubbles (mode 1) open on exactly the
 * same page. The song, a switch between the two games, the difficulty, what the song's analysis found, your
 * best run, what the bubbles follow, the sound timing and the lyrics; Play at the top and, at the very end, the
 * test song (Audacity, which ships with the app) with its cover.
 */
@Composable
fun GameStartScreen(
    mode: Int,
    accent: Color,
    songTitle: String,
    songArtist: String,
    playable: Boolean,
    status: String,
    analysing: Boolean,
    startEnabled: Boolean = true,
    onPlay: () -> Unit,
    onTest: () -> Unit,
    onBack: () -> Unit,
) {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val white = Color.White
    val soft = Color.White.copy(alpha = 0.72f)
    val card = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.09f)).padding(horizontal = 16.dp, vertical = 12.dp)
    val gameName = when (mode) {
        0 -> stringResource(R.string.game_name_beat)
        1 -> stringResource(R.string.game_name_tiles)
        3 -> stringResource(R.string.game_name_slice)
        else -> stringResource(R.string.game_name_orbit)
    }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.30f), Color.Black.copy(alpha = 0.55f))))) {
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = onBack) { Icon(AppIcons.Back, contentDescription = stringResource(R.string.back), tint = white) }
                // Tiles Bubbles is a page of its own: a close button on it leaves the game straight away.
                if (mode >= 1) IconButton(onClick = onBack) { Icon(AppIcons.Close, contentDescription = stringResource(R.string.game_close), tint = white) }
            }
            Text(stringResource(R.string.game_minigame_label), color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(gameName, color = white, fontSize = 34.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            NoDescription(
                when (mode) {
                    0 -> stringResource(R.string.game_desc_beat_long)
                    1 -> stringResource(R.string.game_desc_tiles_long)
                    3 -> stringResource(R.string.game_desc_slice_long)
                    else -> stringResource(R.string.game_desc_orbit_long)
                },
                color = soft, fontSize = 14.sp, textAlign = TextAlign.Center,
            )

            // Keep Play / Settings in one fixed position; it should not jump when the page changes.
            GameStartTabs(tab, accent) { tab = it }

            // The page content crossfades and moves only a few pixels: no spring overshoot or layout jump.
            androidx.compose.animation.AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(MotionTokens.contentMs, easing = MotionTokens.softLanding)) +
                        androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(MotionTokens.contentMs, easing = MotionTokens.softLanding)) { it / 24 }) togetherWith
                    (androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(MotionTokens.microMs)) +
                        androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(MotionTokens.microMs)) { -it / 32 })
                },
                label = "gameStartTabContent",
            ) { currentTab ->
                Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // One page at a time: only the chosen page is built, so nothing long has to scroll and draw at once.
            if (currentTab == 0) {
            // The song and what was found in it.
            Column(card, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!playable) {
                    Text(stringResource(R.string.game_play_song_first), color = white, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.game_song_length_hint), color = soft, fontSize = 13.sp, textAlign = TextAlign.Center)
                } else {
                    Text(songTitle, color = white, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2, textAlign = TextAlign.Center)
                    Text(songArtist, color = soft, fontSize = 14.sp, maxLines = 1)
                    Text(if (analysing) stringResource(R.string.game_analysis_listening) else status, color = lerp(accent, white, 0.6f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // Play, right where the eye lands.
            val ready = playable && !analysing && startEnabled
            Box(Modifier.alpha(if (ready) 1f else 0.4f).fillMaxWidth()) {
                GameButton(stringResource(R.string.game_start_action), true, accent) { if (ready) onPlay() }
            }

            // Your best.
            Row(card, horizontalArrangement = Arrangement.SpaceEvenly) {
                GameStat(stringResource(R.string.game_best_score), if (settings.beatBestScore > 0) "%,d".format(settings.beatBestScore) else "\u2013", white, soft)
                GameStat(stringResource(R.string.game_best_combo), if (settings.beatBestCombo > 0) "${settings.beatBestCombo}x" else "\u2013", white, soft)
                GameStat(stringResource(R.string.game_best_rank), settings.beatBestRank.ifEmpty { "\u2013" }, if (settings.beatBestRank.isEmpty()) white else rankColour(settings.beatBestRank), soft)
            }

            // (The test song is pinned to the bottom of the screen, below.)
            if (playable) {
                Column(card, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.game_find_this_song), color = white, fontWeight = FontWeight.SemiBold)
                    SourceLinkButtons(artist = songArtist, title = songTitle, showNote = false)
                }
            }
            Spacer(Modifier.height(220.dp))
            }
            if (currentTab == 1) {
            // Round 12: every option the in-game menu has, here too, from the same list (GameOptions), so the
            // two menus can never disagree. Cards wrap two per row instead of squeezing four names into one.
            Column(card, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.game_difficulty), color = white, fontWeight = FontWeight.SemiBold)
                GameOptionGrid(
                    labels = GameOptions.difficultyLabels(),
                    selected = settings.beatDifficulty,
                    accent = accent,
                    
                    onPick = { GameOptions.setDifficulty(container.store, it) },
                )
                Text(stringResource(R.string.game_combo_multiplier_ceiling, GameOptions.maximumComboMultiplier(settings.beatDifficulty)), color = soft, fontSize = 12.sp)
            }

            // What the notes come from.
            Column(card, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(if (mode == 1) R.string.game_tiles_follow else R.string.game_bubbles_follow), color = white, fontWeight = FontWeight.SemiBold)
                GameOptionGrid(
                    labels = GameOptions.focusLabels(),
                    selected = settings.beatTuneFocus,
                    accent = accent,
                    
                    onPick = { GameOptions.setFocus(container.store, it) },
                )
                Text(
                    stringResource(R.string.game_focus_help),
                    color = soft, fontSize = 12.sp,
                )
            }

            // How fast notes arrive, and how many.
            Column(card, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.game_approach_speed), color = white, fontWeight = FontWeight.SemiBold)
                GameOptionGrid(
                    labels = GameOptions.approachLabels(),
                    selected = settings.beatApproach,
                    accent = accent,
                    onPick = { GameOptions.setApproach(container.store, it) },
                )
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.game_note_density), color = white, fontWeight = FontWeight.SemiBold)
                GameOptionGrid(
                    labels = GameOptions.densityLabels(),
                    selected = settings.beatDensity,
                    accent = accent,
                    
                    onPick = { GameOptions.setDensity(container.store, it) },
                )
            }

            // Timing.
            Column(card, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                var sync by remember(settings.beatSyncMs) { mutableFloatStateOf(settings.beatSyncMs.toFloat()) }
                val shown = sync.toInt()
                Text(stringResource(R.string.game_sound_timing, (if (shown > 0) "+" else "") + shown), color = white, fontWeight = FontWeight.SemiBold)
                Slider(
                    value = sync,
                    onValueChange = { sync = (it / 10f).toInt() * 10f },
                    onValueChangeFinished = { container.store.update { it.copy(beatSyncMs = sync.toInt()) } },
                    valueRange = -300f..300f,
                    colors = SliderDefaults.colors(thumbColor = white, activeTrackColor = accent),
                )
                NoDescription(stringResource(R.string.game_sound_timing_hint), color = soft, fontSize = 12.sp)
            }

            // What shows on screen while you play (these were in the pause menu too; this is their home now).
            Column(card, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.game_on_screen), color = white, fontWeight = FontWeight.SemiBold)
                ScreenToggle(stringResource(R.string.game_score_display), stringResource(R.string.game_score_display_hint), settings.beatShowHud, white, soft, accent) { on ->
                    container.store.update { it.copy(beatShowHud = on) }
                }
                ScreenToggle(stringResource(R.string.game_hit_labels), stringResource(R.string.game_hit_labels_hint), settings.beatShowJudgement, white, soft, accent) { on ->
                    container.store.update { it.copy(beatShowJudgement = on) }
                }
                ScreenToggle(stringResource(R.string.game_result_card), stringResource(R.string.game_result_card_hint), settings.beatResultCard, white, soft, accent) { on ->
                    container.store.update { it.copy(beatResultCard = on) }
                }
            }

            // Lyrics.
            Row(card, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.game_show_lyrics), color = white, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.game_lyrics_hint), color = soft, fontSize = 12.sp)
                }
                Switch(
                    checked = settings.cleanLyrics,
                    onCheckedChange = { on -> container.store.update { it.copy(cleanLyrics = on) } },
                    colors = SwitchDefaults.colors(checkedTrackColor = accent),
                )
            }

            }

                }
            }
        }
        // The test song, slid right down to the very end of the screen: it stays there however long the page is.
        androidx.compose.animation.AnimatedVisibility(
            visible = tab == 0,
            enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(MotionTokens.feedbackMs)) +
                androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(MotionTokens.feedbackMs)) { it / 8 },
            exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(MotionTokens.microMs)),
        ) {
            val coverShape = RoundedCornerShape(18.dp)
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier.size(56.dp).clip(coverShape)
                            .border(1.5.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.8f), accent.copy(alpha = 0.6f))), coverShape),
                    ) {
                        Image(painterResource(R.drawable.minigame_cover), contentDescription = "Audacity cover", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.game_test_song_label), color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("Audacity \u00B7 Track Fusion", color = white, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.game_test_song_info), color = soft, fontSize = 12.sp)
                    }
                }
                GameButton(stringResource(R.string.game_test_action), false, accent) { onTest() }
            }
        }
    }
}

@Composable
private fun GameStartTabs(selected: Int, accent: Color, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).padding(4.dp)) {
        listOf(stringResource(R.string.game_tab_play), stringResource(R.string.game_tab_settings)).forEachIndexed { index, label ->
            val isSelected = index == selected
            val tabFill by androidx.compose.animation.animateColorAsState(
                targetValue = if (isSelected) accent.copy(alpha = 0.90f) else Color.Transparent,
                animationSpec = androidx.compose.animation.core.tween(MotionTokens.feedbackMs, easing = MotionTokens.softLanding),
                label = "gameTabFill",
            )
            val labelColour by androidx.compose.animation.animateColorAsState(
                targetValue = if (isSelected) Color.White else Color.White.copy(alpha = 0.76f),
                animationSpec = androidx.compose.animation.core.tween(MotionTokens.feedbackMs, easing = MotionTokens.softLanding),
                label = "gameTabLabel",
            )
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(50))
                    .background(tabFill)
                    .clickable {
                        if (!isSelected) {
                            AeroSounds.play(AeroSounds.Kind.Tap)
                            onSelect(index)
                        }
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = labelColour, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

@Composable
internal fun GameButton(text: String, filled: Boolean, accent: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier.fillMaxWidth().clip(shape)
            .then(
                if (filled) Modifier.background(Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.7f))))
                else Modifier.background(Color.White.copy(alpha = 0.10f)).border(1.dp, accent.copy(alpha = 0.6f), shape)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
}

@Composable
private fun GameStat(label: String, value: String, colour: Color, soft: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = colour)
        Text(label, fontSize = 12.sp, color = soft)
    }
}

/** One switch of the "On screen" card. */
@Composable
private fun ScreenToggle(title: String, line: String, checked: Boolean, white: Color, soft: Color, accent: Color, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = white)
            Text(line, color = soft, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = accent))
    }
}
