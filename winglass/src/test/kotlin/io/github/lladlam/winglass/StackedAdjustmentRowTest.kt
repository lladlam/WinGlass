package io.github.lladlam.winglass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.ui.GlasmioListRow
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalComposeUiApi::class)
class StackedAdjustmentRowTest {
    private fun verify(direction: LayoutDirection, fontScale: Float) {
        var x = Float.NaN
        var y = Float.NaN
        var width = -1
        var rowHeight = -1
        val scene = ImageComposeScene(240, 240, density = Density(1f, fontScale), layoutDirection = direction) {
            WinGlassTheme {
                GlasmioListRow(
                    "45%",
                    adjustment = {
                        Box(Modifier.fillMaxWidth().height(40.dp).onGloballyPositioned {
                            x = it.positionInRoot().x
                            y = it.positionInRoot().y
                            width = it.size.width
                        })
                    },
                    modifier = Modifier.onGloballyPositioned { rowHeight = it.size.height },
                    subtitle = "Current value",
                )
            }
        }
        try {
            repeat(3) { scene.render().close() }
            assertEquals(20f, x, absoluteTolerance = .1f)
            assertEquals(200, width)
            assertTrue(y >= (if (fontScale > 1) 64f else 44f), "title and subtitle precede slider: y=$y")
            assertEquals(12, rowHeight - y.toInt() - 40)
        } finally {
            scene.close()
        }
    }

    @Test fun labelsAndAdjustmentUseSeparateRows() = verify(LayoutDirection.Ltr, 1f)
    @Test fun largeRtlLabelsCannotTakeWidthFromAdjustment() = verify(LayoutDirection.Rtl, 2f)
}
