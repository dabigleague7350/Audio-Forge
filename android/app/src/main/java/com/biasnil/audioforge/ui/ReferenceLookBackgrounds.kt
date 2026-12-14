package com.biasnil.audioforge.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.delay
import com.biasnil.audioforge.R

private val AURORA_REFERENCES = listOf(
    R.drawable.theme_aurora_01,
    R.drawable.theme_aurora_02,
    R.drawable.theme_aurora_03,
    R.drawable.theme_aurora_04,
    R.drawable.theme_aurora_05,
    R.drawable.theme_aurora_06,
    R.drawable.theme_aurora_07,
    R.drawable.theme_aurora_08,
    R.drawable.theme_aurora_09,
    R.drawable.theme_aurora_10,
)

private val METRO_REFERENCES = listOf(
    R.drawable.theme_metro_01,
    R.drawable.theme_metro_02,
    R.drawable.theme_metro_03,
    R.drawable.theme_metro_04,
    R.drawable.theme_metro_05,
    R.drawable.theme_metro_06,
    R.drawable.theme_metro_07,
    R.drawable.theme_metro_08,
    R.drawable.theme_metro_09,
    R.drawable.theme_metro_10,
)

private val DARK_AERO_REFERENCES = listOf(
    R.drawable.theme_dark_aero_01,
    R.drawable.theme_dark_aero_02,
    R.drawable.theme_dark_aero_03,
    R.drawable.theme_dark_aero_04,
    R.drawable.theme_dark_aero_05,
    R.drawable.theme_dark_aero_06,
    R.drawable.theme_dark_aero_07,
    R.drawable.theme_dark_aero_08,
    R.drawable.theme_dark_aero_09,
    R.drawable.theme_dark_aero_10,
)

private val TECHNOZEN_REFERENCES = listOf(
    R.drawable.theme_technozen_01,
    R.drawable.theme_technozen_02,
    R.drawable.theme_technozen_03,
    R.drawable.theme_technozen_04,
    R.drawable.theme_technozen_05,
    R.drawable.theme_technozen_06,
    R.drawable.theme_technozen_07,
    R.drawable.theme_technozen_08,
    R.drawable.theme_technozen_09,
    R.drawable.theme_technozen_10,
)

/** Aurora uses the actual ten supplied reference wallpapers, changing gently rather than drawing a generic sky. */
@Composable
fun AuroraReferenceBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) = ReferenceImageBackground(modifier, AURORA_REFERENCES, light, veil, tint, bubbles = true)

/** Metro keeps its flat graphic wallpapers clean: no glass bubbles are drawn over the reference images. */
@Composable
fun MetroReferenceBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) = ReferenceImageBackground(modifier, METRO_REFERENCES, light, veil, tint, bubbles = false)

/** Dark Aero uses the supplied glossy black, blue and violet artwork. */
@Composable
fun DarkAeroReferenceBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) = ReferenceImageBackground(modifier, DARK_AERO_REFERENCES, light, veil, tint, bubbles = true)

/** Technozen uses the supplied lime, glass and futuristic-room artwork. */
@Composable
fun TechnozenReferenceBackground(
    modifier: Modifier = Modifier,
    light: Boolean = false,
    veil: Color = Color.Black.copy(alpha = 0.12f),
    tint: Color? = null,
) = ReferenceImageBackground(modifier, TECHNOZEN_REFERENCES, light, veil, tint, bubbles = true)

@Composable
private fun ReferenceImageBackground(
    modifier: Modifier,
    images: List<Int>,
    light: Boolean,
    veil: Color,
    tint: Color?,
    bubbles: Boolean,
) {
    val animated = LocalBackdropAnimated.current
    var imageIndex by remember(images) { mutableIntStateOf(0) }
    LaunchedEffect(images, animated) {
        if (!animated || images.size < 2) {
            imageIndex = 0
            return@LaunchedEffect
        }
        while (true) {
            delay(32_000L)
            imageIndex = (imageIndex + 1) % images.size
        }
    }

    val bubbleClock = rememberInfiniteTransition(label = "referenceLookBubbles").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(240_000, easing = LinearEasing)),
        label = "referenceLookBubbleClock",
    )

    Box(modifier.fillMaxSize()) {
        Crossfade(
            targetState = imageIndex,
            animationSpec = tween(durationMillis = 1_600, easing = LinearEasing),
            label = "referenceWallpaper",
        ) { index ->
            Image(
                painter = painterResource(images[index]),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            // A subtle theme-aware veil protects text contrast without hiding the supplied artwork.
            drawRect((if (light) Color.White else Color.Black).copy(alpha = 0.16f))
            if (tint != null) drawRect(tint.copy(alpha = 0.08f))
            drawRect(veil)
            drawRect(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.58f to Color.Transparent,
                    1f to (if (light) Color.White else Color.Black).copy(alpha = 0.16f),
                )
            )
            if (bubbles) {
                BackdropTouch.version
                drawBubbleField(AERO_BUBBLES, if (animated) bubbleClock.value else 0.18f, animated)
                drawBackdropTouchEffect()
            }
        }
    }
    if (bubbles) BackdropTouchTimer()
}
