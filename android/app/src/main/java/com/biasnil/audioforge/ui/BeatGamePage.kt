package com.biasnil.audioforge.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
    val accent = MaterialTheme.colorScheme.primary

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
        onBack()
        UiReveal.cleanScreen = true
    }

    Scaffold(topBar = { DetailTopBar("Beat Bubbles", onBack) }) { innerPadding ->
        Column(
            Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // The preview: the cover with the song's name over its bottom edge.
            val shape = RoundedCornerShape(28.dp)
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(shape)
                    .border(1.dp, Color.White.copy(alpha = 0.35f), shape),
            ) {
                Image(
                    painter = painterResource(R.drawable.minigame_cover),
                    contentDescription = "Audacity cover",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xDD020812))))
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                ) {
                    Column {
                        Text("PREVIEW TRACK", color = Color(0xFF6BE4FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(MinigamePreview.track.title, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
                        Text("Beat Bubbles \u00B7 0:39", color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
                    }
                }
            }

            BigButton("Play the preview", filled = true, accent = accent) { startRun(useOwnMusic = false) }
            BigButton("Play with my music", filled = false, accent = accent) { startRun(useOwnMusic = true) }

            // The best run so far.
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(glassColor())
                    .padding(vertical = 16.dp),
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
                    "A bubble appears on every beat of the song, with a ring closing in on it. Tap the bubble just as the ring touches it.",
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
