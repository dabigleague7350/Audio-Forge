package com.biasnil.audioforge.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.biasnil.audioforge.R

/** A locally bundled, optimized image with its original Danbooru post identifier. */
private data class VocaloidArtwork(val resource: Int, val postId: Int, val rating: String = "G")

/**
 * Curated images from the archive uploaded for this patch. These are kept as independent cards rather
 * than replacing the small character stickers: many are full illustrations or group compositions.
 */
private val VOCALOID_ARTWORKS = listOf(
    VocaloidArtwork(R.drawable.vocaloid_art_12540067, 12540067),
    VocaloidArtwork(R.drawable.vocaloid_art_12540069, 12540069),
    VocaloidArtwork(R.drawable.vocaloid_art_12540152, 12540152),
    VocaloidArtwork(R.drawable.vocaloid_art_12544943, 12544943),
    VocaloidArtwork(R.drawable.vocaloid_art_12549133, 12549133),
    VocaloidArtwork(R.drawable.vocaloid_art_12549719, 12549719),
    VocaloidArtwork(R.drawable.vocaloid_art_12553917, 12553917),
    VocaloidArtwork(R.drawable.vocaloid_art_12555362, 12555362),
    VocaloidArtwork(R.drawable.vocaloid_art_12555962, 12555962),
    VocaloidArtwork(R.drawable.vocaloid_art_12556069, 12556069),
    VocaloidArtwork(R.drawable.vocaloid_art_12556111, 12556111),
    VocaloidArtwork(R.drawable.vocaloid_art_12556330, 12556330),
    VocaloidArtwork(R.drawable.vocaloid_art_12557189, 12557189),
    VocaloidArtwork(R.drawable.vocaloid_art_12557276, 12557276),
    VocaloidArtwork(R.drawable.vocaloid_art_12557300, 12557300),
    VocaloidArtwork(R.drawable.vocaloid_art_12558280, 12558280),
    VocaloidArtwork(R.drawable.vocaloid_art_12564379, 12564379),
    VocaloidArtwork(R.drawable.vocaloid_art_12564387, 12564387),
    VocaloidArtwork(R.drawable.vocaloid_art_12565832, 12565832),
    VocaloidArtwork(R.drawable.vocaloid_art_12568170, 12568170),
    VocaloidArtwork(R.drawable.vocaloid_art_12570002, 12570002),
    VocaloidArtwork(R.drawable.vocaloid_art_12571128, 12571128),
    VocaloidArtwork(R.drawable.vocaloid_art_12577726, 12577726),
    VocaloidArtwork(R.drawable.vocaloid_art_12583508, 12583508),
    VocaloidArtwork(R.drawable.vocaloid_art_12587641, 12587641),
    VocaloidArtwork(R.drawable.vocaloid_art_12590494, 12590494),
    VocaloidArtwork(R.drawable.vocaloid_art_12606147, 12606147),
    VocaloidArtwork(R.drawable.vocaloid_art_12619361, 12619361),
    VocaloidArtwork(R.drawable.vocaloid_art_12626978, 12626978),
    VocaloidArtwork(R.drawable.vocaloid_art_12654656, 12654656),
    VocaloidArtwork(R.drawable.vocaloid_art_12661132, 12661132),
    VocaloidArtwork(R.drawable.vocaloid_art_12664890, 12664890),
    VocaloidArtwork(R.drawable.vocaloid_art_12671472, 12671472),
    VocaloidArtwork(R.drawable.vocaloid_art_12681818, 12681818),
    VocaloidArtwork(R.drawable.vocaloid_art_12682047, 12682047),
    VocaloidArtwork(R.drawable.vocaloid_art_12690603, 12690603),
    VocaloidArtwork(R.drawable.vocaloid_art_12695206, 12695206),
    VocaloidArtwork(R.drawable.vocaloid_art_12699759, 12699759),
    VocaloidArtwork(R.drawable.vocaloid_art_12701691, 12701691),
    VocaloidArtwork(R.drawable.vocaloid_art_12710163, 12710163),
    VocaloidArtwork(R.drawable.vocaloid_art_12713377, 12713377),
    VocaloidArtwork(R.drawable.vocaloid_art_12722525, 12722525),
    VocaloidArtwork(R.drawable.vocaloid_art_12739141, 12739141),
    VocaloidArtwork(R.drawable.vocaloid_art_12745109, 12745109),
    VocaloidArtwork(R.drawable.vocaloid_art_12745256, 12745256),
    VocaloidArtwork(R.drawable.vocaloid_art_12766941, 12766941),
    VocaloidArtwork(R.drawable.vocaloid_art_12770434, 12770434),
    VocaloidArtwork(R.drawable.vocaloid_art_12773064, 12773064),
    VocaloidArtwork(R.drawable.vocaloid_art_12773510, 12773510),
    VocaloidArtwork(R.drawable.vocaloid_art_12774050, 12774050),
    VocaloidArtwork(R.drawable.vocaloid_art_12776380, 12776380),
    VocaloidArtwork(R.drawable.vocaloid_art_12776749, 12776749),
    VocaloidArtwork(R.drawable.vocaloid_art_12777191, 12777191),
    VocaloidArtwork(R.drawable.vocaloid_art_12777271, 12777271),
    VocaloidArtwork(R.drawable.vocaloid_art_12777291, 12777291),
    VocaloidArtwork(R.drawable.vocaloid_art_12777320, 12777320),
    VocaloidArtwork(R.drawable.vocaloid_art_12778507, 12778507),
    VocaloidArtwork(R.drawable.vocaloid_art_12779594, 12779594),
    VocaloidArtwork(R.drawable.vocaloid_art_12780082, 12780082),
    VocaloidArtwork(R.drawable.vocaloid_art_12780683, 12780683),
    VocaloidArtwork(R.drawable.vocaloid_art_12780700, 12780700),
    VocaloidArtwork(R.drawable.vocaloid_art_12780707, 12780707),
    VocaloidArtwork(R.drawable.vocaloid_art_12780738, 12780738),
    VocaloidArtwork(R.drawable.vocaloid_art_12780784, 12780784),
    VocaloidArtwork(R.drawable.vocaloid_art_12782757, 12782757),
    VocaloidArtwork(R.drawable.vocaloid_art_12782807, 12782807),
    VocaloidArtwork(R.drawable.vocaloid_art_12782841, 12782841),
    VocaloidArtwork(R.drawable.vocaloid_art_12783024, 12783024),
    VocaloidArtwork(R.drawable.vocaloid_art_12783075, 12783075),
    VocaloidArtwork(R.drawable.vocaloid_art_12783094, 12783094),
    VocaloidArtwork(R.drawable.vocaloid_art_12783119, 12783119),
    VocaloidArtwork(R.drawable.vocaloid_art_12783266, 12783266),
    VocaloidArtwork(R.drawable.vocaloid_art_12784018, 12784018),
    VocaloidArtwork(R.drawable.vocaloid_art_12784068, 12784068),
    VocaloidArtwork(R.drawable.vocaloid_art_12784083, 12784083),
    VocaloidArtwork(R.drawable.vocaloid_art_12784160, 12784160),
    VocaloidArtwork(R.drawable.vocaloid_art_12784186, 12784186),
    VocaloidArtwork(R.drawable.vocaloid_art_12784200, 12784200),
    VocaloidArtwork(R.drawable.vocaloid_art_12785299, 12785299),
    VocaloidArtwork(R.drawable.vocaloid_art_12785302, 12785302),
    VocaloidArtwork(R.drawable.vocaloid_art_12785327, 12785327),
    VocaloidArtwork(R.drawable.vocaloid_art_12785454, 12785454),
    VocaloidArtwork(R.drawable.vocaloid_art_12785683, 12785683),
    VocaloidArtwork(R.drawable.vocaloid_art_12786154, 12786154),
    VocaloidArtwork(R.drawable.vocaloid_art_12786231, 12786231),
    VocaloidArtwork(R.drawable.vocaloid_art_12786570, 12786570),
    VocaloidArtwork(R.drawable.vocaloid_art_12786573, 12786573),
    VocaloidArtwork(R.drawable.vocaloid_art_12788685, 12788685),
    VocaloidArtwork(R.drawable.vocaloid_art_12789270, 12789270),
    VocaloidArtwork(R.drawable.vocaloid_art_12789953, 12789953),
    VocaloidArtwork(R.drawable.vocaloid_art_12790471, 12790471),
    VocaloidArtwork(R.drawable.vocaloid_art_12790522, 12790522),
    VocaloidArtwork(R.drawable.vocaloid_art_12792132, 12792132),
    VocaloidArtwork(R.drawable.vocaloid_art_12792341, 12792341),
    VocaloidArtwork(R.drawable.vocaloid_art_12792376, 12792376),
    VocaloidArtwork(R.drawable.vocaloid_art_12794326, 12794326),
    VocaloidArtwork(R.drawable.vocaloid_art_12796015, 12796015),
    VocaloidArtwork(R.drawable.vocaloid_art_12796429, 12796429),
    VocaloidArtwork(R.drawable.vocaloid_art_12797081, 12797081),
    VocaloidArtwork(R.drawable.vocaloid_art_12798288, 12798288),
    VocaloidArtwork(R.drawable.vocaloid_art_12798371, 12798371),
    VocaloidArtwork(R.drawable.vocaloid_art_12798694, 12798694),
)

