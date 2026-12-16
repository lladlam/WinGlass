// Adapted from Glasmio c0c1950 / AndroidLiquidGlass, copyright 2025 Kyant, 2026 Glasmio contributors.
// SPDX-License-Identifier: Apache-2.0
package io.github.lladlam.winglass.glass.render.backdrops

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import io.github.lladlam.winglass.glass.render.Backdrop

private class CanvasBackdrop(val draw: DrawScope.() -> Unit) : Backdrop() {
    override val isCoordinatesDependent = false
    override fun DrawScope.drawBackdrop(
        density: Density, coordinates: LayoutCoordinates?, layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) = draw()
}

@Composable
fun rememberCanvasBackdrop(onDraw: DrawScope.() -> Unit): Backdrop =
    remember(onDraw) { CanvasBackdrop(onDraw) }

@Composable
fun rememberCanvasBackdrop(color: Color): Backdrop =
    remember(color) { CanvasBackdrop { drawRect(color) } }
