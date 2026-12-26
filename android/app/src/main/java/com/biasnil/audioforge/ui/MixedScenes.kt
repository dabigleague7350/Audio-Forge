package com.biasnil.audioforge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer

/**
 * A deliberate two-generation treatment for Aurora, Metro, Dark Aero and Technozen.
 *
 * The first-generation looks in MoreLooks.kt retain the wallpaper detail; the newer scene files add
 * the newer motion, touch response and colour-aware objects. The old scene is held still underneath
 * the animated foreground, so both generations do not run two full-screen animation loops.
 */

private fun specialThemeFallback(scene: Int, light: Boolean): List<Color> = when (scene) {
    1 -> if (light) {
        listOf(Color(0xFFE8F5FF), Color(0xFFDDE7FA), Color(0xFFF7E7F1))
    } else {
        listOf(Color(0xFF06132C), Color(0xFF0A2140), Color(0xFF111B38))
    }
    2 -> if (light) {
        listOf(Color(0xFFFFF0D9), Color(0xFFF0E8F2), Color(0xFFDDEEF5))
    } else {
        listOf(Color(0xFF10243C), Color(0xFF173D60), Color(0xFF14283D))
    }
    3 -> if (light) {
        listOf(Color(0xFFF0F4F9), Color(0xFFDDE6F0), Color(0xFFF8FAFC))
    } else {
        listOf(Color(0xFF080C12), Color(0xFF111A24), Color(0xFF0A111C))
    }
    4 -> if (light) {
        listOf(Color(0xFFF5FFD9), Color(0xFFDDF3AE), Color(0xFFCFE8B7))
    } else {
        listOf(Color(0xFF071B12), Color(0xFF0C2C1D), Color(0xFF153A27))
    }
    else -> if (light) {
        listOf(Color(0xFFF4F7FB), Color(0xFFE5ECF4), Color(0xFFF8FAFC))
    } else {
        listOf(Color(0xFF101722), Color(0xFF182331), Color(0xFF101A27))
    }
}

@Composable
private fun LegacySpecialBackdrop(scene: Int, light: Boolean, tint: Color?) {
    // The legacy layer is artwork, not a second source of dimming. The foreground owns readability.
    val noExtraVeil = Color.Transparent
    CompositionLocalProvider(LocalBackdropAnimated provides false) {
        when (scene) {
            1 -> AuroraBackground(
                modifier = Modifier.fillMaxSize(),
                light = light,
                veil = noExtraVeil,
                tint = tint,
                showBubbles = false,
                showTouchEffects = false,
                listenToTouch = false,
            )
            2 -> MetroBackground(
                modifier = Modifier.fillMaxSize(),
                light = light,
                veil = noExtraVeil,
                tint = tint,
                showTouchEffects = false,
                listenToTouch = false,
            )
            3 -> DarkAeroBackground(
                modifier = Modifier.fillMaxSize(),
                light = light,
                veil = noExtraVeil,
                tint = tint,
                showBubbles = false,
                showTouchEffects = false,
                listenToTouch = false,
            )
            4 -> TechnozenBackground(
                modifier = Modifier.fillMaxSize(),
                light = light,
                veil = noExtraVeil,
                tint = tint,
                showBubbles = false,
                showTouchEffects = false,
                listenToTouch = false,
            )
            else -> Unit
        }
    }
}

/**
 * Blend the original rich wallpaper with the current live scene while preserving one readable veil
 * and one accent-colour pass. [AeroBubbles.skin] uses the same 1..4 IDs as the Appearance selector.
 */
