package io.github.lladlam.winglass.ui

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import io.github.lladlam.winglass.DesktopMenuAnchorPortal
import io.github.lladlam.winglass.ToolbarMenuTransfer
import io.github.lladlam.winglass.relativeTo
import io.github.lladlam.winglass.glass.LocalFusedToolbarMenuGroup
import io.github.lladlam.winglass.LocalMenuAnchorPortal
import io.github.lladlam.winglass.LocalGlassAppearance
import io.github.lladlam.winglass.glass.LiquidMenuMorphMotion
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.glass.GlassSurface
import io.github.lladlam.winglass.glass.GlasmioBackdropProvider
import io.github.lladlam.winglass.glass.GlasmioMenuAnchorState
import io.github.lladlam.winglass.glass.LocalBlurBackdrop
import io.github.lladlam.winglass.glass.LocalGlassBackdrop
import io.github.lladlam.winglass.glass.NavigationGlassMaterial
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.icons.SfIcon
import kotlin.math.roundToInt

@Composable
fun GlasmioMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    itemCount: Int,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBlurBackdrop.current,
    forceBelowAnchor: Boolean = false,
    centerHorizontally: Boolean = false,
    alignToAnchorStart: Boolean = false,
    expandFromAnchor: Alignment.Horizontal = Alignment.End,
    menuAnchorState: GlasmioMenuAnchorState? = null,
    onClosed: (() -> Unit)? = null,
    anchor: @Composable () -> Unit,
    content: @Composable ColumnScope.(Backdrop, close: () -> Unit) -> Unit,
) {
    var bounds by remember { mutableStateOf<Rect?>(null) }
    val source = if (menuAnchorState == null) bounds else menuAnchorState.renderBounds(expanded)
    val anchorOwner = remember { Any() }
    val currentChange by rememberUpdatedState(onExpandedChange)
    val currentExpanded by rememberUpdatedState(expanded)
    DisposableEffect(menuAnchorState, anchorOwner) {
        onDispose { menuAnchorState?.release(anchorOwner) }
    }
    LaunchedEffect(menuAnchorState, expanded, menuAnchorState?.liveBounds == null) {
        if (expanded && menuAnchorState != null && menuAnchorState.liveBounds == null) {
            // A keyed toolbar may replace its anchor within this layout pass.
            // Give the incoming owner a frame to publish before declaring it gone.
            repeat(2) { withFrameNanos { } }
            if (currentExpanded && menuAnchorState.liveBounds == null) {
                if (menuAnchorState.renderBounds(false) == null) menuAnchorState.release(anchorOwner)
                currentChange(false)
            }
        }
    }
    val onMenuClosed = {
        if (!currentExpanded) menuAnchorState?.release(anchorOwner)
        onClosed?.invoke()
        Unit
    }
    val motion = remember { LiquidMenuMorphMotion() }
    val morphing = remember { mutableStateOf(false) }
    val appearance = LocalGlassAppearance.current
    val stack = LocalDesktopCascadeVisual.current
    val cascadeMetrics = LocalDesktopCascadeMetrics.current
    val paneTitle = LocalDesktopCascadeTitle.current
    val originalHost = LocalOverlays.current
    val borrowedScene = if (originalHost == null && appearance.liquidGlassEnabled && !appearance.reduceTransparency) {
        menuAnchorState?.renderScene()?.takeIf { scene ->
            scene.owns(scene.backdrop) && (backdrop.frame == null || scene.owns(backdrop))
        }
    } else null
    val sceneBackdrop = if (backdrop.frame == null) borrowedScene?.backdrop ?: backdrop else backdrop
    val refracting = sceneBackdrop.frame != null && appearance.liquidGlassEnabled && !appearance.reduceTransparency
    val liquid = (originalHost != null || borrowedScene != null) && (stack != null || refracting) &&
        source != null && source.width > 0 && source.height > 0
    if (remember { java.lang.Boolean.getBoolean("winglass.qa.traceMenuOwner") }) {
        LaunchedEffect(expanded, liquid) {
            if (expanded) println("MENU_OWNER ${if (liquid) "Liquid" else "Popup"} ${sceneBackdrop.frame != null} ${borrowedScene != null}")
        }
    }
    val isVisible = rememberUpdatedState(expanded && liquid)
    val acceptsDrag = rememberUpdatedState(expanded)
    val rowsInteractive = expanded && LocalDesktopCascadeItemInteractive.current
    val drag = remember(menuAnchorState) { menuAnchorState?.dragSession ?: DesktopMenuDragSession { acceptsDrag.value } }
    val anchorPortal = remember {
        DesktopMenuAnchorPortal({ isVisible.value || morphing.value }, { morphing.value })
    }
    DisposableEffect(anchorPortal) { onDispose { anchorPortal.close() } }
    val externalPortal = menuAnchorState?.let { state ->
        remember(state) {
            DesktopMenuAnchorPortal(
                { isVisible.value || morphing.value }, { morphing.value },
                acceptsKey = state::ownsForeground, external = true,
            )
        }
    }
    DisposableEffect(externalPortal) { onDispose { externalPortal?.close() } }
    val activeExternalPortal = externalPortal.takeIf { borrowedScene != null && liquid && stack == null && refracting }
    val externalLight = remember(activeExternalPortal, expanded || morphing.value) {
        io.github.lladlam.winglass.ToolbarMenuOpeningLight()
    }
    LaunchedEffect(menuAnchorState, expanded, activeExternalPortal) {
        if (expanded) menuAnchorState?.acquire(anchorOwner)
        menuAnchorState?.setDragEnabled(anchorOwner, expanded)
        menuAnchorState?.setForegroundPortal(anchorOwner, activeExternalPortal)
    }
    val toolbar = LocalFusedToolbarMenuGroup.current?.takeIf { liquid && stack == null && originalHost != null && it.backdrop === sceneBackdrop }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val groupedSource = if (expanded || morphing.value) source?.let {
        toolbar?.menuSource(it, with(density) { 8.dp.toPx() }, density.density)
    } else null
    val traceGroupedForeground = remember { java.lang.Boolean.getBoolean("winglass.qa.traceGroupForeground") }
    val groupPortal = remember(toolbar, groupedSource?.keys) {
        groupedSource?.keys?.let { keys ->
            DesktopMenuAnchorPortal({ isVisible.value || morphing.value },
                { morphing.value }, acceptsKey = { it in keys },
                traceGroup = traceGroupedForeground, completeKeys = keys)
        }
    }
    // Like Glasmio's source recipe, retain the presented tone on acquisition, including
    // an in-flight fraction. Do not retarget it from the menu's overlay or another group.
    val sourceTone = remember(toolbar, groupPortal, groupedSource?.keys) {
        if (groupPortal != null && !DisableAdaptiveToolbarMenuForQa) toolbar?.adaptiveTone?.value else null
    }
    val transfer = remember(groupPortal, groupedSource?.keys) {
        if (groupPortal != null) ToolbarMenuTransfer(checkNotNull(groupedSource).keys, groupPortal) else null
    }
    DisposableEffect(toolbar, groupPortal) { onDispose { groupPortal?.close() } }
    DisposableEffect(toolbar, transfer) {
        if (toolbar != null && transfer != null) toolbar.acquireMenu(transfer)
        onDispose { if (toolbar != null && transfer != null) toolbar.releaseMenu(transfer) }
    }
    val maxHeight = cascadeMetrics?.height ?: (itemCount.coerceIn(1, 10) * 64 + 20).dp
    val start = alignToAnchorStart || expandFromAnchor == Alignment.Start
    Box(modifier.onGloballyPositioned { bounds = it.boundsInWindow() }) {
        Box(Modifier.graphicsLayer {
            alpha = if (transfer == null && liquid && stack == null && morphing.value) motion.frame.sourceOpacity else 1f
        }) {
            CompositionLocalProvider(
                LocalMenuAnchorPortal provides anchorPortal.takeIf { stack == null && transfer == null },
                LocalDesktopMenuDrag provides drag,
            ) { anchor() }
        }
        if (liquid && source != null) {
            val panel: @Composable () -> Unit = {
                DesktopLiquidMenu(expanded, { onExpandedChange(false) }, sceneBackdrop, source,
                    forceBelowAnchor, centerHorizontally, start, maxHeight, onClosed = onMenuClosed, motion = motion, mounted = morphing,
                    maxWidth = cascadeMetrics?.width ?: 300.dp, padding = if (cascadeMetrics != null) CascadePadding else 6.dp,
                    pane = paneTitle, anchorPortal = (groupPortal ?: activeExternalPortal ?: anchorPortal).takeIf { refracting && stack == null },
                    morphSource = groupedSource?.bounds ?: source,
                    toolbarOutline = groupedSource?.outline()?.copy(adaptiveToneAtAcquisition = sourceTone),
                    toolbarLight = if (groupedSource != null && transfer != null && toolbar != null) {
                        { geometry, dark ->
                            if (!transfer.replacesLive) null else transfer.openingLight.project(geometry) {
                                toolbar.topPress(transfer.keys, density.density, dark)
                                    ?.relativeTo(groupedSource.bounds.center - groupedSource.hostOrigin)
                            }
                        }
                    } else if (activeExternalPortal != null) {
                        { geometry, _ ->
                            if (!activeExternalPortal.hasExternalOpeningLightOwner()) null
                            else externalLight.project(geometry, source.size, activeExternalPortal::externalOpeningLight)
                        }
                    } else null,
                    drag = drag, rear = stack, renderOptics = refracting,
                ) {
                    CompositionLocalProvider(
                        LocalDesktopMenuDrag provides drag, LocalDesktopCascadeItemInteractive provides rowsInteractive,
                    ) {
                        content(sceneBackdrop) { onExpandedChange(false) }
                    }
                }
            }
            if (borrowedScene != null) CompositionLocalProvider(LocalOverlays provides borrowedScene.overlay) {
                GlasmioBackdropProvider(sceneBackdrop, content = panel)
            } else panel()
        } else if (menuAnchorState == null || source != null) GlassPopup(
            expanded, { onExpandedChange(false) }, backdrop, source.takeIf { menuAnchorState != null },
            preferredBelow = forceBelowAnchor, centerHorizontally = centerHorizontally,
            alignStart = start,
            onClosed = onMenuClosed,
            maxHeight = maxHeight,
            maxWidth = cascadeMetrics?.width ?: 300.dp,
            drag = drag,
        ) {
            CompositionLocalProvider(
                LocalDesktopMenuDrag provides drag, LocalDesktopCascadeItemInteractive provides rowsInteractive,
            ) {
                content(backdrop) { onExpandedChange(false) }
            }
        }
    }
}

