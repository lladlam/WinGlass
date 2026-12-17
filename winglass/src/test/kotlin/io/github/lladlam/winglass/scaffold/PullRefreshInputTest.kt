package io.github.lladlam.winglass.scaffold

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.WinGlassTheme
import org.jetbrains.skia.Bitmap
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalComposeUiApi::class)
class PullRefreshInputTest {
    @Test
    fun ordinaryWheelPassesThroughButCannotRefreshAndNextTouchPullCan() {
        var count = 0
        val refreshing = mutableStateOf(false)
        ImageComposeScene(320, 480) {
            WinGlassTheme {
                GlasmioPullToRefreshBox(refreshing.value, { count++; refreshing.value = true }, Modifier.fillMaxSize()) {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(24) { i ->
                            Box(Modifier.fillMaxWidth().height(80.dp).background(if (i == 0) Color.Red else Color.Blue))
                        }
                    }
                }
            }
        }.let { scene ->
            try {
                var millis = 1000L
                fun tick() { millis += 16; scene.render(millis * 1_000_000).close() }
                fun pixel(): Int {
                    millis += 16
                    return scene.render(millis * 1_000_000).use {
                        Bitmap.makeFromImage(it).use { bitmap -> bitmap.getColor(160, 12) }
                    }
                }
                fun wheel(amount: Float) {
                    scene.sendPointerEvent(PointerEventType.Scroll, Offset(160f, 220f),
                        scrollDelta = Offset(0f, amount), timeMillis = millis, type = PointerType.Mouse)
                    repeat(8) { tick() }
                }
                repeat(4) { tick() }
                val topRed = pixel()
                wheel(10f)
                repeat(20) { tick() }
                assertTrue(pixel() != topRed, "wheel should still scroll the list normally")
                repeat(6) { wheel(-12f) }
                repeat(24) { tick() }
                assertEquals(0, count, "wheel overscroll should not refresh")
                assertEquals(topRed, pixel(), "wheel should not leave the body pulled below the top")

                fun touch(type: PointerEventType, y: Float) {
                    scene.sendPointerEvent(type, Offset(160f, y), timeMillis = millis, type = PointerType.Touch)
                    repeat(2) { tick() }
                }
                touch(PointerEventType.Press, 110f)
                for (y in 125..190 step 10) touch(PointerEventType.Move, y.toFloat())
                touch(PointerEventType.Release, 190f)
                repeat(50) { tick() }
                assertEquals(0, count, "a short genuine pull must cancel")
                touch(PointerEventType.Press, 110f)
                for (y in 125..330 step 10) touch(PointerEventType.Move, y.toFloat())
                touch(PointerEventType.Release, 330f)
                repeat(36) { tick() }
                assertEquals(1, count, "a long genuine pull must refresh once after wheel input")
            } finally {
                scene.close()
            }
        }
    }
}
