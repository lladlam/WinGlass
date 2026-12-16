package io.github.lladlam.winglass.scaffold

import org.junit.Assert.*
import org.junit.Test

class KeyedPinnedToolbarTest {
    @Test fun aMatchingVisualStaysAtFullPresenceForEntireGestureAndOnlyOneLayer() {
        for (p in listOf(0f, .2f, .5f, .8f, 1f)) {
            assertEquals(listOf(PinnedToolbarLayer(1f, true, true, true)),
                pinnedToolbarLayers(true, true, true, true, true, p))
            assertEquals(listOf(PinnedToolbarLayer(1f, true, true, false)),
                pinnedToolbarLayers(true, true, true, false, false, p))
        }
    }

    @Test fun unlikeGroupsRetainSeparateWeightsAndOnlyCommittedOwnerCanInteract() {
        assertEquals(listOf(PinnedToolbarLayer(.75f, true, false, true), PinnedToolbarLayer(.25f, false, true, false)),
            pinnedToolbarLayers(true, true, false, true, true, .25f))
        assertEquals(listOf(PinnedToolbarLayer(.75f, true, false, false), PinnedToolbarLayer(.25f, false, true, true)),
            pinnedToolbarLayers(true, true, false, false, true, .25f))
    }

    @Test fun missingAndRetiredGroupsDoNotMountAfterBeingFullyHidden() {
        assertEquals(emptyList<PinnedToolbarLayer>(), pinnedToolbarLayers(true, false, false, false, true, 1f))
        assertEquals(emptyList<PinnedToolbarLayer>(), pinnedToolbarLayers(false, true, false, true, true, 0f))
        assertEquals(emptyList<PinnedToolbarLayer>(), pinnedToolbarLayers(false, false, true, false, true, 1f))
    }
}
