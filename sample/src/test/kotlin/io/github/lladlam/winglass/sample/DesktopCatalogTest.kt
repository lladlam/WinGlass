package io.github.lladlam.winglass.sample

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.ExperimentalComposeUiApi
import org.jetbrains.skia.Bitmap
import java.awt.EventQueue
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalComposeUiApi::class)
class DesktopCatalogTest {
    @Test
    fun catalogComposesAndRendersAWindowsFrame() {
        var failure: Throwable? = null
        EventQueue.invokeAndWait {
            val scene = ImageComposeScene(1080, 720) { DesktopCatalog() }
            try {
                scene.render().use { image ->
                    val colors = Bitmap.makeFromImage(image).use { bitmap -> buildSet {
                        for (y in 0 until bitmap.height step 8) for (x in 0 until bitmap.width step 8) {
                            add(bitmap.getColor(x, y))
                        }
                    } }
                    assertTrue(colors.size > 24, "Expected text, controls and a rendered background, got ${colors.size} colors")
                    val preview = File("build/reports/winglass-catalog.png")
                    preview.parentFile.mkdirs()
                    preview.writeBytes(image.encodeToData()?.bytes ?: error("Skia PNG encoder is unavailable"))
                }
            } catch (error: Throwable) {
                failure = error
            } finally {
                scene.close()
            }
        }
        failure?.let { throw it }
    }
}
