package com.biasnil.audioforge.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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

private data class VocaloidArtwork(
    val resource: Int,
    val postId: Int,
    val kind: String = "ART",
    val caption: String,
    /** Verified source rating when available; null means the original archive omitted its metadata. */
    val sourceRating: String? = null,
    val artist: String? = null,
    val sourceUrl: String? = null,
)

/** Whole original files from the user's archive. No generated images and no synthetic character crops. */
private val VOCALOID_ARTWORKS = listOf(
    VocaloidArtwork(R.drawable.vocaloid_art_12770434, 12770434, caption = "Miku chibi sticker"),
    VocaloidArtwork(R.drawable.vocaloid_art_12773064, 12773064, caption = "Miku portrait"),
    VocaloidArtwork(R.drawable.vocaloid_art_12773510, 12773510, caption = "Miku reaction"),
    VocaloidArtwork(R.drawable.vocaloid_art_12780707, 12780707, caption = "Miku · pink stage", sourceRating = "G", artist = "tomekami", sourceUrl = "https://seiga.nicovideo.jp/seiga/im11705535"),
    VocaloidArtwork(R.drawable.vocaloid_art_12780738, 12780738, caption = "Miku · portrait", sourceRating = "G", artist = "tomekami", sourceUrl = "https://seiga.nicovideo.jp/seiga/im11709184"),
    VocaloidArtwork(R.drawable.vocaloid_art_12783119, 12783119, caption = "Miku illustration"),
    VocaloidArtwork(R.drawable.vocaloid_art_12784083, 12784083, caption = "Miku · soft expression"),
    VocaloidArtwork(R.drawable.vocaloid_art_12784160, 12784160, caption = "Miku school look"),
    VocaloidArtwork(R.drawable.vocaloid_art_12785454, 12785454, caption = "Miku character art"),
    VocaloidArtwork(R.drawable.vocaloid_art_12785683, 12785683, caption = "Miku portrait"),
    VocaloidArtwork(R.drawable.vocaloid_art_12786154, 12786154, caption = "Miku chibi"),
    VocaloidArtwork(R.drawable.vocaloid_art_12789561, 12789561, caption = "Miku illustration"),
    VocaloidArtwork(R.drawable.vocaloid_art_12794326, 12794326, kind = "DUO", caption = "Miku and Teto · original comic"),
    VocaloidArtwork(R.drawable.vocaloid_art_12796429, 12796429, kind = "CAST", caption = "Teto, Gumi, Miku and Neru · ensemble"),
    VocaloidArtwork(R.drawable.vocaloid_art_12796773, 12796773, caption = "Miku · puzzled reaction"),
    VocaloidArtwork(R.drawable.vocaloid_art_12798288, 12798288, kind = "COMIC", caption = "Vocal-synth comic"),
    VocaloidArtwork(R.drawable.vocaloid_art_12798694, 12798694, caption = "Miku illustration"),
    VocaloidArtwork(R.drawable.vocaloid_art_12783266, 12783266, kind = "DUO", caption = "Miku and Kagamine Rin · original duo"),
    VocaloidArtwork(R.drawable.vocaloid_art_12792341, 12792341, caption = "Miku illustration"),
    VocaloidArtwork(R.drawable.vocaloid_art_12796015, 12796015, kind = "MEME", caption = "Miku · normal / sensing danger"),
)

