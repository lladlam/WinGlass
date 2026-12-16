// Desktop counterparts to Glasmio sidebar controls (c0c1950), copyright 2026 NEORUAA, Apache-2.0.
package io.github.lladlam.winglass.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isUnspecified
import androidx.compose.ui.unit.sp
import io.github.lladlam.winglass.core.GlassAppearance
import io.github.lladlam.winglass.core.GlassColors
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassAppearance
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.core.LocalGlassDimensions
import io.github.lladlam.winglass.core.segmentedControlBackground
import io.github.lladlam.winglass.geometry.ContinuousRoundedRectangle
import io.github.lladlam.winglass.glass.ConvexCapsule
import io.github.lladlam.winglass.glass.GlassSurface
import io.github.lladlam.winglass.glass.NavigationGlassMaterial
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.icons.SfIcon
import io.github.lladlam.winglass.icons.SfSymbol
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable fun GlasmioSidebarToolbar(
    modifier: Modifier = Modifier,
    leading: @Composable RowScope.() -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(modifier.fillMaxWidth().height(GlasmioToolbarDefaults.Height)
        .padding(vertical = GlasmioToolbarDefaults.VerticalPadding),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Row(verticalAlignment = Alignment.CenterVertically, content = leading)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically, content = trailing)
    }
}

