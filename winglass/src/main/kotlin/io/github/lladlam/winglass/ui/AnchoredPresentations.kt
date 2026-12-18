package io.github.lladlam.winglass.ui

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import io.github.lladlam.winglass.core.LocalGlassAppearance
import io.github.lladlam.winglass.glass.LiquidMenuMorphMotion
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.glass.LocalBlurBackdrop
import io.github.lladlam.winglass.glass.render.Backdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun GlasmioTooltip(text: String, modifier: Modifier = Modifier, anchor: @Composable () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    var presented by remember { mutableStateOf(false) }
    LaunchedEffect(hovered, text) {
        if (hovered && text.isNotBlank()) delay(550)
        presented = hovered && text.isNotBlank()
    }
    Box(modifier.hoverable(interactions)) {
        anchor()
        GlassPopup(
            presented, { presented = false }, LocalBlurBackdrop.current,
            centerHorizontally = true, focusable = false, maxWidth = 235.dp,
        ) { Text(text, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = IosTypography.footnote) }
    }
}

@Composable
fun GlasmioPopover(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    adaptToSheet: Boolean = true,
    maxWidth: Dp = 296.dp,
    title: String = "Popover",
    backdrop: Backdrop? = null,
    preferBelowAnchor: Boolean = false,
    anchorBoundsInWindow: Rect? = null,
    anchor: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val width = LocalWindowInfo.current.containerDpSize.width
    Box(modifier) {
        anchor()
        if (adaptToSheet && width > 0.dp && width < 450.dp) {
            GlasmioBottomSheet(
                onDismissRequest, backdrop = backdrop ?: LocalBlurBackdrop.current,
                visible = visible, fitContent = true, title = title, content = content,
            )
        } else {
            GlassPopup(
                visible, onDismissRequest, backdrop ?: LocalBlurBackdrop.current, anchorBoundsInWindow,
                preferredBelow = preferBelowAnchor, centerHorizontally = true, maxWidth = maxWidth,
                content = content,
            )
        }
    }
}

data class GlasmioCascadingMenuItem(
    val title: String,
    val systemName: String? = null,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
    val children: List<GlasmioCascadingMenuItem> = emptyList(),
    val onClick: (() -> Unit)? = null,
    val separatorBefore: Boolean = false,
    val subtitle: String? = null,
    val icon: (@Composable () -> Unit)? = null,
    val checked: Boolean? = null,
) {
    @Deprecated("Binary bridge", level = DeprecationLevel.HIDDEN)
    constructor(title: String, systemName: String? = null, enabled: Boolean = true,
        destructive: Boolean = false, children: List<GlasmioCascadingMenuItem> = emptyList(),
        onClick: (() -> Unit)? = null) : this(title, systemName, enabled, destructive, children,
        onClick, false, null, null, null)

    @Deprecated("Binary bridge", level = DeprecationLevel.HIDDEN)
    fun copy(title: String = this.title, systemName: String? = this.systemName, enabled: Boolean = this.enabled,
        destructive: Boolean = this.destructive, children: List<GlasmioCascadingMenuItem> = this.children,
        onClick: (() -> Unit)? = this.onClick): GlasmioCascadingMenuItem =
        GlasmioCascadingMenuItem(title, systemName, enabled, destructive, children, onClick,
            separatorBefore, subtitle, icon, checked)
}

@Composable
fun GlasmioCascadingMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: List<GlasmioCascadingMenuItem>,
    modifier: Modifier = Modifier,
    anchor: @Composable () -> Unit,
) = GlasmioCascadingMenu(expanded, onExpandedChange, items, emptyList(), modifier, anchor = anchor)

@Composable
fun GlasmioCascadingMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: List<GlasmioCascadingMenuItem>,
    headerActions: List<GlasmioCascadingMenuItem>,
    modifier: Modifier = Modifier,
    title: String = "Menu",
    headerContentHeight: Dp = 0.dp,
    headerContent: (@Composable (execute: (() -> Unit) -> Unit) -> Unit)? = null,
    anchor: @Composable () -> Unit,
) {
    val hosted = hasGlasmioOverlayHost()
    val stage = rememberDesktopCascadeStage()
    val metrics = desktopCascadeMetrics(headerActions, items, headerContentHeight)
    val columns = cascadeColumns(items)
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    var trigger by remember { mutableStateOf<Rect?>(null) }
    var pane by remember { mutableStateOf<Rect?>(null) }
    LaunchedEffect(expanded) { if (!expanded) stage.close() }
    val activate: (() -> Unit) -> Unit = { action ->
        if (expanded && stage.selected == null && pending == null) {
            pending = action
            stage.close()
            onExpandedChange(false)
        }
    }
    CompositionLocalProvider(LocalDesktopCascadeVisual provides stage.visual.takeIf { hosted },
        LocalDesktopCascadeMetrics provides metrics, LocalDesktopCascadeTitle provides title) {
        GlasmioMenu(expanded, { next ->
            if (!next && stage.open) stage.close() else onExpandedChange(next)
        }, items.size, modifier, onClosed = {
            val action = pending
            pending = null
            action?.invoke()
        }, anchor = {
            Box(Modifier.onGloballyPositioned { trigger = it.boundsInWindow() }
                .glasmioMenuGesture(onOpenMenu = { onExpandedChange(true) }, mouseLongPress = true)) { anchor() }
        }) { backdrop, close ->
            if (hosted) {
                androidx.compose.foundation.layout.Column(Modifier.onGloballyPositioned { pane = it.boundsInWindow() }) {
                    val parent = pane
                    val pivot = if (parent != null && parent.width > 0f) trigger?.center?.x?.let {
                        ((it - parent.left) / parent.width).coerceIn(0f, 1f)
                    } ?: .5f else .5f
                    val takeHeader = expanded && stage.selected == null
                    if (headerContent != null && headerContentHeight > 0.dp) {
                        Box(Modifier.height(headerContentHeight)) { headerContent { if (takeHeader) activate(it) } }
                        DesktopCascadeSeparator(columns)
                    } else if (headerActions.isNotEmpty()) {
                        DesktopCascadeActionBar(headerActions, checkNotNull(metrics.actions), takeHeader, activate)
                        DesktopCascadeSeparator(columns)
                    }
                    DesktopCascadeRows(stage, items, backdrop, expanded, pivot) { action ->
                        if (expanded && pending == null) {
                            pending = action
                            stage.close()
                            onExpandedChange(false)
                        }
                    }
                }
            } else {
                val execute: (() -> Unit) -> Unit = { action -> close(); action() }
                if (headerContent != null && headerContentHeight > 0.dp) {
                    Box(Modifier.height(headerContentHeight)) { headerContent(execute) }
                    DesktopCascadeSeparator(columns)
                } else if (headerActions.isNotEmpty()) {
                    DesktopCascadeActionBar(headerActions, checkNotNull(metrics.actions), expanded, execute)
                    DesktopCascadeSeparator(columns)
                }
                CascadingItems(items, backdrop, close)
            }
        }
    }
}

