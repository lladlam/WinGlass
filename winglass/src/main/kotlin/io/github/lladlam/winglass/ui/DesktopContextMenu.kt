package io.github.lladlam.winglass.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.geometry.ContinuousRoundedRectangle
import io.github.lladlam.winglass.glass.GlassSurface
import io.github.lladlam.winglass.glass.LiquidMenuMorphMotion
import io.github.lladlam.winglass.glass.LocalBlurBackdrop
import io.github.lladlam.winglass.glass.NavigationGlassMaterial
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.glass.render.backdrops.LayerBackdrop
import io.github.lladlam.winglass.glass.render.backdrops.layerBackdrop
import io.github.lladlam.winglass.glass.render.backdrops.rememberLayerBackdrop

internal data class DesktopContextMenuTransform(
    val origin: TransformOrigin,
    val scale: Float,
    val translationX: Float,
    val translationY: Float,
)

internal fun desktopContextMenuTransform(
    animationProgress: Float,
    transformOriginProgress: Float,
    opensAbove: Boolean,
    initialTransformOrigin: TransformOrigin?,
    menuScale: Float,
    width: Float,
    height: Float,
): DesktopContextMenuTransform {
    val p = animationProgress.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f
    val pivotProgress = transformOriginProgress.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f
    val start = initialTransformOrigin ?: TransformOrigin(1f, if (opensAbove) 1f else 0f)
    val customScale = menuScale.takeIf { it.isFinite() && it > 0f } ?: 1f
    val moving = TransformOrigin(
        start.pivotFractionX + (.5f - start.pivotFractionX) * pivotProgress,
        start.pivotFractionY + (.5f - start.pivotFractionY) * pivotProgress,
    )
    return DesktopContextMenuTransform(
        moving, (.2f + .8f * p) * customScale,
        (1f - customScale) * (start.pivotFractionX - moving.pivotFractionX) * width,
        (1f - customScale) * (start.pivotFractionY - moving.pivotFractionY) * height,
    )
}

private fun alphaOrZero(value: Float): Float = value.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f

