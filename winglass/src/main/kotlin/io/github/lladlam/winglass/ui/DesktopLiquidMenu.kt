package io.github.lladlam.winglass.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.desktopMenuContentTransform
import io.github.lladlam.winglass.DesktopMenuPortalBuffers
import io.github.lladlam.winglass.DesktopMenuAnchorPortal
import io.github.lladlam.winglass.DesktopMenuGaussianCache
import io.github.lladlam.winglass.DesktopMenuGeometry
import io.github.lladlam.winglass.ToolbarMenuOutline
import io.github.lladlam.winglass.ToolbarSharedPress
import io.github.lladlam.winglass.menuFaceOptics
import io.github.lladlam.winglass.menuFaceTint
import io.github.lladlam.winglass.menuOpticalDarkFraction
import io.github.lladlam.winglass.menuMaterialProgress
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.drawGlass
import io.github.lladlam.winglass.drawDesktopMenuShadow
import io.github.lladlam.winglass.glass.LiquidMenuMorphMotion
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.core.LocalGlassAppearance
import kotlin.math.roundToInt

private class MenuPlacement {
    var coordinates: LayoutCoordinates? = null
    var origin by mutableStateOf(Offset.Zero)
    var screenOffset by mutableStateOf(Offset.Zero)
    var target by mutableStateOf<Rect?>(null)
}

