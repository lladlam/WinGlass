// Geometry and spring channels adapted from Glasmio c0c1950, copyright 2026 NEORUAA (Apache-2.0).
package io.github.lladlam.winglass.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isFinite
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility

import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.DesktopMenuGaussianCache
import io.github.lladlam.winglass.DesktopMenuGeometry
import io.github.lladlam.winglass.core.LocalGlassAppearance
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.glass.LiquidMenuMorphFrame
import io.github.lladlam.winglass.glass.render.Backdrop
import kotlin.math.PI
import kotlin.math.roundToInt

internal val LocalDesktopCascadeItemInteractive = staticCompositionLocalOf { true }
internal val LocalDesktopCascadeTitle = staticCompositionLocalOf { "Menu" }
internal val LocalDesktopCascadeVisual = staticCompositionLocalOf<MenuStackVisual?> { null }

internal class MenuStackVisual(private val geometry: () -> Float) {
    val scale get() = 1f - .03f * geometry().coerceIn(0f, 1f)
    val contentAlpha get() = 1f - .5f * geometry().coerceIn(0f, 1f)
    fun frame(morph: LiquidMenuMorphFrame): LiquidMenuMorphFrame {
        val k = scale
        if (k == 1f) return morph
        val b = morph.bounds
        val dx = b.width * (1f - k) / 2f
        return morph.copy(bounds = Rect(b.left + dx, b.top, b.right - dx, b.top + b.height * k),
            radiusX = morph.radiusX * k, radiusY = morph.radiusY * k)
    }
}

internal data class CascadeSelection(
    val index: Int, val title: String, val source: Rect,
    val original: GlasmioCascadingMenuItem? = null, val wasUnique: Boolean = true,
) {
    fun resolve(items: List<GlasmioCascadingMenuItem>): Int? {
        val exact = items.indexOfFirst { it === original }
        val found = if (exact >= 0) exact
        else if (wasUnique) items.indices.singleOrNull { items[it].title == title }
        else null
        return found?.takeIf { items[it].enabled && items[it].children.isNotEmpty() }
    }
}

private class CascadeIdentity(private val item: GlasmioCascadingMenuItem) {
    override fun equals(other: Any?) = other is CascadeIdentity && other.item === item
    override fun hashCode() = System.identityHashCode(item)
}

internal class DesktopCascadeStage {
    var selected by mutableStateOf<CascadeSelection?>(null)
        private set
    var open by mutableStateOf(false)
        private set
    var headingPlaced by mutableStateOf(false)
    var geometry by mutableFloatStateOf(0f)
    var appearance by mutableFloatStateOf(0f)
    var pivot by mutableFloatStateOf(1f)
    val visual = MenuStackVisual { geometry }
    val interactive get() = open && geometry > .95f
    fun show(source: CascadeSelection) {
        if (open) return
        if (selected != source) headingPlaced = false
        selected = source
        open = true
    }
    fun close() { open = false }
    fun detach() { if (!open) { selected = null; headingPlaced = false } }
}

private fun cascadeSpring(damping: Float, seconds: Float) = spring<Float>(
    dampingRatio = damping, stiffness = (2f * PI.toFloat() / seconds).let { it * it }, visibilityThreshold = .001f,
)
private val openGeometry = cascadeSpring(.85f, .40f)
private val closeGeometry = cascadeSpring(1f, .40f)
private val openAppearance = cascadeSpring(1f, .20f)
private val closeAppearance = cascadeSpring(1f, .50f)

@Composable
internal fun rememberDesktopCascadeStage(): DesktopCascadeStage {
    val stage = remember { DesktopCascadeStage() }
    val target = if (stage.open && stage.headingPlaced) 1f else 0f
    LaunchedEffect(stage) {
        if (java.lang.Boolean.getBoolean("winglass.traceCascade")) snapshotFlow {
            Triple(stage.open, stage.headingPlaced, (stage.geometry * 10f).roundToInt())
        }.collect { println("Cascade transition open=${it.first} placed=${it.second} geometry=${it.third}") }
    }
    val g = animateFloatAsState(target, if (stage.open) openGeometry else closeGeometry).value
    val a = animateFloatAsState(target, if (stage.open) openAppearance else closeAppearance).value
    val p = animateFloatAsState(if (stage.selected == null) 1f else 0f, openGeometry).value
    SideEffect {
        stage.geometry = g
        stage.appearance = a
        stage.pivot = p
        if (!stage.open && g == 0f && a == 0f) stage.detach()
    }
    return stage
}

internal fun desktopCascadeBounds(
    source: Rect,
    viewport: Size,
    desiredHeight: Float,
    inset: Float,
    margin: Float,
): Rect {
    val w = viewport.width.coerceAtLeast(1f)
    val h = viewport.height.coerceAtLeast(1f)
    val width = (source.width + 2f * inset).coerceIn(1f, w)
    val mx = minOf(margin, (w - width) / 2f)
    val my = minOf(margin, (h - 1f) / 2f)
    val height = desiredHeight.coerceIn(1f, (h - 2f * my).coerceAtLeast(1f))
    val l = (source.left - inset).coerceIn(mx, (w - mx - width).coerceAtLeast(mx))
    val t = (source.top - inset).coerceIn(my, (h - my - height).coerceAtLeast(my))
    return Rect(l, t, l + width, t + height)
}