/**
 * Context-panel surface from Glasmio c0c1950 (Apache-2.0), ported to desktop Skia.
 * Its parent owns positioning, visibility, Escape, and outside dismissal. This panel never
 * installs a competing focus trap, so key handling belongs to the surrounding menu host.
 *
 * [onMenuBoundsChanged] and [onMorphReady] receive the stable window-local layout bounds,
 * before the visual scale. [morphMotion] optionally supplies the animated window-space contour.
 * [exportChildBackdrop] captures the glass body, not the item subtree, avoiding feedback.
 * The Android RenderEffect, toolbar portal and shader-program knobs have no desktop equivalent.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlasmioContextMenu(
    visible: Boolean,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBlurBackdrop.current,
    animationProgress: Float = 1f,
    transformOriginProgress: Float = animationProgress,
    menuAlpha: Float = animationProgress,
    contentAlpha: Float = animationProgress,
    shadowAlpha: Float = animationProgress,
    highlightAlpha: Float? = null,
    opensAbove: Boolean = false,
    itemCount: Int = 1,
    compact: Boolean = false,
    heightOverride: Dp? = null,
    menuWidth: Dp = 238.dp,
    menuScale: () -> Float = { 1f },
    exportChildBackdrop: Boolean = true,
    initialTransformOrigin: TransformOrigin? = null,
    onMenuBoundsChanged: ((Rect) -> Unit)? = null,
    morphMotion: LiquidMenuMorphMotion? = null,
    morphSourceAcquired: Boolean = true,
    onMorphReady: ((Rect) -> Unit)? = null,
    morphSourceBackdrop: Backdrop? = null,
    content: @Composable ColumnScope.(LayerBackdrop) -> Unit,
) {
    if (!visible) return
    require(menuWidth.value.isFinite() && menuWidth > 0.dp)
    require(heightOverride == null || (heightOverride.value.isFinite() && heightOverride > 0.dp))
    val inset = if (compact) 6.dp else 10.dp
    val height = heightOverride ?: (itemCount.coerceIn(1, 100) * 44 + (2 * inset.value).toInt()).dp
    val colors = LocalGlassColors.current
    val radius = 34.dp
    val shape = remember(radius) { ContinuousRoundedRectangle(radius) }
    var rest by remember { mutableStateOf<Rect?>(null) }
    val acceptsDrag = rememberUpdatedState(alphaOrZero(menuAlpha) >= .45f && morphSourceAcquired)
    val paneDrag = LocalDesktopMenuDrag.current ?: remember { DesktopMenuDragSession { acceptsDrag.value } }
    val childBackdrop = rememberLayerBackdrop()
    val faceLift = if (colors.isDark) Color.White else Color(0xFF767680)
    val surfaceAlpha = alphaOrZero(menuAlpha)
    val bodyShadow = alphaOrZero(shadowAlpha)
    val itemAlpha = alphaOrZero(contentAlpha)
    val highlightAmount = highlightAlpha?.let(::alphaOrZero) ?: 0f
    Box(
        modifier.size(menuWidth, height).onGloballyPositioned {
            val bounds = it.boundsInWindow()
            if (!bounds.isFinite || bounds.isEmpty || bounds == rest) return@onGloballyPositioned
            rest = bounds
            onMenuBoundsChanged?.invoke(bounds)
            onMorphReady?.invoke(bounds)
        },
    ) {
        Box(Modifier.fillMaxSize().graphicsLayer {
            val morph = morphMotion?.takeIf { it.initialized && morphSourceAcquired }?.frame
            val stable = rest
            if (morph != null && stable != null && morph.bounds.isFinite && !morph.bounds.isEmpty) {
                transformOrigin = TransformOrigin(0f, 0f)
                // The context panel is a standalone body. The full two-lobe optical
                // portal lives in DesktopLiquidMenu, not in this rectangular layer.
                translationX = morph.bounds.left - stable.left
                translationY = morph.bounds.top - stable.top
                scaleX = morph.bounds.width / stable.width
                scaleY = morph.bounds.height / stable.height
            } else {
                val transform = desktopContextMenuTransform(
                    animationProgress, transformOriginProgress, opensAbove, initialTransformOrigin,
                    menuScale(), size.width, size.height,
                )
                transformOrigin = transform.origin
                scaleX = transform.scale
                scaleY = transform.scale
                translationX = transform.translationX
                translationY = transform.translationY
            }
        }) {
            // Only this sibling samples the window and exports its result. Capturing
            // the whole panel would let a child recursively sample itself.
            val opticalSource = if (morphMotion?.initialized == true && morphSourceAcquired) morphSourceBackdrop ?: backdrop else backdrop
            Box(Modifier.fillMaxSize().dropShadow(shape, Shadow(
                radius = 15.dp, spread = 0.dp, color = Color.Black.copy(alpha = .27f * bodyShadow),
                offset = DpOffset(0.dp, if (opensAbove) (-4).dp else 5.dp),
            ))) {
                GlassSurface(
                    Modifier.fillMaxSize()
                        .then(if (exportChildBackdrop) Modifier.layerBackdrop(childBackdrop) else Modifier)
                        .graphicsLayer { alpha = surfaceAlpha },
                    backdrop = opticalSource,
                    material = NavigationGlassMaterial.RegularMedium,
                    cornerRadius = radius,
                    shape = shape,
                ) {
                    if (highlightAmount > 0f) Box(Modifier.fillMaxSize().background(
                        faceLift.copy(alpha = .10f * highlightAmount), shape,
                    ))
                }
            }
            CompositionLocalProvider(LocalDesktopMenuDrag provides paneDrag, LocalOverscrollFactory provides null) {
                Column(
                    Modifier.fillMaxSize().clip(shape).graphicsLayer { alpha = itemAlpha }
                        .verticalScroll(rememberScrollState()).padding(inset),
                ) { content(childBackdrop) }
            }
        }
    }
}