/** Guests gallery: filters reflect supplied metadata, not assumptions based on appearance. */
@Composable
internal fun VocaloidArtGallery(accent: Color) {
    var preview by remember { mutableStateOf<VocaloidArtwork?>(null) }
    var selectedFilter by rememberSaveable { mutableStateOf("All") }
    var sensitiveUnlocked by rememberSaveable { mutableStateOf(false) }
    var showSensitiveNotice by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val visibleArtworks = remember(selectedFilter) {
        when (selectedFilter) {
            "Art" -> VOCALOID_ARTWORKS.filter { it.kind == "ART" || it.kind == "CAST" }
            "Memes" -> VOCALOID_ARTWORKS.filter { it.kind == "MEME" || it.kind == "COMIC" }
            "G" -> VOCALOID_ARTWORKS.filter { it.sourceRating == "G" }
            "S" -> emptyList()
            else -> VOCALOID_ARTWORKS
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Original Vocal-synth artwork", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("${visibleArtworks.size} full-frame images · original archive files, optimized for the app.", color = Color.White.copy(alpha = 0.70f), fontSize = 12.sp)
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf("All", "Art", "Memes", "G", "S").forEach { filter ->
                    val title = when (filter) {
                        "G" -> "G · source verified"
                        "S" -> if (sensitiveUnlocked) "S · empty" else "S · locked"
                        else -> filter
                    }
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = {
                            if (filter == "S" && !sensitiveUnlocked) showSensitiveNotice = true
                            else selectedFilter = filter
                        },
                        label = { Text(title, maxLines = 1) },
                    )
                }
            }
            Text(
                "The G filter contains only posts whose Danbooru General rating was checked. Other images are marked SCREENED because the downloaded archive omitted rating metadata. No S-rated images are bundled.",
                color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp,
            )
        }

        if (visibleArtworks.isEmpty()) {
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = Color.White.copy(alpha = 0.08f)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (selectedFilter == "S") "No S-rated artwork included" else "No source-verified G artwork found", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(
                        if (selectedFilter == "S") "The supplied archive did not contain verifiable S-rated art. This lane stays empty rather than guessing." else "Two posts have a verified Danbooru General rating. Locally screened images remain under All and Art.",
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
                        Modifier.width(150.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.08f))
                            .clickable { AeroSounds.play(AeroSounds.Kind.Tap); preview = artwork }
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(Modifier.fillMaxWidth().height(172.dp).clip(RoundedCornerShape(11.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                            Image(
                                painter = painterResource(artwork.resource),
                                contentDescription = "Full original artwork from Danbooru post ${artwork.postId}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth().height(172.dp),
                            )
                        }
                        NoDescription(artwork.caption, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, textAlign = TextAlign.Center)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("#${artwork.postId}", color = Color.White.copy(alpha = 0.86f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(if (artwork.sourceRating == "G") "SOURCE G" else "SCREENED · ${artwork.kind}", color = Color(0xFF9DE8D6), fontSize = 8.sp, fontWeight = FontWeight.Black, maxLines = 1)
                        }
                    }
                }
            }
        }
        NoDescription(
            "Miku has one solo image; Teto uses a whole Miku–Teto original. Neru and Gumi appear in the single full-cast source image. None of those source images are divided into fake individual portraits.",
            color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp,
        )
    }

    preview?.let { artwork ->
        Dialog(onDismissRequest = { preview = null }) {
            Surface(Modifier.fillMaxWidth().widthIn(max = 520.dp), shape = RoundedCornerShape(24.dp), color = Color(0xFF111A2A)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().heightIn(max = 520.dp).clip(RoundedCornerShape(16.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(artwork.resource),
                            contentDescription = "Original artwork post ${artwork.postId}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp),
                        )
                    }
                    NoDescription(artwork.caption, color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text("Danbooru post #${artwork.postId}", color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp)
                    Text(
                        buildString {
                            append(if (artwork.sourceRating == "G") "Source rating: General (verified)." else "Source rating: not verifiable from the supplied archive.")
                            artwork.artist?.let { append(" Artist: $it.") }
                            append(" Visual screening is not a substitute for artist permission. Check the original terms before redistributing.")
                        },
                        color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp, textAlign = TextAlign.Center,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = {
                            try { uriHandler.openUri(artwork.sourceUrl ?: "https://danbooru.donmai.us/posts/${artwork.postId}") } catch (_: Exception) { }
                        }) { Text(if (artwork.sourceUrl != null) "Open artist source" else "Open source post", color = accent) }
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
            text = { Text("The S lane is reserved for source-verified Sensitive artwork. No matching S-rated files were supplied, so this build does not include any.") },
            confirmButton = { TextButton(onClick = { sensitiveUnlocked = true; selectedFilter = "S"; showSensitiveNotice = false }) { Text("Open empty S lane") } },
            dismissButton = { TextButton(onClick = { showSensitiveNotice = false }) { Text("Cancel") } },
        )
    }
}
