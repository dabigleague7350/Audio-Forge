package com.biasnil.audioforge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.biasnil.audioforge.audio.NoteMap
import com.biasnil.audioforge.data.AppStore

/**
 * Round 12: the minigame options in one place, so the start screen's Settings tab and the dark in-game
 * menu always offer the same choices with the same names, and write the same settings.
 */
internal object GameOptions {
    @Composable
    fun difficultyLabels(): List<String> = listOf(
        stringResource(R.string.game_difficulty_easy),
        stringResource(R.string.game_difficulty_normal),
        stringResource(R.string.game_difficulty_hard),
        stringResource(R.string.game_difficulty_extreme),
    )

    @Composable
    fun focusLabels(): List<String> = listOf(
        stringResource(R.string.game_focus_melody),
        stringResource(R.string.game_focus_rhythm),
        stringResource(R.string.game_focus_mix),
        stringResource(R.string.game_focus_everything),
    )

    @Composable
    fun approachLabels(): List<String> = listOf(
        stringResource(R.string.game_approach_slow),
        stringResource(R.string.game_difficulty_normal),
        stringResource(R.string.game_approach_fast),
        stringResource(R.string.game_approach_furious),
    )

    @Composable
    fun densityLabels(): List<String> = listOf(
        stringResource(R.string.game_density_sparse),
        stringResource(R.string.game_difficulty_normal),
        stringResource(R.string.game_density_dense),
        stringResource(R.string.game_density_every),
    )

    // Combo-based score multiplier ceilings by difficulty: Easy 3x, Normal 5x, Hard 7x, Extreme 10x.
    private val comboCaps = intArrayOf(50, 100, 150, 225)
    fun comboBonus(combo: Int, difficulty: Int): Int =
        minOf(combo.coerceAtLeast(0), comboCaps[difficulty.coerceIn(0, 3)]) / 25
    fun comboMultiplier(combo: Int, difficulty: Int): Float = 1f + comboBonus(combo, difficulty)
    fun maximumComboMultiplier(difficulty: Int): Int = 1 + comboCaps[difficulty.coerceIn(0, 3)] / 25

    fun setDifficulty(store: AppStore, i: Int) = store.update { it.copy(beatDifficulty = i.coerceIn(0, 3)) }
    fun setFocus(store: AppStore, i: Int) = store.update { it.copy(beatTuneFocus = i.coerceIn(0, 3)) }
    fun setApproach(store: AppStore, i: Int) = store.update { it.copy(beatApproach = i.coerceIn(0, 3)) }
    fun setDensity(store: AppStore, i: Int) {
        // Density 3 is the unrestricted “Every” mode; NoteMap uses 0..2 for its tuned presets.
        val choice = i.coerceIn(0, 3)
        NoteMap.density = choice
        store.update { it.copy(beatDensity = choice) }
    }
}

/**
 * A choice as a grid of equal cards: the name, and an optional short line under it. Cards wrap two per row
 * on narrow screens (or when they carry a description), so no label is ever cut off.
 */
@Composable
internal fun GameOptionGrid(
    labels: List<String>,
    selected: Int,
    accent: Color,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    lines: List<String>? = null,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val minCell = if (lines != null) 136.dp else 60.dp
        val fit = ((maxWidth + 8.dp) / (minCell + 8.dp)).toInt().coerceAtLeast(1)
        // Balanced rows: 4 -> 4 or 2+2, 3 -> 3 or 2+1, never 3+1.
        val perRow = when {
            fit >= labels.size -> labels.size
            labels.size == 4 && fit >= 2 -> 2
            else -> fit.coerceAtMost(labels.size)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            labels.indices.chunked(perRow).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { i ->
                        val chosen = i == selected
                        val shape = RoundedCornerShape(14.dp)
                        Column(
                            Modifier
                                .weight(1f)
                                .heightIn(min = if (lines != null) 58.dp else 42.dp)
                                .clip(shape)
                                .background(if (chosen) accent.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.07f))
                                .border(if (chosen) 2.dp else 1.dp, if (chosen) accent else Color.White.copy(alpha = 0.18f), shape)
                                .clickable { AeroSounds.play(AeroSounds.Kind.Tap); onPick(i) }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                        ) {
                            Text(
                                labels[i],
                                color = Color.White,
                                fontWeight = if (chosen) FontWeight.Black else FontWeight.Bold,
                                fontSize = if (labels.size >= 4 && lines == null) 12.sp else 14.sp,
                                maxLines = 1,
                                softWrap = false,
                                textAlign = TextAlign.Center,
                            )
                            if (lines != null && i < lines.size) {
                                Text(
                                    lines[i],
                                    color = Color.White.copy(alpha = 0.70f),
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                    // Keep the last row's cards the same width as the ones above it.
                    repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** A small left-aligned heading for one option group in the game menus. */
@Composable
internal fun GameOptionHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        color = Color.White.copy(alpha = 0.70f),
        fontSize = 11.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 1.4.sp,
        modifier = modifier.fillMaxWidth().padding(top = 6.dp),
    )
}
