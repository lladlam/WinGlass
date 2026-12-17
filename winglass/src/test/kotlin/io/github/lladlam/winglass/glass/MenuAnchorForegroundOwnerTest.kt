package io.github.lladlam.winglass.glass

import androidx.compose.ui.geometry.Rect
import io.github.lladlam.winglass.DesktopMenuAnchorPortal
import kotlin.test.*

class MenuAnchorForegroundOwnerTest {
    @Test fun onlyTheLiveHeaderMayCaptureAndPaintItsForeground() {
        val anchors = GlasmioMenuAnchorState()
        val old = Any()
        val current = Any()
        val oldIcon = Any()
        val currentIcon = Any()
        val owner = Any()
        val otherMenu = Any()
        val bounds = Rect(1f, 2f, 40f, 42f)
        val portal = DesktopMenuAnchorPortal({ true }, { true })
        anchors.bind(old)
        anchors.place(old, bounds, foregroundOwner = oldIcon)
        anchors.acquire(owner)
        anchors.setForegroundPortal(otherMenu, portal)
        assertNull(anchors.foregroundPortalFor(oldIcon))
        anchors.setForegroundPortal(owner, portal)
        assertSame(portal, anchors.foregroundPortalFor(oldIcon))
        anchors.bind(current)
        anchors.place(current, bounds, foregroundOwner = currentIcon)
        anchors.place(old, bounds, foregroundOwner = oldIcon)
        anchors.unbind(old)
        assertFalse(anchors.ownsForeground(oldIcon))
        assertSame(portal, anchors.foregroundPortalFor(currentIcon))
        anchors.unbind(current)
        assertNull(anchors.foregroundPortalFor(currentIcon))
        anchors.release(owner)
        portal.close()
    }
}
