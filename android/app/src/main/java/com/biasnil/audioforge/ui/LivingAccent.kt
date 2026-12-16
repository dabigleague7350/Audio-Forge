package com.biasnil.audioforge.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.PI
import kotlin.math.sin

/** Three soft lights over every background, in the colour of the playing cover (else the theme's colour). */
@Composable
fun LivingAccent() {
    val playback = LocalAppContainer.current.playback
    val track by remember { playback.state.map { it.current }.distinctUntilChanged() }.collectAsStateWithLifecycle(initialValue = null)
    val cover = track?.let { rememberCoverArt(it, decodeSize = 64.dp).value }
    val fromCover = remember(cover) { cover?.themeColor() }
    val colour by animateColorAsState(fromCover ?: MaterialTheme.colorScheme.primary, tween(900), label = "livingAccent")
    val moving = LocalBackdropAnimated.current
    val clock = rememberInfiniteTransition(label = "livingAccentDrift")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(40_000, easing = LinearEasing)), label = "drift")
    Canvas(Modifier.fillMaxSize()) {
        val t = if (moving) clock.value else 0f
        for (k in 0..2) {
            val a = 2.0 * PI * (t + k / 3f)
            val centre = Offset(size.width * (0.15f + 0.35f * k + 0.12f * sin(a).toFloat()), size.height * (0.12f + 0.38f * k + 0.06f * sin(a * 2).toFloat()))
            val radius = size.width * 0.65f
            drawCircle(Brush.radialGradient(listOf(colour.copy(alpha = 0.30f), Color.Transparent), center = centre, radius = radius), radius, centre)
        }
    }
}
