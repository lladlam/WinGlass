package io.github.lladlam.winglass.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ToolbarEntryPlacementTest {
    @Test fun insertedWideControlDoesNotCoverRetainedHitRectangle() {
        val before = listOf(ToolbarSlotInterval(0,80),ToolbarSlotInterval(88,140),ToolbarSlotInterval(109,100))
        val clear = listOf(ToolbarSlotInterval(0,80),ToolbarSlotInterval(88,140),ToolbarSlotInterval(236,100))
        val priority = listOf(0,2,1)
        assertEquals(setOf(0,2), toolbarSafePlacements(before, priority, 340, 8, setOf(0,2)))
        assertEquals(setOf(0), toolbarSafePlacements(clear.take(2), listOf(0,1), 210, 8, setOf(0)))
        assertEquals(setOf(0,2,1), toolbarSafePlacements(clear, priority, 340, 8, setOf(0,2)))
    }

    @Test fun aButtonWithNoSpaceIsUnplacedEvenWhenItUsedToOwnTheSlot() {
        val boxes = listOf(ToolbarSlotInterval(0,44),ToolbarSlotInterval(36,44))
        assertEquals(setOf(0),toolbarSafePlacements(boxes,listOf(0,1),100,8,setOf(0,1)))
        assertEquals(setOf(1),toolbarSafePlacements(boxes,listOf(1,0),100,8,setOf(0,1)))
        assertEquals(emptySet<Int>(),toolbarSafePlacements(boxes,listOf(1,0),30,8,setOf(0,1)))
    }
}
