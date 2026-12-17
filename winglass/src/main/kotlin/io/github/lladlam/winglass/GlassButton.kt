package io.github.lladlam.winglass

import io.github.lladlam.winglass.glass.resolvedToolbarInk
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil
import androidx.compose.ui.graphics.layer.drawLayer

import io.github.lladlam.winglass.glass.LocalDesktopBottomContact
import io.github.lladlam.winglass.glass.LocalBottomControlContactMemberActive

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.core.LocalGlassContentColor
import io.github.lladlam.winglass.glass.ConvexCapsule
import io.github.lladlam.winglass.glass.LocalGlassBackdrop
import io.github.lladlam.winglass.glass.NavigationGlassMaterial
import io.github.lladlam.winglass.glass.GlassSurface as MaterialGlassSurface
import io.github.lladlam.winglass.glass.inspectDragGestures
import io.github.lladlam.winglass.glass.render.Backdrop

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
    val colors = LocalGlassColors.current
    val backdrop = LocalGlassBackdrop.current
    val ink = resolvedToolbarInk(colors, backdrop, enabled)
    val original = if (ink.content != colors.content) ink.content else MaterialTheme.colorScheme.onSurface
    val color = original.copy(alpha = if (enabled) 1f else .38f)
    DesktopButtonSurface(onClick, modifier.heightIn(min = size.height.dp), enabled, backdrop,
        ConvexCapsule, Color.Unspecified, color) {
        Row(
            modifier = Modifier.padding(horizontal = size.horizontalPadding.dp).retainMenuAnchorForeground(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(color = color)) { content() }
        }
    }
}

