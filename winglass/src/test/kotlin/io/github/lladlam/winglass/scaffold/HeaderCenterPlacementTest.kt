package io.github.lladlam.winglass.scaffold

import org.junit.Assert.assertEquals
import org.junit.Test

class HeaderCenterPlacementTest {
    @Test fun itsPreferredPositionIsCenteredIfTheActionsFit() {
        assertEquals(HeaderCenterPlacement(150f, 200f), headerCenterPlacement(500f, 60f, 80f, 200f))
    }

    @Test fun aLargerLeadingSideShiftsOnlyAsFarAsNecessary() {
        assertEquals(HeaderCenterPlacement(150f, 240f), headerCenterPlacement(500f, 150f, 60f, 240f))
    }

    @Test fun extraWideCenterKeepsBothActionSidesVisible() {
        assertEquals(HeaderCenterPlacement(150f, 290f), headerCenterPlacement(500f, 150f, 60f, 600f))
    }

    @Test fun anUnspecifiedWidthPreservesSymmetricCentering() {
        assertEquals(HeaderCenterPlacement(150f, 200f), headerCenterPlacement(500f, 150f, 60f, null))
    }
}
