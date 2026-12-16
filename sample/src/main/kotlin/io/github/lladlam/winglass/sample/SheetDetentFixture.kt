package io.github.lladlam.winglass.sample

import androidx.compose.foundation.Canvas
import io.github.lladlam.winglass.ui.GlasmioGroupedList
import io.github.lladlam.winglass.ui.GlasmioListRow
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.GlassAppearance
import io.github.lladlam.winglass.GlassBackdropHost
import io.github.lladlam.winglass.WinGlassTheme
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.ui.GlasmioBottomSheet
import io.github.lladlam.winglass.ui.GlasmioButton
import io.github.lladlam.winglass.ui.rememberGlasmioSheetState
import kotlinx.coroutines.launch

/** A known app-owned source makes the optical difference testable without desktop capture. */
@Composable
internal fun SheetDetentFixture(
    dark: Boolean, reduced: Boolean, cells: Boolean = false,
    customBackground: Boolean = false, topBar: Boolean = false,
) {
    WinGlassTheme(dark = dark, appearance = GlassAppearance(reduceTransparency = reduced)) {
        var open by remember { mutableStateOf(false) }
        var palette by remember { mutableStateOf(false) }
        var customPalette by remember { mutableStateOf(false) }
        var pageForeground by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        val colors = LocalGlassColors.current
        val state = rememberGlasmioSheetState(skipPartiallyExpanded = false)
        if (cells) {
            LaunchedEffect(state) {
                snapshotFlow { listOf(open, state.offset, state.presentationProgress) }.collect {
                    println("SHEET ${it.joinToString(" ")}")
                }
            }
        }
        GlassBackdropHost(Modifier.fillMaxSize().onPreviewKeyEvent {
            if (cells && it.type == KeyEventType.KeyDown && it.key == Key.F6) {
                open = !open
                true
            } else if (cells && it.type == KeyEventType.KeyDown && it.key == Key.F7) {
                palette = !palette
                true
            } else if (customBackground && it.type == KeyEventType.KeyDown && it.key == Key.F8) {
                customPalette = !customPalette
                true
            } else if (customBackground && it.type == KeyEventType.KeyDown && it.key == Key.F9) {
                pageForeground = !pageForeground
                true
            } else false
        }, sampledContent = {
            Canvas(Modifier.fillMaxSize()) {
                val stripe = size.width / 6f
                val paint = if (palette) listOf(Color(0xFFC32A73), Color(0xFF3AD3A8), Color(0xFF954ADD))
                    else listOf(Color(0xFF285596), Color(0xFFE0A03F), Color(0xFF007D78))
                repeat(6) { index ->
                    drawRect(paint[index % paint.size], Offset(index * stripe, 0f), Size(stripe + 1f, size.height))
                }
            }
        }) {
            GlasmioButton({ open = true }, Modifier.align(Alignment.TopCenter).padding(top = 17.dp)) { Text("Open sheet") }
            GlasmioBottomSheet(
                onDismissRequest = { open = false }, visible = open, sheetState = state,
                skipPartiallyExpanded = false, title = "Material detents",
                contentBackground = if (!customBackground) null else {
                    {
                        Canvas(Modifier.matchParentSize()) {
                            val tint = if (customPalette) Color(0xFFEB276A) else Color(0xFF2989B8)
                            drawRect(tint.copy(alpha = .52f))
                            drawRect(tint.copy(alpha = .19f), topLeft = Offset(size.width * .48f, 0f),
                                size = Size(size.width * .52f, size.height))
                        }
                    }
                },
                topBar = if (!topBar) null else {
                    {
                        Box(Modifier.fillMaxWidth().height(28.dp), contentAlignment = Alignment.Center) {
                            Text("Material detents", color = if (pageForeground) Color.Magenta else colors.content)
                        }
                    }
                },
                topBarBlurProgress = if (topBar) .8f else 0f,
                windowOverlay = if (!cells) null else {
                    {
                        GlasmioButton({ open = !open }, Modifier.align(Alignment.TopCenter).padding(top = 17.dp)) {
                            Text("Toggle sheet")
                        }
                    }
                },
            ) {
                Column(Modifier.fillMaxWidth().height(625.dp).padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (cells) {
                        GlasmioGroupedList(Modifier.width(620.dp)) {
                            GlasmioListRow("Northern route", subtitle = "Secondary sample", showTopSeparator = false)
                            GlasmioListRow("Southern route", subtitle = "Secondary sample", detail = "Station")
                        }
                    } else Text("Sheet controls", color = colors.content)
                    GlasmioButton({ scope.launch { state.expand() } }) { Text("Expand") }
                    GlasmioButton({ scope.launch { state.partialExpand() } }) { Text("Collapse") }
                }
            }
        }
    }
}
