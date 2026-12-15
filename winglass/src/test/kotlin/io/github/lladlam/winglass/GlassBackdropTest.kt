package io.github.lladlam.winglass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import io.github.lladlam.winglass.glass.NavigationGlassMaterial
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import org.jetbrains.skia.Bitmap
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalComposeUiApi::class)
class GlassBackdropTest {
    @Test
    fun glassSamplesTheCurrentSourceAtItsOffsetAndHonorsAppearance() {
        val refraction = mutableStateOf(true)
        val opaque = mutableStateOf(false)
        val blur = mutableStateOf(0.dp)
        val boundary = mutableStateOf(25f)
        var surfaceColor = Color.Unspecified
        val scene = ImageComposeScene(100, 72) {
            WinGlassTheme(dark = false, appearance = GlassAppearance(refraction.value, opaque.value)) {
                surfaceColor = MaterialTheme.colorScheme.surface
                GlassBackdropHost(
                    modifier = Modifier.fillMaxSize(),
                    sampledContent = {
                        Canvas(Modifier.fillMaxSize()) {
                            drawRect(Color.Blue)
                            drawRect(Color.Red, size = Size(boundary.value, size.height))
                        }
                    },
                    overlayContent = {
                        GlassSurface(
                            modifier = Modifier.offset(20.dp, 20.dp).size(60.dp, 36.dp),
                            cornerRadius = 0.dp,
                            blurRadius = blur.value,
                            refraction = 16.dp,
                            tint = Color.Transparent,
                        ) {}
                    },
                )
            }
        }
        try {
            assertEquals(Color.Red.toArgb(), scene.pixel(12, 35))
            assertEquals(Color.Blue.toArgb(), scene.pixel(22, 35))

            refraction.value = false
            Snapshot.sendApplyNotifications()
            assertEquals(Color.Red.toArgb(), scene.pixel(22, 35))

            blur.value = 4.dp
            Snapshot.sendApplyNotifications()
            val blended = Color(scene.pixel(22, 35))
            assertEquals(1f, blended.alpha)
            assertNotEquals(0f, blended.red)
            assertNotEquals(0f, blended.blue)

            blur.value = 0.dp
            boundary.value = 10f
            Snapshot.sendApplyNotifications()
            assertEquals(Color.Blue.toArgb(), scene.pixel(22, 35))

            opaque.value = true
            Snapshot.sendApplyNotifications()
            assertNotEquals(Color.Blue.toArgb(), surfaceColor.toArgb())
            assertEquals(surfaceColor.toArgb(), scene.pixel(22, 35))
        } finally {
            scene.close()
        }
    }

    @Test
    fun semanticClearMaterialRefractsTheCurrentComposeFrame() {
        val refraction = mutableStateOf(true)
        val opaque = mutableStateOf(false)
        val boundary = mutableStateOf(25f)
        val scene = ImageComposeScene(100, 72) {
            WinGlassTheme(dark = false, appearance = GlassAppearance(refraction.value, opaque.value)) {
                GlassBackdropHost(
                    modifier = Modifier.fillMaxSize(),
                    sampledContent = {
                        Canvas(Modifier.fillMaxSize()) {
                            drawRect(Color.Blue)
                            drawRect(Color.Red, size = Size(boundary.value, size.height))
                        }
                    },
                    overlayContent = {
                        io.github.lladlam.winglass.glass.GlassSurface(
                            modifier = Modifier.offset(20.dp, 20.dp).size(60.dp, 36.dp),
                            material = NavigationGlassMaterial.Clear,
                            cornerRadius = 0.dp,
                            shape = RectangleShape,
                            tint = Color.Transparent,
                        ) {}
                    },
                )
            }
        }
        try {
            assertEquals(Color.Red.toArgb(), scene.pixel(8, 35))
            assertEquals(Color.Blue.toArgb(), scene.pixel(23, 35))
            refraction.value = false
            Snapshot.sendApplyNotifications()
            val unrefracted = Color(scene.pixel(23, 35))
            assertTrue(unrefracted.red > .8f && unrefracted.blue < .2f,
                "Blur stays active, but sampling should move back to the red side: $unrefracted")
            boundary.value = 10f
            Snapshot.sendApplyNotifications()
            assertEquals(Color.Blue.toArgb(), scene.pixel(23, 35))
            opaque.value = true
            Snapshot.sendApplyNotifications()
            assertNotEquals(Color.Blue.toArgb(), scene.pixel(23, 35))
        } finally {
            scene.close()
        }
    }

    private fun ImageComposeScene.pixel(x: Int, y: Int): Int =
        render().use { image -> Bitmap.makeFromImage(image).use { bitmap -> bitmap.getColor(x, y) } }
}