@Composable
internal fun DesktopButtonSurface(
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    backdrop: Backdrop,
    shape: Shape,
    tint: Color,
    contentColor: Color,
    sampleBackdrop: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    nativeNavigationFlex: Boolean = false,
    material: NavigationGlassMaterial? = null,
    cornerRadius: Dp = 1000.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val appearance = LocalGlassAppearance.current
    val showMaterialMotion = material == null || (appearance.liquidGlassEnabled && !appearance.reduceTransparency)
    val dark = LocalGlassColors.current.isDark
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val focused by interactions.collectIsFocusedAsState()
    val scope = rememberCoroutineScope()
    val motion = remember(scope) { DesktopButtonMotion(scope) }
    var measured by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current.density
    val motionSpec by rememberUpdatedState<(Boolean) -> DesktopButtonSpring> { pressed ->
        desktopButtonSpring(pressed, nativeNavigationFlex, maxOf(measured.width, measured.height) / density)
    }
    LaunchedEffect(enabled) { if (!enabled) motion.cancel() }
    LaunchedEffect(focused) {
        if (!focused) motion.up(DesktopButtonPressOwner.Keyboard, motionSpec(false))
    }
    val clickable = if (onLongClick != null) Modifier.combinedClickable(
        interactionSource = interactions, indication = null, enabled = enabled, role = Role.Button,
        onLongClick = onLongClick, onClick = onClick,
    ) else Modifier.clickable(
        interactionSource = interactions, indication = null, enabled = enabled, role = Role.Button, onClick = onClick,
    )
    val input = if (!enabled || !showMaterialMotion) Modifier else Modifier
        .onPreviewKeyEvent {
            if (it.key == Key.Enter || it.key == Key.NumPadEnter || it.key == Key.Spacebar || it.key == Key.DirectionCenter) {
                if (it.type == KeyEventType.KeyDown) motion.down(DesktopButtonPressOwner.Keyboard,
                    Offset(measured.width / 2f, measured.height / 2f), motionSpec(true))
                else if (it.type == KeyEventType.KeyUp) motion.up(DesktopButtonPressOwner.Keyboard, motionSpec(false))
            }
            false // Compose still owns Space/Enter activation, repeats and accessibility actions.
        }
        .pointerInput(motion) {
            try {
                inspectDragGestures(
                    onDragStart = { motion.down(DesktopButtonPressOwner.Pointer, it.position, motionSpec(true)) },
                    onDragEnd = { motion.up(DesktopButtonPressOwner.Pointer, motionSpec(false)) },
                    onDragCancel = { motion.up(DesktopButtonPressOwner.Pointer, motionSpec(false)) },
                ) { event, _ -> motion.move(event.position) }
            } finally {
                motion.up(DesktopButtonPressOwner.Pointer, motionSpec(false))
            }
        }
    val ring = if (focused && enabled) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier
    val group = (LocalDesktopBottomContact.current ?: LocalDesktopToolbarGroup.current)?.takeIf {
        material == null && enabled && tint == Color.Unspecified && sampleBackdrop && it.backdrop === backdrop
    }
    val member = remember { Any() }
    val sources = group?.bottomLens
    val foreground = if (sources != null) rememberGraphicsLayer() else null
    val memberActive = rememberUpdatedState(LocalBottomControlContactMemberActive.current)
    val drive = rememberUpdatedState {
        if (appearance.liquidGlassEnabled) DesktopToolbarLiftDrive(motion.pressProgress, motion.offset,
            motion.glowProgress, nativeNavigationFlex) else DesktopToolbarLiftDrive()
    }
    val livePress = remember(motion) { { motion.pressProgress + motion.offset.x + motion.offset.y } }
    DisposableEffect(group, member) {
        onDispose { group?.release(member); sources?.removeNeighbor(member) }
    }
    val hitPlane = modifier.onSizeChanged { measured = it }.then(input).then(clickable)
    val visualTransform = Modifier.graphicsLayer {
            if (enabled && appearance.liquidGlassEnabled && showMaterialMotion) {
                val transform = desktopButtonTransform(size, this.density, motion.pressProgress,
                    motion.offset, nativeNavigationFlex)
                translationX = transform.translation.x
                translationY = transform.translation.y
                scaleX = transform.scaleX
                scaleY = transform.scaleY
            } else {
                translationX = 0f
                translationY = 0f
                scaleX = 1f
                scaleY = 1f
            }
        }.then(ring)
    val buttonContent: @Composable BoxScope.() -> Unit = {
        // Draw after material and before the caption. OpticalGlassSurface clips to [shape].
        Box(Modifier.matchParentSize().drawWithContent {
            if (enabled && group?.menuTransfer?.let { member in it.keys && it.replacesLive } != true) {
                // The upstream material sample has press feedback, not the
                // standard desktop button's hover wash. Keep its resting tone
                // independent of pointer entry/exit and preserve keyboard focus.
                if (material == null && hovered) drawRect(Brush.verticalGradient(listOf(
                    if (dark) Color.White.copy(alpha = .09f) else Color.Black.copy(alpha = .055f),
                    Color.Transparent,
                )))
                if (showMaterialMotion && motion.glowProgress > .001f && group?.sharesBottomPress(member, density) != true &&
                    group?.sharesTopPress(member, density) != true) {
                    drawDesktopButtonGlow(motion.position, motion.glowProgress, motion.dissipationProgress,
                        dark, tint.takeIf { it != Color.Unspecified })
                }
            }
            drawContent()
        })
        val environment = LocalGlassColors.current
        val ink = resolvedToolbarInk(environment, backdrop, group != null)
        CompositionLocalProvider(LocalContentColor provides contentColor, LocalGlassColors provides ink,
            LocalGlassContentColor provides (if (ink != environment) contentColor else LocalGlassContentColor.current)) {
            val recording = if (sources != null && foreground != null) Modifier
                .onGloballyPositioned { sources.placeNeighbor(member, foreground, it) { memberActive.value() } }
                .drawWithContent {
                    if (sources.capturing && memberActive.value() && size.width >= 1f && size.height >= 1f) {
                        val original = this
                        val previous = drawContext.canvas
                        foreground.record(Density(density, fontScale), layoutDirection,
                            IntSize(ceil(size.width).toInt(), ceil(size.height).toInt())) {
                            original.drawContext.canvas = drawContext.canvas
                            try { original.drawContent() } finally { original.drawContext.canvas = previous }
                        }
                        sources.recordNeighbor(member)
                        drawLayer(foreground)
                    } else drawContent()
                } else Modifier
            val menuRecording = if (group != null && sources == null)
                Modifier.retainToolbarMenuForeground(group, member) else Modifier
            if (material != null) content(this)
            else Box(
                Modifier.align(Alignment.Center).then(recording).then(menuRecording),
                // Grouped toolbar members can propagate a minimum height equal to the whole
                // hit target. Center the caption inside that space, not just this box.
                contentAlignment = Alignment.Center,
                content = content,
            )
        }
    }
    if (group == null) {
        MaterialGlassSurface(hitPlane.then(visualTransform), backdrop = backdrop, sampleBackdrop = sampleBackdrop,
            material = material ?: NavigationGlassMaterial.RegularSmall,
            cornerRadius = cornerRadius, shape = shape, tint = tint, content = buttonContent)
    } else {
        val press = { ToolbarContactPress(motion.position, motion.glowProgress, motion.dissipationProgress) }
        if (sources == null) {
            Box(hitPlane.onGloballyPositioned {
                group.place(member, it, livePress, { memberActive.value() }, press, topDrive = { drive.value() })
            }, propagateMinConstraints = true) {
                Box(Modifier.drawWithContent {
                    val pose = group.topButtonPose(member, density) ?: drive.value().transform(size, density)
                    // The draw observes every group member. Input and the menu anchor stay put.
                    withTransform({
                        translate(pose.translation.x, pose.translation.y)
                        scale(pose.scaleX, pose.scaleY, center)
                    }) { this@drawWithContent.drawContent() }
                }.then(ring).clip(shape), propagateMinConstraints = true, content = buttonContent)
            }
        } else {
            Box(hitPlane.then(visualTransform).onGloballyPositioned {
                group.place(member, it, livePress, { memberActive.value() }, press)
            }.clip(shape), content = buttonContent)
        }
    }

}
