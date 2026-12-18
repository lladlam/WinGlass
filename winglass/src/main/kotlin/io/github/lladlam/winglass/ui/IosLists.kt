package io.github.lladlam.winglass.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.constrainHeight
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.core.segmentedControlBackground
import io.github.lladlam.winglass.core.swipeBackExcluded
import io.github.lladlam.winglass.geometry.ContinuousRoundedRectangle
import io.github.lladlam.winglass.icons.SfIcon
import io.github.lladlam.winglass.icons.LocalSfToolbarSymbols
import io.github.lladlam.winglass.glass.ConvexCapsule
import kotlin.math.abs
import kotlin.math.roundToInt

private val GroupedListRadius = 26.dp
private val GroupedListShape = ContinuousRoundedRectangle(GroupedListRadius)
private val LocalGroupedListCoordinates = staticCompositionLocalOf<androidx.compose.runtime.State<LayoutCoordinates?>?> { null }

internal fun groupedListSeparatorVisible(rowTopInGroupPx: Float?): Boolean =
    rowTopInGroupPx == null || abs(rowTopInGroupPx) >= 0.5f

private fun rowTopInGroup(owner: LayoutCoordinates?, row: LayoutCoordinates?): Float? =
    if (owner != null && row != null && owner.isAttached && row.isAttached &&
        owner.findRootCoordinates() === row.findRootCoordinates()
    ) owner.localPositionOf(row, Offset.Zero).y else null
internal val LocalOptionTrailing = staticCompositionLocalOf { false }
internal val LocalOptionRowContentAlpha = staticCompositionLocalOf { 1f }