/** Swipeable gallery for the guest tab. Every card can be opened, then traced to its source post. */
@Composable
internal fun VocaloidArtGallery(accent: Color) {
    var preview by remember { mutableStateOf<VocaloidArtwork?>(null) }
    var selectedRating by rememberSaveable { mutableStateOf("G") }
    var sensitiveUnlocked by rememberSaveable { mutableStateOf(false) }
    var showSensitiveNotice by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val visibleArtworks = remember(selectedRating) { VOCALOID_ARTWORKS.filter { it.rating == selectedRating } }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("Artwork collection", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(
                "${visibleArtworks.size} illustrations · swipe sideways, then tap a card to inspect it.",
                color = Color.White.copy(alpha = 0.70f),
                fontSize = 12.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = selectedRating == "G", onClick = { selectedRating = "G" }, label = { Text("G · General") })
                FilterChip(
                    selected = selectedRating == "S",
                    onClick = { if (sensitiveUnlocked) selectedRating = "S" else showSensitiveNotice = true },
                    label = { Text(if (sensitiveUnlocked) "S · Sensitive" else "S · Sensitive · locked") },
                )
            }
            Text(
                "G is the default. S stays hidden until you explicitly enable it. The archive did not include source ratings, so no S artwork is bundled.",
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 11.sp,
            )
        }
        if (visibleArtworks.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = Color.White.copy(alpha = 0.08f),
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("S lane is currently empty", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(
                        "No sensitive artwork is bundled in this build. Add only age-appropriate images with verified source ratings and redistribution permission. The S filter is ready for that future collection.",
                        color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp,
                    )
                }
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(visibleArtworks, key = { it.postId }) { artwork ->
                    Column(
                        Modifier
                            .width(142.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable {
                                AeroSounds.play(AeroSounds.Kind.Tap)
                                preview = artwork
                            }
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(166.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(Color.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(artwork.resource),
                                contentDescription = "Vocal-synth artwork from Danbooru post ${artwork.postId}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth().height(166.dp),
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("POST #${artwork.postId}", color = Color.White.copy(alpha = 0.86f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(artwork.rating, color = Color(0xFF9DE8D6), fontSize = 10.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
        Text(
            "The four compact guest stickers remain on Home and in golden-bubble reactions. Gallery artwork is loaded locally; the original 176 MB source archive is never bundled.",
            color = Color.White.copy(alpha = 0.68f),
            fontSize = 12.sp,
        )
    }

    preview?.let { artwork ->
        Dialog(onDismissRequest = { preview = null }) {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF111A2A),
            ) {
                Column(
                    Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 520.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(artwork.resource),
                            contentDescription = "Vocal-synth artwork from Danbooru post ${artwork.postId}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp),
                        )
                    }
                    Text("Danbooru post #${artwork.postId} · local ${artwork.rating} lane", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(
                        "The ZIP did not include Danbooru rating or artist-license metadata. G/S here are visual-screening labels only, not verified source ratings. Check the original post and artist terms before public redistribution.",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = {
                            try {
                                uriHandler.openUri("https://danbooru.donmai.us/posts/${artwork.postId}")
                            } catch (_: Exception) {
                                // Keep the preview usable when no browser handler is available.
                            }
                        }) { Text("Open source post", color = accent) }
                        TextButton(onClick = { preview = null }) { Text("Close", color = Color.White) }
                    }
                }
            }
        }
    }

    if (showSensitiveNotice) {
        AlertDialog(
            onDismissRequest = { showSensitiveNotice = false },
            title = { Text("Show sensitive artwork?") },
            text = { Text("The S lane is reserved for age-appropriate sensitive artwork with verified source ratings and redistribution permission. The supplied archive did not include that metadata, so this build currently has no S images.") },
            confirmButton = {
                TextButton(onClick = {
                    sensitiveUnlocked = true
                    selectedRating = "S"
                    showSensitiveNotice = false
                }) { Text("Show S artwork") }
            },
            dismissButton = {
                TextButton(onClick = { showSensitiveNotice = false }) { Text("Keep G only") }
            },
        )
    }
}
