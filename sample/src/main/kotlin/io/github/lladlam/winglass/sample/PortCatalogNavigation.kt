// Adapted from the per-tab sample navigation in Glasmio c0c1950 (Apache-2.0).
package io.github.lladlam.winglass.sample

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal data class PortCatalogDestination(val tab: String, val route: String, val depth: Int) {
    val contentKey: String get() = "$tab/$depth/$route"
}

internal class PortCatalogNavigation {
    val roots = listOf("Home", "Materials", "Settings", "About")
    private val stacks = roots.associateWith { mutableStateListOf(PortCatalogDestination(it, it, 0)) }
    val retainedRootKeys = roots.mapTo(mutableSetOf()) { stacks.getValue(it).first().contentKey }
    var selected by mutableStateOf("Home")
        private set
    val compact get() = stack(selected).size > 1

    fun stack(tab: String): List<PortCatalogDestination> = stacks.getValue(tab)

    fun select(tab: String) {
        val stack = stacks[tab] ?: return
        if (tab == selected) {
            if (stack.size > 1) stack.subList(1, stack.size).clear()
        } else selected = tab
    }

    /** A sidebar component belongs to the Home directory, not the active tab's hierarchy. */
    fun selectSidebarComponent(route: String) {
        if (route !in portSidebarCatalogRoutes) return
        val home = stacks.getValue("Home")
        if (home.getOrNull(1)?.route == route) {
            // Preserve this component's saved entry; only close its deeper drill-down.
            if (home.size > 2) home.subList(2, home.size).clear()
        } else {
            home.subList(1, home.size).clear()
            home += PortCatalogDestination("Home", route, 1)
        }
        selected = "Home"
    }

    fun push(route: String, expected: PortCatalogDestination = stack(selected).last()) {
        val stack = stacks.getValue(selected)
        if (stack.last() != expected || expected.route == route) return
        stack += PortCatalogDestination(selected, route, stack.size)
    }

    fun back(expected: PortCatalogDestination = stack(selected).last()) {
        val stack = stacks.getValue(selected)
        if (stack.last() != expected) return
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
        else selected = "Home"
    }

    fun visibleTabEntries(): List<PortCatalogDestination> =
        if (selected == "Home") stack("Home") else listOf(stack("Home").last()) + stack(selected)
}

internal fun portUsesTabFade(from: PortCatalogDestination, to: PortCatalogDestination): Boolean =
    portUsesTabFade(from.contentKey, to.contentKey)

internal fun portUsesTabFade(from: String, to: String): Boolean {
    val old = from.split('/', limit = 3)
    val next = to.split('/', limit = 3)
    if (old.size != 3 || next.size != 3) return false
    return old[0] != next[0] || (from != to && next[1] != "0" && old[1] == next[1])
}

/** Pinned sidebar order, with the actual destination keys (not display aliases). */
internal val portSidebarCatalogRoutes = listOf(
    "Controls", "Navigation", "Lists", "Menus", "Sheets", "Text Editing",
    "Text Styles and Dynamic Type", "Messages",
)

internal fun portSidebarMatches(term: String, vararg fields: String): Boolean =
    fields.any { it.contains(term.trim(), ignoreCase = true) }
