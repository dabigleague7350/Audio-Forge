package com.biasnil.audioforge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** One clear destination for the full set of rhythm games, not a shortcut to only Bubbles Beat. */
@Composable
fun GameHubPage(onBack: () -> Unit, onOpenGame: (Page) -> Unit) {
    data class Entry(
        val title: String,
        val type: String,
        val description: String,
        val icon: ImageVector,
        val colors: List<Color>,
        val page: Page,
    )
    val entries = listOf(
        Entry(stringResource(R.string.game_name_beat), stringResource(R.string.game_tag_timing), stringResource(R.string.game_desc_beat), AppIcons.SurroundSound,
            listOf(Color(0xFF075B77), Color(0xFF163D78)), Page.BeatGame),
        Entry(stringResource(R.string.game_name_tiles), stringResource(R.string.game_tag_lanes), stringResource(R.string.game_desc_tiles), AppIcons.LibraryMusic,
            listOf(Color(0xFF65428F), Color(0xFF25366F)), Page.BeatTiles),
        Entry(stringResource(R.string.game_name_orbit), stringResource(R.string.game_tag_steer), stringResource(R.string.game_desc_orbit), AppIcons.Shuffle,
            listOf(Color(0xFF8A4B34), Color(0xFF6C286E)), Page.BeatCatch),
        Entry(stringResource(R.string.game_name_slice), stringResource(R.string.game_tag_swipe), stringResource(R.string.game_desc_slice), AppIcons.Waveform,
            listOf(Color(0xFF145B4B), Color(0xFF244D86)), Page.BeatSlice),
    )
    Column(Modifier.fillMaxSize()) {
        TabHeader(stringResource(R.string.game_hub_title), onBack = onBack, icon = AppIcons.Gamepad)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.game_hub_subtitle), style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            entries.forEachIndexed { index, entry ->
                androidx.compose.animation.AnimatedVisibility(
                    visible = true,
                    enter = androidx.compose.animation.fadeIn(
                        androidx.compose.animation.core.tween(MotionTokens.contentMs, delayMillis = index * 45, easing = MotionTokens.softLanding),
                    ) + androidx.compose.animation.slideInVertically(
                        androidx.compose.animation.core.tween(MotionTokens.contentMs, delayMillis = index * 45, easing = MotionTokens.softLanding),
                    ) { it / 18 },
                ) {
                val shape = RoundedCornerShape(22.dp)
                Column(
                    Modifier.fillMaxWidth().clip(shape)
                        .background(Brush.linearGradient(entry.colors))
                        .border(0.8.dp, Color.White.copy(alpha = 0.22f), shape)
                        .clickable { AeroSounds.play(AeroSounds.Kind.Tap); onOpenGame(entry.page) }
                        .padding(17.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(entry.type, color = Color.White.copy(alpha = 0.68f),
                                style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                            Text(entry.title, color = Color.White, style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Black)
                        }
                        Icon(entry.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    Text(entry.description, color = Color.White.copy(alpha = 0.82f),
                        style = MaterialTheme.typography.bodyMedium)
                }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
