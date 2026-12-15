package io.github.lladlam.winglass.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.glass.ConvexCapsule
import io.github.lladlam.winglass.glass.GlassSurface
import io.github.lladlam.winglass.glass.GlassControlLens
import io.github.lladlam.winglass.glass.NativeControlLensStyle
import io.github.lladlam.winglass.glass.desktopControlLift
import io.github.lladlam.winglass.glass.LocalGlassBackdrop
import io.github.lladlam.winglass.glass.NavigationGlassMaterial
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.icons.SfIcon
import io.github.lladlam.winglass.icons.SfSymbol

@Immutable
data class GlasmioTabItem<T>(
    val key: T, val label: String, val symbol: SfSymbol, val contentDescription: String = label,
)

enum class GlasmioNavigationBarStyle {
    Portrait, Horizontal;
    val surfaceHeight: Dp get() = if (this == Horizontal) 44.dp else 58.dp
    val iconSize: Dp get() = if (this == Horizontal) 20.dp else 25.dp
}

object GlasmioTabBarDefaults {
    val Height = 44.dp
}

@Composable
fun <T> GlasmioNavigationBar(
    items: List<GlasmioTabItem<T>>,
    selected: T,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    style: GlasmioNavigationBarStyle = GlasmioNavigationBarStyle.Portrait,
    compact: Boolean = false,
    backdrop: Backdrop = LocalGlassBackdrop.current,
) {
    GlassSurface(modifier, backdrop, cornerRadius = 1000.dp, shape = ConvexCapsule) {
        Row(
            Modifier.padding(4.dp).selectableGroup().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items.forEach { item ->
                androidx.compose.runtime.key(item.key) {
                    val chosen = selected == item.key
                    val interaction = remember { MutableInteractionSource() }
                    val lift = desktopControlLift(interaction)
                    val colors = LocalGlassColors.current
                    val color = if (chosen) colors.accent else colors.content
                    val target = Modifier.widthIn(min = if (compact) 44.dp else 58.dp)
                        .heightIn(min = style.surfaceHeight - 8.dp).clip(ConvexCapsule)
                        .semantics { contentDescription = item.contentDescription }
                        .selectable(chosen, interactionSource = interaction, indication = null, role = Role.Tab) { onSelected(item.key) }
                    val label: @Composable () -> Unit = {
                        AnimatedVisibility(!compact) {
                            Text(item.label, style = IosTypography.caption, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    val icon: @Composable () -> Unit = { SfIcon(item.symbol, null, tint = color, size = style.iconSize) }
                    val button: @Composable () -> Unit = {
                        if (style == GlasmioNavigationBarStyle.Horizontal) {
                            Row(
                                Modifier.padding(horizontal = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) { icon(); label() }
                        } else {
                            Column(Modifier.padding(horizontal = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                icon()
                                label()
                            }
                        }
                    }
                    if (chosen) {
                        GlassControlLens(NativeControlLensStyle.TabBarIndicator, lift, target,
                            backdrop, colors.accent.copy(alpha = .17f)) { Box(Modifier.align(Alignment.Center)) { button() } }
                    } else Box(target, contentAlignment = Alignment.Center) { button() }
                }
            }
        }
    }
}

@Composable
fun <T> GlasmioTabBar(
    items: List<GlasmioTabItem<T>>, selected: T, onSelected: (T) -> Unit,
    modifier: Modifier = Modifier, backdrop: Backdrop = LocalGlassBackdrop.current,
) = GlasmioNavigationBar(items, selected, onSelected, modifier, GlasmioNavigationBarStyle.Horizontal, backdrop = backdrop)

@Composable
fun GlasmioSidebar(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    GlassSurface(modifier, material = NavigationGlassMaterial.RegularLarge, cornerRadius = 28.dp) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp), content = content)
    }
}

@Composable
fun GlasmioSidebarRow(
    title: String, systemName: String, selected: Boolean, onClick: () -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true,
) {
    val colors = LocalGlassColors.current
    Row(
        modifier.fillMaxWidth().heightIn(min = 38.dp).clip(ConvexCapsule)
            .background(if (selected) colors.accent.copy(alpha = .14f) else androidx.compose.ui.graphics.Color.Transparent)
            .selectable(selected, enabled, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        val ink = if (selected) colors.accent else colors.content
        SfIcon(systemName, null, tint = ink, size = 19.dp)
        Text(title, color = ink, style = IosTypography.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun GlasmioSidebarSectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(title, modifier.padding(horizontal = 12.dp, vertical = 7.dp), style = IosTypography.headline)
}

enum class GlasmioBottomToolbarStyle { Text, Symbols, Search }

object GlasmioToolbarDefaults {
    val Height = 56.dp
}

@Composable
fun GlasmioTopBar(
    title: String, modifier: Modifier = Modifier, subtitle: String? = null,
    style: GlasmioTopBarStyle = GlasmioTopBarStyle.Default,
    navigation: @Composable RowScope.() -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    GlassSurface(modifier) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = GlasmioToolbarDefaults.Height).padding(horizontal = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            navigation()
            Column(Modifier.weight(1f)) {
                val type = if (style == GlasmioTopBarStyle.LargeTitle) IosTypography.largeTitle else IosTypography.headline
                Text(title, style = type, maxLines = 1, overflow = TextOverflow.Ellipsis)
                subtitle?.let { Text(it, style = IosTypography.caption, maxLines = 1) }
            }
            actions()
        }
    }
}

@Composable
fun GlasmioBottomToolbar(
    modifier: Modifier = Modifier,
    style: GlasmioBottomToolbarStyle = GlasmioBottomToolbarStyle.Symbols,
    content: @Composable RowScope.() -> Unit,
) {
    val spacing = when (style) {
        GlasmioBottomToolbarStyle.Text -> Arrangement.spacedBy(16.dp)
        GlasmioBottomToolbarStyle.Symbols -> Arrangement.spacedBy(8.dp)
        GlasmioBottomToolbarStyle.Search -> Arrangement.spacedBy(4.dp)
    }
    GlassSurface(modifier, cornerRadius = 1000.dp, shape = ConvexCapsule) {
        Row(
            Modifier.heightIn(min = 46.dp).padding(horizontal = 10.dp), spacing,
            verticalAlignment = Alignment.CenterVertically, content = content,
        )
    }
}