/** The popup body and source capsule share one refracting field in the original scene. */
@Composable
internal fun DesktopLiquidMenu(
    visible: Boolean,
    onDismiss: () -> Unit,
    backdrop: Backdrop,
    anchor: Rect,
    preferredBelow: Boolean,
    center: Boolean,
    alignStart: Boolean,
    maxHeight: Dp,
    maxWidth: Dp = 300.dp,
    sides: List<AnchoredSide> = emptyList(),
    onClosed: (() -> Unit)?,
    motion: LiquidMenuMorphMotion,
    mounted: MutableState<Boolean>,
    anchorPortal: DesktopMenuAnchorPortal? = null,
    morphSource: Rect = anchor,
    toolbarOutline: ToolbarMenuOutline? = null,
    toolbarLight: ((DesktopMenuGeometry, Boolean) -> ToolbarSharedPress?)? = null,
    drag: DesktopMenuDragSession? = LocalDesktopMenuDrag.current,
    rear: MenuStackVisual? = null,
    renderOptics: Boolean = true,
    padding: Dp = 6.dp,
    pane: String = "Menu",
    content: @Composable ColumnScope.() -> Unit,
) {
    val placement = remember { MenuPlacement() }
    val precision = backdrop.frame?.workingRange ?: io.github.lladlam.winglass.GlassWorkingPrecision.Sdr8
    val portal = remember(precision) { DesktopMenuPortalBuffers(precision) }
    val gaussian = remember { DesktopMenuGaussianCache() }
    val dark = LocalGlassColors.current.isDark
    val traceToolbarLight = remember { java.lang.Boolean.getBoolean("winglass.qa.traceTopTabOptics") }
    val appearance = LocalGlassAppearance.current
    val diffusion = appearance.resolvedGlassDiffusion
    val fallback = LocalGlassColors.current.elevatedBackground
    val closed by rememberUpdatedState(onClosed)
    val currentAnchor by rememberUpdatedState(morphSource)
    if (!visible && !mounted.value) return

    DisposableEffect(portal, gaussian) {
        onDispose { portal.close(); gaussian.close() }
    }
    DisposableEffect(Unit) {
        onDispose { mounted.value = false; closed?.invoke() }
    }
    val target = placement.target
    val density = androidx.compose.ui.platform.LocalDensity.current
    val panel = rememberMenuPanelFlex(drag, visible) {
        visible && mounted.value && motion.frame.contentProgress >= MenuPanelReadyProgress
    }
    SideEffect {
        panel.bounds = target?.translate(placement.screenOffset) ?: Rect.Zero
        panel.opensAbove = target?.let { it.bottom <= anchor.top } == true
    }
    fun elasticFrame() = motion.frame.let {
        rear?.frame(elasticMenuFrame(it, panel.transform(it.contentProgress.coerceIn(0f, 1f)), panel.pivot.pivotFractionY))
            ?: elasticMenuFrame(it, panel.transform(it.contentProgress.coerceIn(0f, 1f)), panel.pivot.pivotFractionY)
    }
    val corner = with(density) { (if (rear != null) 34.dp else 24.dp).toPx() }
    LaunchedEffect(visible, target != null, density) {
        val firstTarget = placement.target
        if (firstTarget == null) {
            if (!visible) mounted.value = false
            return@LaunchedEffect
        }
        if (!mounted.value) {
            if (!visible) return@LaunchedEffect
            motion.initialize(currentAnchor, firstTarget, corner, density.density)
            mounted.value = true
        }
        motion.animateTo(visible)
        if (!visible) {
            mounted.value = false
            placement.target = null
        }
    }
    LaunchedEffect(target, corner) {
        if (mounted.value && target != null) motion.animateToTarget(target, corner)
    }
    LaunchedEffect(morphSource) { if (mounted.value) motion.updateSource(morphSource) }

    GlasmioOverlay(dismiss = onDismiss.takeIf { visible }, pane = pane) {
        val frame = backdrop.frame
        val retainPaint = frame?.retainMenuPaint == true && renderOptics && !DisableMenuCaptureRevision
        val sourceRevision = remember(frame) { mutableLongStateOf(0L) }
        if (frame != null && retainPaint) DisposableEffect(frame) {
            var revision = 0L
            val detach = frame.observeHostFrame { sourceRevision.longValue = ++revision }
            onDispose { detach() }
        }
        // Keep animated menu paint separate from the source draw. Generic foreground
        // surfaces retain the original draw path and their first-frame behavior.
        val materialLayer = if (retainPaint) Modifier.graphicsLayer() else Modifier
        Layout(
            modifier = Modifier.fillMaxSize().then(materialLayer)
                .onGloballyPositioned {
                    placement.coordinates = it
                    placement.origin = it.positionInWindow()
                    placement.screenOffset = it.localToScreen(Offset.Zero) - placement.origin
                }
                .drawWithContent {
                    if (mounted.value) {
                        sourceRevision.longValue
                        val m = elasticFrame()
                        val g = DesktopMenuGeometry(m, placement.origin, toolbarOutline)
                        val light = toolbarLight?.invoke(g, g.menuOpticalDarkFraction(dark)?.let { it >= .5f } ?: dark)
                        if (TraceAdaptiveMenuTone && toolbarOutline != null) println(
                            "WG_MENU_TONE shown=$visible from=${toolbarOutline.adaptiveToneAtAcquisition} " +
                                "progress=${m.contentProgress} edge=${g.menuOpticalDarkFraction(dark)} " +
                                "body=${g.incoming.left},${g.incoming.top},${g.incoming.right},${g.incoming.bottom}",
                        )
                        if (traceToolbarLight && light != null) println(
                            "${if (toolbarOutline == null) "EXTERNAL_MENU_PRESS" else "TOP_MENU_PRESS"} " +
                                "${light.center.x} ${light.center.y} ${light.opacity.y} ${m.sourceOpacity}",
                        )
                        drawDesktopMenuFace(g.copy(toolbarPress = light), placement.coordinates, frame.takeIf { renderOptics },
                            dark, diffusion, fallback, gaussian)
                        anchorPortal?.draw(this, motion.sourceBounds, m, placement.origin)
                    }
                    drawContent()
                },
            content = {
                Column(
                    Modifier.desktopMenuPanelGesture(drag, panel).graphicsLayer {
                        val targetBounds = placement.target
                        if (targetBounds != null && mounted.value) {
                            val m = elasticFrame()
                            val transform = desktopMenuContentTransform(targetBounds, m.bounds, m.contentZoom)
                            transformOrigin = TransformOrigin(0f, 0f)
                            translationX = transform.topLeft.x - targetBounds.left
                            translationY = transform.topLeft.y - targetBounds.top
                            scaleX = transform.scale.x
                            scaleY = transform.scale.y
                        }
                    }.drawWithContent {
                        val body = placement.target
                        if (mounted.value && body != null) {
                            val m = elasticFrame()
                            val alpha = m.contentProgress * (rear?.contentAlpha ?: 1f)
                            if (rear != null && alpha >= .999f && m.lensHeight <= .08f &&
                                m.portalBlur + m.contentBlur <= .08f &&
                                kotlin.math.abs(m.contentZoom - 1f) <= .001f) {
                                // At rest there is no optical displacement. Staying in the scene
                                // draw path lets an invalidated rear row repaint after Escape
                                // without an offscreen portal replay of the previous frame.
                                drawContent()
                            } else {
                                val g = DesktopMenuGeometry(m, placement.origin, toolbarOutline)
                                val transform = desktopMenuContentTransform(body, m.bounds, m.contentZoom)
                                portal.draw(this, g, transform.copy(topLeft = transform.topLeft - placement.origin),
                                    alpha, gaussian = gaussian.update(g))
                            }
                        }
                    }.blockOutsideTap().verticalScroll(rememberScrollState()).padding(padding),
                    content = { CompositionLocalProvider(LocalDesktopMenuPanel provides panel) { content() } },
                )
            },
        ) { children, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val maxW = minOf(width, maxWidth.roundToPx()).coerceAtLeast(0)
            val maxH = minOf((height - 16.dp.roundToPx()).coerceAtLeast(0), maxHeight.roundToPx())
            val child = children.single().measure(Constraints(
                minWidth = if (rear != null) maxW else minOf(maxW, 160.dp.roundToPx()), maxWidth = maxW, maxHeight = maxH,
            ))
            val origin = placement.origin
            val a = anchor.translate(-origin)
            val pos = GlasmioPopupPosition(null, preferredBelow, center, alignStart, 6.dp.roundToPx(), sides)
                .calculatePosition(IntRect(a.left.roundToInt(), a.top.roundToInt(), a.right.roundToInt(), a.bottom.roundToInt()),
                    IntSize(width, height), layoutDirection, IntSize(child.width, child.height))
            layout(width, height) {
                if (child.width > 0 && child.height > 0) {
                    placement.target = Rect(origin + Offset(pos.x.toFloat(), pos.y.toFloat()),
                        androidx.compose.ui.geometry.Size(child.width.toFloat(), child.height.toFloat()))
                    child.place(pos.x, pos.y)
                }
            }
        }
    }
}

internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDesktopMenuFace(
    g: DesktopMenuGeometry,
    coord: LayoutCoordinates?,
    frame: io.github.lladlam.winglass.BackdropFrame?,
    dark: Boolean,
    diffusion: Float,
    fallback: androidx.compose.ui.graphics.Color,
    gaussian: DesktopMenuGaussianCache,
    shadowAlpha: Float = 1f,
) {
    val m = g.frame
    drawDesktopMenuShadow(g, shadowAlpha * g.menuMaterialProgress)
    val source = frame?.sourceCoordinates
    val shader = frame?.shader
    if (coord?.isAttached == true && source?.isAttached == true && shader != null) {
        val optics = g.menuFaceOptics(density, dark, diffusion)
        drawGlass(shader, source, coord, 0f, 0f, 0f, g.menuFaceTint(dark, diffusion),
            optics = optics, allowOuterStroke = true, frame = frame, menu = g, menuGaussian = gaussian.update(g))
    } else {
        drawRoundRect(fallback, g.incoming.topLeft, g.incoming.size,
            androidx.compose.ui.geometry.CornerRadius(m.radiusX, m.radiusY))
    }
}

private val TraceAdaptiveMenuTone = java.lang.Boolean.getBoolean("winglass.qa.traceAdaptiveMenuTone")

private val DisableMenuCaptureRevision = java.lang.Boolean.getBoolean("winglass.qa.disableCaptureLayer")