@Composable
internal fun GlassPopup(
    visible: Boolean,
    onDismiss: () -> Unit,
    backdrop: Backdrop,
    anchor: Rect? = null,
    preferredBelow: Boolean = false,
    centerHorizontally: Boolean = false,
    alignStart: Boolean = true,
    focusable: Boolean = true,
    onClosed: (() -> Unit)? = null,
    maxWidth: Dp = 300.dp,
    maxHeight: Dp = 480.dp,
    sides: List<AnchoredSide> = emptyList(),
    messageMotion: DesktopMessageContextTransition? = null,
    drag: DesktopMenuDragSession? = LocalDesktopMenuDrag.current,
    content: @Composable ColumnScope.() -> Unit,
) {
    val acceptsDrag = rememberUpdatedState(visible && focusable)
    val ownDrag = remember { DesktopMenuDragSession { acceptsDrag.value } }
    val panelDrag = drag ?: ownDrag
    val state = remember { MutableTransitionState(false) }
    state.targetState = visible
    val transition = rememberTransition(state)
    val progress by transition.animateFloat(transitionSpec = { spring(dampingRatio = .82f, stiffness = 420f) }) {
        if (it) 1f else 0f
    }
    val closed by rememberUpdatedState(onClosed)
    val mounted = messageMotion?.mounted ?: (visible || state.currentState || !state.isIdle)
    if (!mounted) return
    DisposableEffect(Unit) { onDispose { closed?.invoke() } }
    val panel = rememberMenuPanelFlex(panelDrag, visible && focusable) {
        visible && focusable && progress >= MenuPanelReadyProgress
    }
    val gap = with(LocalDensity.current) { 6.dp.roundToPx() }
    val positioner = remember(anchor, preferredBelow, centerHorizontally, alignStart, gap, sides, panel) {
        val delegate = GlasmioPopupPosition(anchor, preferredBelow, centerHorizontally, alignStart, gap, sides)
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize,
                layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
                val pos = delegate.calculatePosition(anchorBounds, windowSize, layoutDirection, popupContentSize)
                panel.opensAbove = pos.y + popupContentSize.height <= (anchor?.top ?: anchorBounds.top.toFloat())
                return pos
            }
        }
    }
    val viewport = LocalWindowInfo.current.containerDpSize.height
    val usableHeight = if (viewport.value > 0f) minOf(maxHeight, (viewport - 16.dp).coerceAtLeast(48.dp))
        else maxHeight
    Popup(
        popupPositionProvider = positioner,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = focusable),
    ) {
        GlassSurface(
            Modifier.widthIn(min = minOf(maxWidth, 160.dp), max = maxWidth)
                .onGloballyPositioned {
                    panel.bounds = Rect(it.localToScreen(Offset.Zero), Size(it.size.width.toFloat(), it.size.height.toFloat()))
                }.desktopMenuPanelGesture(panelDrag, panel).graphicsLayer {
                val open = (messageMotion?.channel(MessageContextMotion.Channel.Pill) ?: progress).coerceIn(0f, 1f)
                alpha = open
                panel.applyTo(this, open, .86f + .14f * open, if (alignStart) 0f else 1f)
            },
            backdrop, NavigationGlassMaterial.RegularMedium, cornerRadius = 24.dp,
        ) {
            Column(
                Modifier.heightIn(max = usableHeight).verticalScroll(rememberScrollState()).padding(6.dp),
            ) {
                CompositionLocalProvider(LocalDesktopMenuDrag provides panelDrag, LocalDesktopMenuPanel provides panel) { content() }
            }
        }
    }
}

