package io.github.lladlam.winglass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private class SurfacePlacement {
    var coordinates: LayoutCoordinates? = null
}

/** Draws an in-window glass material, with an opaque theme surface when sampling is unavailable. */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    blurRadius: Dp = 4.dp,
    refraction: Dp = 14.dp,
    tint: Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.30f),
    shape: Shape = RoundedCornerShape(cornerRadius),
    fallbackColor: Color = MaterialTheme.colorScheme.surface,
    magnification: Float = 1f,
    sampleTarget: Offset? = null,
    adaptiveAppearance: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val appearance = LocalGlassAppearance.current
    val frame = LocalBackdropFrame.current
    val placement = remember { SurfacePlacement() }
    val surface = modifier.onGloballyPositioned { placement.coordinates = it }
        .drawWithCache {
            val radius = cornerRadius.toPx().coerceIn(0f, size.minDimension / 2f)
            val outline = shape.createOutline(size, layoutDirection, this)
            val mask = when (outline) {
                is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
                is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
                is Outline.Generic -> outline.path
            }
            onDrawWithContent {
                clipPath(mask) {
                    val shader = frame?.shader
                    val source = frame?.sourceCoordinates
                    val coordinates = placement.coordinates
                    if (!appearance.reduceTransparency && shader != null &&
                        source?.isAttached == true && coordinates?.isAttached == true
                    ) {
                        drawGlass(
                            backdrop = shader,
                            source = source,
                            surface = coordinates,
                            corner = radius,
                            blur = blurRadius.toPx().coerceAtLeast(0f),
                            refraction = if (appearance.liquidGlassEnabled) refraction.toPx() else 0f,
                            tint = tint,
                            magnification = magnification,
                            sampleTarget = sampleTarget,
                            adaptiveAppearance = adaptiveAppearance,
                        )
                    } else {
                        drawRect(fallbackColor)
                    }
                    this@onDrawWithContent.drawContent()
                }
            }
        }
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Box(surface, content = content)
    }
}