@Composable
fun GlasmioOptionRow(
    modifier: Modifier,
    bodySizing: Modifier,
    contentAlpha: Float,
    showTopSeparator: Boolean,
    leading: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    bodyVerticalPadding: Dp = 0.dp,
    labelVerticalPadding: Dp = 0.dp,
    labels: @Composable () -> Unit,
    trailing: @Composable RowScope.() -> Unit,
) {
    val colors = LocalGlassColors.current
    Row(
        modifier.fillMaxWidth()
            .glasmioGroupedListSeparator(LocalDesktopSheetMaterial.current?.separator ?: colors.separator, showTopSeparator, 20.dp)
            .then(bodySizing).padding(horizontal = 20.dp, vertical = bodyVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CompositionLocalProvider(
            LocalContentColor provides colors.content.copy(alpha = contentAlpha),
            LocalOptionRowContentAlpha provides contentAlpha,
        ) {
            leading?.invoke()
            icon?.invoke()
            Column(Modifier.weight(1f).padding(vertical = labelVerticalPadding)) { labels() }
            CompositionLocalProvider(LocalOptionTrailing provides true) { trailing() }
        }
    }
}

fun Modifier.glasmioGroupedListClip(): Modifier = clip(GroupedListShape)

/** Draws an inset rule, suppressing it only at the actual top of a framed list. */
@Composable
fun Modifier.glasmioGroupedListSeparator(
    color: Color,
    visible: Boolean = true,
    horizontalInset: Dp = 0.dp,
): Modifier {
    if (!visible) return this
    val group = LocalGroupedListCoordinates.current
    var row by remember(group) { mutableStateOf<LayoutCoordinates?>(null) }
    var atTopEdge by remember(group) { mutableStateOf<Boolean?>(null) }
    val position = if (group != null) Modifier.onGloballyPositioned {
        row = it
        atTopEdge = rowTopInGroup(group.value, it)?.let { y -> !groupedListSeparatorVisible(y) }
    } else Modifier
    return this.then(position).drawBehind {
        val topEdge = atTopEdge ?: !groupedListSeparatorVisible(rowTopInGroup(group?.value, row))
        if (!topEdge) {
            val inset = horizontalInset.toPx().coerceIn(0f, size.width / 2f)
            val stroke = 1.dp.toPx()
            drawLine(color, Offset(inset, stroke / 2f), Offset(size.width - inset, stroke / 2f), strokeWidth = stroke)
        }
    }
}

@Composable
fun Modifier.glasmioGroupedListBackground(shape: Shape = GroupedListShape): Modifier {
    val row = if (shape is GroupedListSlice) drawWithContent {
        clipRect { this@drawWithContent.drawContent() }
    } else this
    val sheet = LocalDesktopSheetMaterial.current
    // A retained Compose clip can cache an opaque dark cell even after the
    // custom backplate changes. Keep the same outline in the scene draw pass.
    return if (sheet != null) {
        row.drawWithCache {
            val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
            onDrawWithContent { clipPath(path) { this@onDrawWithContent.drawContent() } }
        }.desktopSheetCell(sheet)
    } else row.clip(shape).background(LocalGlassColors.current.elevatedBackground)
}

@Composable
fun Modifier.glasmioGroupedListRowBackground(): Modifier = glasmioGroupedListBackground(RectangleShape)

@Composable
fun Modifier.glasmioGroupedListRowBackground(first: Boolean, last: Boolean): Modifier =
    glasmioGroupedListBackground(
        when {
            first && last -> GroupedListShape
            first -> FirstRegularGroupRow
            last -> LastRegularGroupRow
            else -> RectangleShape
        },
    )

/** A virtual row's visible slice of the full outline, including compact/variable-height rows. */
@Composable
fun Modifier.glasmioGroupedListRowBackground(groupHeight: Dp, rowTop: Dp): Modifier {
    require(groupHeight.value.isFinite() && rowTop.value.isFinite() && rowTop >= 0.dp && rowTop <= groupHeight)
    return glasmioGroupedListBackground(remember(groupHeight, rowTop) { GroupedListSlice(groupHeight, rowTop) })
}

private val FirstRegularGroupRow = GroupedListSlice(height = null, top = 0.dp)
private val LastRegularGroupRow = GroupedListSlice(height = null, top = null)

private class GroupedListSlice(private val height: Dp?, private val top: Dp?) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val groupHeight = height?.roundToPx()?.toFloat() ?: maxOf(
            (GroupedListRadius * 4).toPx(), size.height + 52.dp.toPx(),
        )
        val rowTop = top?.roundToPx()?.toFloat() ?: (groupHeight - size.height)
        if (size.width <= 0f || size.height <= 0f || rowTop >= groupHeight) return@with Outline.Rectangle(Rect.Zero)
        val cornerExtent = GroupedListRadius.toPx() * 2f
        if (rowTop >= cornerExtent && groupHeight - rowTop - size.height >= cornerExtent) {
            return@with Outline.Rectangle(Rect(0f, 0f, size.width, size.height))
        }
        val outline = GroupedListShape.createOutline(Size(size.width, groupHeight), layoutDirection, density)
        if (rowTop == 0f && size.height == groupHeight) return@with outline
        Outline.Generic(Path().apply {
            addOutline(outline)
            translate(Offset(0f, -rowTop))
        })
    }
}

@Composable
fun GlasmioGroupedList(
    modifier: Modifier = Modifier,
    framed: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val group = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val inSheet = LocalDesktopSheetMaterial.current != null
    CompositionLocalProvider(LocalGroupedListCoordinates provides if (framed) group else null) {
        Column(
            modifier.fillMaxWidth().then(
                if (framed) Modifier.onGloballyPositioned { group.value = it }
                    .then(if (inSheet) Modifier else Modifier.glasmioGroupedListClip()).glasmioGroupedListBackground() else Modifier,
            ),
            content = content,
        )
    }
}