internal class GlasmioPopupPosition(
    val externalAnchor: Rect?,
    val forceBelow: Boolean,
    val center: Boolean,
    val alignStart: Boolean,
    val gap: Int,
    val sides: List<AnchoredSide>,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val anchor = externalAnchor?.let {
            IntRect(it.left.roundToInt(), it.top.roundToInt(), it.right.roundToInt(), it.bottom.roundToInt())
        } ?: anchorBounds
        if (sides.isNotEmpty()) {
            return placeAnchoredSurface(
                anchor, IntRect(0, 0, windowSize.width, windowSize.height),
                popupContentSize, sides, gap, 16,
            ).body.topLeft
        }
        val width = popupContentSize.width
        val height = popupContentSize.height
        val x = when {
            center -> anchor.left + (anchor.width - width) / 2
            alignStart == (layoutDirection == LayoutDirection.Ltr) -> anchor.left
            else -> anchor.right - width
        }
        val below = anchor.bottom + gap
        val above = anchor.top - height - gap
        val y = if (forceBelow || below + height <= windowSize.height || above < 0) below else above
        return IntOffset(x.coerceIn(0, (windowSize.width - width).coerceAtLeast(0)),
            y.coerceIn(0, (windowSize.height - height).coerceAtLeast(0)))
    }
}

