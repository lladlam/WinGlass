package io.github.lladlam.winglass.sample

import androidx.compose.runtime.mutableStateOf
import org.junit.Assert.*
import org.junit.Test

class PortHeaderActionRegistryTest {
    private val home = PortCatalogDestination("Home", "Home", 0)
    private val lists = PortCatalogDestination("Home", "Lists", 1)
    private val menus = PortCatalogDestination("Home", "Menus", 1)
    private val listsActions: PortHeaderActions = { }
    private val menuActions: PortHeaderActions = { }

    @Test fun onlyTheActiveEntryPublishesAndSearchSuspendsIt() {
        val r = PortHeaderActionRegistry<PortCatalogDestination>()
        val state = mutableStateOf(listsActions)
        r.put(lists, Any(), state)
        r.put(menus, Any(), mutableStateOf(menuActions))
        assertSame(listsActions, r.actionsFor(lists, lists, false))
        assertNull(r.actionsFor(menus, lists, false))
        assertNull(r.actionsFor(lists, lists, true))
        assertNull(r.actionsFor(lists, home, false))
        assertSame(menuActions, r.actionsFor(menus, menus, false))
        state.value = menuActions
        assertSame(menuActions, r.actionsFor(lists, lists, false))
    }

    @Test fun disposingAnOutgoingSlotDoesNotEraseItsReplacementOrReusedRoute() {
        val r = PortHeaderActionRegistry<PortCatalogDestination>()
        val prior = Any()
        val replacement = Any()
        r.put(lists, prior, mutableStateOf(listsActions))
        r.put(lists, replacement, mutableStateOf(menuActions))
        r.remove(lists, prior)
        assertSame(menuActions, r.actionsFor(lists, lists, false))
        val reopened = lists.copy()
        r.put(reopened, Any(), mutableStateOf(listsActions))
        assertNull(r.actionsFor(lists, reopened, false))
        assertSame(listsActions, r.actionsFor(reopened, reopened, false))
        r.remove(lists, replacement)
        assertSame(listsActions, r.actionsFor(reopened, reopened, false))
        assertNull(r.actionsFor(lists, lists, false))
    }
}
