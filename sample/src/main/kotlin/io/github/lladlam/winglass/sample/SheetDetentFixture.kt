package io.github.lladlam.winglass.sample

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import io.github.lladlam.winglass.ui.GlasmioGroupedList
import io.github.lladlam.winglass.ui.GlasmioListRow
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.onFocusChanged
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import io.github.lladlam.winglass.GlassAppearance
import io.github.lladlam.winglass.GlassBackdropHost
import io.github.lladlam.winglass.WinGlassTheme
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.ui.GlasmioBottomSheet
import io.github.lladlam.winglass.ui.GlasmioButton
import io.github.lladlam.winglass.ui.GlasmioSlider
import io.github.lladlam.winglass.ui.GlasmioSegmentedControl
import io.github.lladlam.winglass.ui.GlasmioSwitch
import io.github.lladlam.winglass.ui.glasmioControlBackground
import io.github.lladlam.winglass.glass.GlassControlLens
import io.github.lladlam.winglass.glass.LocalGlassBackdrop
import io.github.lladlam.winglass.glass.NativeControlLensStyle
import io.github.lladlam.winglass.glass.rememberCrossWindowBackdrop
import io.github.lladlam.winglass.ui.GlasmioSheetScrollSource
import io.github.lladlam.winglass.ui.LocalGlasmioSheetContentPadding
import io.github.lladlam.winglass.ui.rememberGlasmioSheetState
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

