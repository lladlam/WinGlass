// Sheet cell and text transfer recipes adapted from Glasmio c0c1950 (Apache-2.0).
package io.github.lladlam.winglass.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.LongState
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
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import io.github.lladlam.winglass.glass.render.Backdrop

enum class GlasmioSheetGroupedListStyle { Native, ToolbarTint }
val LocalGlasmioSheetGroupedListStyle = staticCompositionLocalOf { GlasmioSheetGroupedListStyle.Native }
internal val LocalDesktopSheetMaterial = staticCompositionLocalOf<DesktopSheetMaterial?> { null }

@Stable
internal class DesktopSheetMaterial(
    val dark: Boolean, val fraction: State<Float>, val plate: Backdrop, val chromePlate: Backdrop,
    val directBackplate: Boolean, val sourceRedraw: LongState,
) {
    val vibrancy get() = fraction.value.coerceIn(0f, 1f)
    val additiveInk get() = desktopSheetAdditiveInk(dark, vibrancy, directBackplate)
    val cell get() = if (dark) Color(0xFF272729) else Color.White
    val separator get() = if (dark) Color(0x80545458) else Color(0x1F3C3C43)
    val primary get() = if (dark) Color.White else Color.Black
    val secondary get() = if (dark) Color(0x99EBEBF5) else Color(0x993C3C43)
}

internal fun desktopSheetAdditiveInk(dark: Boolean, vibrancy: Float, directBackplate: Boolean): Boolean =
    dark && vibrancy >= 1f && directBackplate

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
private val cellPlus = Color.White.copy(alpha = .06f)
private val secondaryPlus = Color.White.copy(alpha = .30f)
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
        if (context.additiveInk) {
            drawRect(cellPlus, blendMode = BlendMode.Plus)
            drawContent()
            return@drawWithContent
        }
        val v = context.vibrancy
        if (v > 0f) context.sourceRedraw.longValue
        drawRect(context.cell)
        if (v > 0f && context.plate.canRead(target.coordinates)) {
            val canvas = drawContext.canvas
            paint.alpha = v
            canvas.saveLayer(Rect(Offset.Zero, size), paint)
            try {
                clipRect {
                    with(context.plate) { drawBackdrop(this@drawWithContent, target.coordinates) }
                }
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
    val additivePaint = remember {
        Paint().apply {
            blendMode = BlendMode.Plus
            colorFilter = ColorFilter.tint(secondaryPlus, BlendMode.SrcIn)
        }
    }
    Text(
        text,
        modifier.onGloballyPositioned { target.coordinates = it }.drawWithContent {
            val rect = Rect(Offset.Zero, size)
            val canvas = drawContext.canvas
            if (context.additiveInk) {
                // Same visible destination as the pinned dark sheet: premultiplied
                // white .30 added only where these glyphs paint, no plate readback.
                canvas.saveLayer(rect, additivePaint)
                try { drawContent() } finally { canvas.restore() }
                return@drawWithContent
            }
            val fraction = context.vibrancy
            if (fraction > 0f) context.sourceRedraw.longValue
            val v = if (fraction > 0f && context.plate.canRead(target.coordinates)) fraction else 0f
            if (v < 1f) {
                semanticPaint.alpha = 1f - v
                canvas.saveLayer(rect, semanticPaint)
                try { drawContent() } finally { canvas.restore() }
            }
            if (v > 0f) {
                mergePaint.alpha = v
                canvas.saveLayer(rect, mergePaint)
                try {
                    clipRect {
                        this@drawWithContent.drawContent()
                        canvas.saveLayer(rect, maskPaint)
                        try { with(context.plate) { drawBackdrop(this@drawWithContent, target.coordinates) } }
                        finally { canvas.restore() }
                    }
                } finally { canvas.restore() }
            }
        },
        color = Color.White, style = style, maxLines = maxLines, overflow = overflow, textAlign = textAlign,
    )
}
