package io.github.lladlam.winglass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.glass.LocalGlassBackdrop
import io.github.lladlam.winglass.ui.GlasmioButton
import io.github.lladlam.winglass.ui.GlasmioButtonSize
import org.junit.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalComposeUiApi::class)
class ToolbarCaptionAlignmentTest {
    @Test
    fun groupedCaptionCentersInsideTheSameHitBoundsAsStandalone() {
        val hitCenters = FloatArray(2) { Float.NaN }
        val contentCenters = FloatArray(2) { Float.NaN }
        val scene = ImageComposeScene(140, 110) {
            WinGlassTheme(dark = false) {
                val backdrop = LocalGlassBackdrop.current
                val group = remember(backdrop) { DesktopToolbarGroup(backdrop) }
                Column {
                    repeat(2) { index ->
                        CompositionLocalProvider(LocalDesktopToolbarGroup provides if (index == 0) group else null) {
                            GlasmioButton(
                                onClick = {},
                                modifier = Modifier.size(96.dp, 44.dp).onGloballyPositioned {
                                    hitCenters[index] = it.positionInRoot().y + it.size.height / 2f
                                },
                                size = GlasmioButtonSize.Small,
                            ) {
                                Box(Modifier.size(36.dp, 12.dp).onGloballyPositioned {
                                    contentCenters[index] = it.positionInRoot().y + it.size.height / 2f
                                })
                            }
                        }
                    }
                }
            }
        }
        try {
            repeat(3) { scene.render().close() }
            assertEquals(22f, hitCenters[0], absoluteTolerance = .01f)
            assertEquals(66f, hitCenters[1], absoluteTolerance = .01f)
            for (index in hitCenters.indices) {
                assertEquals(hitCenters[index], contentCenters[index], absoluteTolerance = .5f,
                    message = if (index == 0) "shared glass caption" else "standalone caption")
            }
        } finally {
            scene.close()
        }
    }
}
