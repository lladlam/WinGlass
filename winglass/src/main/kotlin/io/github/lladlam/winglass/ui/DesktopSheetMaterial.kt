// Sheet cell and text transfer recipes adapted from Glasmio c0c1950 (Apache-2.0).
package io.github.lladlam.winglass.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import io.github.lladlam.winglass.glass.render.backdropTransform

enum class GlasmioSheetGroupedListStyle { Native, ToolbarTint }
val LocalGlasmioSheetGroupedListStyle = staticCompositionLocalOf { GlasmioSheetGroupedListStyle.Native }
internal val LocalDesktopSheetMaterial = staticCompositionLocalOf<DesktopSheetMaterial?> { null }

@Stable
internal class DesktopSheetMaterial(val dark: Boolean, val fraction: State<Float>, val plate: GraphicsLayer) {
    var coordinates: LayoutCoordinates? = null
    val vibrancy get() = fraction.value.coerceIn(0f, 1f)
    val cell get() = if (dark) Color(0xFF272729) else Color.White
    val separator get() = if (dark) Color(0x80545458) else Color(0x1F3C3C43)
    val primary get() = if (dark) Color.White else Color.Black
    val secondary get() = if (dark) Color(0x99EBEBF5) else Color(0x993C3C43)
}

internal fun desktopSheetCellFill(dark: Boolean, fraction: Float): Color =
    (if (dark) Color(0xFF272729) else Color.White).copy(alpha = 1f - .45f * fraction.coerceIn(0f, 1f))

internal fun desktopSheetLabelBias(dark: Boolean, secondary: Boolean): Float = when {
    dark && secondary -> .3f
    dark -> .95f
    secondary -> -.4f
    else -> -1f
}

private fun biasFilter(bias: Float): ColorFilter = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
    1f, 0f, 0f, 0f, bias * 255f,
    0f, 1f, 0f, 0f, bias * 255f,
    0f, 0f, 1f, 0f, bias * 255f,
    0f, 0f, 0f, 1f, 0f,
)))
private val cellBias = biasFilter(.06f)
private class PlateTarget { var coordinates: LayoutCoordinates? = null }

@Composable
internal fun Modifier.desktopSheetCell(context: DesktopSheetMaterial): Modifier {
    val style = LocalGlasmioSheetGroupedListStyle.current
    if (!context.dark || style == GlasmioSheetGroupedListStyle.ToolbarTint) {
        return drawWithContent {
            drawRect(desktopSheetCellFill(context.dark, context.vibrancy))
            drawContent()
        }
    }
    val target = remember(context) { PlateTarget() }
    val paint = remember { Paint().apply { colorFilter = cellBias } }
    return onGloballyPositioned { target.coordinates = it }.drawWithContent {
        val v = context.vibrancy
        val matrix = if (v > 0f) backdropTransform(context.coordinates, target.coordinates, false) else null
        drawRect(context.cell)
        if (matrix != null) {
            val canvas = drawContext.canvas
            paint.alpha = v
            canvas.saveLayer(Rect(Offset.Zero, size), paint)
            try {
                clipRect { withTransform({ transform(matrix) }) { drawLayer(context.plate) } }
            } finally {
                canvas.restore()
            }
        }
        drawContent()
    }
}

@Composable
internal fun DesktopSheetLabel(
    text: String, modifier: Modifier, style: TextStyle,
    secondary: Boolean, maxLines: Int, overflow: TextOverflow, textAlign: TextAlign?,
    color: Color = Color.Unspecified,
) {
    val context = LocalDesktopSheetMaterial.current
    val resolved = if (color != Color.Unspecified || context == null) color
        else if (secondary) context.secondary else context.primary
    if (context == null || color != Color.Unspecified || !secondary) {
        // The light primary matrix yields black, and the dark primary matrix saturates to white
        // on the sheet's dark material. Explicit colors opt out of the semantic transform.
        Text(text, modifier, color = resolved, style = style,
            maxLines = maxLines, overflow = overflow, textAlign = textAlign)
        return
    }
    val target = remember(context) { PlateTarget() }
    val semanticPaint = remember(resolved) { Paint().apply { colorFilter = ColorFilter.tint(resolved, BlendMode.SrcIn) } }
    val maskPaint = remember(context.dark) {
        Paint().apply {
            colorFilter = biasFilter(desktopSheetLabelBias(context.dark, true))
            blendMode = BlendMode.SrcIn
        }
    }
    val mergePaint = remember { Paint() }
    Text(
        text,
        modifier.onGloballyPositioned { target.coordinates = it }.drawWithContent {
            val fraction = context.vibrancy
            val matrix = if (fraction > 0f) backdropTransform(context.coordinates, target.coordinates, false) else null
            val v = if (matrix != null) fraction else 0f
            val rect = Rect(Offset.Zero, size)
            val canvas = drawContext.canvas
            if (v < 1f) {
                semanticPaint.alpha = 1f - v
                canvas.saveLayer(rect, semanticPaint)
                try { drawContent() } finally { canvas.restore() }
            }
            if (matrix != null && v > 0f) {
                mergePaint.alpha = v
                canvas.saveLayer(rect, mergePaint)
                try {
                    clipRect {
                        this@drawWithContent.drawContent()
                        canvas.saveLayer(rect, maskPaint)
                        try { withTransform({ transform(matrix) }) { drawLayer(context.plate) } }
                        finally { canvas.restore() }
                    }
                } finally { canvas.restore() }
            }
        },
        color = Color.White, style = style, maxLines = maxLines, overflow = overflow, textAlign = textAlign,
    )
}
