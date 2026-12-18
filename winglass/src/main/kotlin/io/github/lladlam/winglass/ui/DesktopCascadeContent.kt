// Layout adapted from Glasmio c0c1950 (copyright 2026 NEORUAA, Apache-2.0).
package io.github.lladlam.winglass.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.geometry.ContinuousRoundedRectangle
import io.github.lladlam.winglass.icons.SfIcon

internal val CascadePadding = 10.dp
internal val CascadeSeparatorHeight = 20.dp
internal val LocalDesktopCascadeMetrics = staticCompositionLocalOf<CascadeSurfaceMetrics?> { null }

internal data class CascadeColumns(val checks: Boolean, val icons: Boolean)
internal data class CascadeHeaderGrid(
    val columns: Int,
    val columnWidthPx: Int,
    val horizontalInsetPx: Int,
    val rows: Int,
    val maxLabelLines: Int,
)

internal data class CascadeHeaderLayout(val grid: CascadeHeaderGrid, val rowHeight: Dp, val horizontalInset: Dp)
internal data class CascadeSurfaceMetrics(val width: Dp, val height: Dp, val actions: CascadeHeaderLayout?)

internal fun planCascadeHeader(
    count: Int,
    contentWidthPx: Int,
    longestLabelPx: Int,
    regularInsetPx: Int,
    minimumInsetPx: Int,
    minimumTargetPx: Int,
): CascadeHeaderGrid {
    require(count > 0)
    val width = contentWidthPx.coerceAtLeast(1)
    val required = maxOf(1, minimumTargetPx, longestLabelPx + 2 * minimumInsetPx)
    val columns = (width / required).coerceIn(1, count)
    val cell = width / columns
    val inset = ((cell - longestLabelPx) / 2).coerceIn(minimumInsetPx, regularInsetPx)
        .coerceAtMost((cell - 1) / 2)
    return CascadeHeaderGrid(columns, cell, inset, (count - 1) / columns + 1,
        if (longestLabelPx > cell - 2 * inset) 2 else 1)
}
internal fun cascadeColumns(rows: List<GlasmioCascadingMenuItem>, heading: GlasmioCascadingMenuItem? = null): CascadeColumns {
    val checks = heading?.checked != null || rows.any { it.checked != null }
    val icons = !checks || heading?.hasCascadeIcon() == true || rows.any { it.hasCascadeIcon() }
    return CascadeColumns(checks, icons)
}
private fun GlasmioCascadingMenuItem.hasCascadeIcon() = icon != null || systemName != null

internal fun cascadeRowHeight(row: GlasmioCascadingMenuItem): Dp =
    44.dp + (if (row.subtitle != null) 12.dp else 0.dp) + (if ('\n' in row.title) 20.dp else 0.dp)

internal fun Density.cascadeRowsHeight(rows: List<GlasmioCascadingMenuItem>): Int =
    rows.sumOf { cascadeRowHeight(it).roundToPx() + if (it.separatorBefore) CascadeSeparatorHeight.roundToPx() else 0 }

