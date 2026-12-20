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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biasnil.audioforge.R

/**
 * The start screen both minigames share: Bubbles Beat (mode 0) and Tiles Beat (mode 1) open on exactly the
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
    onSwitchMode: ((Int) -> Unit)? = null,
    onPlay: () -> Unit,
    onTest: () -> Unit,
    onBack: () -> Unit,
) {
    val container = LocalAppContainer.current
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val white = Color.White
    val soft = Color.White.copy(alpha = 0.72f)
    val card = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.09f)).padding(horizontal = 16.dp, vertical = 12.dp)
    val gameName = when (mode) { 0 -> "Bubbles Beat"; 1 -> "Tiles Beat"; else -> "Bubbles Orbit" }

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
                IconButton(onClick = onBack) { Icon(AppIcons.Back, contentDescription = "Back", tint = white) }
                // Tiles Beat is a page of its own: a close button on it leaves the game straight away.
                if (mode >= 1) IconButton(onClick = onBack) { Icon(AppIcons.Close, contentDescription = "Close", tint = white) }
            }
            Text("MINIGAME", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(gameName, color = white, fontSize = 34.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            Text(
                when (mode) {
                    0 -> "Glass bubbles bloom on the music. Tap each one as its ring closes and build an uninterrupted combo."
                    1 -> "Bubbles fall down four lanes to your song. Tap the lane as the ring reaches the pad; long notes become holds."
                    else -> "Steer a shell around the ring. Bubbles drift in from the edge and reach the ring on the beat: point a finger at where each one lands to catch it. Fast passages come as a quick sweep around the ring."
                },
                color = soft, fontSize = 14.sp, textAlign = TextAlign.Center,
            )

            // Optional switch between the two games (not used any more: each game has its own page).
            if (onSwitchMode != null) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.10f)).padding(4.dp)) {
                    listOf("Bubbles Beat", "Tiles Beat").forEachIndexed { i, label ->
                        val on = i == mode
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(50))
                                .background(if (on) accent.copy(alpha = 0.85f) else Color.Transparent)
                                .clickable { if (!on) { AeroSounds.play(AeroSounds.Kind.Tap); onSwitchMode(i) } }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text(label, color = white, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                    }
                }
            }

            // One page at a time: only the chosen page is built, so nothing long has to scroll and draw at once.
            if (tab != 0) GameStartTabs(tab, accent) { tab = it }

            if (tab == 0) {
            // The song and what was found in it.
            Column(card, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!playable) {
                    Text("Play a song first", color = white, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Your own songs need to be at least 20 seconds long (not radio). Or try the test song at the bottom.", color = soft, fontSize = 13.sp, textAlign = TextAlign.Center)
                } else {
                    Text(songTitle, color = white, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2, textAlign = TextAlign.Center)
                    Text(songArtist, color = soft, fontSize = 14.sp, maxLines = 1)
                    Text(if (analysing) "Listening to the song\u2026" else status, color = lerp(accent, white, 0.6f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // Play, right where the eye lands.
            val ready = playable && !analysing
            Box(Modifier.alpha(if (ready) 1f else 0.4f).fillMaxWidth()) {
                GameButton("Play $gameName", true, accent) { if (ready) onPlay() }
            }
            GameStartTabs(tab, accent) { tab = it }

            // Your best.
            Row(card, horizontalArrangement = Arrangement.SpaceEvenly) {
                GameStat("Best score", if (settings.beatBestScore > 0) "%,d".format(settings.beatBestScore) else "\u2013", white, soft)
                GameStat("Best combo", if (settings.beatBestCombo > 0) "${settings.beatBestCombo}x" else "\u2013", white, soft)
                GameStat("Best rank", settings.beatBestRank.ifEmpty { "\u2013" }, if (settings.beatBestRank.isEmpty()) white else rankColour(settings.beatBestRank), soft)
            }

            // (The test song is pinned to the bottom of the screen, below.)
            Spacer(Modifier.height(130.dp))
            }
            if (tab == 1) {
            // Difficulty: three cards, each with its bubble at the real relative size.
            Column(card, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Difficulty", color = white, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val names = listOf("Easy", "Normal", "Hard", "Extreme")
                    val lines = when (mode) {
                        0 -> listOf("Smaller targets, gentle movement", "Balanced size and movement", "More variation and challenge", "Tiny rings, wild paths, no mercy")
                        1 -> listOf("Slow fall, calm lanes", "Quicker fall, any lane", "Fast fall, chords", "Very fast fall, many chords")
                        else -> listOf("Longer windows, relaxed chains", "Balanced chain spacing", "Tighter rhythm, quicker routes", "Relentless chains, wide sweeps")
                    }
                    val sizes = listOf(34, 38, 42, 46)
                    names.forEachIndexed { i, name ->
                        val chosen = settings.beatDifficulty == i
                        val shape = RoundedCornerShape(16.dp)
                        Column(
                            Modifier.weight(1f).clip(shape)
                                .background(if (chosen) accent.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.06f))
                                .border(if (chosen) 2.dp else 1.dp, if (chosen) accent else Color.White.copy(alpha = 0.2f), shape)
                                .clickable { AeroSounds.play(AeroSounds.Kind.Tap); container.store.update { it.copy(beatDifficulty = i) } }
                                .padding(vertical = 10.dp, horizontal = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Canvas(Modifier.size(50.dp)) {
                                val r = sizes[i].dp.toPx() / 2f
                                val c = Offset(size.width / 2f, size.height / 2f)
                                drawCircle(accent.copy(alpha = 0.22f), radius = r, center = c)
                                drawCircle(Color.White.copy(alpha = 0.85f), radius = r, center = c, style = Stroke(2.dp.toPx()))
                                drawCircle(Color.White.copy(alpha = 0.4f), radius = size.width / 2f - 1.dp.toPx(), center = c, style = Stroke(1.5.dp.toPx()))
                            }
                            Text(name, color = if (chosen) accent else white, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                            Text(lines[i], color = soft, fontSize = 11.sp, textAlign = TextAlign.Center, minLines = 4)
                        }
                    }
                }
            }

            // What the notes come from.
            Column(card, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Notes follow", color = white, fontWeight = FontWeight.SemiBold)
                val sources = listOf("Melody", "Rhythm", "Mix", "Everything")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    sources.forEachIndexed { index, label ->
                        SegmentedButton(
                            selected = settings.beatTuneFocus == index,
                            onClick = { container.store.update { it.copy(beatTuneFocus = index) } },
                            shape = SegmentedButtonDefaults.itemShape(index, sources.size),
                        ) { Text(label, maxLines = 1, fontSize = 12.sp) }
                    }
                }
                Text(
                    "Mix listens to bass, chords, melody and highs separately, so no single instrument takes over, and adds notes where the song plays on quietly. Melody and Rhythm favour one side. Everything keeps every note the song offers, from every part at once. This is frequency-band detection, not stem separation.",
                    color = soft, fontSize = 12.sp,
                )
            }

            // How early the bubbles show.
            Column(card, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Approach speed", color = white, fontWeight = FontWeight.SemiBold)
                val speeds = listOf("Slow", "Normal", "Fast", "Furious")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    speeds.forEachIndexed { index, label ->
                        SegmentedButton(
                            selected = settings.beatApproach == index,
                            onClick = { container.store.update { it.copy(beatApproach = index) } },
                            shape = SegmentedButtonDefaults.itemShape(index, speeds.size),
                        ) { Text(label, maxLines = 1, fontSize = 12.sp) }
                    }
                }
                Text("How early a bubble shows before its note. Furious leaves the least time to see it coming.", color = soft, fontSize = 12.sp)
            }

            // How many notes get a bubble.
            Column(card, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Note density", color = white, fontWeight = FontWeight.SemiBold)
                val densities = listOf("Sparse", "Normal", "Dense")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    densities.forEachIndexed { index, label ->
                        SegmentedButton(
                            selected = settings.beatDensity == index,
                            onClick = {
                                com.biasnil.audioforge.audio.NoteMap.density = index
                                container.store.update { it.copy(beatDensity = index) }
                            },
                            shape = SegmentedButtonDefaults.itemShape(index, densities.size),
                        ) { Text(label, maxLines = 1, fontSize = 12.sp) }
                    }
                }
                Text("Sparse keeps only the strongest notes, Dense lets in more of the small ones. Works in every minigame.", color = soft, fontSize = 12.sp)
            }

            // Bubble size on top of the difficulty (Bubbles Beat).
            if (mode == 0) Column(card, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Bubble size", color = white, fontWeight = FontWeight.SemiBold)
                val bubbleSizes = listOf("Small", "Normal", "Large")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    bubbleSizes.forEachIndexed { index, label ->
                        SegmentedButton(
                            selected = settings.beatSize == index,
                            onClick = { container.store.update { it.copy(beatSize = index) } },
                            shape = SegmentedButtonDefaults.itemShape(index, bubbleSizes.size),
                        ) { Text(label, maxLines = 1, fontSize = 12.sp) }
                    }
                }
                Text("Changes the size of every bubble, whatever the difficulty.", color = soft, fontSize = 12.sp)
            }

            // Timing.
            Column(card, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                var sync by remember(settings.beatSyncMs) { mutableFloatStateOf(settings.beatSyncMs.toFloat()) }
                val shown = sync.toInt()
                Text("Sound timing: " + (if (shown > 0) "+" else "") + shown + " ms", color = white, fontWeight = FontWeight.SemiBold)
                Slider(
                    value = sync,
                    onValueChange = { sync = (it / 10f).toInt() * 10f },
                    onValueChangeFinished = { container.store.update { it.copy(beatSyncMs = sync.toInt()) } },
                    valueRange = -300f..300f,
                    colors = SliderDefaults.colors(thumbColor = white, activeTrackColor = accent),
                )
                Text("Sound before the ring closes: move it later (+). Sound after it: earlier (-). Bluetooth usually needs a later setting.", color = soft, fontSize = 12.sp)
            }

            // Lyrics.
            Row(card, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Show the lyrics", color = white, fontWeight = FontWeight.SemiBold)
                    Text("Time-synced lyrics while you play, in the game and in Clear mode. Songs without them show nothing.", color = soft, fontSize = 12.sp)
                }
                Switch(
                    checked = settings.cleanLyrics,
                    onCheckedChange = { on -> container.store.update { it.copy(cleanLyrics = on) } },
                    colors = SwitchDefaults.colors(checkedTrackColor = accent),
                )
            }

            }
            if (tab == 2) {
            // How it works.
            Column(card, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("How it works", color = white, fontWeight = FontWeight.SemiBold)
                Text(
                    when (mode) {
                        0 -> "Tap each bubble as its ring closes: 300 on the beat, 100 a little off, 50 barely. Every hit raises the combo and multiplies your points. Keep the bubbles readable and follow the music, not a hold gesture."
                        1 -> "Tap the lane as a tile reaches its pad. Long notes are holds: keep your finger down until the bar ends. Chords can arrive together on stronger passages."
                        else -> "Swipe through each connected group in the numbered order. Each bubble is judged against its own beat; a clean chain keeps your combo alive. Gold bubbles give bonus points. Your rank comes from accuracy: SS, S, A, B, C or D."
                    },
                    color = soft, fontSize = 13.sp,
                )
            }

            // Find the song elsewhere.
            Column(card, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Find this song on", color = white, fontWeight = FontWeight.SemiBold)
                SourceLinkButtons(artist = songArtist, title = songTitle)
            }

            }
            if (tab == 3) {
                Column(card, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Guest cast", color = white, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Miku, Teto, Neru and Gumi keep the same Home and golden-bubble identities. The hidden encore appears after you find one.",
                        color = soft, fontSize = 12.sp,
                    )
                    AnimeRoster()
                }
                VocaloidArtGallery(accent)
            }
        }
        // The test song, slid right down to the very end of the screen: it stays there however long the page is.
        if (tab == 0) {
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
                        Text("TEST SONG", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("Audacity \u00B7 Track Fusion", color = white, fontWeight = FontWeight.Bold)
                        Text("41 seconds, comes with the app", color = soft, fontSize = 12.sp)
                    }
                }
                GameButton("Test it", false, accent) { onTest() }
            }
        }
    }
}

@Composable
private fun GameStartTabs(selected: Int, accent: Color, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.10f)).padding(4.dp)) {
        listOf("Play", "Settings", "Info", "Guests").forEachIndexed { index, label ->
            val isSelected = index == selected
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(50))
                    .background(if (isSelected) accent.copy(alpha = 0.85f) else Color.Transparent)
                    .clickable {
                        if (!isSelected) {
                            AeroSounds.play(AeroSounds.Kind.Tap)
                            onSelect(index)
                        }
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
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