/** A known app-owned source makes the optical difference testable without desktop capture. */
@Composable
internal fun SheetDetentFixture(
    dark: Boolean, reduced: Boolean, cells: Boolean = false,
    customBackground: Boolean = false, topBar: Boolean = false, scrollEdge: Boolean = false, rtl: Boolean = false,
    lensFixture: Boolean = false, programmatic: Boolean = false,
    programmaticSimple: Boolean = false, omitProgrammaticSource: Boolean = false,
    programmaticAnimate: Boolean = false,
    windowLensFixture: Boolean = false, windowLensControl: Boolean = false,
    bodyLensFixture: Boolean = false, ephemeralBodyLens: Boolean = false,
    headerDragFixture: Boolean = false, headerDragBodyFirst: Boolean = false, headerDragFit: Boolean = false,
    compactFixture: Boolean = false, compactEdge: Boolean = false,
) {
    WinGlassTheme(dark = dark, appearance = GlassAppearance(reduceTransparency = reduced)) {
        var open by remember { mutableStateOf(false) }
        var palette by remember { mutableStateOf(false) }
        var customPalette by remember { mutableStateOf(false) }
        var pageForeground by remember { mutableStateOf(false) }
        var revealEdge by remember { mutableStateOf(programmatic || headerDragFixture) }
        val listState = rememberLazyListState()
        val scrollState = rememberScrollState()
        val density = LocalDensity.current
        val itemPx = with(density) { 39.dp.roundToPx() }
        val offsetPx = with(density) { 14.dp.roundToPx() }
        if (scrollEdge) {
            LaunchedEffect(listState, scrollState, itemPx, programmaticSimple) {
                snapshotFlow {
                    if (programmaticSimple) scrollState.value / itemPx to scrollState.value % itemPx
                    else listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
                }
                    .collect { println("SHEET_SCROLL ${it.first} ${it.second}") }
            }
        }
        var lensClicks by remember { mutableIntStateOf(0) }
        var floatingSlider by remember { mutableFloatStateOf(.5f) }
        var bodyMarker by remember { mutableStateOf(false) }
        var bodySwitch by remember { mutableStateOf(false) }
        var segment by remember { mutableIntStateOf(0) }
        var headerButtonClicks by remember { mutableIntStateOf(0) }
        var headerSlider by remember { mutableFloatStateOf(.5f) }
        var headerBodyFirst by remember { mutableStateOf(headerDragBodyFirst) }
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
        val direction = if (rtl) LayoutDirection.Rtl else LocalLayoutDirection.current
        val host: @Composable () -> Unit = {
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
            } else if (scrollEdge && it.type == KeyEventType.KeyDown && it.key == Key.F10) {
                revealEdge = !revealEdge
                true
            } else if (headerDragFixture && it.type == KeyEventType.KeyDown && it.key == Key.F11) {
                headerBodyFirst = !headerBodyFirst
                println("SHEET_HEADER_BODY_FIRST $headerBodyFirst")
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
            val sheet: @Composable () -> Unit = { GlasmioBottomSheet(
                onDismissRequest = { open = false }, visible = open, sheetState = state,
                skipPartiallyExpanded = false, fitContent = headerDragFit, title = "Material detents",
                edgeAttachedInCompactHeight = compactEdge,
                contentWindowInsets = { if (compactFixture) WindowInsets(left = 36, top = 18, right = 62, bottom = 24)
                    else WindowInsets(0, 0, 0, 0) },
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
                        if (headerDragFixture) {
                            Row(Modifier.fillMaxWidth().height(44.dp), horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically) {
                                GlasmioButton(
                                    onClick = { println("SHEET_HEADER_BUTTON ${++headerButtonClicks}") },
                                    modifier = Modifier.onFocusChanged { println("SHEET_HEADER_FOCUS ${it.isFocused}") },
                                ) { Text("Inspect") }
                                Spacer(Modifier.width(20.dp))
                                GlasmioSlider(headerSlider, { headerSlider = it }, Modifier.width(162.dp),
                                    onValueChangeFinished = { println("SHEET_HEADER_SLIDER $headerSlider") })
                            }
                        } else Box(Modifier.fillMaxWidth().height(if (lensFixture || compactFixture) 44.dp else 28.dp), contentAlignment = Alignment.Center) {
                            Text("Material detents", color = if (pageForeground) Color.Magenta else colors.content)
                            if (compactFixture) GlasmioButton(
                                onClick = { open = false; println("SHEET_COMPACT_CLOSE") },
                                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 12.dp),
                            ) { Text("Done") }
                            if (bodyLensFixture) GlasmioButton(
                                onClick = { open = false },
                                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 22.dp),
                            ) { Text("Close") }
                            if (lensFixture) GlasmioButton(
                                onClick = { println("SHEET_LENS_CLICK ${++lensClicks}") },
                                modifier = Modifier.align(Alignment.CenterStart).padding(start = 48.dp),
                            ) { Text("Inspect", color = if (pageForeground) Color.Magenta else colors.content) }
                        }
                    }
                },
                topBarBlurProgress = if (scrollEdge) (if (revealEdge) .9f else 0f) else if (topBar) .8f else 0f,
                prefersScrollingExpandsWhenScrolledToEdge = if (headerDragFixture) headerBodyFirst else !scrollEdge,
                windowOverlay = if (!cells || bodyLensFixture || compactFixture) null else {
                    {
                        GlasmioButton({ open = !open }, Modifier.align(Alignment.TopCenter).padding(top = 17.dp)) {
                            Text("Toggle sheet")
                        }
                        if (windowLensFixture) {
                            val root = LocalGlassBackdrop.current
                            val probeBackdrop = if (windowLensControl) rememberCrossWindowBackdrop(root) else root
                            GlassControlLens(NativeControlLensStyle.SliderThumb, 1f,
                                Modifier.align(Alignment.BottomCenter).padding(bottom = 124.dp).size(112.dp, 38.dp),
                                probeBackdrop, Color.White) {}
                            GlassControlLens(NativeControlLensStyle.SliderThumb, 1f,
                                Modifier.align(Alignment.TopStart).padding(start = 46.dp, top = 115.dp).size(108.dp, 38.dp),
                                probeBackdrop, Color.White) {}
                            GlasmioSlider(floatingSlider, { floatingSlider = it },
                                Modifier.align(Alignment.BottomCenter).padding(bottom = 65.dp).width(185.dp),
                                backdrop = probeBackdrop,
                                onValueChangeFinished = { println("SHEET_FLOAT_SLIDER $floatingSlider") })
                            GlasmioButton({ customPalette = !customPalette; println("SHEET_WINDOW_PALETTE $customPalette") },
                                Modifier.align(Alignment.TopEnd).padding(8.dp)) { Text("Palette") }
                            GlasmioButton({ bodyMarker = !bodyMarker; println("SHEET_WINDOW_BODY $bodyMarker") },
                                Modifier.align(Alignment.TopStart).padding(8.dp)) { Text("Body") }
                        }
                        if (programmatic) {
                            GlasmioButton({
                                scope.launch {
                                    // Let this button's motion finish before a list-only operation.
                                    delay(1400)
                                    val atStart = if (programmaticSimple) scrollState.value == 0
                                        else listState.firstVisibleItemIndex == 0
                                    println(if (atStart) "SHEET_PROGRAM forward" else "SHEET_PROGRAM back")
                                    if (programmaticSimple) {
                                        val target = if (atStart) itemPx + offsetPx else 0
                                        if (programmaticAnimate) scrollState.animateScrollTo(target) else scrollState.scrollTo(target)
                                    } else {
                                        val index = if (atStart) 1 else 0
                                        val offset = if (atStart) offsetPx else 0
                                        if (programmaticAnimate) listState.animateScrollToItem(index, offset)
                                        else listState.scrollToItem(index, offset)
                                    }
                                }
                            }, Modifier.align(Alignment.TopEnd).padding(8.dp)) { Text("Jump") }
                        }
                        if (scrollEdge && rtl) {
                            // Fixture controls are outside the Sheet capture so an A/B toggle
                            // need not compete with a focused scroll child for function keys.
                            if (!programmatic) GlasmioButton({ revealEdge = !revealEdge }, Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                                Text("Blur")
                            }
                            GlasmioButton({ pageForeground = !pageForeground }, Modifier.align(Alignment.TopStart).padding(8.dp)) {
                                Text("Ink")
                            }
                        }
                    }
                },
            ) {
                if (headerDragFit) {
                    Box(Modifier.fillMaxWidth().padding(LocalGlasmioSheetContentPadding.current)
                        .height(if (compactFixture) 84.dp else 234.dp), contentAlignment = Alignment.Center) {
                        Text("Fit-content material", color = colors.content)
                    }
                } else if (bodyLensFixture) {
                    Column(Modifier.fillMaxWidth().padding(LocalGlasmioSheetContentPadding.current).padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            GlasmioButton({
                                customPalette = !customPalette
                                println("SHEET_WINDOW_PALETTE $customPalette")
                            }) { Text("Palette") }
                            Spacer(Modifier.width(12.dp))
                            GlasmioButton({
                                bodyMarker = !bodyMarker
                                println("SHEET_WINDOW_BODY $bodyMarker")
                            }) { Text("Body") }
                        }
                        Box(Modifier.fillMaxWidth().height(62.dp)) {
                            if (bodyMarker) Box(Modifier.matchParentSize().background(Color(0xFF17E42B)))
                            if (!ephemeralBodyLens) Row(Modifier.align(Alignment.Center),
                                horizontalArrangement = Arrangement.spacedBy(38.dp)) {
                                GlassControlLens(NativeControlLensStyle.SliderThumb, 1f,
                                    Modifier.size(106.dp, 38.dp), restingColor = Color.White) {}
                                Box(Modifier.glasmioControlBackground(Color(0x5029F5A4))) {
                                    GlassControlLens(NativeControlLensStyle.SliderThumb, 1f,
                                        Modifier.size(106.dp, 38.dp), restingColor = Color.White) {}
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth().height(54.dp), horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically) {
                            GlasmioSlider(floatingSlider, { floatingSlider = it }, Modifier.width(185.dp),
                                onValueChangeFinished = { println("SHEET_BODY_SLIDER $floatingSlider") })
                            Spacer(Modifier.width(24.dp))
                            GlasmioSwitch(bodySwitch, {
                                bodySwitch = it
                                println("SHEET_BODY_SWITCH $it")
                            }, Modifier.onFocusChanged { println("SHEET_BODY_SWITCH_FOCUS ${it.isFocused}") })
                        }
                        GlasmioSegmentedControl(listOf(0 to "One", 1 to "Two", 2 to "Three"), segment, {
                            segment = it
                            println("SHEET_BODY_SEGMENT $it")
                        }, Modifier.width(272.dp))
                    }
                } else if (scrollEdge) {
                    val padding = LocalGlasmioSheetContentPadding.current
                    val item: @Composable (Int) -> Unit = { i ->
                        Box(Modifier.fillMaxWidth().height(39.dp), contentAlignment = Alignment.CenterStart) {
                            Canvas(Modifier.matchParentSize()) {
                                val palette = listOf(Color(0xFFFDC04A), Color(0xFF693BE9), Color(0xFFE43271))
                                val width = minOf(264.dp.toPx(), size.width)
                                val x = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
                                drawRect(palette[i % palette.size], topLeft = Offset(x, 0f),
                                    size = Size(width, size.height - 2.dp.toPx()))
                            }
                            Text("Scrolling item ${i + 1}", Modifier.padding(start = 20.dp), color = Color.White)
                        }
                    }
                    if (programmaticSimple) {
                        Column(Modifier.fillMaxWidth().height(625.dp).verticalScroll(scrollState).padding(padding)) {
                            repeat(36) { item(it) }
                        }
                    } else LazyColumn(Modifier.fillMaxWidth().height(625.dp), state = listState, contentPadding = padding) {
                        items(36) { item(it) }
                    }
                } else Column(Modifier.fillMaxWidth().height(625.dp).padding(LocalGlasmioSheetContentPadding.current).padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (windowLensFixture) Box(
                        Modifier.size(270.dp, 156.dp).background(
                            if (bodyMarker) Color(0xFF17E42B) else Color.Transparent
                        )
                    )
                    if (cells) {
                        GlasmioGroupedList(Modifier.width(620.dp)) {
                            GlasmioListRow("Northern route", subtitle = "Secondary sample", showTopSeparator = false)
                            GlasmioListRow("Southern route", subtitle = "Secondary sample", detail = "Station")
                        }
                    } else Text("Sheet controls", color = colors.content)
                    GlasmioButton({ scope.launch { state.expand() } }) { Text("Expand") }
                    GlasmioButton({ scope.launch { state.partialExpand() } }) { Text("Collapse") }
                }
            } }
            when {
                !programmatic || omitProgrammaticSource -> sheet()
                programmaticSimple -> GlasmioSheetScrollSource(scrollState, sheet)
                else -> GlasmioSheetScrollSource(listState, sheet)
            }
        }
        }
        CompositionLocalProvider(LocalLayoutDirection provides direction, content = host)
    }
}
