package io.github.lladlam.winglass.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.core.segmentedControlBackground
import io.github.lladlam.winglass.core.swipeBackExcluded
import io.github.lladlam.winglass.geometry.ContinuousRoundedRectangle
import io.github.lladlam.winglass.icons.SfIcon
import kotlin.math.roundToInt

private val GroupedListShape = ContinuousRoundedRectangle(26.dp)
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
            .glasmioGroupedListSeparator(colors.separator, showTopSeparator, 20.dp)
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

fun Modifier.glasmioGroupedListSeparator(
    color: Color,
    visible: Boolean = true,
    horizontalInset: Dp = 0.dp,
): Modifier {
    if (!visible) return this
    return drawBehind {
        val inset = horizontalInset.toPx().coerceIn(0f, size.width / 2f)
        drawLine(color, Offset(inset, 0.5f), Offset(size.width - inset, 0.5f), strokeWidth = 1f)
    }
}

@Composable
fun Modifier.glasmioGroupedListBackground(shape: Shape = GroupedListShape): Modifier =
    background(LocalGlassColors.current.elevatedBackground, shape)

@Composable
fun Modifier.glasmioGroupedListRowBackground(): Modifier = glasmioGroupedListBackground(RectangleShape)

@Composable
fun Modifier.glasmioGroupedListRowBackground(first: Boolean, last: Boolean): Modifier =
    glasmioGroupedListBackground(
        when {
            first && last -> GroupedListShape
            first -> ContinuousRoundedRectangle(topStart = 26.dp, topEnd = 26.dp, bottomStart = 0.dp, bottomEnd = 0.dp)
            last -> ContinuousRoundedRectangle(topStart = 0.dp, topEnd = 0.dp, bottomStart = 26.dp, bottomEnd = 26.dp)
            else -> RectangleShape
        },
    )

@Composable
fun GlasmioGroupedList(
    modifier: Modifier = Modifier,
    framed: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxWidth().then(
            if (framed) Modifier.glasmioGroupedListClip().glasmioGroupedListBackground() else Modifier,
        ),
        content = content,
    )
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
    Text(
        text, modifier, color = resolved, textAlign = textAlign, maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = if (secondary) IosTypography.subheadline else IosTypography.body,
    )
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
    titleContent = { Text(title) },
    modifier = modifier,
    subtitleContent = subtitle?.let { { Text(it) } },
    detail = detail, systemName = systemName, leading = leading, onClick = onClick, trailing = trailing,
    showTopSeparator = showTopSeparator, enabled = enabled,
)

@Composable
fun GlasmioListRow(
    title: String,
    adjustment: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    systemName: String? = null,
    enabled: Boolean = true,
    showTopSeparator: Boolean = true,
) = GlasmioListRow(
    title, modifier, subtitle, systemName = systemName, trailing = adjustment,
    showTopSeparator = showTopSeparator, enabled = enabled,
)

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
    Text(
        title, modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 6.dp),
        style = IosTypography.body.copy(fontWeight = FontWeight(590)),
        color = LocalGlassColors.current.secondaryContent,
    )
}

@Composable
fun GlasmioSectionTitle(title: String, modifier: Modifier = Modifier) = GlasmioCardTitle(title, modifier)

@Composable
fun GlasmioGroupedTableFooter(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 8.dp),
        style = IosTypography.footnote, color = LocalGlassColors.current.secondaryContent,
    )
}

@Composable
fun GlasmioListValuePill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Text(
        text,
        modifier.clip(ContinuousRoundedRectangle(17.dp)).background(LocalGlassColors.current.segmentedControlBackground)
            .clickable(enabled, role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp),
        style = IosTypography.subheadline,
    )
}

@Composable
fun GlasmioListSwipeActions(
    revealed: Boolean,
    onRevealedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    actionsAtStart: Boolean = false,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable () -> Unit,
) {
    var extent by remember { mutableFloatStateOf(0f) }
    var drag by remember { mutableFloatStateOf(Float.NaN) }
    val direction = LocalLayoutDirection.current
    val sign = if (actionsAtStart == (direction == LayoutDirection.Ltr)) 1f else -1f
    val target = if (drag.isFinite()) drag else if (revealed) extent else 0f
    val animated by animateFloatAsState(target, spring(dampingRatio = .82f))
    val offset = if (drag.isFinite()) drag else animated
    val update by rememberUpdatedState(onRevealedChange)
    val isRevealed by rememberUpdatedState(revealed)
    Box(modifier.fillMaxWidth().clipToBounds().swipeBackExcluded()) {
        Box(Modifier.matchParentSize(), contentAlignment = if (actionsAtStart) Alignment.CenterStart else Alignment.CenterEnd) {
            Row(Modifier.onSizeChanged { extent = it.width.toFloat() }, content = actions)
        }
        Box(
            Modifier.fillMaxWidth().offset { IntOffset((offset * sign).roundToInt(), 0) }
                .background(LocalGlassColors.current.elevatedBackground)
                .pointerInput(sign) {
                    detectHorizontalDragGestures(
                        onDragStart = { drag = if (isRevealed) extent else 0f },
                        onDragCancel = { drag = Float.NaN },
                        onDragEnd = {
                            val reveal = extent > 0f && drag >= extent * .4f
                            drag = Float.NaN
                            update(reveal)
                        },
                    ) { change, amount ->
                        change.consume()
                        drag = (drag + amount * sign).coerceIn(0f, extent)
                    }
                },
        ) { content() }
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
    Column(
        modifier.widthIn(min = 64.dp).background(containerColor).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = if (style == GlasmioSwipeActionStyle.SymbolAndLabelTall) 12.dp else 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        SfIcon(systemName, contentDescription, tint = Color.White, size = 21.dp)
        if (label != null && style != GlasmioSwipeActionStyle.SymbolOnly) {
            Text(label, color = Color.White, style = IosTypography.caption)
        }
    }
}