@Composable
fun GlasmioListRowText(
    text: String,
    modifier: Modifier = Modifier,
    secondary: Boolean = false,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
    maxLines: Int = 1,
) {
    val colors = LocalGlassColors.current
    val resolved = if (color != Color.Unspecified) color else if (secondary) colors.secondaryContent else colors.content
    val style = if (secondary) IosTypography.subheadline else IosTypography.body
    val carrier = if (LocalDesktopSheetMaterial.current != null) color else resolved
    DesktopSheetLabel(text, modifier, style, secondary, maxLines, TextOverflow.Ellipsis, textAlign, carrier)
}

@Composable
fun GlasmioListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    detail: String? = null,
    systemName: String? = null,
    leading: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    showTopSeparator: Boolean = true,
    enabled: Boolean = true,
) = GlasmioListRow(
    titleContent = {
        if (LocalDesktopSheetMaterial.current == null) Text(title)
        else GlasmioListRowText(title, color = if (enabled) Color.Unspecified else LocalContentColor.current)
    },
    modifier = modifier,
    subtitleContent = subtitle?.let { subtitleText ->
        {
            if (LocalDesktopSheetMaterial.current == null) Text(subtitleText)
            else GlasmioListRowText(subtitleText, secondary = true)
        }
    },
    detail = detail, systemName = systemName, leading = leading, onClick = onClick, trailing = trailing,
    showTopSeparator = showTopSeparator, enabled = enabled,
)

/** A full-width adjustment belongs below its option label, not in the trailing accessory slot. */
@Composable
fun GlasmioListRow(
    title: String,
    adjustment: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    systemName: String? = null,
    enabled: Boolean = true,
    showTopSeparator: Boolean = true,
) {
    val colors = LocalGlassColors.current
    val sheet = LocalDesktopSheetMaterial.current
    Box(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth()) {
            GlasmioOptionRow(
                modifier = Modifier.padding(top = 12.dp),
                bodySizing = Modifier,
                contentAlpha = if (enabled) 1f else .4f,
                showTopSeparator = false,
                icon = systemName?.let { { SfIcon(it, null, size = 20.dp, tint = colors.accent) } },
                labels = {
                    val labelColor = LocalContentColor.current
                    GlasmioListRowText(title, color = if (enabled && sheet != null) Color.Unspecified else labelColor)
                    subtitle?.let {
                        val subtitleColor = colors.secondaryContent
                        GlasmioListRowText(it, secondary = true, color = when {
                            !enabled -> subtitleColor.copy(alpha = subtitleColor.alpha * .4f)
                            sheet != null -> Color.Unspecified
                            else -> subtitleColor
                        })
                    }
                },
                trailing = {},
            )
            Box(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 12.dp)) {
                adjustment()
            }
        }
        if (showTopSeparator) {
            Box(Modifier.matchParentSize()
                .padding(start = if (systemName == null) 20.dp else 60.dp, end = 20.dp)
                .glasmioGroupedListSeparator(sheet?.separator ?: colors.separator))
        }
    }
}

@Composable
fun GlasmioListRow(
    titleContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    subtitleContent: (@Composable () -> Unit)? = null,
    detail: String? = null,
    systemName: String? = null,
    leading: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    showTopSeparator: Boolean = true,
    enabled: Boolean = true,
) {
    val colors = LocalGlassColors.current
    val action = if (onClick == null) Modifier else Modifier.clickable(enabled, role = Role.Button, onClick = onClick)
    GlasmioOptionRow(
        modifier.then(action), Modifier.heightIn(min = 52.dp), if (enabled) 1f else 0.45f, showTopSeparator,
        leading = leading,
        icon = systemName?.let { { SfIcon(it, null, tint = colors.accent, size = 20.dp) } },
        labelVerticalPadding = 8.dp,
        labels = {
            ProvideTextStyle(IosTypography.body, titleContent)
            subtitleContent?.let {
                CompositionLocalProvider(LocalContentColor provides colors.secondaryContent) {
                    ProvideTextStyle(IosTypography.subheadline, it)
                }
            }
        },
        trailing = {
            detail?.let { GlasmioListRowText(it, secondary = true) }
            trailing?.invoke()
            if (onClick != null && trailing == null) {
                SfIcon("chevron.forward", null, size = 15.dp, tint = colors.tertiaryContent)
            }
        },
    )
}

