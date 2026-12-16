package io.github.lladlam.winglass.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopAdaptiveSegmentedTest {
    @Test fun oneAdaptiveTrackGrowsInPlaceAsOffDisappears() {
        val expanded = adaptiveGeometry(450f, floatArrayOf(0f, 1f, 3f, 1f))
        assertEquals(listOf(0f, 0f, 90f, 360f), expanded.cells.map { it.left })
        assertEquals(listOf(0f, 90f, 270f, 90f), expanded.cells.map { it.width })
        val adaptive = expanded.cells[2]
        assertEquals(135f, adaptiveChildCenter(adaptive, expanded.unit, 0f))
        assertEquals(225f, adaptiveChildCenter(adaptive, expanded.unit, .5f))
        assertEquals(315f, adaptiveChildCenter(adaptive, expanded.unit, 1f))
    }

    @Test fun thumbStaysInsideDuringExpansionAndRapidReverse() {
        for (adaptiveWidth in listOf(0f, 2f, 17f, 33f, 66f, 100f, 300f)) {
            val cell = AdaptiveCell(80f, adaptiveWidth)
            for (value in listOf(-.4f, 0f, .33f, .6f, 1f, 1.7f)) {
                val center = adaptiveChildCenter(cell, 100f, value)
                assertTrue(center in cell.left..(cell.left + cell.width))
            }
        }
    }

    @Test fun routesOnlyAtPhysicalEdgesAndOnlyToVisibleNeighbors() {
        val visible = listOf(1, 2, 3)
        assertEquals(1, adaptiveNeighborIndex(19f, 450f, 20f, 2, visible))
        assertNull(adaptiveNeighborIndex(20f, 450f, 20f, 2, visible))
        assertNull(adaptiveNeighborIndex(430f, 450f, 20f, 2, visible))
        assertEquals(3, adaptiveNeighborIndex(431f, 450f, 20f, 2, visible))
        assertEquals(1, adaptiveNeighborIndex(adaptiveLogicalX(431f, 450f, false), 450f, 20f, 2, visible))
        assertEquals(3, adaptiveNeighborIndex(adaptiveLogicalX(19f, 450f, false), 450f, 20f, 2, visible))
        assertNull(adaptiveNeighborIndex(19f, 450f, 20f, 2, listOf(2, 3)))
    }

    @Test fun ordinaryIndicatorInterpolatesPastTheAdaptiveSlotAndHiddenItems() {
        val items = listOf("off", "ambient", "adaptive", "anc").map { it to it }
        val geometry = adaptiveGeometry(450f, floatArrayOf(0f, 1f, 3f, 1f))
        assertEquals(45f, geometry.ordinaryCenter(1f, items, 2, setOf("off")))
        assertEquals(225f, geometry.ordinaryCenter(2f, items, 2, setOf("off")))
        assertEquals(405f, geometry.ordinaryCenter(3f, items, 2, setOf("off")))
    }

    @Test fun discreteUsesPinnedDetentThresholds() {
        assertEquals(0f, adaptiveInteractionValue(.309f, discrete = true))
        assertEquals(.5f, adaptiveInteractionValue(.31f, discrete = true))
        assertEquals(.5f, adaptiveInteractionValue(.70f, discrete = true))
        assertEquals(1f, adaptiveInteractionValue(.701f, discrete = true))
        assertEquals(.628f, adaptiveInteractionValue(.628f, discrete = false))
    }
}