internal fun cascadeRevealFrame(
    source: Rect, target: Rect, geometry: Float, appearance: Float, movingPivot: Float,
    pivotX: Float, inset: Float, radius: Float,
): LiquidMenuMorphFrame {
    val g = geometry.coerceIn(0f, 1f)
    val a = appearance.coerceIn(0f, 1f)
    val extra = inset * (1f - maxOf(g, a))
    val x = source.left + (target.left - source.left) * geometry -
        (target.width - source.width) * ((pivotX.coerceIn(0f, 1f) - .5f) * movingPivot * geometry)
    val y = source.top + (target.top - source.top) * g
    val width = (source.width + (target.width - source.width) * geometry).coerceAtLeast(1f)
    val height = (source.height + (target.height - source.height) * g).coerceAtLeast(1f)
    val body = Rect(x, y, x + width, y + height).inflate(extra)
    val by = minOf(radius, body.height / 2)
    return LiquidMenuMorphFrame(body, by, by, a, 1f)
}

internal data class CascadeRowContent(
    val item: GlasmioCascadingMenuItem,
    val modifier: Modifier,
    val backdrop: Backdrop,
    val enabled: Boolean,
    val heading: Boolean,
    val titleProgress: Float = 0f,
    val columns: CascadeColumns = CascadeColumns(false, true),
    val onClick: () -> Unit,
)

@Composable
internal fun DesktopCascadeRows(
    stage: DesktopCascadeStage,
    items: List<GlasmioCascadingMenuItem>,
    backdrop: Backdrop,
    enabled: Boolean,
    triggerPivotX: Float = .5f,
    columns: CascadeColumns = cascadeColumns(items),
    activate: (() -> Unit) -> Unit,
) {
    val selected = stage.selected
    val selectedIndex = selected?.resolve(items)
    val frequencies = items.groupingBy { it.title }.eachCount()
    val displayedIndex = selectedIndex
    LaunchedEffect(selected, selectedIndex) {
        if (selected != null && selectedIndex == null) stage.close()
    }
    items.forEachIndexed { index, item ->
        val unique = frequencies[item.title] == 1
        val identity = if (unique) item.title else CascadeIdentity(item)
        val occurrence = if (unique) 0 else items.take(index).count { it === item }
        key(identity, occurrence) {
            if (item.separatorBefore) DesktopCascadeSeparator(columns)
            var bounds by remember { mutableStateOf<Rect?>(null) }
            val lifted = selected != null && displayedIndex == index && selected.title == item.title &&
                item.enabled && item.children.isNotEmpty()
            // Keep the rear row measured and its layer mounted, but not readable or
            // actionable while its visible counterpart occupies the submenu overlay.
            // Removing and reinserting it across a closing overlay can leave the
            // retained menu portal with a stale, blank placeholder.
            val rearVisible by rememberUpdatedState(!lifted)
            Box(Modifier.drawWithContent { if (rearVisible) drawContent() }
                .then(if (lifted) Modifier.clearAndSetSemantics { hideFromAccessibility() } else Modifier)) {
                CompositionLocalProvider(LocalDesktopMenuDwellMillis provides
                    DesktopSubmenuDwellMillis.takeIf { item.children.isNotEmpty() && selected == null }) {
                    DesktopCascadeItemRow(CascadeRowContent(item,
                        Modifier.onGloballyPositioned { bounds = it.boundsInWindow() },
                        backdrop, enabled && selected == null, false, columns = columns) {
                        if (stage.selected != null || !enabled) return@CascadeRowContent
                        if (item.children.isEmpty()) activate { item.onClick?.invoke() }
                        else bounds?.takeUnless { it.isEmpty }?.let {
                            stage.show(CascadeSelection(index, item.title, it, item, unique))
                        }
                    })
                }
            }
            if (lifted) {
                val child = rememberDesktopCascadeStage()
                val childColumns = cascadeColumns(item.children, item)
                DesktopCascadeReveal(stage, selected.source, item, triggerPivotX, item.children, child.visual, backdrop) { interactive ->
                    CompositionLocalProvider(LocalDesktopMenuDwellMillis provides null) {
                        DesktopCascadeItemRow(CascadeRowContent(item, Modifier, backdrop,
                            stage.open && child.selected == null, true, stage.appearance, childColumns) {
                                if (child.selected != null) child.close() else stage.close()
                            })
                    }
                    Column(Modifier.weight(1f, fill = false)
                        .graphicsLayer { alpha = stage.appearance.coerceIn(0f, 1f) }
                        .verticalScroll(rememberScrollState(), enabled = interactive)) {
                        DesktopCascadeSeparator(childColumns)
                        DesktopCascadeRows(child, item.children, backdrop, interactive, .5f, childColumns, activate)
                    }
                }
            }
        }
    }
}

