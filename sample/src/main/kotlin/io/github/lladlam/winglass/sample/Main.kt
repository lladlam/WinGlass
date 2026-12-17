package io.github.lladlam.winglass.sample

import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import java.nio.file.Path
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.lladlam.winglass.GlassAppearance
import io.github.lladlam.winglass.GlassBackdropHost
import io.github.lladlam.winglass.GlassButton
import io.github.lladlam.winglass.glass.GlassSurface
import io.github.lladlam.winglass.glass.NavigationGlassMaterial
import io.github.lladlam.winglass.WinGlassTheme

fun main(args: Array<String>) = application {
    val optics = "--optics-fixture" in args
    val menu = "--menu-fixture" in args
    val anchorMenu = "--menu-anchor-fixture" in args
    val headerGesture = "--header-gesture-fixture" in args
    val toolbarMenu = "--toolbar-menu-fixture" in args
    val volume = "--volume-fixture" in args
    val button = "--button-fixture" in args
    val bottomLensPlane = "--bottom-lens-plane-fixture" in args
    val bottomContact = "--bottom-contact-fixture" in args
    val scaffold = "--scaffold-fixture" in args
    val sidebarExtension = "--sidebar-extension-fixture" in args
    val sidebarInputs = remember { SidebarExtensionInput() }
    val sheetDetent = "--sheet-detent-fixture" in args
    val listSwipe = "--list-swipe-fixture" in args
    val editing = "--editing-fixture" in args
    val messages = "--message-fixture" in args
    val traceMessageKeys = messages && java.lang.Boolean.getBoolean("winglass.qa.traceMessageFocus")
    val glasmioCatalog = "--glasmio-catalog" in args
    val adaptiveToolbar = "--adaptive-toolbar-fixture" in args
    val captureInput = if ("--live-backdrop" in args) remember { BackdropCaptureFixtureInput() } else null
    val adaptiveAppearance = "--adaptive-appearance-fixture" in args
    val catalogFontScale = args.firstOrNull { it.startsWith("--catalog-font-scale=") }
        ?.substringAfter('=')?.toFloatOrNull()?.takeIf { it in 1f..2f }
    val toolbar = "--toolbar-fixture" in args
    val keyedToolbar = "--keyed-toolbar-fixture" in args
    val toolbarContour = "--toolbar-contour-fixture" in args
    val rangeProbe = "--range-probe" in args
    val darkFixture = "--dark" in args
    val restingFixture = "--rest" in args
    val capturePath = args.firstOrNull { it.startsWith("--capture-png=") }?.substringAfter("=")
    require(capturePath == null || ((menu || optics || rangeProbe) && capturePath.endsWith(".png"))) {
        "--capture-png is available only for a fixture, ending in .png"
    }
    val captureOpen = menu && "--open" in args
    Window(
        onCloseRequest = ::exitApplication,
        onPreviewKeyEvent = {
            if (traceMessageKeys) println("WG_MESSAGE_WINDOW_KEY ${it.key} ${it.type}")
            captureInput?.dispatch(it) == true || (sidebarExtension && sidebarInputs.dispatch(it))
        },
        undecorated = capturePath != null,
        resizable = capturePath == null,
        title = if (listSwipe) "WinGlass list swipe fixture" else if (adaptiveToolbar) "WinGlass adaptive toolbar fixture" else if (adaptiveAppearance) "WinGlass adaptive appearance fixture" else if (glasmioCatalog) "WinGlass Glasmio catalog" else if (bottomLensPlane) "WinGlass bottom lens plane fixture" else if (bottomContact) "WinGlass bottom contact fixture" else if (button) "WinGlass button fixture" else if (sheetDetent) "WinGlass sheet detent fixture" else if (editing) "WinGlass editing fixture" else if (messages) "WinGlass message fixture" else if (sidebarExtension) "WinGlass sidebar extension fixture" else if (scaffold) "WinGlass scaffold fixture" else if (toolbarContour) "WinGlass toolbar contour fixture" else if (keyedToolbar) "WinGlass keyed toolbar fixture" else if (toolbar) "WinGlass toolbar fixture" else if (volume) "WinGlass volume fixture" else if (rangeProbe) "WinGlass range probe" else if (toolbarMenu) "WinGlass toolbar menu fixture" else if (headerGesture) "WinGlass header gesture fixture" else if (anchorMenu) "WinGlass menu anchor fixture" else if (menu) "WinGlass menu fixture" else if (optics) "WinGlass optical fixture" else "WinGlass",
        state = rememberWindowState(width = if (sheetDetent && "--narrow-sheet-fixture" in args) 490.dp else 900.dp,
            height = when {
                sheetDetent && "--sheet-compact-window" in args -> 360.dp
                optics -> 600.dp
                else -> 650.dp
            }),
    ) {
        if (listSwipe) ListSwipeFixture(darkFixture, "--rtl" in args, "--leading" in args)
        else if (adaptiveToolbar) AdaptiveToolbarFixture(darkFixture, "--rtl" in args, "--reduced" in args, "--separated" in args, "--menu-tone" in args, captureInput)
        else if (adaptiveAppearance) AdaptiveAppearanceFixture(darkFixture, "--reduced" in args)
        else if (glasmioCatalog) {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides
                (catalogFontScale?.let { Density(base.density, it) } ?: base)) { GlasmioCatalogPort() }
        } else if (bottomLensPlane) BottomLensPlaneFixture(darkFixture, "--reduced" in args, "--rtl" in args, "--blank-marker" !in args,
            pressDetached = "--press-detached" in args, pressScale = "--press-scale" in args, lensAffine = "--lens-affine" in args) else if (bottomContact) BottomContactFixture(darkFixture, "--reduced" in args, "--rtl" in args, "--handoff-probe" in args) else if (button) ButtonFixture(darkFixture) else if (sheetDetent) SheetDetentFixture(darkFixture, "--reduced" in args, "--cells" in args,
            customBackground = "--custom-sheet-background" in args, topBar = "--sheet-top-bar" in args,
            scrollEdge = "--sheet-scroll-edge" in args, rtl = "--rtl" in args,
            lensFixture = "--sheet-lens-fixture" in args, programmatic = "--sheet-programmatic-fixture" in args,
            programmaticSimple = "--sheet-programmatic-simple" in args,
            omitProgrammaticSource = "--sheet-programmatic-no-source" in args,
            programmaticAnimate = "--sheet-programmatic-animate" in args,
            windowLensFixture = "--sheet-window-lens" in args,
            windowLensControl = "--sheet-window-lens-control" in args,
            bodyLensFixture = "--sheet-body-lens" in args,
            ephemeralBodyLens = "--sheet-body-lens-ephemeral" in args,
            headerDragFixture = "--sheet-header-drag" in args,
            headerDragBodyFirst = "--sheet-header-drag-body-first" in args,
            headerDragFit = "--sheet-header-drag-fit" in args,
            compactFixture = "--sheet-compact-window" in args,
            compactEdge = "--sheet-compact-edge" in args) else if (editing) EditingFixture(darkFixture, "--legacy-context" in args) else if (messages) MessageFixture(darkFixture, "--rtl" in args) else if (sidebarExtension) SidebarExtensionFixture(darkFixture, "--rtl" in args, "--reduced" in args, "--plain-sidebar" !in args, sidebarInputs, "--top-tab-lens-fixture" in args, "--no-top-tab-marker" !in args) else if (scaffold) ScaffoldFixture(darkFixture) else if (toolbarContour) ToolbarContourFixture("--rtl" in args, "--reduced" in args) else if (keyedToolbar) KeyedToolbarFixture("--rtl" in args) else if (toolbar) ToolbarFixture(darkFixture) else if (volume) VolumeFixture(darkFixture) else if (rangeProbe) RangeProbeFixture()
        else if (toolbarMenu) ToolbarMenuFixture(darkFixture, "--rtl" in args, "--reduced" in args, "--separated" in args, "--stripes" in args)
        else if (headerGesture) HeaderBackGestureFixture(darkFixture, "--header-optics-probe" in args, "--reduced" in args, "--rtl" in args, "--header-foreground-probe" in args) else if (anchorMenu) MenuAnchorFixture(darkFixture, "--rtl" in args, "--reduced" in args, "--anchor-gesture-probe" in args) else if (menu) MenuFixture(darkFixture, "--cascade" in args, captureOpen)
        else if (optics) OpticalFixture(darkFixture, restingFixture)
        else DesktopCatalog()
        if (capturePath != null) {
            val scene = when { rangeProbe -> "range-probe"; menu -> "menu"; else -> "optical-catalog" }
            val capturedState = when {
                rangeProbe -> "sdr-display-probe"
                menu && "--cascade" in args -> if (captureOpen) "cascade-parent-open" else "cascade-closed"
                menu -> if (captureOpen) "open" else "closed"
                restingFixture -> "rest"
                else -> "lift"
            }
            LaunchedEffect(capturePath) {
                // Give the actual drawing and springs time to settle; do not use a synthesized frame.
                delay(2000)
                captureFixture(window, FixtureCaptureRequest(Path.of(capturePath), scene, capturedState,
                    darkFixture, 900, if (optics) 600 else 650))
                exitApplication()
            }
        }
    }
}