@Composable
private fun CascadingItems(
    items: List<GlasmioCascadingMenuItem>,
    backdrop: Backdrop,
    close: () -> Unit,
) {
    var openSubmenu by remember { mutableStateOf<Int?>(null) }
    val columns = cascadeColumns(items)
    items.forEachIndexed { index, item ->
        if (item.separatorBefore) DesktopCascadeSeparator(columns)
        var rowBounds by remember { mutableStateOf<Rect?>(null) }
        Box(Modifier.onGloballyPositioned { rowBounds = it.boundsInWindow() }) {
            CompositionLocalProvider(LocalDesktopMenuDwellMillis provides
                DesktopSubmenuDwellMillis.takeIf { item.children.isNotEmpty() && openSubmenu != index },
            ) {
                DesktopCascadeItemRow(CascadeRowContent(item, Modifier, backdrop,
                    openSubmenu == null, false, columns = columns) {
                    if (item.children.isNotEmpty()) openSubmenu = index
                    else { close(); item.onClick?.invoke() }
                })
            }
            if (item.children.isNotEmpty()) {
                val motion = remember { LiquidMenuMorphMotion() }
                val mounted = remember { mutableStateOf(false) }
                val row = rowBounds
                val sides = listOf(AnchoredSide.Right, AnchoredSide.Left)
                val appearance = LocalGlassAppearance.current
                if (hasGlasmioOverlayHost() && backdrop.frame != null && appearance.usesRefraction &&
                    row != null && row.width > 0 && row.height > 0
                ) {
                    DesktopLiquidMenu(openSubmenu == index, { openSubmenu = null }, backdrop, row,
                        preferredBelow = false, center = false, alignStart = true,
                        maxHeight = (item.children.size.coerceIn(1, 10) * 64 + 20).dp,
                        sides = sides, onClosed = null, motion = motion, mounted = mounted) {
                        CascadingItems(item.children, backdrop, close)
                    }
                } else {
                    GlassPopup(
                        openSubmenu == index, { openSubmenu = null }, backdrop,
                        focusable = true, sides = sides,
                    ) { CascadingItems(item.children, backdrop, close) }
                }
            }
        }
    }
}

@Composable
fun <T> GlasmioPopUpButton(
    options: List<T>, selected: T, onSelected: (T) -> Unit,
    modifier: Modifier = Modifier, label: (T) -> String,
) = GlasmioPopUpButton(options, selected, onSelected, modifier, restoreLauncherFocus = false, label = label)

/** [restoreLauncherFocus] returns focus to the popup button after its menu has unmounted. */
@Composable
fun <T> GlasmioPopUpButton(
    options: List<T>, selected: T, onSelected: (T) -> Unit,
    modifier: Modifier = Modifier, restoreLauncherFocus: Boolean, label: (T) -> String,
) {
    var open by remember { mutableStateOf(false) }
    val launcher = if (restoreLauncherFocus) remember { FocusRequester() } else null
    val scope = if (restoreLauncherFocus) rememberCoroutineScope() else null
    val restore: (() -> Unit)? = if (launcher != null && scope != null) {
        {
            scope.launch {
                // Do not move focus into an obsolete branch during the menu's closing morph.
                withFrameNanos { }
                if (!open) launcher.requestFocus()
            }
        }
    } else null
    GlasmioMenu(open, { open = it }, options.size, modifier, onClosed = restore, anchor = {
        GlasmioButton(
            { open = true },
            (if (launcher != null) Modifier.focusRequester(launcher) else Modifier)
                .glasmioMenuGesture(onOpenMenu = { open = true }, mouseLongPress = true),
        ) { Text(label(selected)) }
    }) { backdrop, close ->
        options.forEach { option ->
            GlasmioMenuItem(
                label(option), { onSelected(option); close() },
                backdrop = backdrop, checked = option == selected, reserveIconSpace = false,
            )
        }
    }
}