@Composable
internal fun ColourSynced(
    scene: Int,
    tint: Color?,
    light: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val hasLegacyBase = scene in 1..4 && !(scene == 1 && !light)
    val liveAlpha = when (scene) {
        1 -> if (light) 0.48f else 0.54f
        2 -> if (light) 0.58f else 0.56f
        3 -> if (light) 0.60f else 0.58f
        4 -> if (light) 0.62f else 0.60f
        else -> 1f
    }

    Box(
        modifier
            .fillMaxSize()
            // Use a scene-specific deep colour instead of MaterialTheme.background. Some themes map
            // that value to pure black, which made transparent edges flash as a black rectangle.
            .background(Brush.verticalGradient(specialThemeFallback(scene, light)))
            .drawWithContent {
                drawContent()
                // Apply colour-sync once to the finished composite, not separately to each generation.
                if (tint != null) {
                    drawRect(
                        tint,
                        alpha = if (light) 0.20f else 0.24f,
                        blendMode = BlendMode.Color,
                    )
                }
            },
    ) {
        if (hasLegacyBase) {
            LegacySpecialBackdrop(scene, light, null)
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = liveAlpha },
            ) {
                content()
            }
        } else {
            // Dark Aurora already delegates to its original rich AuroraBackground.
            content()
        }
    }
}


// ---------------------------------------------------------------------------------------------------------------
// Core Frutiger looks — preserve the original wallpaper art under the modern live scene.
// ---------------------------------------------------------------------------------------------------------------

private fun coreThemeFallback(scene: Int, light: Boolean): List<Color> = when (scene) {
    0 -> if (light) {
        listOf(Color(0xFFBDEBFF), Color(0xFF77C8F0), Color(0xFFDDF5E5))
    } else {
        listOf(Color(0xFF071B3A), Color(0xFF0A4C88), Color(0xFF062B4D))
    }
    5 -> if (light) {
        listOf(Color(0xFFFFF0B8), Color(0xFFD5EEA0), Color(0xFF83C96B))
    } else {
        listOf(Color(0xFF102719), Color(0xFF163E25), Color(0xFF0B2419))
    }
    6 -> if (light) {
        listOf(Color(0xFFB9F6F4), Color(0xFF65D9E6), Color(0xFF187F9F))
    } else {
        listOf(Color(0xFF063A50), Color(0xFF07576F), Color(0xFF032536))
    }
    else -> if (light) {
        listOf(Color(0xFFF4F7FB), Color(0xFFE5ECF4), Color(0xFFF8FAFC))
    } else {
        listOf(Color(0xFF101722), Color(0xFF182331), Color(0xFF101A27))
    }
}

/**
 * Keep the original Aero, Aqua and Eco wallpaper artwork as a frozen decorative underlay.
 * The current scene on top owns motion, the shared interactive bubble field and touch response.
 * This keeps one set of bubbles and one set of tap targets.
 *
 * Scene IDs: 0 Aero, 5 Eco, 6 Aqua.
 */
@Composable
internal fun CoreRichThemeBlend(
    scene: Int,
    light: Boolean,
    tint: Color?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val legacyAlpha = if (light) 0.78f else 0.62f
    val liveAlpha = when (scene) {
        0 -> if (light) 0.48f else 0.44f
        5 -> if (light) 0.48f else 0.46f
        6 -> if (light) 0.50f else 0.47f
        else -> 1f
    }

    Box(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(coreThemeFallback(scene, light)))
            .drawWithContent {
                drawContent()
                if (tint != null) {
                    drawRect(
                        tint,
                        alpha = if (light) 0.20f else 0.24f,
                        blendMode = BlendMode.Color,
                    )
                }
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = legacyAlpha },
        ) {
            CompositionLocalProvider(LocalBackdropAnimated provides false) {
                when (scene) {
                    0 -> FrutigerAeroBackground(
                        modifier = Modifier.fillMaxSize(),
                        light = light,
                        veil = Color.Transparent,
                        tint = null,
                        showBubbles = false,
                        showTouchEffects = false,
                        dimBackground = false,
                        listenToTouch = false,
                    )
                    5 -> EcoBackground(
                        modifier = Modifier.fillMaxSize(),
                        light = light,
                        veil = Color.Transparent,
                        tint = null,
                        showBubbles = false,
                        showTouchEffects = false,
                        dimBackground = false,
                        listenToTouch = false,
                    )
                    6 -> AquaBackground(
                        modifier = Modifier.fillMaxSize(),
                        light = light,
                        veil = Color.Transparent,
                        tint = null,
                        showBubbles = false,
                        showTouchEffects = false,
                        dimBackground = false,
                        listenToTouch = false,
                    )
                }
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = liveAlpha },
        ) {
            content()
        }
    }
}
