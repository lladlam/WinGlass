package io.github.lladlam.winglass.sample

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawWithContent
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicInteger
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.WinGlassTheme
import io.github.lladlam.winglass.GlassAppearance
import io.github.lladlam.winglass.glass.GlasmioBackdropHost
import io.github.lladlam.winglass.icons.SfSymbol
import io.github.lladlam.winglass.scaffold.GlasmioNavigationBarWithTrailingItem
import io.github.lladlam.winglass.ui.GlasmioTabItem

@Composable
internal fun BottomContactFixture(dark: Boolean, reduced: Boolean, rtl: Boolean, handoffProbe: Boolean = false) {
    WinGlassTheme(dark = dark, appearance = GlassAppearance(true, reduced)) {
        CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            var selection by remember { mutableStateOf("Library") }
            var detached by remember { mutableStateOf(true) }
            var compact by remember { mutableStateOf(false) }
            val draws = remember { AtomicInteger() }
            LaunchedEffect(Unit) {
                while (true) {
                    delay(400)
                    println("NAVDRAW ${draws.get()}")
                }
            }
            LaunchedEffect(selection) { println("NAVSELECT $selection") }
            val animated = animateFloatAsState(if (compact) 1f else 0f, spring(.82f, 140f), label = "FixtureCompact")
            val staged = remember { mutableFloatStateOf(0f) }
            val progress = if (handoffProbe) staged else animated
            LaunchedEffect(progress) {
                snapshotFlow { progress.value to compact }.collect { (p, requested) ->
                    println("NAVCOMPACT $p $requested")
                }
            }
            val items = remember {
                listOf(GlasmioTabItem("Library", "Library", SfSymbol.House), GlasmioTabItem("Explore", "Explore", SfSymbol.Search))
            }
            val trailing = remember { GlasmioTabItem("Favorites", "Favorites", SfSymbol.Heart) }
            GlasmioBackdropHost(
                Modifier.fillMaxSize().drawWithContent { draws.incrementAndGet(); drawContent() },
                sampledContent = {
                    Box(Modifier.fillMaxSize().background(if (dark) Color(0xFF222034) else Color(0xFFDBBEE6))) {
                        Row(Modifier.fillMaxWidth().height(200.dp).align(Alignment.BottomCenter)) {
                            repeat(45) { band ->
                                Box(Modifier.weight(1f).fillMaxHeight().background(
                                    when (band % 3) { 0 -> Color(0xFFFF9944); 1 -> Color(0xFF3453DB); else -> Color(0xFF511C88) },
                                ))
                            }
                        }
                        Text(selection, Modifier.align(Alignment.Center), color = if (dark) Color.White else Color.Black)
                    }
                },
                overlayContent = {
                    Row(Modifier.align(Alignment.TopCenter).padding(24.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Button(onClick = { detached = !detached }) { Text(if (detached) "Detach mode" else "Merge mode") }
                        Button(onClick = { compact = !compact }) { Text(if (compact) "Collapse target" else "Expand target") }
                    }
                    if (handoffProbe) {
                        Row(Modifier.align(Alignment.TopCenter).padding(top = 84.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(0f, .25f, .5f, .70f, .74f, .78f, 1f).forEachIndexed { index, value ->
                                Button(onClick = { staged.floatValue = value }, modifier = Modifier.width(54.dp)
                                    .onGloballyPositioned {
                                        val center = it.boundsInWindow().center
                                        println("NAVSTAGE $index ${center.x} ${center.y}")
                                    }) { Text(index.toString()) }
                            }
                        }
                    }
                    GlasmioNavigationBarWithTrailingItem(
                        items, trailing, selection, { selection = it }, {
                            compact = false; staged.floatValue = 0f
                            if (handoffProbe) println("NAVEXPAND $selection")
                        }, progress,
                        Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp).width(360.dp),
                        detachTrailingItem = detached,
                        onItemBoundsChanged = { key, r -> println("NAV $key ${r.left} ${r.top} ${r.right} ${r.bottom}") },
                    )
                },
            )
        }
    }
}
