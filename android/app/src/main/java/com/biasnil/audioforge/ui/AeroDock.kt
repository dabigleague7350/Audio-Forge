package com.biasnil.audioforge.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.biasnil.audioforge.R

/**
 * The new navigation bar: a floating bar of curved glass with a bright gloss over its top half.
 * Every tab shows its icon with its name underneath; the selected one sits in a glowing glass
 * pill and its icon bounces up. Home is a glossy orb in the Windows 7 and Aero 7 looks.
 *
 *  - Classic: the app's own surface colours and accent.
 *  - Frutiger Aero: aqua glass.
 *  - Windows 7: a full-width taskbar of dark blue glass.
 *  - Aero 7 mix: aqua-to-blue glass that floats like Aero and glows like the taskbar.
 */
@Composable
fun AeroDock(
    items: List<Pair<String, LibraryTab?>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val aero = LocalAeroStyle.current
    val win7 = LocalWin7.current
    val mix = LocalAeroMix.current
    val scheme = MaterialTheme.colorScheme

    val taskbar = win7 && !mix
    val shape = if (taskbar) RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp) else RoundedCornerShape(30.dp)
    val glass: Brush = when {
        mix -> Brush.verticalGradient(listOf(Color(0xCC45B8EE), Color(0xCC1B72C6), Color(0xCC0A3A7C)))
        taskbar -> Brush.verticalGradient(listOf(Color(0xE64A74A6), Color(0xE61C4373), Color(0xE60B2142)))
        aero -> Brush.verticalGradient(listOf(Color(0xCC4FC0EE), Color(0xCC1F86CF), Color(0xCC0B4F90)))
        else -> Brush.verticalGradient(listOf(scheme.surfaceContainerHigh.copy(alpha = 0.96f), scheme.surfaceContainer.copy(alpha = 0.96f)))
    }
    val glassy = aero || win7 || mix
    val onBar = if (glassy) Color.White else scheme.onSurface
    val accent = if (glassy) Color.White else scheme.primary

    val barModifier = if (taskbar) {
        Modifier.fillMaxWidth()
    } else {
        Modifier
            .navigationBarsPadding()
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 8.dp)
            // Under translucent glass a shadow shows through as a dark smudge, so only the solid classic bar gets one.
            .then(if (glassy) Modifier else Modifier.shadow(14.dp, shape, clip = false))
    }

    Box(
        barModifier
            .clip(shape)
            .background(glass)
            .aeroGloss(if (taskbar) 16.dp else 30.dp, strength = if (glassy) 1f else 0f)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = if (glassy) 0.75f else 0.12f), Color.White.copy(alpha = if (glassy) 0.12f else 0.04f))
                ),
                shape = shape,
            )
            .then(if (taskbar) Modifier.navigationBarsPadding() else Modifier)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { (key, tab) ->
                val isSelected = key == selected
                val icon = when {
                    key == HOME_TAB_KEY -> AppIcons.Home
                    tab != null -> tab.icon
                    else -> AppIcons.MoreHoriz
                }
                val label = when {
                    key == HOME_TAB_KEY -> "Home"
                    tab != null -> stringResource(tab.title)
                    else -> stringResource(R.string.tab_more)
                }
                val bounce by animateFloatAsState(
                    targetValue = if (isSelected) 1.18f else 1f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                    label = "dockBounce",
                )
                val lift by animateFloatAsState(
                    targetValue = if (isSelected) -2f else 0f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                    label = "dockLift",
                )
                val pill = RoundedCornerShape(if (taskbar) 8.dp else 22.dp)
                val orb = key == HOME_TAB_KEY && (win7 || mix)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp)
                        .clip(pill)
                        .then(
                            if (isSelected) {
                                Modifier
                                    .background(
                                        if (glassy) {
                                            // A glowing glass capsule: bright at the top, melting into the bar below.
                                            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.36f), Color(0xFFA8EBFF).copy(alpha = 0.10f)))
                                        } else {
                                            Brush.verticalGradient(listOf(scheme.primary.copy(alpha = 0.30f), scheme.primary.copy(alpha = 0.12f)))
                                        }
                                    )
                                    .border(1.dp, Color.White.copy(alpha = if (glassy) 0.70f else 0.0f), pill)
                            } else {
                                Modifier
                            }
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            // Every tab plays the same glass blip a little higher than the one before, so
                            // sliding along the bar plays a tiny rising scale.
                            if (!isSelected) {
                                val position = items.indexOfFirst { it.first == key }.coerceAtLeast(0)
                                AeroSounds.play(AeroSounds.Kind.Dock, 0.88f + 0.08f * position)
                            }
                            onSelect(key)
                        }
                        .padding(top = 7.dp, bottom = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.graphicsLayer {
                            scaleX = bounce
                            scaleY = bounce
                            translationY = lift * density
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (orb) {
                            // The glossy start orb.
                            Box(
                                Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(Color(0xFFB4F0FF), Color(0xFF1F8FE0), Color(0xFF0A3A86)),
                                            center = Offset(30f, 22f),
                                            radius = 70f,
                                        )
                                    )
                                    .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        } else {
                            Icon(
                                icon,
                                contentDescription = label,
                                tint = if (isSelected) accent else onBar.copy(alpha = if (glassy) 0.85f else 0.75f),
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) accent else onBar.copy(alpha = if (glassy) 0.80f else 0.70f),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
