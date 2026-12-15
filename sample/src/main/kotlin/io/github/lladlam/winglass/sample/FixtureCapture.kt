package io.github.lladlam.winglass.sample

import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Robot
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import javax.swing.JFrame
import javax.swing.SwingUtilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal data class FixtureCaptureRequest(
    val output: Path,
    val scene: String,
    val state: String,
    val dark: Boolean,
    val width: Int,
    val height: Int,
)

private data class FixtureClientArea(
    val bounds: Rectangle,
    val visible: Boolean,
    val scaleX: Double,
    val scaleY: Double,
    val focused: Boolean,
    val device: java.awt.GraphicsDevice,
)

private fun JFrame.fixtureClientArea(): FixtureClientArea {
    check(SwingUtilities.isEventDispatchThread())
    val panel = contentPane
    val config = graphicsConfiguration
    val start = panel.locationOnScreen
    return FixtureClientArea(Rectangle(start.x, start.y, panel.width, panel.height),
        isShowing && panel.isShowing && config.bounds.contains(Rectangle(start.x, start.y, panel.width, panel.height)),
        config.defaultTransform.scaleX, config.defaultTransform.scaleY, isFocused, config.device)
}

/** Explicit fixture-only capture. Saves the visible client area without resizing or OS decorations. */
internal suspend fun captureFixture(window: JFrame, request: FixtureCaptureRequest) {
    check(!GraphicsEnvironment.isHeadless()) { "A graphical session is required; an offscreen render is not a device screenshot." }
    // The requested fixture has no document/user content. Only capture it while visible and focused.
    window.toFront()
    window.requestFocus()
    var area = window.fixtureClientArea()
    for (attempt in 0 until 35) {
        if (area.focused && area.visible) break
        delay(100)
        area = window.fixtureClientArea()
    }
    check(area.focused && area.visible) { "Fixture window must be in the foreground and fully on one display." }
    check(area.scaleX == 1.0 && area.scaleY == 1.0) {
        "Use 100% display scale for a pixel comparison. Actual Java display scale: ${area.scaleX} × ${area.scaleY}."
    }
    check(area.bounds.width == request.width && area.bounds.height == request.height) {
        "Expected ${request.width}×${request.height} client pixels; got ${area.bounds.width}×${area.bounds.height}."
    }
    val robot = withContext(Dispatchers.IO) { Robot(area.device) }
    suspend fun snapshot(): BufferedImage {
        val current = window.fixtureClientArea()
        check(current.visible && current.focused && current.bounds == area.bounds) {
            "Fixture moved or lost focus during capture; no file was written."
        }
        return withContext(Dispatchers.IO) { robot.createScreenCapture(area.bounds) }
    }
    fun BufferedImage.pixels() = getRGB(0, 0, width, height, null, 0, width)
    var previous = snapshot().pixels()
    var stable: BufferedImage? = null
    for (attempt in 0 until 10) {
        delay(160)
        val next = snapshot()
        val data = next.pixels()
        if (previous.contentEquals(data)) {
            stable = next
            break
        }
        previous = data
    }
    val frame = checkNotNull(stable) { "Fixture pixels did not settle; no screenshot was written." }
    val after = window.fixtureClientArea()
    check(after.visible && after.focused && after.bounds == area.bounds) {
        "Fixture moved or lost focus during capture; no file was written."
    }
    check(frame.type != BufferedImage.TYPE_CUSTOM && frame.width == request.width && frame.height == request.height)
    withContext(Dispatchers.IO) {
        val output = request.output.toAbsolutePath().normalize()
        val parent = requireNotNull(output.parent)
        val meta = output.resolveSibling(output.fileName.toString().removeSuffix(".png") + ".json")
        Files.createDirectories(parent)
        check(!Files.exists(output) && !Files.exists(meta)) { "Refusing to overwrite an existing fixture capture." }
        // Sidecar records restrictions, not a claim about the display's actual HDR negotiation.
        val platform = if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) "windows"
            else if (System.getProperty("os.name").startsWith("Linux", ignoreCase = true)) "linux" else "desktop"
        Files.newOutputStream(output, java.nio.file.StandardOpenOption.CREATE_NEW).use {
            check(ImageIO.write(frame, "png", it)) { "No ImageIO PNG encoder." }
        }
        Files.writeString(meta, """
            {
              "schema": 1,
              "platform": "$platform",
              "scene": "${request.scene}",
              "state": "${request.state}",
              "theme": "${if (request.dark) "dark" else "light"}",
              "width": ${request.width},
              "height": ${request.height},
              "colorEncoding": "sdr-png",
              "captureSource": "visible-client-window",
              "scale": 1.0
            }
        """.trimIndent() + "\n", java.nio.file.StandardOpenOption.CREATE_NEW)
    }
}
