package io.github.lladlam.winglass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.glass.ConvexCapsule
import io.github.lladlam.winglass.glass.GlassSurface as MaterialGlassSurface

// Glasmio's text-button sizes and horizontal padding (Copyright 2026 NEORUAA, Apache-2.0).
enum class GlassButtonSize(internal val height: Int, internal val horizontalPadding: Int) {
    Small(28, 10),
    Medium(34, 12),
    Large(50, 20),
}

/** A glass button with Compose focus, keyboard activation and accessibility semantics. */
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: GlassButtonSize = GlassButtonSize.Medium,
    content: @Composable RowScope.() -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val hovered by interactions.collectIsHoveredAsState()
    val focused by interactions.collectIsFocusedAsState()
    val tintAlpha by animateFloatAsState(
        targetValue = when {
            pressed -> 0.65f
            hovered -> 0.46f
            else -> 0.32f
        },
        animationSpec = spring(dampingRatio = 0.8f),
    )
    val focusRing = if (focused) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
        else Modifier
    MaterialGlassSurface(
        modifier = modifier.then(focusRing).clickable(
            interactionSource = interactions,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick,
        ),
        cornerRadius = 1000.dp,
        shape = ConvexCapsule,
        tint = MaterialTheme.colorScheme.surface.copy(alpha = tintAlpha.coerceIn(0f, 1f)),
    ) {
        Row(
            modifier = Modifier.heightIn(min = size.height.dp).padding(horizontal = size.horizontalPadding.dp)
                .retainMenuAnchorForeground(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val style = MaterialTheme.typography.labelLarge
            val color = MaterialTheme.colorScheme.onSurface
            ProvideTextStyle(style.copy(color = color.copy(alpha = if (enabled) 1f else 0.38f))) {
                content()
            }
        }
    }
}
