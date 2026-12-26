package com.biasnil.audioforge.ui

import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SingleChoiceSegmentedButtonRowScope
import androidx.compose.material3.SegmentedButton as MaterialSegmentedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/*
 * Frutiger Aero (and Windows 7) controls. In the glass looks every switch, segmented button
 * and radio button is drawn as glossy glass in the theme's accent colour; in the classic look
 * they stay the normal Material ones. The screens call Switch(...), SegmentedButton(...) and
 * RadioButton(...) exactly as before: these functions live in the screens' own package, and
 * the Material imports were removed from the files, so these are the ones that get used.
 */

/** A glass capsule with a glossy orb: the accent glows when on, clear glass when off. */
@Composable
fun Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (!LocalAeroStyle.current) {
        androidx.compose.material3.Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = modifier, enabled = enabled, colors = settingsSwitchColors())
        return
    }
    val accent = MaterialTheme.colorScheme.primary
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "cartoonSwitch",
    )
    val track = RoundedCornerShape(50)
    val ink = Color(0xFF274060)
    Box(
        modifier
            .size(width = 60.dp, height = 34.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(track)
            .background(if (checked) lerp(accent, Color.White, 0.15f) else Color(0xFFAEBBCB))
            .border(3.dp, Color.White, track)
            .then(
                if (onCheckedChange != null && enabled) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Switch,
                    ) {
                        AeroSounds.play(AeroSounds.Kind.Tap)
                        onCheckedChange(!checked)
                    }
                } else {
                    Modifier
                }
            ),
    ) {
        // A round face that smiles when the switch is on.
        Box(
            Modifier
                .padding(4.dp)
                .offset(x = 26.dp * progress)
                .size(26.dp)
                .clip(CircleShape)
                .background(Color.White)
                .drawBehind {
                    val w = size.width
                    drawCircle(ink, w * 0.08f, androidx.compose.ui.geometry.Offset(w * 0.35f, w * 0.38f))
                    drawCircle(ink, w * 0.08f, androidx.compose.ui.geometry.Offset(w * 0.65f, w * 0.38f))
                    if (checked) {
                        drawArc(
                            ink, 20f, 140f, false,
                            topLeft = androidx.compose.ui.geometry.Offset(w * 0.28f, w * 0.38f),
                            size = androidx.compose.ui.geometry.Size(w * 0.44f, w * 0.36f),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(w * 0.08f),
                        )
                    } else {
                        drawLine(ink, androidx.compose.ui.geometry.Offset(w * 0.36f, w * 0.68f), androidx.compose.ui.geometry.Offset(w * 0.64f, w * 0.68f), w * 0.08f)
                    }
                }
        )
    }
}

/** A glass segment: clear glass when not chosen, a glowing accent capsule when chosen. */
@Composable
fun SingleChoiceSegmentedButtonRowScope.SegmentedButton(
    selected: Boolean,
    onClick: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: @Composable () -> Unit,
) {
    if (!LocalAeroStyle.current) {
        MaterialSegmentedButton(selected = selected, onClick = onClick, shape = shape, modifier = modifier, enabled = enabled, label = label,
            colors = androidx.compose.material3.SegmentedButtonDefaults.colors(inactiveContainerColor = androidx.compose.ui.graphics.Color.Transparent))
        return
    }
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier
            .weight(1f)
            .heightIn(min = 42.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(
                if (selected) {
                    Brush.verticalGradient(listOf(lerp(accent, Color.White, 0.30f), accent.copy(alpha = 0.85f)))
                } else {
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.05f)))
                }
            )
            .border(1.dp, Color.White.copy(alpha = if (selected) 0.85f else 0.35f), shape)
            .aeroGloss(21.dp, strength = if (selected) 1f else 0.5f)
            .clickable(enabled = enabled) {
                if (!selected) AeroSounds.play(AeroSounds.Kind.Tap)
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) { label() }
        }
    }
}

/** A glass bead: a ring of glass with a glowing accent orb inside when chosen. */
@Composable
fun RadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (!LocalAeroStyle.current) {
        androidx.compose.material3.RadioButton(selected = selected, onClick = onClick, modifier = modifier, enabled = enabled)
        return
    }
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier
            .size(24.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.26f), Color.White.copy(alpha = 0.06f))))
            .border(1.5.dp, Color.White.copy(alpha = 0.80f), CircleShape)
            .aeroGloss(12.dp, strength = 0.8f)
            .then(if (onClick != null && enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(lerp(accent, Color.White, 0.40f), accent)))
                    .border(1.dp, Color.White.copy(alpha = 0.9f), CircleShape)
            )
        }
    }
}
