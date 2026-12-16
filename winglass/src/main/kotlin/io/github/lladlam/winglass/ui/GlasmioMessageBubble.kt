// Adapted for WinGlass from Glasmio, copyright 2026 NEORUAA (Apache-2.0).
package io.github.lladlam.winglass.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.GlassColors
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.core.LocalGlassContentColor
import io.github.lladlam.winglass.core.systemGray5
import kotlin.math.ceil

/** A ChatKit-style balloon surface. The host owns message grouping, labels, and actions. */
@Composable
fun GlasmioMessageBubble(
    outgoing: Boolean,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    contentColor: Color = Color.Unspecified,
    showTail: Boolean = true,
    contentPadding: PaddingValues = MessageBubbleDefaults.contentPadding(outgoing, showTail),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalGlassColors.current
    val (fill, foreground) = messageBubbleColors(colors, outgoing, color, contentColor)
    val shape = MessageBubbleDefaults.shape(outgoing, showTail)
    CompositionLocalProvider(LocalContentColor provides foreground, LocalGlassContentColor provides foreground) {
        ProvideTextStyle(IosTypography.body.copy(color = foreground)) {
            Column(
                modifier.defaultMinSize(
                    minWidth = MessageBubbleDefaults.pillHeight,
                    minHeight = MessageBubbleDefaults.minimumHeight(showTail),
                )
                    .drawWithCache {
                        val outline = shape.createOutline(size, layoutDirection, this)
                        val clip = when (outline) {
                            is Outline.Generic -> outline.path
                            is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
                            is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
                        }
                        // Keep the silhouette and content in the outer recording. A clip
                        // GraphicsLayer would leave a child RenderNode owned by the source
                        // window, which disappears when a lifted preview hides that source.
                        onDrawWithContent {
                            drawOutline(outline, fill)
                            clipPath(clip) { this@onDrawWithContent.drawContent() }
                        }
                    }.padding(contentPadding),
                content = content,
            )
        }
    }
}

object MessageBubbleDefaults {
    // CKTextBalloonView measures its text first. Use the host's body line box and the
    // native 10pt text insets so both shape and lifted shadow track Dynamic Type.
    internal val pillHeight: Dp
        @Composable get() {
            val style = IosTypography.body
            return with(LocalDensity.current) {
                ceil((if (style.lineHeight.isSpecified) style.lineHeight else style.fontSize).toPx()).toFloat().toDp()
            } + 20.dp
        }

    @Composable
    fun minimumHeight(showTail: Boolean = true): Dp = messageBubbleMinimumHeight(pillHeight, showTail)

    @Composable
    fun shape(outgoing: Boolean, showTail: Boolean = true): MessageBubbleShape {
        val radius = pillHeight / 2f
        return remember(outgoing, showTail, radius) { MessageBubbleShape(outgoing, showTail, radius) }
    }

    /** iOS 27 round tails reserve only their native vertical inset inside the outline. */
    @Composable
    fun contentPadding(outgoing: Boolean, showTail: Boolean = true): PaddingValues {
        val tail = messageBubbleTailInset(pillHeight, showTail)
        return PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = 10.dp,
            bottom = 10.dp + tail,
        )
    }
}


// Shared measured values; outgoing affects tail reflection, not the text insets.
internal fun messageBubbleMinimumHeight(pillHeight: Dp, showTail: Boolean): Dp =
    pillHeight * if (showTail) 1.169625f else 1f

internal fun messageBubbleTailInset(pillHeight: Dp, showTail: Boolean): Dp =
    if (showTail) pillHeight * .169625f else 0.dp

internal fun messageBubbleColors(
    colors: GlassColors, outgoing: Boolean, fill: Color, content: Color,
): Pair<Color, Color> {
    val body = if (fill != Color.Unspecified) fill else if (outgoing) colors.accent else colors.systemGray5
    val ink = if (content != Color.Unspecified) content else if (outgoing) Color.White else colors.content
    return body to ink
}
