// Adapted from Glasmio c0c1950 / AndroidLiquidGlass, copyright 2025 Kyant, 2026 Glasmio contributors.
// SPDX-License-Identifier: Apache-2.0
package io.github.lladlam.winglass.glass.render.backdrops

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import io.github.lladlam.winglass.glass.render.Backdrop

internal class CombinedBackdrop(private val sources: List<Backdrop>) : Backdrop() {
    override fun canRead(coordinates: LayoutCoordinates?): Boolean = sources.any { it.canRead(coordinates) }
    override val isCoordinatesDependent: Boolean = sources.any { it.isCoordinatesDependent }
    override fun observeSourceChanges(observer: () -> Unit): () -> Unit {
        val detached = sources.map { it.observeSourceChanges(observer) }
        return { detached.forEach { it() } }
    }
    override fun DrawScope.drawBackdrop(
        density: Density, coordinates: LayoutCoordinates?, layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        sources.forEach { with(it) { drawBackdrop(density, coordinates, layerBlock) } }
    }
}

@Composable
fun rememberCombinedBackdrop(backdrop1: Backdrop, backdrop2: Backdrop): Backdrop =
    remember(backdrop1, backdrop2) { CombinedBackdrop(listOf(backdrop1, backdrop2)) }

@Composable
fun rememberCombinedBackdrop(backdrop1: Backdrop, backdrop2: Backdrop, backdrop3: Backdrop): Backdrop =
    remember(backdrop1, backdrop2, backdrop3) { CombinedBackdrop(listOf(backdrop1, backdrop2, backdrop3)) }

@Composable
fun rememberCombinedBackdrop(vararg backdrops: Backdrop): Backdrop =
    remember(*backdrops) { CombinedBackdrop(backdrops.toList()) }