private class CascadeWindowPlacement {
    var coordinates: LayoutCoordinates? = null
    var origin by mutableStateOf(Offset.Zero)
    var screenDelta by mutableStateOf(Offset.Zero)
}

@Composable
private fun DesktopCascadeReveal(
    stage: DesktopCascadeStage,
    source: Rect,
    heading: GlasmioCascadingMenuItem,
    triggerPivotX: Float,
    items: List<GlasmioCascadingMenuItem>,
    rear: MenuStackVisual,
    backdrop: Backdrop,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.(Boolean) -> Unit,
) {
    val session = LocalDesktopMenuDrag.current
    val panel = rememberMenuPanelFlex(session, stage.open) { stage.interactive }
    val currentDensity = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize
    val inset = with(currentDensity) { 10.dp.toPx() }
    val margin = with(currentDensity) { 12.dp.toPx() }
    val radius = with(currentDensity) { 32.dp.toPx() }
    val desiredHeight = with(currentDensity) {
        (cascadeRowHeight(heading).roundToPx() + 2 * CascadePadding.roundToPx() +
            CascadeSeparatorHeight.roundToPx() + cascadeRowsHeight(items)).toFloat()
    }
    val target = desktopCascadeBounds(source, Size(window.width.toFloat(), window.height.toFloat()), desiredHeight, inset, margin)
    val placement = remember { CascadeWindowPlacement() }
    SideEffect { panel.bounds = target.translate(placement.screenDelta) }
    val colors = LocalGlassColors.current
    val appearance = LocalGlassAppearance.current
    val gaussian = remember { DesktopMenuGaussianCache() }
    DisposableEffect(gaussian) { onDispose { gaussian.close() } }
    fun frame(): LiquidMenuMorphFrame = rear.frame(elasticMenuFrame(cascadeRevealFrame(
        source, target, stage.geometry, stage.appearance, stage.pivot, triggerPivotX, inset, radius,
    ), panel.transform(stage.geometry.coerceIn(0f,1f)), panel.pivot.pivotFractionY))
    GlasmioOverlay(dismiss = if (stage.open) stage::close else null, pane = heading.title) {
        val currentFrame = backdrop.frame.takeIf { appearance.usesRefraction }
        Layout(
            modifier = Modifier.fillMaxSize().onGloballyPositioned {
                placement.coordinates = it
                placement.origin = it.positionInWindow()
                val delta = it.localToScreen(Offset.Zero) - placement.origin
                if (delta.isFinite) placement.screenDelta = delta
            }.drawWithContent {
                val g = DesktopMenuGeometry(frame(), placement.origin)
                drawDesktopMenuFace(g, placement.coordinates, currentFrame, colors.isDark,
                    appearance.resolvedGlassDiffusion, colors.elevatedBackground, gaussian, stage.appearance)
                val b = g.incoming
                val path = Path().apply { addRoundRect(RoundRect(b, CornerRadius(g.frame.radiusX, g.frame.radiusY))) }
                clipPath(path) { this@drawWithContent.drawContent() }
            },
            content = {
                Column(Modifier.fillMaxWidth().desktopMenuPanelGesture(session, panel).graphicsLayer {
                    val b = frame().bounds
                    val g = stage.geometry.coerceIn(0f, 1f)
                    val h = cascadeRevealFrame(source, target, stage.geometry, stage.appearance, stage.pivot,
                        triggerPivotX, inset, radius).bounds
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = (b.width / h.width).coerceAtLeast(.01f)
                    scaleY = (b.height / h.height).coerceAtLeast(.01f)
                    val offset = inset * (g + 1f - maxOf(g, stage.appearance.coerceIn(0f, 1f)))
                    // The heading is laid out once at its own size, not vertically squeezed with the body.
                    translationX = b.left - target.left + offset
                    translationY = b.top - target.top + offset
                    alpha = rear.contentAlpha
                }.blockOutsideTap()) {
                    CompositionLocalProvider(LocalDesktopMenuPanel provides panel) { content(stage.interactive) }
                }
            },
        ) { children, constraints ->
            val w = constraints.maxWidth
            val h = constraints.maxHeight
            val area = (target.width - 2f * inset).roundToInt().coerceIn(1, w.coerceAtLeast(1))
            val height = (target.height - 2f * inset).roundToInt().coerceIn(1, h.coerceAtLeast(1))
            val child = children.single().measure(Constraints(minWidth = area, maxWidth = area, maxHeight = height))
            layout(w, h) {
                child.place((target.left - placement.origin.x).roundToInt(), (target.top - placement.origin.y).roundToInt())
                if (!stage.headingPlaced && child.height > 0) stage.headingPlaced = true
            }
        }
    }
}