@Composable
internal fun MaterialGallery() {
    var refract by remember { mutableStateOf(true) }
    var opaque by remember { mutableStateOf(false) }
    var dark by remember { mutableStateOf(false) }
    WinGlassTheme(dark = dark, appearance = GlassAppearance(refract, opaque)) {
        GlassBackdropHost(
            modifier = Modifier.fillMaxSize(),
            sampledContent = { ColorGallery() },
            overlayContent = {
                GlassSurface(
                    modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp),
                    material = NavigationGlassMaterial.RegularMedium,
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GlassButton(onClick = { refract = !refract }) {
                            Text(if (refract) "Refraction on" else "Blur only")
                        }
                        GlassButton(onClick = { opaque = !opaque }) {
                            Text(if (opaque) "Opaque" else "Transparent")
                        }
                        GlassButton(onClick = { dark = !dark }) {
                            Text(if (dark) "Dark" else "Light")
                        }
                    }
                }
            },
        )
    }
}

private val swatches = listOf(
    Color(0xFFC0F3FF) to Color(0xFF226EE6),
    Color(0xFFE7D6FF) to Color(0xFF9153DB),
    Color(0xFFFFEDAD) to Color(0xFFFF8C58),
    Color(0xFFC3F6DD) to Color(0xFF199789),
)

@Composable
private fun ColorGallery() {
    val colors = MaterialTheme.colorScheme
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(colors.background),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(start = 32.dp, end = 32.dp, top = 28.dp, bottom = 100.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("WinGlass", color = colors.onBackground, style = MaterialTheme.typography.headlineLarge)
                Text(
                    "Scroll the gallery behind the toolbar to see the backdrop move through the glass.",
                    color = colors.onBackground,
                )
            }
        }
        items(16) { index ->
            val (light, dark) = swatches[index % swatches.size]
            Row(
                modifier = Modifier.fillMaxWidth().height(120.dp)
                    .background(Brush.horizontalGradient(listOf(light, dark)), RoundedCornerShape(22.dp))
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("Sample ${index + 1}", color = Color(0xFF14213A), style = MaterialTheme.typography.titleMedium)
                repeat(8) {
                    Column(
                        Modifier.weight(1f).height(72.dp)
                            .background(Color.White.copy(alpha = 0.36f), RoundedCornerShape(8.dp)),
                    ) {}
                }
            }
        }
    }
}
