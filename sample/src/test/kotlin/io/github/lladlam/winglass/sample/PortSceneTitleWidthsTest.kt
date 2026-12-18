package io.github.lladlam.winglass.sample

import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.*
import org.junit.Test

class PortSceneTitleWidthsTest {
    private val ltr = LayoutDirection.Ltr
    private val rtl = LayoutDirection.Rtl

    @Test fun sceneTitleWaitsForBothSidesFromSameMeasurementDomain() {
        val entry = PortCatalogDestination("Home", "Lists", 1)
        val widths = PortSceneTitleWidths()
        widths.mount(entry)
        widths.measure(entry, true, 44, 1f, 1f, ltr)
        assertNull(widths.sides(entry, 1f, 1f, ltr))
        widths.measure(entry, false, 208, 1f, 1f, ltr)
        assertEquals(44 to 208, widths.sides(entry, 1f, 1f, ltr))
        assertNull(widths.sides(entry, 1f, 1f, rtl))
        assertNull(widths.sides(entry, 1.2f, 1f, ltr))
        assertNull(widths.sides(entry, 1f, 1.2f, ltr))
    }

    @Test fun aReturningRouteDoesNotInheritAnEarlierInstancesMeasurement() {
        val original = PortCatalogDestination("Home", "Menus", 1)
        val reopened = original.copy()
        val widths = PortSceneTitleWidths()
        widths.mount(original)
        widths.mount(reopened)
        widths.measure(original, true, 44, 1f, 1f, ltr)
        widths.measure(original, false, 96, 1f, 1f, ltr)
        assertNull(widths.entryFor(original.contentKey))
        assertNull(widths.sides(reopened, 1f, 1f, ltr))
        widths.unmount(original)
        widths.measure(original, true, 44, 1f, 1f, ltr)
        assertSame(reopened, widths.entryFor(reopened.contentKey))
        assertNull(widths.sides(reopened, 1f, 1f, ltr))
    }

    @Test fun defaultAppearanceReservesWidthUntilEachEndpointIsMeasured() {
        val widths = PortSceneTitleWidths()
        val home = PortCatalogDestination("Home", "Home", 0)
        val about = PortCatalogDestination("About", "About", 0)
        assertEquals(0 to 52, widths.sides(home, 1f, 1f, ltr))
        assertEquals(0 to 65, widths.endpointSides(home.contentKey, null, 1.25f, 1f, rtl))
        widths.mount(home)
        widths.measure(home, false, 46, 1f, 1f, ltr)
        assertEquals(0 to 46, widths.sides(home, 1f, 1f, ltr))
        assertEquals(0 to 52, widths.sides(home, 1f, 1f, rtl))
        assertEquals(0 to 52, widths.sides(about, 1f, 1f, ltr))
        assertNull(widths.naturalSides(home, 1f, 1f, ltr))
    }

    @Test fun onlyRoutesWithOwnActionsReplaceTheDefaultAppearance() {
        listOf("Home", "Materials", "Settings", "About", "Search", "Controls", "Liquid Glass").forEach {
            assertTrue(portUsesDefaultAppearance(PortCatalogDestination("Home", it, 1).contentKey))
        }
        listOf("Lists", "Menus").forEach {
            assertFalse(portUsesDefaultAppearance(PortCatalogDestination("Home", it, 1).contentKey))
        }
    }
    @Test fun foldedAndAnimatingWidthsNeverReplaceUnfoldedNaturalMeasurement() {
        val entry = PortCatalogDestination("Home", "Lists", 1)
        val widths = PortSceneTitleWidths()
        widths.mount(entry)
        widths.measure(entry, true, 44, 1f, 1f, ltr)
        widths.measure(entry, false, 208, 1f, 1f, ltr)
        assertNull(widths.naturalSides(entry, 1f, 1f, ltr))
        widths.recordNatural(entry, 208, 1f, 1f, ltr)
        widths.setFolded(entry, true)
        widths.measure(entry, false, 103, 1f, 1f, ltr)
        assertTrue(widths.isFolded(entry, 1f, 1f, ltr))
        assertEquals(44 to 103, widths.sides(entry, 1f, 1f, ltr))
        assertEquals(44 to 208, widths.naturalSides(entry, 1f, 1f, ltr))
        assertFalse(widths.isFolded(entry, 1f, 1.25f, ltr))
        assertFalse(widths.isFolded(entry, 1f, 1f, rtl))
    }

    @Test fun thresholdUsesBothActualSidesAndDoesNotFoldEmptyToolbar() {
        assertTrue(portNeedsHeaderOverflow(660, 472, 44, 208, 16, 8))
        assertFalse(portNeedsHeaderOverflow(900, 472, 44, 208, 16, 8))
        assertFalse(portNeedsHeaderOverflow(772, 472, 44, 208, 16, 8))
        assertTrue(portNeedsHeaderOverflow(771, 472, 44, 208, 16, 8))
        assertFalse(portNeedsHeaderOverflow(520, 900, 44, 0, 16, 8))
    }
}
