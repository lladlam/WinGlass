package io.github.lladlam.winglass.ui

import androidx.compose.ui.input.key.Key
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VolumeSliderPolicyTest {
    @Test fun pointerCoordinatesClampAndMirrorInRtl() {
        assertEquals(.25f, volumeAtPosition(75f, 300f, true))
        assertEquals(.75f, volumeAtPosition(75f, 300f, false))
        assertEquals(0f, volumeAtPosition(-100f, 300f, true))
        assertEquals(1f, volumeAtPosition(310f, 300f, true))
        assertEquals(1f, volumeAtPosition(-100f, 300f, false))
        assertEquals(0f, volumeAtPosition(310f, 300f, false))
    }

    @Test fun keyboardUsesPhysicalArrowDirectionAndLogicalEndpoints() {
        assertEquals(.45f, volumeKeyTarget(.5f, true, Key.DirectionLeft)!!, .00001f)
        assertEquals(.55f, volumeKeyTarget(.5f, false, Key.DirectionLeft)!!, .00001f)
        assertEquals(.55f, volumeKeyTarget(.5f, true, Key.DirectionRight)!!, .00001f)
        assertEquals(.45f, volumeKeyTarget(.5f, false, Key.DirectionRight)!!, .00001f)
        assertEquals(1f, volumeKeyTarget(.99f, false, Key.DirectionUp))
        assertEquals(0f, volumeKeyTarget(.01f, false, Key.DirectionDown))
        assertEquals(0f, volumeKeyTarget(.5f, false, Key.MoveHome))
        assertEquals(1f, volumeKeyTarget(.5f, false, Key.MoveEnd))
        assertNull(volumeKeyTarget(.5f, true, Key.Tab))
    }

    @Test fun speakerBandBoundariesMatchUpstream() {
        assertEquals("speaker.slash.fill", volumeSymbol(0f))
        assertEquals("speaker.wave.1.fill", volumeSymbol(.01f))
        assertEquals("speaker.wave.2.fill", volumeSymbol(1f / 3f))
        assertEquals("speaker.wave.3.fill", volumeSymbol(2f / 3f))
        assertEquals("speaker.wave.3.fill", volumeSymbol(1f))
    }
}