@Composable
internal fun desktopCascadeMetrics(
    actions: List<GlasmioCascadingMenuItem>,
    rows: List<GlasmioCascadingMenuItem>,
    customHeaderHeight: Dp = 0.dp,
): CascadeSurfaceMetrics {
    val measure = rememberTextMeasurer()
    val density = LocalDensity.current
    val viewport = LocalWindowInfo.current.containerDpSize.width
    val itemInk = rows.maxOfOrNull {
        measure.measure(it.title, style = IosTypography.body, maxLines = if ('\n' in it.title) 2 else 1).size.width
    } ?: 0
    val columns = cascadeColumns(rows)
    val widths = actions.map {
        measure.measure(it.title, style = IosTypography.footnote, maxLines = 1).size
    }
    return with(density) {
        val maxAction = actions.indices.maxOfOrNull { index ->
            widths[index].width.toDp() + if (actions[index].checked == true) 19.dp else 0.dp
        } ?: 0.dp
        // Keep the reference's ordinary-width sizing. Within the same safe bound,
        // first reclaim empty label inset, then reflow the unchanged actions by row.
        val w = if (actions.isEmpty()) maxOf(250.dp, itemInk.toDp() + 104.dp +
            if (columns.checks && columns.icons) 22.dp else 0.dp) else
            maxOf(250.dp, maxOf((250.dp - 20.dp) / 3, maxAction + 20.dp) * actions.size + 20.dp + 4.dp)
        val bound = if (viewport > 0.dp) (viewport - 24.dp).coerceAtLeast(1.dp) else w
        val width = minOf(w, bound)
        val inset = CascadePadding.roundToPx()
        val actionsLayout = if (actions.isEmpty()) null else {
            val grid = planCascadeHeader(actions.size, width.roundToPx() - 2 * inset,
                maxAction.roundToPx(), 8.dp.roundToPx(), 2.dp.roundToPx(), 48.dp.roundToPx())
            val rowHeight = actions.indices.maxOf { index ->
                val item = actions[index]
                val checkedWidth = if (item.checked == true) 19.dp.roundToPx() else 0
                val labelHeight = if (grid.maxLabelLines == 1) widths[index].height else {
                    val inkWidth = (grid.columnWidthPx - 2 * grid.horizontalInsetPx - checkedWidth).coerceAtLeast(1)
                    measure.measure(item.title, style = IosTypography.footnote, maxLines = grid.maxLabelLines,
                        overflow = TextOverflow.Ellipsis, constraints = Constraints(maxWidth = inkWidth)).size.height
                }
                val label = maxOf(labelHeight, if (item.checked == true) 15.dp.roundToPx() else 0)
                maxOf(48.dp.roundToPx(), label + 2 * 8.dp.roundToPx() +
                    if (item.hasCascadeIcon()) 26.dp.roundToPx() else 0)
            }
            CascadeHeaderLayout(grid, rowHeight.toDp(), grid.horizontalInsetPx.toDp())
        }
        val header = if (customHeaderHeight > 0.dp) customHeaderHeight.roundToPx()
            else if (actionsLayout == null) 0 else actionsLayout.grid.rows * actionsLayout.rowHeight.roundToPx()
        CascadeSurfaceMetrics(width,
            (2 * inset + cascadeRowsHeight(rows) + header +
                if (header > 0) CascadeSeparatorHeight.roundToPx() else 0).toDp(),
            actionsLayout)
    }
}

@Composable
internal fun DesktopCascadeSeparator(columns: CascadeColumns) {
    val c = LocalGlassColors.current.content.copy(alpha = .16f)
    Box(Modifier.fillMaxWidth().height(CascadeSeparatorHeight), contentAlignment = Alignment.Center) {
        HorizontalDivider(Modifier.padding(horizontal = if (columns.checks) 16.dp else 12.dp),
            thickness = .5.dp, color = c)
    }
}

