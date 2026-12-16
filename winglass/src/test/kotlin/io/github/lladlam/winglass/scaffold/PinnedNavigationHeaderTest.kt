package io.github.lladlam.winglass.scaffold

import org.junit.Assert.assertEquals
import org.junit.Test

class PinnedNavigationHeaderTest {
    private val lists = "Home/1/Lists"
    private val home = "Home/0/Home"
    private val base = GlasmioNavigationFrame(1, lists, home, GlasmioNavigationOperation.Pop)

    @Test fun sameFrameDrawsBothEndpointsButOnlyOriginCanInteractWhileTracking() {
        val frame = base.copy(phase = GlasmioNavigationPhase.Tracking)
        assertEquals(listOf(PinnedHeaderEndpoint(lists, .75f, true), PinnedHeaderEndpoint(home, .25f, false)),
            pinnedHeaderEndpoints(frame, .25f, lists))
        assertEquals(emptyList<PinnedHeaderEndpoint>(), pinnedHeaderEndpoints(frame, .25f, home).filter { it.interactive })
    }

    @Test fun cancelKeepsOriginButCommitGrantsInputOnlyToCurrentDestination() {
        val canceled = base.copy(phase = GlasmioNavigationPhase.Canceling)
        val committed = base.copy(phase = GlasmioNavigationPhase.Settling)
        assertEquals(lists, pinnedHeaderEndpoints(canceled, .5f, lists).single { it.interactive }.key)
        assertEquals(home, pinnedHeaderEndpoints(committed, .5f, home).single { it.interactive }.key)
        assertEquals(emptyList<PinnedHeaderEndpoint>(), pinnedHeaderEndpoints(committed, .5f, lists).filter { it.interactive })
    }

    @Test fun searchSuspendsInteractionAndIdleRemovesOutgoingLayer() {
        assertEquals(listOf(PinnedHeaderEndpoint(home, 1f, false)), pinnedHeaderEndpoints(base, .5f, null))
        assertEquals(listOf(PinnedHeaderEndpoint(home, 1f, true)), pinnedHeaderEndpoints(base, .5f, home))
    }
}
