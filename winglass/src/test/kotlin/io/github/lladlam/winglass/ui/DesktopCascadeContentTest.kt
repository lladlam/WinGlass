package io.github.lladlam.winglass.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Test

class DesktopCascadeContentTest {
    private val child = GlasmioCascadingMenuItem("Leaf")
    @Test fun rowHeightIncludesIndependentSubtitleAndTwoLineAllowances() {
        val multiline = GlasmioCascadingMenuItem("A\nB", subtitle = "Secondary", separatorBefore = true)
        assertEquals(44.dp, cascadeRowHeight(child))
        assertEquals(76.dp, cascadeRowHeight(multiline))
        assertEquals(179, with(Density(1.28f)) { cascadeRowsHeight(listOf(child,multiline)) })
    }

    @Test fun headerRetainsNormalInsetsAndFirstReclaimsPaddingOnCompactWidths() {
        assertEquals(CascadeHeaderGrid(3, 92, 8, 1, 1), planCascadeHeader(3, 276, 61, 8, 2, 48))
        assertEquals(CascadeHeaderGrid(3, 67, 3, 1, 1), planCascadeHeader(3, 202, 61, 8, 2, 48))
    }

    @Test fun headerFlowsIntoMoreRowsWithoutDroppingAnyAction() {
        assertEquals(CascadeHeaderGrid(2, 82, 8, 2, 1), planCascadeHeader(3, 164, 61, 8, 2, 48))
        assertEquals(CascadeHeaderGrid(1, 54, 2, 3, 2), planCascadeHeader(3, 54, 61, 8, 2, 48))
    }

    @Test fun gridKeepsALargeFontOrLongCheckedCaptionReachableInAVerySmallViewport() {
        assertEquals(CascadeHeaderGrid(1, 1, 0, 2, 2), planCascadeHeader(2, 0, 140, 16, 4, 96))
        assertEquals(CascadeHeaderGrid(1, 128, 4, 4, 2), planCascadeHeader(4, 128, 135, 16, 4, 96))
    }

    @Test fun reserveCheckColumnWithoutReservingUnusedIconSlots() {
        val plainChecked = GlasmioCascadingMenuItem("Checked", checked = true)
        val explicitUnchecked = GlasmioCascadingMenuItem("Unchecked", checked = false)
        assertEquals(CascadeColumns(false,true), cascadeColumns(listOf(child)))
        assertEquals(CascadeColumns(true,false), cascadeColumns(listOf(plainChecked,explicitUnchecked,child)))
        assertEquals(CascadeColumns(true,true), cascadeColumns(listOf(plainChecked,child.copy(systemName="star"))))
        assertEquals(CascadeColumns(true,true), cascadeColumns(listOf(plainChecked), child.copy(systemName="star")))
    }

    @Test fun neverRebindsDuplicateTitleToAnotherEntry() {
        val a = GlasmioCascadingMenuItem("Repeated", children = listOf(child))
        val b = a.copy(systemName = "star")
        val s = CascadeSelection(0, a.title, Rect(10f, 20f, 200f, 64f), a, false)
        assertEquals(1, s.resolve(listOf(b,a)))
        assertNull(s.resolve(listOf(b)))
        assertNull(s.resolve(listOf(a.copy(enabled=false))))
    }

    @Test fun uniqueTitleCanBeRebuiltButMustStillBeUniqueAndEnabled() {
        val a = GlasmioCascadingMenuItem("Sort", children = listOf(child))
        val s = CascadeSelection(0, a.title, Rect(10f, 20f, 200f, 64f), a)
        assertEquals(1, s.resolve(listOf(child,a.copy())))
        assertNull(s.resolve(listOf(a.copy(),a.copy())))
        assertNull(s.resolve(listOf(a.copy(enabled=false))))
        assertNull(s.resolve(listOf(a.copy(children=emptyList()))))
    }

    @Test fun previouslyPublishedSixArgumentConstructorCopyAndDefaultEntryPointsStillExist() {
        val c = GlasmioCascadingMenuItem::class.java
        val legacy = arrayOf(String::class.java,String::class.java,Boolean::class.javaPrimitiveType!!,
            Boolean::class.javaPrimitiveType!!,List::class.java,Function0::class.java)
        assertNotNull(c.getDeclaredConstructor(*legacy))
        assertNotNull(c.getDeclaredMethod("copy", *legacy))
        assertNotNull(c.getDeclaredMethod("copy\$default", c, *legacy, Int::class.javaPrimitiveType!!, Any::class.java))
        val checked = GlasmioCascadingMenuItem("Name", checked = true)
        val renamed = c.getDeclaredMethod("copy", *legacy).invoke(checked, "Other", null, true, false, emptyList<Any>(), null)
        assertEquals(true,(renamed as GlasmioCascadingMenuItem).checked)
    }
}