@Composable
internal fun DesktopCascadeActionBar(
    actions: List<GlasmioCascadingMenuItem>,
    layout: CascadeHeaderLayout,
    interactive: Boolean,
    activate: (() -> Unit) -> Unit,
) {
    val colors = LocalGlassColors.current
    val shape = ContinuousRoundedRectangle(24.dp)
    if (actions.isEmpty()) return
    FlowRow(Modifier.fillMaxWidth(), maxItemsInEachRow = layout.grid.columns) {
        actions.forEach { action ->
            val allowed = interactive && action.enabled
            val run = { activate { action.onClick?.invoke() } }
            Column(Modifier.weight(1f).height(layout.rowHeight).clip(shape)
                .graphicsLayer { alpha = if (action.enabled) 1f else .45f }
                .semantics(mergeDescendants = true) {
                    if (!action.enabled || !interactive) disabled()
                    action.checked?.let { selected = it }
                }.desktopMenuDragTarget(allowed, run, shape)
                .then(if (allowed) Modifier.clickable(interactionSource = null, indication = null,
                    role = Role.Button, onClick = run) else Modifier)
                .padding(vertical = 8.dp, horizontal = layout.horizontalInset),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                if (action.hasCascadeIcon()) {
                    Box(Modifier.size(20.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                        if (action.icon != null) action.icon.invoke()
                        else action.systemName?.let { SfIcon(it, null, size = 20.dp,
                            tint = if (action.destructive) colors.destructive else colors.content) }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (action.checked == true) SfIcon("checkmark", null, size = 15.dp, tint = colors.content)
                    Text(action.title, style = IosTypography.footnote, color = colors.content,
                        textAlign = TextAlign.Center, maxLines = layout.grid.maxLabelLines, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
internal fun DesktopCascadeItemRow(s: CascadeRowContent) {
    val action = s.item
    val canAct = action.enabled && s.enabled
    val c = LocalGlassColors.current
    val ink = if (action.destructive) c.destructive else c.content
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    Row(s.modifier.fillMaxWidth().height(cascadeRowHeight(action))
        .graphicsLayer { alpha = if (action.enabled) 1f else .45f }
        .semantics(mergeDescendants = true) {
            if (!canAct) disabled()
            action.checked?.let { selected = it }
            if (action.children.isNotEmpty()) stateDescription = if (s.heading) "Expanded" else "Collapsed"
        }
        .desktopMenuDragTarget(canAct, s.onClick, androidx.compose.foundation.shape.CircleShape)
        .then(if (canAct) Modifier.clickable(interactionSource = null, indication = null,
            role = Role.Button, onClick = s.onClick) else Modifier)
        .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (s.columns.checks) {
            Box(Modifier.width(20.dp).clearAndSetSemantics {}, contentAlignment = Alignment.CenterStart) {
                if (action.checked == true) SfIcon("checkmark", null, size = 12.dp, tint = ink)
            }
            Spacer(Modifier.width(2.dp))
        }
        if (s.columns.icons && action.hasCascadeIcon()) {
            Box(Modifier.size(20.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                if (action.icon != null) action.icon.invoke()
                else action.systemName?.let { SfIcon(it, null, size = 20.dp, tint = ink) }
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            val layout = remember { mutableStateOf<TextLayoutResult?>(null) }
            Text(action.title, style = IosTypography.body, color = ink, fontWeight = FontWeight.Normal,
                modifier = Modifier.drawWithContent {
                    drawContent()
                    val strokeEm = cascadeLabelStrokeEm(s.titleProgress)
                    if (strokeEm > 0f) layout.value?.let { glyphs ->
                        // Preserve shaping, line breaks and click bounds on systems with
                        // discrete weights. Draw around the same regular glyph paths.
                        val width = glyphs.layoutInput.style.fontSize.toPx() * strokeEm
                        drawText(glyphs, color = ink, drawStyle = Stroke(width, join = StrokeJoin.Round))
                    }
                },
                maxLines = if ('\n' in action.title) 2 else 1, overflow = TextOverflow.Ellipsis,
                onTextLayout = { layout.value = it })
            action.subtitle?.let { Text(it, style = IosTypography.footnote, color = c.secondaryContent,
                maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        if (action.children.isNotEmpty()) {
            Box(Modifier.size(14.dp, 22.dp).graphicsLayer {
                rotationZ = cascadeDisclosureDegrees(s.titleProgress, rtl = direction < 0)
                if (direction < 0) scaleX = -1f
            }, contentAlignment = Alignment.Center) {
                SfIcon("chevron.right", null, size = 14.dp, tint = ink)
            }
        }
    }
}


// Glasmio desktop fallback: 400→600 appears as 0→.028 em, without remeasuring the typeface.
internal fun cascadeLabelStrokeEm(progress: Float): Float = .028f * progress.coerceIn(0f, 1f)

internal fun cascadeDisclosureDegrees(progress: Float, rtl: Boolean): Float =
    (if (rtl) -90f else 90f) * progress.coerceIn(0f, 1f)
