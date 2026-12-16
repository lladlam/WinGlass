package io.github.lladlam.winglass.ui

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
)

@Composable
fun GlasmioCascadingMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: List<GlasmioCascadingMenuItem>,
    modifier: Modifier = Modifier,
    anchor: @Composable () -> Unit,
) {
    GlasmioMenu(expanded, onExpandedChange, items.size, modifier, anchor = {
        Box(Modifier.glasmioMenuGesture(onOpenMenu = { onExpandedChange(true) }, mouseLongPress = true)) { anchor() }
    }) { backdrop, close ->
        CascadingItems(items, backdrop, close)
    }
}

@Composable
private fun CascadingItems(
    items: List<GlasmioCascadingMenuItem>,
    backdrop: Backdrop,
    close: () -> Unit,
) {
    var openSubmenu by remember { mutableStateOf<Int?>(null) }
    items.forEachIndexed { index, item ->
        var rowBounds by remember { mutableStateOf<Rect?>(null) }
        Box(Modifier.onGloballyPositioned { rowBounds = it.boundsInWindow() }) {
            CompositionLocalProvider(LocalDesktopMenuDwellMillis provides
                DesktopSubmenuDwellMillis.takeIf { item.children.isNotEmpty() && openSubmenu != index },
            ) {
                GlasmioMenuItem(
                    item.title,
                    onClick = {
                        if (item.children.isNotEmpty()) openSubmenu = index
                        else {
                            close()
                            item.onClick?.invoke()
                        }
                    },
                    systemName = item.systemName ?: if (item.children.isNotEmpty()) "chevron.forward" else null,
                    destructive = item.destructive, enabled = item.enabled, backdrop = backdrop,
                )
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
) {
    var open by remember { mutableStateOf(false) }
    GlasmioMenu(open, { open = it }, options.size, modifier, anchor = {
        GlasmioButton(
            { open = true },
            Modifier.glasmioMenuGesture(onOpenMenu = { open = true }, mouseLongPress = true),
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
