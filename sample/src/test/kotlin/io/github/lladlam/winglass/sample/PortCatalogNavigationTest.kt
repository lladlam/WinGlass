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

    @Test fun adaptiveGlassReturnsToTheExactMaterialsEntryInEitherStack() {
        val nav = PortCatalogNavigation()
        nav.push("Materials")
        val homeMaterials = nav.stack("Home").last()
        nav.push("Adaptive Glass", homeMaterials)
        val homeAdaptive = nav.stack("Home").last()
        assertTrue(portSceneShowsBack(homeAdaptive.contentKey))
        nav.select("Materials")
        val tabMaterials = nav.stack("Materials").last()
        nav.push("Adaptive Glass", tabMaterials)
        val tabAdaptive = nav.stack("Materials").last()
        assertNotEquals(homeAdaptive.contentKey, tabAdaptive.contentKey)
        nav.back(homeAdaptive)
        assertEquals(tabAdaptive, nav.stack("Materials").last())
        nav.back(tabAdaptive)
        assertEquals(tabMaterials, nav.stack("Materials").last())
        nav.select("Home")
        assertEquals(homeAdaptive, nav.stack("Home").last())
        nav.back(homeAdaptive)
        assertEquals(homeMaterials, nav.stack("Home").last())
    }

    @Test fun sidebarUsesRealRoutesInPinnedOrder() {
        assertEquals(listOf("Controls", "Navigation", "Lists", "Menus", "Sheets", "Text Editing",
            "Text Styles and Dynamic Type", "Messages"), portSidebarCatalogRoutes)
        val nav = PortCatalogNavigation()
        for (route in portSidebarCatalogRoutes) {
            nav.select("Materials")
            nav.selectSidebarComponent(route)
            assertEquals("Home", nav.selected)
            assertEquals(listOf("Home", route), nav.stack("Home").map { it.route })
            assertEquals(listOf("Materials"), nav.stack("Materials").map { it.route })
            nav.back()
            assertEquals("Home", nav.stack("Home").last().route)
        }
    }

    @Test fun sidebarComponentLeavesTheOriginalSettingsDetailInItsOwnStack() {
        val nav = PortCatalogNavigation()
        nav.select("Settings")
        nav.push("Liquid Glass")
        val settings = nav.stack("Settings").last()
        nav.selectSidebarComponent("Liquid Glass") // Not a component shortcut.
        assertEquals("Settings", nav.selected)
        assertEquals(settings, nav.visibleTabEntries().last())
        nav.selectSidebarComponent("Controls")
        assertEquals("Home", nav.selected)
        assertEquals(listOf("Home", "Controls"), nav.visibleTabEntries().map { it.route })
        nav.back()
        assertEquals(listOf("Home"), nav.visibleTabEntries().map { it.route })
        nav.select("Settings")
        assertEquals(settings, nav.visibleTabEntries().last())
    }

    @Test fun sidebarReselectsTheSameHomeEntryAndReplacesAnUnrelatedBranch() {
        val nav = PortCatalogNavigation()
        nav.selectSidebarComponent("Controls")
        val original = nav.stack("Home").last()
        nav.push("Text Editing")
        nav.selectSidebarComponent("Controls")
        assertEquals(2, nav.stack("Home").size)
        assertTrue(original === nav.stack("Home").last())
        nav.push("Text Editing")
        nav.selectSidebarComponent("Lists")
        assertEquals(listOf("Home", "Lists"), nav.stack("Home").map { it.route })
    }

    @Test fun sidebarFilterFindsRouteAndDisplayAliasWithoutChangingTheDestinationKey() {
        assertTrue(portSidebarMatches("  TYPOgraphy ", "Text Styles and Dynamic Type", "Typography"))
        assertTrue(portSidebarMatches("dynamic type", "Text Styles and Dynamic Type", "Typography"))
        assertTrue(portSidebarMatches("", "Messages"))
        assertFalse(portSidebarMatches("Unknown", "Messages", "Bubbles and reactions"))
    }
}