@Composable
fun GlasmioMenuItem(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    systemName: String? = null,
    destructive: Boolean = false,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    enabled: Boolean = true,
    iconTint: Color? = null,
    fontWeight: FontWeight? = null,
    subtitle: String? = null,
    reserveIconSpace: Boolean = true,
    checked: Boolean? = null,
) {
    val colors = LocalGlassColors.current
    val interactive = enabled && LocalDesktopCascadeItemInteractive.current
    val color = (if (destructive) colors.destructive else colors.content).copy(alpha = if (enabled) 1f else .42f)
    Row(
        modifier.fillMaxWidth().heightIn(min = 38.dp).desktopMenuDragTarget(interactive, onClick)
            .clickable(interactive, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (checked == true) SfIcon("checkmark", null, size = 16.dp, tint = color)
        else if (checked == false) Spacer(Modifier.size(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = color, style = IosTypography.body, fontWeight = fontWeight)
            if (subtitle != null) Text(subtitle, color = colors.secondaryContent, style = IosTypography.footnote)
        }
        if (systemName != null) SfIcon(systemName, null, size = 19.dp, tint = iconTint ?: color)
        else if (reserveIconSpace) Spacer(Modifier.size(19.dp))
    }
}

@Composable
fun GlasmioMenuSwitchItem(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier.fillMaxWidth().padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), style = IosTypography.body)
        GlasmioSwitch(checked, onCheckedChange, enabled = enabled)
    }
}

@Composable
fun GlasmioMenuSeparator(modifier: Modifier = Modifier) =
    HorizontalDivider(modifier.padding(vertical = 3.dp), color = LocalGlassColors.current.separator)

private val DisableAdaptiveToolbarMenuForQa = java.lang.Boolean.getBoolean("winglass.qa.disableAdaptiveToolbarMenu")
