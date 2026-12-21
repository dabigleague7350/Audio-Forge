package com.biasnil.audioforge.ui

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biasnil.audioforge.AppLanguage
import com.biasnil.audioforge.R

/** Values chosen before the first-run intro. All are existing Audio Forge preferences. */
internal data class FirstRunChoices(
    val languageTag: String?,
    val favoriteMascot: String,
    val mascotAutoRotate: Boolean,
    val mascotMotion: Boolean,
    val mascotReactions: Boolean,
    val homeBrowseChips: Boolean,
    val homeBeatCard: Boolean,
    val includePhoneLibrary: Boolean,
    val animeMascot: Boolean,
    val uiSounds: Boolean,
    val mirrorLayout: Boolean,
    val crossfadeEnabled: Boolean,
)

private enum class HomePreset(val title: String, val summary: String, val browse: Boolean, val beatCard: Boolean) {
    Minimal("Minimal", "A quieter Home with more room for your music.", false, false),
    Balanced("Balanced", "A practical mix of library shortcuts and listening space.", true, false),
    Playful("Playful", "Add the Beat Bubbles feature card and all the shortcuts.", true, true),
}

/** A short, skippable-in-spirit setup: choices are optional and can all be changed later in Settings. */
@Composable
internal fun FirstRunSetupWizard(
    initialLanguage: String?,
    initialMirrorLayout: Boolean,
    initialFavorite: String,
    onComplete: (FirstRunChoices) -> Unit,
) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    var language by rememberSaveable { mutableStateOf(initialLanguage ?: "system") }
    var presetName by rememberSaveable { mutableStateOf(HomePreset.Balanced.name) }
    var includePhoneLibrary by rememberSaveable { mutableStateOf(true) }
    var companions by rememberSaveable { mutableStateOf(true) }
    var uiSounds by rememberSaveable { mutableStateOf(true) }
    var mirrorLayout by rememberSaveable { mutableStateOf(initialMirrorLayout || initialLanguage == "ar") }
    var favoriteMascot by rememberSaveable { mutableStateOf(initialFavorite) }
    var mascotAutoRotate by rememberSaveable { mutableStateOf(true) }
    var mascotMotion by rememberSaveable { mutableStateOf(true) }
    var mascotReactions by rememberSaveable { mutableStateOf(true) }
    var crossfade by rememberSaveable { mutableStateOf(false) }

    val preset = HomePreset.entries.firstOrNull { it.name == presetName } ?: HomePreset.Balanced
    val languageTag = language.takeUnless { it == "system" }
    val pageTitles = listOf("Language", "Your Home", "Your essentials", "Ready to listen")
    val accent = Color(0xFF63D9D3)
    val deep = Color(0xFF08233D)
    val cardShape = RoundedCornerShape(28.dp)

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFF061A30), Color(0xFF123D60), Color(0xFF12606B)))),
    ) {
        // Soft, low-cost decorative orbs; no image or animation dependency is required to start the app.
        Box(Modifier.align(Alignment.TopEnd).padding(top = 58.dp, end = 20.dp).size(94.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.045f)))
        Box(Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 46.dp).size(132.dp).clip(CircleShape).background(accent.copy(alpha = 0.09f)))

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("AUDIO FORGE", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.2.sp)
                    Text("Make it yours.", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Black)
                    Text("A few quick choices before the music starts.", color = Color.White.copy(alpha = 0.76f), fontSize = 13.sp)
                    Text("Miku, Teto, Neru and Gumi are your guest cast.", color = accent.copy(alpha = 0.94f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Image(
                    painter = painterResource(R.drawable.vocaloid_miku),
                    contentDescription = "Original full-frame Hatsune Miku artwork from the supplied archive",
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    modifier = Modifier.size(width = 104.dp, height = 122.dp).clip(RoundedCornerShape(18.dp)),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("SETUP  ${page + 1} / 4", color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Text(pageTitles[page].uppercase(), color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                }
                LinearProgressIndicator(
                    progress = { (page + 1) / 4f },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                    color = accent,
                    trackColor = Color.White.copy(alpha = 0.16f),
                )
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = cardShape,
                colors = CardDefaults.cardColors(containerColor = Color(0xFF12314F)),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
            ) {
                AnimatedContent(
                    targetState = page,
                    transitionSpec = {
                        (fadeIn() + slideInHorizontally { it / 10 }) togetherWith
                            (fadeOut() + slideOutHorizontally { -it / 10 })
                    },
                    label = "first-run-page",
                ) { visiblePage ->
                    Column(
                        Modifier.fillMaxWidth().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        when (visiblePage) {
                            0 -> {
                                Text("Choose your language", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                                Text("Pick the language Audio Forge should use. You can change it later in Settings.", color = Color.White.copy(alpha = 0.70f), fontSize = 13.sp)
                                LanguageChoice("System default", language == "system") { language = "system" }
                                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                                AppLanguage.TAGS.forEach { tag ->
                                    LanguageChoice(AppLanguage.nativeName(tag), language == tag) {
                                        language = tag
                                        if (tag == "ar") mirrorLayout = true
                                    }
                                }
                            }
                            1 -> {
                                Text("How should Home feel?", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                                Text("Choose a starting layout. Nothing is permanent; every option stays available in Settings.", color = Color.White.copy(alpha = 0.70f), fontSize = 13.sp)
                                HomePreset.entries.forEach { option ->
                                    val selected = preset == option
                                    Column(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(if (selected) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.07f))
                                            .border(if (selected) 1.5.dp else 1.dp, if (selected) Color(0xFF23A8A2) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                                            .clickable { presetName = option.name }
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(option.title, modifier = Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                            RadioButton(selected = selected, onClick = { presetName = option.name })
                                        }
                                        Text(option.summary, color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp)
                                    }
                                }
                                Text("Who should greet you first?", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    listOf(
                                        "Miku" to Color(0xFF36BFC2),
                                        "Teto" to Color(0xFFD94A63),
                                        "Neru" to Color(0xFFE4B43F),
                                        "Gumi" to Color(0xFF68AE55),
                                    ).forEach { (guest, guestColor) ->
                                        val selected = favoriteMascot == guest
                                        Column(
                                            Modifier.weight(1f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(if (selected) guestColor.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.07f))
                                                .border(if (selected) 1.8.dp else 1.dp, if (selected) guestColor else Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                                                .clickable { favoriteMascot = guest }
                                                .padding(vertical = 10.dp, horizontal = 2.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Box(
                                                Modifier.size(34.dp).clip(CircleShape).background(guestColor),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(guest.take(1), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                                            }
                                            Text(guest, color = Color.White, fontSize = 10.sp, fontWeight = if (selected) FontWeight.Black else FontWeight.Medium)
                                            if (selected) Text("FIRST", color = guestColor, fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                                        }
                                    }
                                }
                                Text("These are character choices, not four cropped portraits. Miku and Teto use supplied full-frame source art; Neru and Gumi use clearly labeled identity cards because no solo images were included.", color = Color.White.copy(alpha = 0.66f), fontSize = 11.sp)
                            }
                            2 -> {
                                Text("Set your essentials", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                                Text("Start with sensible defaults. You can revisit every switch later.", color = Color.White.copy(alpha = 0.70f), fontSize = 13.sp)
                                SetupSwitchRow("Use music on this device", "Include the songs already stored on your phone.", includePhoneLibrary) { includePhoneLibrary = it }
                                SetupSwitchRow("Lively companion", "Show the guest artwork and supportive messages on Home.", companions) { companions = it }
                                SetupSwitchRow("Rotate the guest", "Let Miku, Teto, Neru and Gumi take turns greeting you.", mascotAutoRotate) { mascotAutoRotate = it }
                                SetupSwitchRow("Animate the guest", "Gentle breathing and a small bounce when tapped.", mascotMotion) { mascotMotion = it }
                                SetupSwitchRow("Supportive reactions", "Short music-themed messages; never interrupt playback.", mascotReactions) { mascotReactions = it }
                                SetupSwitchRow("Interface sounds", "Soft taps and page sounds. They duck while music plays.", uiSounds) { uiSounds = it }
                                SetupSwitchRow("Mirror the layout", "Useful for right-to-left reading or a left-handed layout.", mirrorLayout) { mirrorLayout = it }
                                SetupSwitchRow("Crossfade tracks", "Blend the end of one song into the next.", crossfade) { crossfade = it }
                            }
                            else -> {
                                Text("Your listening space is ready", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                                Text("Here is the setup you chose. You can change any of it later without losing your music.", color = Color.White.copy(alpha = 0.70f), fontSize = 13.sp)
                                SummaryRow("Language", languageTag?.let(AppLanguage::nativeName) ?: "System default")
                                SummaryRow("Home layout", preset.title)
                                SummaryRow("Device music", if (includePhoneLibrary) "Included" else "Not included")
                                SummaryRow("First greeting", favoriteMascot)
                                SummaryRow("Companion", if (companions) "On" else "Off")
                                SummaryRow("Guest rotation", if (mascotAutoRotate) "On" else "Off")
                                SummaryRow("Guest animation", if (mascotMotion) "On" else "Off")
                                SummaryRow("Supportive reactions", if (mascotReactions) "On" else "Off")
                                SummaryRow("Interface sounds", if (uiSounds) "On" else "Off")
                                SummaryRow("Right-to-left layout", if (mirrorLayout) "On" else "Off")
                                SummaryRow("Crossfade", if (crossfade) "On" else "Off")
                                Surface(color = accent.copy(alpha = 0.14f), shape = RoundedCornerShape(16.dp)) {
                                    Text(
                                        "Next up: the animated intro, then your library. Your choices remain editable in Settings.",
                                        Modifier.padding(14.dp), color = accent, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (page > 0) {
                    TextButton(
                        onClick = { page-- },
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 13.dp),
                    ) { Text("Back", color = Color.White, fontWeight = FontWeight.Bold) }
                } else {
                    TextButton(
                        onClick = {
                            presetName = HomePreset.Balanced.name
                            favoriteMascot = "Miku"
                            mascotAutoRotate = true
                            mascotMotion = true
                            mascotReactions = true
                            includePhoneLibrary = true
                            companions = true
                            uiSounds = true
                            mirrorLayout = initialMirrorLayout || language == "ar"
                            crossfade = false
                            page = 3
                        },
                    ) { Text("Use defaults", color = Color.White.copy(alpha = 0.88f), fontWeight = FontWeight.Bold) }
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = {
                        if (page < 3) page++ else onComplete(
                            FirstRunChoices(
                                languageTag = languageTag,
                                favoriteMascot = favoriteMascot,
                                mascotAutoRotate = mascotAutoRotate,
                                mascotMotion = mascotMotion,
                                mascotReactions = mascotReactions,
                                homeBrowseChips = preset.browse,
                                homeBeatCard = preset.beatCard,
                                includePhoneLibrary = includePhoneLibrary,
                                animeMascot = companions,
                                uiSounds = uiSounds,
                                mirrorLayout = mirrorLayout,
                                crossfadeEnabled = crossfade,
                            ),
                        )
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = deep),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 13.dp),
                ) {
                    Text(if (page == 3) "Start listening" else "Continue", fontWeight = FontWeight.Black)
                }
            }

            Text(
                "You can revisit these choices anytime in Settings.",
                Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                color = Color.White.copy(alpha = 0.68f), fontSize = 11.sp, textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun LanguageChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 5.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.width(8.dp))
        Text(label, color = Color.White, fontSize = 14.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
private fun SetupSwitchRow(title: String, description: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(description, color = Color.White.copy(alpha = 0.68f), fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp)
        Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}
