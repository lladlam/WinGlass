package io.github.lladlam.winglass.sample

import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.lladlam.winglass.GlassAppearance
import io.github.lladlam.winglass.WinGlassTheme
import io.github.lladlam.winglass.glass.BottomNavigationContact
import io.github.lladlam.winglass.glass.GlasmioBackdropHost
import io.github.lladlam.winglass.icons.SfSymbol
import io.github.lladlam.winglass.ui.GlasmioIconButton
import io.github.lladlam.winglass.ui.GlasmioNavigationBar
import io.github.lladlam.winglass.ui.GlasmioTabItem
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.delay

@Composable
internal fun BottomLensPlaneFixture(
    dark: Boolean, reduced: Boolean, rtl: Boolean, marker: Boolean,
    pressDetached: Boolean = false, pressScale: Boolean = false, lensAffine: Boolean = false,
) {
    WinGlassTheme(dark = dark, appearance = GlassAppearance(reduceTransparency = reduced)) {
        CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            var selected by remember { mutableStateOf("Explore") }
            val draws = remember { AtomicInteger() }
            LaunchedEffect(selected) { println("PORTAL_SELECT $selected") }
            LaunchedEffect(Unit) {
                while (true) {
                    delay(300)
                    println("PORTAL-DRAW ${draws.get()}")
                }
            }
            val items = remember { listOf(
                GlasmioTabItem("Library", "Library", SfSymbol.House),
                GlasmioTabItem("Explore", "Explore", SfSymbol.Search),
            ) }
            GlasmioBackdropHost(
                Modifier.fillMaxSize().drawWithContent { draws.incrementAndGet(); drawContent() },
                sampledContent = {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(if (dark) Color(0xFF242B4E) else Color(0xFFC8D7EE))
                        for (i in 0 until 30) {
                            val u = i * size.width / 30
                            drawRect(if (dark) Color(0xFF675084) else Color(0xFFA4B9D5),
                                Offset(u, size.height * .6f), Size(10.dp.toPx(), size.height * .4f))
                        }
                    }
                    Text(selected, Modifier.align(Alignment.Center))
                },
            ) {
                BottomNavigationContact(
                    io.github.lladlam.winglass.glass.LocalGlassBackdrop.current,
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp)
                        .width(if (pressDetached) 225.dp else 194.dp)
                        .graphicsLayer {
                            if (pressScale) { scaleX = .84f; scaleY = 1.15f }
                        },
                    mergedProgress = null,
                    lensSourceScale = if (lensAffine) ({ lift ->
                        Offset(1f - .27f * lift.coerceIn(0f, 1f), 1f + .22f * lift.coerceIn(0f, 1f))
                    }) else null,
                ) {
                    GlasmioNavigationBar(items, selected, { selected = it }, Modifier.zIndex(1f)
                        .onGloballyPositioned {
                            val r = it.boundsInWindow()
                            println("PORTAL-NAV ${r.left} ${r.top} ${r.right} ${r.bottom}")
                        })
                    Spacer(Modifier.width(2.dp))
                    GlasmioIconButton(
                        onClick = { selected = "Neighbor" },
                        modifier = Modifier.offset(x = if (pressDetached) 13.dp else (-18).dp).onGloballyPositioned {
                            val r = it.boundsInWindow()
                            println("PORTAL-NEIGHBOR ${r.left} ${r.top} ${r.right} ${r.bottom}")
                        },
                        size = 58.dp,
                    ) {
                        Canvas(Modifier.fillMaxSize()) {
                            if (marker) {
                                val width = 17.dp.toPx()
                                val left = if (rtl) size.width - width else 0f
                                drawRect(Color(0xFF00FD30), Offset(left, size.height / 2 - 8.dp.toPx()),
                                    Size(width, 16.dp.toPx()))
                            }
                        }
                    }
                }
            }
        }
    }
}
