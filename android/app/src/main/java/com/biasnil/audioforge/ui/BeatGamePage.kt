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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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

    // While this page is open it has its own background: the preview song's cover, like Colours follow the cover.
    DisposableEffect(Unit) {
        BeatBubbles.inSection = true
        onDispose { BeatBubbles.inSection = false }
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
            // The album: the cover, then the single's name, artist and kind, like any album page.
            val track = MinigamePreview.track
            val shape = RoundedCornerShape(24.dp)
            Box(
                Modifier
                    .fillMaxWidth(0.72f)
                    .align(Alignment.CenterHorizontally)
                    .aspectRatio(1f)
                    .clip(shape)
                    .border(1.dp, Color.White.copy(alpha = 0.35f), shape),
            ) {
                Image(
                    painter = painterResource(R.drawable.minigame_cover),
                    contentDescription = "${track.album} cover",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(track.album, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(track.artist, style = MaterialTheme.typography.titleMedium, color = accent)
                Text(
                    "${MinigamePreview.ALBUM_KIND} \u00B7 ${track.genre} \u00B7 1 song, 0:39",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) { BigButton("Play", filled = true, accent = accent) { playSong() } }
                Box(Modifier.weight(1f)) { BigButton("Play the game", filled = false, accent = accent) { startRun(useOwnMusic = false) } }
            }

            // The track list, like an album's: number, title, artist and length; tap to play it.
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
                        Text(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    Text("0:39", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(10.dp))
                    Icon(AppIcons.Play, contentDescription = "Play", tint = accent, modifier = Modifier.size(24.dp))
                }
            }

            // How hard: Easy is the default and only follows the main tune.
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(glassColor())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Difficulty", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Easy", "Normal", "Hard").forEachIndexed { level, name ->
                        val chosen = settings.beatDifficulty == level
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .then(
                                    if (chosen) Modifier.background(accent)
                                    else Modifier.background(glassColor(0.10f)).border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(50))
                                )
                                .clickable {
                                    AeroSounds.play(AeroSounds.Kind.Tap)
                                    container.store.update { it.copy(beatDifficulty = level) }
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                name,
                                fontWeight = FontWeight.SemiBold,
                                color = if (chosen) Color.White else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                Text(
                    when (settings.beatDifficulty) {
                        0 -> "Easy: small bubbles."
                        1 -> "Normal: medium bubbles."
                        else -> "Hard: big bubbles."
                    } + " It works the same for every song; the bubbles just follow the music.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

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
                    "A bubble appears on the main notes of the song, with a ring closing in on it. Tap the bubble just as the ring touches it. While the game is on, the ordinary background bubbles are gone and Colours follow the cover switches itself off.",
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