@Composable
fun GlasmioCardTitle(title: String, modifier: Modifier = Modifier) {
    val sheet = LocalDesktopSheetMaterial.current
    DesktopSheetLabel(title, modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 6.dp),
        IosTypography.body.copy(fontWeight = FontWeight(590)), true, 1, TextOverflow.Ellipsis, null,
        if (sheet == null) LocalGlassColors.current.secondaryContent else Color.Unspecified)

}

@Composable
fun GlasmioSectionTitle(title: String, modifier: Modifier = Modifier) = GlasmioCardTitle(title, modifier)

@Composable
fun GlasmioGroupedTableFooter(text: String, modifier: Modifier = Modifier) {
    val sheet = LocalDesktopSheetMaterial.current
    DesktopSheetLabel(text, modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 8.dp),
        IosTypography.footnote, true, Int.MAX_VALUE, TextOverflow.Clip, null,
        if (sheet == null) LocalGlassColors.current.secondaryContent else Color.Unspecified)
}

/** The collapsed date/time accessory uses the pinned 34dp capsule. */
@Composable
fun GlasmioListValuePill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = LocalGlassColors.current
    Box(
        Modifier.offset(x = if (LocalOptionTrailing.current) 2.dp else 0.dp).then(modifier)
            .height(34.dp).clip(ConvexCapsule).background(colors.segmentedControlBackground)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = IosTypography.body, color = colors.content.copy(alpha = if (enabled) 1f else 0.4f))
    }
}

internal fun listSwipePhysicalSign(atStart: Boolean, direction: LayoutDirection): Float =
    if (atStart == (direction == LayoutDirection.Ltr)) 1f else -1f

internal fun listSwipeShouldReveal(distance: Float, offset: Float): Boolean =
    distance > 0f && offset >= distance * .5f

private val LocalListSwipeActionEnabled = staticCompositionLocalOf { true }

@Composable
fun GlasmioListSwipeActions(
    revealed: Boolean,
    onRevealedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    actionsAtStart: Boolean = false,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable () -> Unit,
) {
    var actionWidth by remember { mutableFloatStateOf(0f) }
    var drag by remember { mutableFloatStateOf(Float.NaN) }
    val direction = LocalLayoutDirection.current
    val sign = listSwipePhysicalSign(actionsAtStart, direction)
    val extent = if (actionWidth > 0f) actionWidth + with(LocalDensity.current) { 10.dp.toPx() } else 0f
    val animated by animateFloatAsState(
        if (drag.isFinite()) drag else if (revealed) extent else 0f,
        if (drag.isFinite()) androidx.compose.animation.core.snap() else spring(stiffness = Spring.StiffnessMediumLow),
    )
    val offset = if (drag.isFinite()) drag else animated
    val shown = revealed || drag.isFinite() || offset > .5f
    val interactive = revealed && !drag.isFinite()
    val update by rememberUpdatedState(onRevealedChange)
    Layout(
        modifier = modifier.fillMaxWidth().clipToBounds().swipeBackExcluded(),
        content = {
            // Measure while closed, but don't place hidden actions in the input/semantics tree.
            CompositionLocalProvider(LocalListSwipeActionEnabled provides interactive) {
                Row(Modifier.onSizeChanged { actionWidth = it.width.toFloat() }
                    .padding(start = if (actionsAtStart) 16.dp else 0.dp, end = if (actionsAtStart) 0.dp else 16.dp)
                    .alpha(if (shown) 1f else 0f)
                    .then(if (interactive) Modifier else Modifier.clearAndSetSemantics {}),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
                    content = actions)
            }
            Box(
                Modifier.fillMaxWidth().absoluteOffset { IntOffset((offset * sign).roundToInt(), 0) }
                    .clip(ConvexCapsule).background(LocalGlassColors.current.elevatedBackground)
                    .pointerInput(sign, extent) {
                        detectHorizontalDragGestures(
                            onDragStart = { drag = offset.coerceIn(0f, extent) },
                            onDragCancel = { drag = Float.NaN },
                            onDragEnd = {
                                val reveal = listSwipeShouldReveal(extent, drag)
                                drag = Float.NaN
                                update(reveal)
                            },
                        ) { change, amount ->
                            change.consume()
                            drag = (drag + amount * sign).coerceIn(0f, extent)
                        }
                    }, propagateMinConstraints = true, content = { content() },
            )
        },
    ) { measurables, constraints ->
        val actionsPlaceable = measurables[0].measure(constraints.copy(minWidth = 0, minHeight = 0))
        val row = measurables[1].measure(constraints.copy(minHeight = maxOf(constraints.minHeight, actionsPlaceable.height)))
        val width = constraints.constrainWidth(maxOf(actionsPlaceable.width, row.width))
        val height = constraints.constrainHeight(maxOf(actionsPlaceable.height, row.height))
        layout(width, height) {
            if (shown) actionsPlaceable.placeRelative(
                if (actionsAtStart) 0 else width - actionsPlaceable.width, (height - actionsPlaceable.height) / 2,
            )
            row.placeRelative(0, 0)
        }
    }
}

