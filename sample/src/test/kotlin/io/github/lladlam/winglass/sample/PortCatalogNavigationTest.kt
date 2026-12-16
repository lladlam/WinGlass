package io.github.lladlam.winglass.sample

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class PortCatalogNavigationTest {
    @Test fun searchResultPopsToOriginatingDetailRatherThanTabRoot() {
        val nav = PortCatalogNavigation()
        nav.push("Controls")
        val source = nav.stack("Home").last()
        nav.push("Text Editing", source)
        assertEquals(listOf("Home", "Controls", "Text Editing"), nav.visibleTabEntries().map { it.route })
        assertTrue(nav.compact)
        nav.back()
        assertEquals(source, nav.visibleTabEntries().last())
        nav.back()
        assertFalse(nav.compact)
    }

    @Test fun retainsOtherTabAndIgnoreStaleDepartingSceneHandlers() {
        val nav = PortCatalogNavigation()
        nav.push("Controls")
        val previous = nav.stack("Home").last()
        nav.select("Settings")
        nav.push("Liquid Glass", previous)
        assertFalse(nav.compact)
        nav.push("Liquid Glass")
        assertEquals(listOf("Controls", "Settings", "Liquid Glass"), nav.visibleTabEntries().map { it.route })
        nav.back(previous)
        assertEquals("Liquid Glass", nav.visibleTabEntries().last().route)
        nav.select("Home")
        assertEquals(previous, nav.visibleTabEntries().last())
        nav.select("Home")
        assertEquals("Home", nav.visibleTabEntries().last().route)
    }

    @Test fun keysDistinguishSameRouteAcrossTabsAndDepths() {
        val nav = PortCatalogNavigation()
        nav.push("Materials")
        val entry = nav.visibleTabEntries().last()
        nav.push("Materials")
        assertEquals(2, nav.visibleTabEntries().size)
        nav.select("Materials")
        val materials = nav.visibleTabEntries().last()
        assertNotEquals(entry.contentKey, materials.contentKey)
        assertTrue(portUsesTabFade(entry, materials))
        assertFalse(portUsesTabFade(nav.stack("Home").first(), entry))
        nav.back()
        assertEquals(entry, nav.visibleTabEntries().last())
    }
}