@Composable fun GlasmioSidebarRow(
    title: String,
    symbol: SfSymbol,
    selected: Boolean = false,
    detail: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalGlassColors.current
    GlasmioSidebarRow(title, selected, onClick, modifier,
        leading = { SfIcon(symbol, null, size = 20.dp, tint = colors.accent) },
        trailing = {
            if (detail != null) Text(detail, Modifier.padding(start = 8.dp), style = IosTypography.body,
                color = colors.secondaryContent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        })
}

@Composable fun GlasmioSidebarRow(
    title: String,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    leading: @Composable () -> Unit,
    trailing: @Composable () -> Unit = {},
    leadingControl: @Composable () -> Unit = {},
    contentIndent: Dp = 0.dp,
) {
    val colors = LocalGlassColors.current
    val selection = if (onClick != null) Modifier.selectable(selected, interactionSource = null,
        indication = null, role = Role.Tab, onClick = onClick) else Modifier.semantics { this.selected = selected }
    Row(modifier.fillMaxWidth().heightIn(min = 44.dp).clip(ConvexCapsule)
        .background(if (selected) colors.content.copy(alpha = .1f) else Color.Transparent)
        .then(selection).padding(start = 10.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        leadingControl()
        if (contentIndent > 0.dp) Spacer(Modifier.width(contentIndent))
        Box(Modifier.width(34.dp), contentAlignment = Alignment.Center) { leading() }
        Spacer(Modifier.width(4.dp))
        Text(title, Modifier.weight(1f).padding(vertical = 11.dp), style = IosTypography.body,
            color = colors.content, maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing()
    }
}

@Composable fun GlasmioSidebarSectionHeader(
    title: String,
    expanded: Boolean = true,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    detail: String? = null,
    modifier: Modifier = Modifier,
) = GlasmioSidebarSectionHeader(title, expanded, onExpandedChange, detail, modifier, onExpandedChange != null)

@Composable fun GlasmioSidebarSectionHeader(
    title: String,
    expanded: Boolean,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    detail: String? = null,
    modifier: Modifier = Modifier,
    showsDisclosure: Boolean,
) {
    val colors = LocalGlassColors.current
    Row(modifier.fillMaxWidth().heightIn(min = 54.dp)
        .then(if (onExpandedChange != null) Modifier.clickable(interactionSource = null, indication = null, role = Role.Button) { onExpandedChange(!expanded) } else Modifier)
        .padding(start = 12.dp, end = 16.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = IosTypography.subheadline, color = colors.secondaryContent,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (detail != null) Text(detail, Modifier.padding(start = 8.dp), style = IosTypography.subheadline,
            color = colors.secondaryContent)
        if (showsDisclosure) SfIcon(if (expanded) "chevron.down" else "chevron.forward", null,
            size = 12.dp, tint = colors.content, modifier = Modifier.padding(start = 12.dp))
    }
}

@Composable fun GlasmioSidebarSearchField(
    query: String, onQueryChange: (String) -> Unit, onSearch: (() -> Unit)? = null,
    placeholder: String = "Search", modifier: Modifier = Modifier,
) = GlasmioSidebarSearchField(query, onQueryChange, onSearch, placeholder, modifier, enabled = true)

@Composable fun GlasmioSidebarSearchField(
    query: String, onQueryChange: (String) -> Unit, onSearch: (() -> Unit)? = null,
    placeholder: String = "Search", modifier: Modifier = Modifier,
    enabled: Boolean,
    onBounds: ((Rect) -> Unit)? = null,
) {
    var previous by remember { mutableStateOf(TextFieldValue(query)) }
    val value = previous.copy(text = query)
    SideEffect { if (value != previous) previous = value }
    GlasmioSidebarSearchField(value, {
        previous = it
        if (query != it.text) onQueryChange(it.text)
    }, onSearch, placeholder, modifier, enabled, onBounds)
}

@Composable fun GlasmioSidebarSearchField(
    query: TextFieldValue, onQueryChange: (TextFieldValue) -> Unit, onSearch: (() -> Unit)? = null,
    placeholder: String = "Search", modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onBounds: ((Rect) -> Unit)? = null,
    inputModifier: Modifier = Modifier,
) {
    val colors = LocalGlassColors.current
    val capture = if (onBounds != null && enabled) Modifier.onGloballyPositioned { onBounds(it.boundsInWindow()) }
        else Modifier
    Row(modifier.fillMaxWidth().padding(bottom = 20.dp).then(capture).height(LocalGlassDimensions.current.iconButtonSize)
        .clip(ConvexCapsule).background(colors.segmentedControlBackground).padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically) {
        SfIcon("magnifyingglass", null, size = 16.dp, tint = colors.secondaryContent)
        Spacer(Modifier.width(8.dp))
        BasicTextField(query, onQueryChange, Modifier.weight(1f).then(inputModifier).onPreviewKeyEvent {
            if (!enabled || it.type != KeyEventType.KeyDown) false
            else if (it.key == Key.A && (it.isCtrlPressed || it.isMetaPressed)) {
                onQueryChange(query.copy(selection = TextRange(0, query.text.length), composition = null))
                true
            } else if (onSearch != null && (it.key == Key.Enter || it.key == Key.NumPadEnter)) {
                onSearch()
                true
            } else false
        }, textStyle = IosTypography.body.copy(color = colors.content), singleLine = true, enabled = enabled,
            cursorBrush = SolidColor(colors.accent), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
            decorationBox = { input ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.text.isEmpty()) Text(placeholder, style = IosTypography.body, color = colors.secondaryContent,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    input()
                }
            })
    }
}

/** A drawn desktop symbol at the reference optical size; does not embed platform-private glyphs. */
@Composable fun GlasmioSidebarToggleIcon(modifier: Modifier = Modifier, tint: Color = LocalGlassColors.current.content) {
    val pt = IosTypography.body.fontSize.takeUnless { it.isUnspecified } ?: 17.sp
    val bodyScale = with(LocalDensity.current) { pt.toDp().value / 17f }
    Canvas(modifier.size((25.257129f * bodyScale).dp, (19.782044f * bodyScale).dp)) {
        val f = minOf(size.width / 25.257129f, size.height / 19.782044f)
        val width = 25.257129f * f
        val height = 19.782044f * f
        val stroke = 1.82f * f
        val offset = Offset((size.width - width) / 2 + stroke / 2, (size.height - height) / 2 + stroke / 2)
        drawRoundRect(tint, offset, Size(width - stroke, height - stroke), CornerRadius(2.42f * f),
            style = Stroke(stroke))
        drawLine(tint, Offset(size.width / 2 - 4.68f * f, offset.y + 3.25f * f),
            Offset(size.width / 2 + 4.68f * f, offset.y + 3.25f * f), 1.34f * f, StrokeCap.Round)
    }
}

/** Sized at the current physical rectangle rather than scaling a stretched capsule. */
@Composable fun GlasmioSidebarMorphSurface(
    backdrop: Backdrop,
    bounds: () -> Rect,
    cornerRadius: () -> Float,
    sidebarMaterialProgress: () -> Float,
    modifier: Modifier = Modifier,
    sidebarBackdrop: Backdrop = backdrop,
    tabsColors: GlassColors = LocalGlassColors.current,
    tabsAppearance: GlassAppearance = LocalGlassAppearance.current,
) {
    val density = LocalDensity.current
    val outsets = remember { LayerOutsets(48.dp, 48.dp, 48.dp, 48.dp) }
    val radius = with(density) { cornerRadius().takeIf(Float::isFinite)?.coerceAtLeast(0f)?.toDp() ?: 0.dp }
    fun alpha() = sidebarMaterialProgress().takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f
    Layout(modifier = modifier, content = {
        Box(Modifier.fillMaxSize().graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
            this.outsets = outsets
        }) {
            CompositionLocalProvider(LocalGlassColors provides tabsColors, LocalGlassAppearance provides tabsAppearance) {
                GlassSurface(Modifier.matchParentSize().graphicsLayer {
                    this.alpha = 1f - alpha()
                    this.outsets = outsets
                }, backdrop, NavigationGlassMaterial.RegularLarge, radius, ContinuousRoundedRectangle(radius)) {}
            }
            GlassSurface(Modifier.matchParentSize().graphicsLayer {
                this.alpha = alpha()
                blendMode = BlendMode.Plus
                this.outsets = outsets
            }, sidebarBackdrop, NavigationGlassMaterial.RegularMedium, radius, ContinuousRoundedRectangle(radius)) {}
        }
    }) { children, constraints ->
        val r = bounds().takeIf { !it.isEmpty && it.left.isFinite() && it.top.isFinite() &&
            it.right.isFinite() && it.bottom.isFinite() } ?: Rect.Zero
        val width = constraints.constrainWidth(r.width.roundToInt().coerceAtLeast(0))
        val height = constraints.constrainHeight(r.height.roundToInt().coerceAtLeast(0))
        val child = children.single().measure(Constraints.fixed(width, height))
        val viewportWidth = if (constraints.hasBoundedWidth) constraints.maxWidth
            else constraints.constrainWidth(ceil(r.right.coerceAtLeast(0f)).toInt())
        val viewportHeight = if (constraints.hasBoundedHeight) constraints.maxHeight
            else constraints.constrainHeight(ceil(r.bottom.coerceAtLeast(0f)).toInt())
        layout(viewportWidth, viewportHeight) { child.place(r.left.roundToInt(), r.top.roundToInt()) }
    }
}