enum class GlasmioSwipeActionStyle { SymbolOnly, SymbolAndLabel, SymbolAndLabelTall }

@Composable
fun GlasmioListSwipeAction(
    systemName: String,
    onClick: () -> Unit,
    containerColor: Color,
    modifier: Modifier = Modifier,
    label: String? = null,
    contentDescription: String? = label,
    style: GlasmioSwipeActionStyle = if (label == null) GlasmioSwipeActionStyle.SymbolOnly
        else GlasmioSwipeActionStyle.SymbolAndLabelTall,
) {
    val colors = LocalGlassColors.current
    val enabled = LocalListSwipeActionEnabled.current
    val inline = style == GlasmioSwipeActionStyle.SymbolAndLabel
    val caption = IosTypography.body.copy(fontSize = 13.sp, lineHeight = 15.sp, letterSpacing = 0.sp,
        fontWeight = if (style == GlasmioSwipeActionStyle.SymbolAndLabelTall) FontWeight(510) else FontWeight.Normal)
    val description = if (contentDescription == null) Modifier else Modifier.semantics {
        this.contentDescription = contentDescription
    }
    val symbol: @Composable () -> Unit = {
        CompositionLocalProvider(LocalSfToolbarSymbols provides true) {
            SfIcon(systemName, null, modifier = Modifier.size(if (inline) 15.dp else 44.dp, 20.dp),
                size = 20.dp, fontSize = if (inline) 16.sp else 17.sp,
                fontFeatureSettings = if (inline) "'ss15' 1" else "'ss16' 1", tint = Color.White)
        }
    }
    if (style == GlasmioSwipeActionStyle.SymbolAndLabelTall) {
        Column(modifier.width(60.dp).height(68.dp).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .then(description).padding(top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.fillMaxWidth().height(38.dp).clip(ConvexCapsule).background(containerColor),
                contentAlignment = Alignment.Center) { symbol() }
            Text(label.orEmpty(), Modifier.fillMaxWidth(), style = caption,
                color = if (colors.isDark) Color(0xFFEBEBF5).copy(alpha = .70f) else Color(0xFF3C3C43).copy(alpha = .60f),
                textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } else {
        Row(modifier.height(44.dp).width(if (inline) 84.dp else 60.dp).clip(ConvexCapsule)
            .background(containerColor).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .then(description).padding(horizontal = if (inline) 4.dp else 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically) {
            symbol()
            if (inline) Text(label.orEmpty(), color = Color.White, style = caption, maxLines = 1)
        }
    }
}
