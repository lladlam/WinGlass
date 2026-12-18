// Pinned Glasmio demo routes and content adapted to Compose Desktop.
// Upstream c0c1950, Copyright 2026 NEORUAA, Apache-2.0.
package io.github.lladlam.winglass.sample

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import io.github.lladlam.winglass.scaffold.GlasmioTopNavigationSides
import io.github.lladlam.winglass.scaffold.rememberGlasmioFlingBehavior
import io.github.lladlam.winglass.scaffold.LocalGlasmioSidebarExpanded
import io.github.lladlam.winglass.scaffold.LocalGlasmioSharedTopTabs
import io.github.lladlam.winglass.scaffold.LocalGlasmioSharedTopNavigationSides
import io.github.lladlam.winglass.scaffold.LocalGlasmioAdaptiveContentOverlay
import io.github.lladlam.winglass.scaffold.LocalGlasmioExtendContentUnderSidebar
import io.github.lladlam.winglass.scaffold.LocalGlasmioAdaptiveSidebarTitle
import io.github.lladlam.winglass.scaffold.LocalGlasmioAdaptiveSidebarBody
import io.github.lladlam.winglass.scaffold.GlasmioKeyedPinnedNavigationHeader
import io.github.lladlam.winglass.scaffold.GlasmioPinnedToolbarGroup
import io.github.lladlam.winglass.scaffold.GlasmioPinnedToolbarGroups
import io.github.lladlam.winglass.scaffold.LocalGlasmioExternalPinnedTitle
import io.github.lladlam.winglass.scaffold.LocalGlasmioExternalPinnedToolbar
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.lladlam.winglass.GlassBackdropHost
import io.github.lladlam.winglass.IosDynamicTypeSize
import io.github.lladlam.winglass.IosTextStyle
import io.github.lladlam.winglass.ProvideGlassDynamicRange
import io.github.lladlam.winglass.core.GlasmioTheme
import io.github.lladlam.winglass.core.GlassAppearance
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.IosPageHorizontalPadding
import io.github.lladlam.winglass.core.IosCardGroupSpacing
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.rememberGlasmioTextStyles
import io.github.lladlam.winglass.geometry.ContinuousRoundedRectangle
import io.github.lladlam.winglass.glass.GlassEmphasis
import io.github.lladlam.winglass.glass.GlassSurface
import io.github.lladlam.winglass.glass.NavigationGlassMaterial
import io.github.lladlam.winglass.icons.SfIcon
import io.github.lladlam.winglass.icons.SfSymbol
import io.github.lladlam.winglass.preference.GlasmioSwitchPreference
import io.github.lladlam.winglass.preference.GlasmioPreferenceGroupTitle
import io.github.lladlam.winglass.core.DefaultGlassDiffusion
import io.github.lladlam.winglass.core.normalizeGlassDiffusion
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import io.github.lladlam.winglass.scaffold.navigation.GlasmioDecoratedNavDisplay
import io.github.lladlam.winglass.scaffold.GlasmioNavigationOperation
import io.github.lladlam.winglass.scaffold.GlasmioNavigationPhase
import io.github.lladlam.winglass.scaffold.navigation.GlasmioNavHeaderMotion
import io.github.lladlam.winglass.scaffold.navigation.iosTransitionSpec
import io.github.lladlam.winglass.scaffold.navigation.iosPopTransitionSpec
import io.github.lladlam.winglass.scaffold.navigation.iosPredictivePopTransitionSpec
import io.github.lladlam.winglass.scaffold.GlasmioAdaptiveNavigationScaffold
import io.github.lladlam.winglass.scaffold.GlasmioFloatingSearch
import io.github.lladlam.winglass.scaffold.GlasmioNavigationLayout
import io.github.lladlam.winglass.scaffold.GlasmioPinnedPage
import io.github.lladlam.winglass.scaffold.GlasmioPinnedListPage
import io.github.lladlam.winglass.scaffold.LocalGlasmioSidebarInsets
import io.github.lladlam.winglass.scaffold.glasmioNavigationLayout
import io.github.lladlam.winglass.scaffold.rememberGlasmioHeaderCollapseState
import io.github.lladlam.winglass.scaffold.rememberGlasmioHeaderScrollEdgeState
import io.github.lladlam.winglass.scaffold.rememberGlasmioNavigationScrollState
import io.github.lladlam.winglass.scaffold.rememberGlasmioSearchTransition
import io.github.lladlam.winglass.ui.*
import java.util.prefs.BackingStoreException
import java.util.prefs.Preferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class PortCatalogEntry(val route: String, val icon: String, val subtitle: String, val title: String = route)
private val portCatalogEntries = listOf(
    PortCatalogEntry("Materials", "square.stack.3d.up", "Light, depth, and refraction"),
    PortCatalogEntry("Controls", "slider.horizontal.3", "Switches and sliders"),
    PortCatalogEntry("Navigation", "rectangle.3.group", "Tabs and toolbars"),
    PortCatalogEntry("Lists", "list.bullet", "Rows and swipe actions"),
    PortCatalogEntry("Search", "magnifyingglass", "Find a component"),
    PortCatalogEntry("Menus", "ellipsis", "Actions and context"),
    PortCatalogEntry("Sheets", "inset.filled.bottomthird.rectangle", "Layers and gestures"),
    PortCatalogEntry("Text Styles and Dynamic Type", "textformat.size", "Type and hierarchy", "Typography"),
    PortCatalogEntry("Text Editing", "character.cursor.ibeam", "Selection and input"),
    PortCatalogEntry("Messages", "message", "Bubbles and reactions"),
)

private data class PortDemoPrefs(
    val dark: Boolean = false,
    val reduced: Boolean = false,
    val diffusion: Float = DefaultGlassDiffusion,
    val hdr: Boolean = false,
    val rtl: Boolean = false,
    val fps: Boolean = false,
    val separateNavigationItem: Boolean = true,
    val alwaysExpandNavigationBar: Boolean = false,
)

private fun Preferences.loadPortPrefs() = PortDemoPrefs(
    getBoolean("dark", false), getBoolean("reduced", false), normalizeGlassDiffusion(getFloat("diffusion", DefaultGlassDiffusion)),
    getBoolean("hdr", false), getBoolean("rtl", false), getBoolean("fps", false),
    getBoolean("separateNavigationItem", true), getBoolean("alwaysExpandNavigationBar", false),
)

private fun Preferences.savePortPrefs(p: PortDemoPrefs) {
    putBoolean("dark", p.dark); putBoolean("reduced", p.reduced); putFloat("diffusion", normalizeGlassDiffusion(p.diffusion))
    putBoolean("hdr", p.hdr); putBoolean("rtl", p.rtl); putBoolean("fps", p.fps)
    putBoolean("separateNavigationItem", p.separateNavigationItem)
    putBoolean("alwaysExpandNavigationBar", p.alwaysExpandNavigationBar)
}

private data class CatalogSearchAnchor(val window: IntSize, val bounds: Rect) {
    fun inWindow(current: IntSize): Rect? = bounds.takeIf { current == window }
}

@Composable internal fun GlasmioCatalogPort() {
    val windowSize = LocalWindowInfo.current.containerSize
    val traceSearchMarker = remember { java.lang.Boolean.getBoolean("winglass.qa.searchResultsMarker") }
    val stored = remember { Preferences.userRoot().node("io/github/lladlam/winglass/pinned-glasmio-demo") }
    var prefs by remember { mutableStateOf(stored.loadPortPrefs()) }
    fun update(next: PortDemoPrefs) { prefs = next; stored.savePortPrefs(next) }
    // Persist after a quiet interval off the composition thread. Don't wait for
    // the JVM's periodic Preferences sync, or flush the disk on every drag tick.
    LaunchedEffect(stored, prefs) {
        delay(240)
        withContext(Dispatchers.IO) {
            try {
                stored.flush()
            } catch (_: BackingStoreException) {
                System.err.println("WinGlass could not flush demo preferences.")
            }
        }
    }
    val navigation = remember { PortCatalogNavigation() }
    // Same sample document regardless of whether Home, Search or another tab opened it.
    val editingDocument = rememberGlasmioEditingDocument()
    val scrollRegistry = remember { PortScrollRegistry() }
    val headerRegistry = remember { PortHeaderActionRegistry<PortCatalogDestination>() }
    val titleWidths = remember { PortSceneTitleWidths() }
    val motion = remember {
        GlasmioNavHeaderMotion(navigation.stack("Home").first().contentKey) { from, to, pop ->
            if (portUsesTabFade(from.toString(), to.toString())) GlasmioNavigationOperation.Tab
            else if (pop) GlasmioNavigationOperation.Pop else GlasmioNavigationOperation.Push
        }
    }
    val pageCompact = remember { mutableMapOf<PortCatalogDestination, Boolean>() }
    val tabs = listOf(
        GlasmioTabItem("Home", "Home", SfSymbol.House),
        GlasmioTabItem("Materials", "Materials", SfSymbol.Sparkles),
        GlasmioTabItem("Settings", "Settings", SfSymbol.Settings),
        GlasmioTabItem("About", "About", SfSymbol.InfoCircle),
        GlasmioTabItem("Search", "Search", SfSymbol.Search),
    )
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf(TextFieldValue()) }
    var searchAnchor by remember { mutableStateOf<CatalogSearchAnchor?>(null) }
    var navSearchBounds by remember { mutableStateOf<CatalogSearchAnchor?>(null) }
    var sidebarQuery by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    var sidebarComponentsExpanded by rememberSaveable { mutableStateOf(true) }
    val sidebarListScroll = rememberScrollState()
    val sidebarFocus = remember { FocusRequester() }
    var restoreSidebarFocus by remember { mutableStateOf(false) }
    var sidebarSearchBounds by remember { mutableStateOf<CatalogSearchAnchor?>(null) }
    var sidebarSearchRowBounds by remember { mutableStateOf<CatalogSearchAnchor?>(null) }
    fun launchSearch(text: String, source: CatalogSearchAnchor?, returnFocus: Boolean) {
        if (searching) return
        searchAnchor = source
        query = TextFieldValue(text, selection = TextRange(text.length))
        restoreSidebarFocus = returnFocus
        searching = true
    }
    val searchTransition = rememberGlasmioSearchTransition(searching)
    val selected = navigation.selected
    val currentPage = navigation.stack(selected).last()
    val open: (String) -> Unit = { navigation.push(it, currentPage) }
    GlasmioTheme(isDark = prefs.dark, appearance = GlassAppearance(
        reduceTransparency = prefs.reduced, glassDiffusion = prefs.diffusion,
    )) {
        ProvideGlassDynamicRange(prefs.hdr && !prefs.reduced) {
            CompositionLocalProvider(LocalLayoutDirection provides if (prefs.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                val bottom = glasmioNavigationLayout() == GlasmioNavigationLayout.BottomBar
                val scrollOwner = scrollRegistry.current(currentPage)
                val scrollDriver = rememberGlasmioNavigationScrollState(scrollOwner,
                    enabled = bottom && !prefs.alwaysExpandNavigationBar && !searching && searchTransition.progress <= .01f)
                // Desktop wheel smoothing can consume the exact last pixel before the
                // outer nested observer sees any remainder. Restore on the actual top crossing,
                // but don't expand an initially compact, unscrolled detail.
                LaunchedEffect(scrollOwner, bottom, prefs.alwaysExpandNavigationBar, searching) {
                    if (scrollOwner != null && bottom && !prefs.alwaysExpandNavigationBar && !searching) {
                        var previouslyScrolled = scrollOwner.canScrollBackward
                        snapshotFlow { scrollOwner.canScrollBackward }.collect { canGoBack ->
                            if (previouslyScrolled && !canGoBack) scrollDriver.expand()
                            previouslyScrolled = canGoBack
                        }
                    }
                }
                LaunchedEffect(currentPage, prefs.alwaysExpandNavigationBar, bottom) {
                    scrollDriver.showCompact(bottom && !prefs.alwaysExpandNavigationBar &&
                        (pageCompact[currentPage] ?: (currentPage.depth > 0)))
                    if (bottom && !prefs.alwaysExpandNavigationBar) snapshotFlow { scrollDriver.isCompact }.collect {
                        pageCompact[currentPage] = it
                        pageCompact.keys.retainAll(navigation.roots.flatMap { navigation.stack(it) }.toSet())
                    }
                }
                val headerAvailable = !searching && searchTransition.progress <= .01f
                val viewport = LocalWindowInfo.current.containerDpSize
                val fullTabsWidth = if (bottom) 0.dp else
                    glasmioTopNavigationPreferredWidth(tabs, prefs.separateNavigationItem, viewport.width >= 640.dp)
                val chrome: @Composable androidx.compose.foundation.layout.BoxScope.(PaddingValues) -> Unit = { padding ->
                    Box(Modifier.fillMaxSize().padding(padding)) {
                        PortCatalogChrome(
                            navigation, currentPage, motion, headerRegistry, titleWidths, headerAvailable, fullTabsWidth,
                            dark = prefs.dark, onToggleAppearance = { update(prefs.copy(dark = !prefs.dark)) },
                        )
                    }
                }
                val topSides: @Composable () -> GlasmioTopNavigationSides = {
                    portTopNavigationSides(currentPage, motion, titleWidths, headerAvailable)
                }
                CompositionLocalProvider(
                    LocalGlasmioSharedTopNavigationSides provides topSides,
                    LocalGlasmioAdaptiveContentOverlay provides chrome,
                    LocalGlasmioExtendContentUnderSidebar provides true,
                    LocalGlasmioAdaptiveSidebarTitle provides { Text("Glasmio", style = IosTypography.headline,
                        modifier = Modifier.padding(start = 12.dp)) },
                    LocalGlasmioAdaptiveSidebarBody provides { interactive ->
                        if (interactive && !searching && searchTransition.progress <= .01f && restoreSidebarFocus) {
                            LaunchedEffect(sidebarFocus) {
                                androidx.compose.runtime.withFrameNanos { }
                                if (sidebarFocus.requestFocus()) restoreSidebarFocus = false
                            }
                        }
                        PortAdaptiveSidebarBody(tabs, selected, currentPage.route,
                            sidebarQuery, { sidebarQuery = it }, sidebarComponentsExpanded,
                            { sidebarComponentsExpanded = it }, sidebarListScroll, interactive,
                            searchModifier = Modifier.focusRequester(sidebarFocus),
                            onSearchFieldPosition = { sidebarSearchBounds = CatalogSearchAnchor(windowSize, it) },
                            onSearch = { launchSearch(sidebarQuery.text.trim(), sidebarSearchBounds, true) },
                            onTab = { key ->
                                if (key == "Search") launchSearch("", sidebarSearchRowBounds, false)
                                else navigation.select(key)
                            },
                            onSearchRowPosition = { sidebarSearchRowBounds = CatalogSearchAnchor(windowSize, it) },
                            onComponent = navigation::selectSidebarComponent,
                        )
                    },
                    LocalGlasmioExternalPinnedToolbar provides true,
                ) {
                    GlasmioAdaptiveNavigationScaffold(items = tabs, selected = selected, onSelected = {
                        if (it == "Search") launchSearch("", navSearchBounds, false) else navigation.select(it)
                    }, modifier = Modifier.onPreviewKeyEvent {
                        if (headerAvailable && it.type == KeyEventType.KeyDown && it.isAltPressed && it.key == Key.DirectionLeft) {
                            navigation.back(); true
                        } else false
                    }, compact = navigation.compact, separateNavigationItem = prefs.separateNavigationItem,
                        alwaysExpandNavigationBar = prefs.alwaysExpandNavigationBar,
                        onReselect = navigation::select,
                        onItemBoundsChanged = { key, bounds ->
                            if (key == "Search") navSearchBounds = CatalogSearchAnchor(windowSize, bounds)
                        },
                        searchTransition = searchTransition,
                        navigationScroll = scrollDriver,
                        foreground = { layout ->
                            val sidebarVisible = LocalGlasmioSidebarExpanded.current
                            val currentControl = if (sidebarVisible) {
                                if (restoreSidebarFocus) sidebarSearchBounds else sidebarSearchRowBounds
                            } else navSearchBounds
                            // Preserve the actual opener within its viewport; after
                            // a resize use only positions measured in the new one.
                            val source = searchAnchor?.inWindow(windowSize) ?: currentControl?.inWindow(windowSize)
                            GlasmioFloatingSearch(
                                active = searching, query = query, onQueryChange = { query = it }, onSearch = {},
                                onDismiss = {
                                    searching = false
                                    if (!sidebarVisible) restoreSidebarFocus = false
                                }, placeholder = "Search", cancelLabel = "Cancel",
                                handleBack = true, transition = searchTransition, sourceBoundsInWindow = source,
                                topAligned = layout == GlasmioNavigationLayout.TopTabs,
                                results = { insets ->
                                    Box(Modifier.fillMaxSize().background(LocalGlassColors.current.groupedBackground)
                                        .padding(insets)) {
                                        PortSearchResults(query.text) { route ->
                                            searching = false; restoreSidebarFocus = false; query = TextFieldValue(); open(route)
                                        }
                                    }
                                    if (traceSearchMarker) Canvas(Modifier.fillMaxSize()) {
                                        // An application-painted result source, never in the moving editor.
                                        val color = if (query.text.endsWith("x")) Color(0xff10df76) else Color(0xfff2298b)
                                        val depth = 35.dp.toPx()
                                        val mid = if (layout == GlasmioNavigationLayout.TopTabs) depth else size.height - depth
                                        val witness = if (layout == GlasmioNavigationLayout.TopTabs) 66.dp.toPx() else size.height - 74.dp.toPx()
                                        val x = size.width * .33f
                                        val w = size.width * .34f
                                        drawRect(color, Offset(x, mid - 11.dp.toPx()), Size(w, 22.dp.toPx()))
                                        drawRect(color, Offset(x, witness), Size(w, 5.dp.toPx()))
                                    }
                                },
                            ) {}
                        }) { padding ->
                        DesktopDrawMetricsBox(prefs.fps, Modifier.fillMaxSize().padding(padding)) {
                            PortCatalogDisplay(navigation, motion, !headerAvailable) { page ->
                                val connection = scrollDriver.nestedScrollConnection.takeIf { page == currentPage }
                                CompositionLocalProvider(
                                    LocalPortScrollBinding provides PortScrollBinding(scrollRegistry, page, connection),
                                    LocalGlasmioExternalPinnedTitle provides portSceneTitle(page, titleWidths),
                                    LocalPortHeaderActionBinding provides PortHeaderActionBinding(
                                        headerRegistry, page, currentPage, searching || searchTransition.progress > .01f,
                                    ),
                                    // Scaffold outer padding already reserves the measured sidebar once.
                                    LocalGlasmioSidebarInsets provides WindowInsets(0, 0, 0, 0),
                                ) { PortCatalogPage(page, prefs, ::update, navigation, editingDocument) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun PortCatalogDisplay(
    navigation: PortCatalogNavigation,
    motion: GlasmioNavHeaderMotion,
    searching: Boolean,
    pageContent: @Composable (PortCatalogDestination) -> Unit,
) {
    val currentContent by rememberUpdatedState(pageContent)
    val provider = remember {
        { page: PortCatalogDestination ->
            NavEntry(page, contentKey = page.contentKey) { currentContent(page) }
        }
    }
    val tabEntries = navigation.roots.associateWith { tab ->
        androidx.compose.runtime.key(tab) {
            rememberDecoratedNavEntries(
                backStack = navigation.stack(tab),
                entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
                entryProvider = provider,
            )
        }
    }
    val entries = navigation.visibleTabEntries().map { page -> tabEntries.getValue(page.tab)[page.depth] }
    val direction = LocalLayoutDirection.current
    val density = LocalDensity.current.density
    GlasmioDecoratedNavDisplay(
        entries = entries, motion = motion, retainedTabKeys = navigation.retainedRootKeys,
        modifier = Modifier.fillMaxSize(),
        swipeBackEnabled = !searching,
        onBack = { if (!searching) navigation.back() },
        transitionSpec = {
            if (portUsesTabFade(initialState.entries.last().contentKey.toString(), targetState.entries.last().contentKey.toString())) fadeIn() togetherWith fadeOut()
            else iosTransitionSpec<PortCatalogDestination>(direction, density).invoke(this)
        },
        popTransitionSpec = {
            if (portUsesTabFade(initialState.entries.last().contentKey.toString(), targetState.entries.last().contentKey.toString())) fadeIn() togetherWith fadeOut()
            else iosPopTransitionSpec<PortCatalogDestination>(direction, density).invoke(this)
        },
        predictivePopTransitionSpec = { swipeEdge ->
            iosPredictivePopTransitionSpec<PortCatalogDestination>(direction, density).invoke(this, swipeEdge)
        },
    )
}

@Composable
private fun PortCatalogChrome(
    navigation: PortCatalogNavigation,
    activeDestination: PortCatalogDestination,
    motion: GlasmioNavHeaderMotion,
    headerRegistry: PortHeaderActionRegistry<PortCatalogDestination>,
    widths: PortSceneTitleWidths,
    headerAvailable: Boolean,
    naturalTabsWidth: androidx.compose.ui.unit.Dp,
    dark: Boolean,
    onToggleAppearance: () -> Unit,
) {
    val direction = LocalLayoutDirection.current
    val density = LocalDensity.current
    val sharedTop = LocalGlasmioSharedTopTabs.current
    val viewport = LocalWindowInfo.current.containerSize.width
    val frame by motion.frame
    if (sharedTop && headerAvailable && frame.phase == GlasmioNavigationPhase.Idle) {
        val full = widths.naturalSides(activeDestination, density.density, density.fontScale, direction)
        if (full != null) {
            val fold = with(density) {
                portNeedsHeaderOverflow(viewport, naturalTabsWidth.roundToPx(), full.first, full.second,
                    IosPageHorizontalPadding.roundToPx(), 8.dp.roundToPx())
            }
            SideEffect { widths.setFolded(activeDestination, fold) }
        }
    }
    GlasmioKeyedPinnedNavigationHeader(motion, activeDestination.contentKey.takeIf { headerAvailable }) { key, ownsInput ->
        val keyText = key.toString()
        val endpoint = if (ownsInput) activeDestination else widths.entryFor(keyText)
        val backVisible = portSceneShowsBack(keyText)
        val customActions = if (!headerAvailable) null else if (ownsInput) {
            // An earlier instance with the same route/depth must never open a menu.
            headerRegistry.actionsFor(activeDestination, activeDestination, false)
        } else headerRegistry.endpointFor { it.contentKey == keyText }?.second
        val appearance: PortHeaderActions? = if (headerAvailable && portUsesDefaultAppearance(keyText)) {
            { interactive ->
                GlasmioToolbarVisualIconButton(
                    if (dark) "sun.max" else "moon",
                    if (dark) "Light appearance" else "Dark appearance",
                    onToggleAppearance, enabled = interactive,
                )
            }
        } else null
        val actions = customActions ?: appearance
        val folded = sharedTop && endpoint?.let {
            widths.isFolded(it, density.density, density.fontScale, direction)
        } == true
        fun measure(leading: Boolean, width: Int) {
            if (endpoint != null && headerAvailable) {
                widths.measure(endpoint, leading, width, density.density, density.fontScale, direction)
            }
        }
        val icon = if (direction == LayoutDirection.Rtl) "chevron.right" else "chevron.left"
        GlasmioPinnedToolbarGroups(
            leading = if (backVisible && headerAvailable) GlasmioPinnedToolbarGroup(
                key = "navigation.back", visualKey = icon, onMeasured = { measure(true, it) },
            ) { interactive ->
                GlasmioIconButton(icon, "Back", { navigation.back(activeDestination) }, enabled = interactive)
            } else null,
            trailing = actions?.let { content ->
                GlasmioPinnedToolbarGroup(
                    key = "primary", visualKey = if (customActions == null) "appearance.toggle"
                    else endpoint?.let(::PortSceneIdentity) ?: keyText,
                    onMeasured = { measure(false, it) },
                ) { interactive ->
                    val report: ((Int) -> Unit)? = if (customActions == null || folded || endpoint == null) null else { width ->
                        widths.recordNatural(endpoint, width, density.density, density.fontScale, direction)
                    }
                    CompositionLocalProvider(LocalPortHeaderFolded provides folded,
                        LocalGlasmioToolbarNaturalWidth provides report) { content(interactive) }
                }
            },
        )
    }
}

private val portActionRoutes = setOf("Lists", "Menus")
internal fun portUsesDefaultAppearance(contentKey: String): Boolean =
    contentKey.substringAfterLast('/') !in portActionRoutes

internal fun portSceneShowsBack(contentKey: String): Boolean {
    val path = contentKey.split('/', limit = 3)
    return path.getOrNull(1) != "0" || path.last() == "Materials"
}

internal class PortSceneIdentity(private val entry: PortCatalogDestination) {
    override fun equals(other: Any?) = other is PortSceneIdentity && other.entry === entry
    override fun hashCode() = System.identityHashCode(entry)
}

internal class PortSceneTitleWidths {
    private data class Measure(val width: Int, val density: Float, val fontScale: Float, val direction: LayoutDirection)
    private data class EntryWidths(
        val entry: PortCatalogDestination, val leading: Measure? = null, val trailing: Measure? = null,
        val naturalTrailing: Measure? = null, val folded: Boolean = false,
    )
    private val entries = mutableStateMapOf<PortSceneIdentity, EntryWidths>()

    fun mount(page: PortCatalogDestination) {
        val identity = PortSceneIdentity(page)
        if (identity !in entries) entries[identity] = EntryWidths(page)
    }

    fun unmount(page: PortCatalogDestination) { entries.remove(PortSceneIdentity(page)) }

    fun entryFor(key: String): PortCatalogDestination? = entries.values
        .singleOrNull { it.entry.contentKey == key }?.entry

    fun measure(page: PortCatalogDestination, leading: Boolean, width: Int, density: Float, fontScale: Float, direction: LayoutDirection) {
        val k = PortSceneIdentity(page)
        val old = entries[k] ?: return
        val value = Measure(width, density, fontScale, direction)
        val next = if (leading) old.copy(leading = value) else old.copy(trailing = value)
        if (next != old) entries[k] = next
    }

    fun recordNatural(page: PortCatalogDestination, width: Int, density: Float, fontScale: Float, direction: LayoutDirection) {
        if (width <= 0) return
        val key = PortSceneIdentity(page)
        val old = entries[key] ?: return
        val value = Measure(width, density, fontScale, direction)
        if (value != old.naturalTrailing) entries[key] = old.copy(naturalTrailing = value)
    }

    fun setFolded(page: PortCatalogDestination, folded: Boolean) {
        val key = PortSceneIdentity(page)
        val old = entries[key] ?: return
        if (old.folded != folded) entries[key] = old.copy(folded = folded)
    }

    fun naturalSides(page: PortCatalogDestination, density: Float, fontScale: Float, direction: LayoutDirection): Pair<Int, Int>? {
        if (portUsesDefaultAppearance(page.contentKey)) return null // the single default action cannot be folded
        val state = entries[PortSceneIdentity(page)]
        fun Measure?.valid() = this?.takeIf { it.density == density && it.fontScale == fontScale && it.direction == direction }?.width
        val leading = if (portSceneShowsBack(page.contentKey)) state?.leading.valid()?.takeIf { it > 0 } ?: return null else 0
        val trailing = state?.naturalTrailing.valid() ?: return null
        return leading to trailing
    }

    fun isFolded(page: PortCatalogDestination, density: Float, fontScale: Float, direction: LayoutDirection): Boolean =
        entries[PortSceneIdentity(page)]?.folded == true && naturalSides(page, density, fontScale, direction) != null

    // Do not reserve an unrelated earlier page's width. Until the first live
    // endpoint measure arrives, keep a conservative opening for the transitioning controls.
    fun endpointSides(key: String, page: PortCatalogDestination?, density: Float, fontScale: Float,
        direction: LayoutDirection): Pair<Int, Int> {
        val state = page?.let { entries[PortSceneIdentity(it)] }
        fun Measure?.valid() = this?.takeIf { it.density == density && it.fontScale == fontScale && it.direction == direction }?.width
        val leading = if (portSceneShowsBack(key)) state?.leading.valid() ?: kotlin.math.ceil(52 * density).toInt() else 0
        val trailing = state?.trailing.valid() ?: if (portUsesDefaultAppearance(key)) {
            defaultAppearanceWidth(density)
        } else kotlin.math.ceil(190 * density * maxOf(1f, fontScale)).toInt()
        return leading to trailing
    }

    fun sides(page: PortCatalogDestination, density: Float, fontScale: Float, direction: LayoutDirection): Pair<Int, Int>? {
        val state = entries[PortSceneIdentity(page)]
        fun Measure?.valid() = this?.takeIf { it.density == density && it.fontScale == fontScale && it.direction == direction }?.width
        val leading = if (portSceneShowsBack(page.contentKey)) state?.leading.valid() ?: return null else 0
        val trailing = state?.trailing.valid() ?: if (portUsesDefaultAppearance(page.contentKey)) {
            defaultAppearanceWidth(density)
        } else return null
        return leading to trailing
    }

    private fun defaultAppearanceWidth(density: Float): Int = kotlin.math.ceil(52 * density).toInt()
}

internal fun portNeedsHeaderOverflow(viewport: Int, tabs: Int, leading: Int, trailing: Int, margin: Int, gap: Int): Boolean {
    if (trailing <= 0) return false
    val safe = viewport - 2 * margin - leading - trailing - gap * (if (leading > 0) 2 else 1)
    return tabs > safe
}

@Composable
private fun portTopNavigationSides(
    page: PortCatalogDestination,
    motion: GlasmioNavHeaderMotion,
    widths: PortSceneTitleWidths,
    available: Boolean,
): GlasmioTopNavigationSides {
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val frame by motion.frame
    fun measure(key: String): Pair<Int, Int> {
        val endpoint = if (key == page.contentKey) page else widths.entryFor(key)
        return widths.endpointSides(key, endpoint, density.density, density.fontScale, direction)
    }
    if (!available) return GlasmioTopNavigationSides(0.dp, 0.dp)
    val source = measure(frame.fromEntryKey.toString())
    val target = measure(frame.toEntryKey.toString())
    return with(density) {
        GlasmioTopNavigationSides(maxOf(source.first, target.first).toDp(), maxOf(source.second, target.second).toDp())
    }
}

@Composable
private fun portSceneTitle(
    page: PortCatalogDestination,
    widths: PortSceneTitleWidths,
): @Composable (String, String?, () -> Float, Modifier) -> Unit {
    val identity = PortSceneIdentity(page)
    DisposableEffect(widths, identity) {
        widths.mount(page)
        onDispose { widths.unmount(page) }
    }
    return { title, subtitle, collapse, modifier ->
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        val sides = widths.sides(page, density.density, density.fontScale, direction)
        if (sides != null && !LocalGlasmioSharedTopTabs.current) GlasmioSceneToolbarTitle(title, subtitle, collapse, sides.first, sides.second, modifier)
    }
}

@Composable private fun PortCatalogPage(
    page: PortCatalogDestination,
    prefs: PortDemoPrefs,
    update: (PortDemoPrefs) -> Unit,
    navigation: PortCatalogNavigation,
    editingDocument: MutableState<TextFieldValue>,
) {
    val open: (String) -> Unit = { navigation.push(it, page) }
    val back: () -> Unit = { navigation.back(page) }
    val active = page.route
    // Every scene owns an opaque page backplate. Transformed pages therefore don't
    // bleed through a second screen's content during the spring or predictive preview.
    Box(Modifier.fillMaxSize().background(LocalGlassColors.current.groupedBackground)) {
        when (active) {
            "Home" -> PortHome(open)
            "Search" -> PortPage("Search", back) { PortSearch(open) }
            "Settings" -> PortSettings(prefs, update, open)
            "About" -> PortPage("About") { PortAbout() }
            "Materials" -> GlasmioMaterialsDemo(onAdaptive = { open("Adaptive Glass") }, onBack = back)
            "Adaptive Glass" -> GlasmioAdaptiveMaterialsDemo()
            "Controls" -> PortPage("Controls", back) { GlasmioControlsDemo() }
            "Navigation" -> GlasmioNavigationDemo(back)
            "Lists" -> GlasmioListDemo(back)
            "Menus" -> PortBoundedPage("Menus", back) {
                GlasmioMenusDemo(prefs.dark) { update(prefs.copy(dark = it)) }
            }
            "Sheets" -> PortPage("Sheets", back) { PortSheets() }
            "Text Styles and Dynamic Type" -> PortTypography(active, back)
            "Text Editing" -> GlasmioTextEditingPage(title = active, onBack = back, document = editingDocument)
            "Messages" -> GlasmioMessagesPage(onBack = back)
            "Liquid Glass" -> PortBoundedPage(active, back) {
                GlasmioLiquidGlassDemo(prefs.diffusion) { update(prefs.copy(diffusion = it)) }
            }
        }
    }
}

@Composable private fun PortPage(
    title: String,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    val collapse = rememberGlasmioHeaderCollapseState(scroll)
    val edge = rememberGlasmioHeaderScrollEdgeState(scroll)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    GlasmioPinnedPage(title, scrollBarState = scroll, onNavigateBack = onBack,
        collapseProgressProvider = { collapse.value }, topBarBlurProgressProvider = { edge.value }) { padding ->
        Column(Modifier.fillMaxSize().portObservedScroll(scroll).verticalScroll(scroll).padding(padding),
            verticalArrangement = Arrangement.spacedBy(15.dp)) {
            Text(title, Modifier.fillMaxWidth().graphicsLayer {
                val at = collapse.value.coerceIn(0f, 1f)
                alpha = 1f - at
                scaleX = 1f - .04f * at
                scaleY = scaleX
                transformOrigin = TransformOrigin(if (rtl) 1f else 0f, .5f)
                val radius = 6.dp.toPx() * at
                clip = radius >= .5f
                renderEffect = if (clip) BlurEffect(radius, radius) else null
            }, style = IosTypography.largeTitle)
            content()
        }
    }
}

@Composable private fun PortBoundedPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    // These demos own their scrolling and may switch between a list and a grid.
    val binding = LocalPortScrollBinding.current
    val edge = {
        val offset = binding?.registry?.current(binding.page)?.scrollIndicatorState?.scrollOffset ?: 0
        (offset / 60f).coerceIn(0f, 1f)
    }
    GlasmioPinnedPage(title, onNavigateBack = onBack, collapseProgress = 1f,
        topBarBlurProgressProvider = edge) { padding ->
        // Keep the actual child viewport bounded; don't add another scroller around it.
        Box(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) { content() }
    }
}

// Glasmio Catalog at c0c1950: the header and stable, equal-height rows share one scroll owner.
@Composable private fun PortHome(open: (String) -> Unit) {
    val scroll = rememberLazyListState()
    val colors = LocalGlassColors.current
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxSize().testTag("component-catalog")) {
        val columns = when {
            maxWidth < 360.dp || fontScale > 1.3f -> 1
            maxWidth >= 720.dp -> 3
            else -> 2
        }
        val rows = remember(columns) { portCatalogEntries.drop(1).chunked(columns) }
        GlasmioPinnedListPage(
            title = "Glasmio", modifier = Modifier.portObservedScroll(scroll),
            listState = scroll, verticalArrangement = Arrangement.spacedBy(IosCardGroupSpacing),
        ) {
            item(key = "catalog-intro") {
                Text("A little depth. A lighter touch.", style = IosTypography.subheadline,
                    color = colors.secondaryContent, modifier = Modifier.padding(horizontal = 4.dp))
            }
            item(key = "catalog-materials") { PortHomeMaterials(open) }
            item(key = "catalog-heading") {
                Text("Explore components", style = IosTypography.headline,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp))
            }
            items(rows, key = { it.first().route }, contentType = { "catalog-row" }) { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { entry ->
                        GlasmioCard(Modifier.weight(1f).fillMaxHeight().heightIn(min = 124.dp)
                            .testTag("catalog-${entry.route}"), onClick = { open(entry.route) }) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                SfIcon(entry.icon, null, size = 25.dp, tint = colors.accent)
                                Spacer(Modifier.height(7.dp))
                                Text(entry.title, style = IosTypography.headline)
                                Text(entry.subtitle, style = IosTypography.caption1, color = colors.secondaryContent)
                            }
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable private fun PortHomeMaterials(open: (String) -> Unit) {
    val colors = LocalGlassColors.current
    val fontScale = LocalDensity.current.fontScale
    GlassBackdropHost(
        Modifier.fillMaxWidth().height(172.dp * fontScale.coerceAtLeast(1f))
            .clip(ContinuousRoundedRectangle(28.dp)).testTag("catalog-materials-preview"),
        sampledContent = {
            // Desktop fallback, not Apple's licensed original wallpaper.
            Canvas(Modifier.fillMaxSize()) {
                val palette = if (colors.isDark) listOf(Color(0xff202448), Color(0xff593767), Color(0xff3b6684))
                    else listOf(Color(0xff99cbf1), Color(0xffc893dc), Color(0xffedb2cc))
                drawRect(Brush.linearGradient(palette, Offset.Zero, Offset(size.width, size.height)))
            }
        },
        overlayContent = {
            GlasmioCard(Modifier.align(Alignment.Center).padding(18.dp).fillMaxWidth(), onClick = { open("Materials") }) {
                Row(Modifier.fillMaxWidth().padding(22.dp), horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Materials", style = IosTypography.title2)
                        Text("Light, depth, and refraction", style = IosTypography.subheadline)
                    }
                    SfIcon("chevron.right", null, size = 20.dp)
                }
            }
        },
    )
}

@Composable private fun ColumnScope.PortAdaptiveSidebarBody(
    tabs: List<GlasmioTabItem<String>>, selected: String, currentRoute: String,
    term: TextFieldValue, onTerm: (TextFieldValue) -> Unit, expanded: Boolean, onExpanded: (Boolean) -> Unit,
    scroll: ScrollState, interactive: Boolean, searchModifier: Modifier, onSearchFieldPosition: (Rect) -> Unit,
    onSearch: () -> Unit, onTab: (String) -> Unit, onSearchRowPosition: (Rect) -> Unit,
    onComponent: (String) -> Unit,
) {
    val colors = LocalGlassColors.current
    val normalized = term.text.trim()
    val visibleTabs = tabs.filter { it.label.contains(normalized, ignoreCase = true) }
    val matches = portSidebarCatalogRoutes.mapNotNull { route -> portCatalogEntries.firstOrNull { it.route == route } }
        .filter { portSidebarMatches(normalized, it.route, it.title, it.subtitle) }
    GlasmioSidebarSearchField(term, onTerm, onSearch = onSearch.takeIf { interactive },
        placeholder = "Search Components", inputModifier = searchModifier, enabled = interactive, onBounds = onSearchFieldPosition)
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll, enabled = interactive)) {
        visibleTabs.forEach { tab ->
            key(tab.key) {
                GlasmioSidebarRow(title = tab.label, selected = tab.key == selected,
                    onClick = if (interactive) ({ onTab(tab.key) }) else null,
                    modifier = if (tab.key == "Search") Modifier.onGloballyPositioned {
                        if (interactive) onSearchRowPosition(it.boundsInWindow())
                    } else Modifier,
                    leading = { SfIcon(tab.symbol, null, size = 20.dp, tint = colors.accent) })
            }
        }
        if (matches.isNotEmpty() || normalized.isEmpty()) {
            GlasmioSidebarSectionHeader("Components", expanded, onExpanded.takeIf { interactive }, showsDisclosure = true)
            if (expanded) matches.forEach { entry ->
                key(entry.route) {
                    GlasmioSidebarRow(title = entry.route, selected = currentRoute == entry.route,
                        onClick = if (interactive) ({ onComponent(entry.route) }) else null,
                        leading = { SfIcon(SfSymbol.Layers, null, size = 20.dp, tint = colors.accent) })
                }
            }
        }
        if (visibleTabs.isEmpty() && matches.isEmpty()) {
            Text("No matching components", Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                color = colors.secondaryContent, style = IosTypography.subheadline)
        }
    }
}

// The Home card opens a browsing page, not a second search editor. The
// floating navigation search keeps its own opener, draft and results state.
@Composable private fun PortSearch(open: (String) -> Unit) {
    PortSearchRows(remember { portCatalogEntries.filterNot { it.route == "Search" } }, open)
}

@Composable private fun PortSearchResults(query: String, open: (String) -> Unit) {
    val matches = remember(query) {
        portCatalogEntries.filter { it.route != "Search" &&
            portSidebarMatches(query, it.route, it.title, it.subtitle) }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("catalog-search-results"),
        contentPadding = PaddingValues(horizontal = IosPageHorizontalPadding, vertical = 14.dp),
        flingBehavior = rememberGlasmioFlingBehavior(),
    ) {
        if (matches.isEmpty()) {
            item(key = "no-matching-components") {
                val colors = LocalGlassColors.current
                Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 56.dp)
                    .testTag("catalog-search-no-results"), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SfIcon(SfSymbol.Search, null, size = 30.dp, tint = colors.tertiaryContent)
                    Text("No Results", style = IosTypography.title2.copy(textDirection = TextDirection.Content),
                        textAlign = TextAlign.Center)
                    Text("Try sliders, menus, or type.",
                        style = IosTypography.subheadline.copy(textDirection = TextDirection.Content),
                        color = colors.secondaryContent, textAlign = TextAlign.Center)
                }
            }
        } else item(key = "matching-components") {
            PortSearchRows(matches, open)
        }
    }
}

@Composable private fun PortSearchRows(matches: List<PortCatalogEntry>, open: (String) -> Unit) {
    GlasmioGroupedList {
        matches.forEachIndexed { index, entry ->
            GlasmioListRow(entry.title, subtitle = entry.subtitle, systemName = entry.icon,
                showTopSeparator = index > 0, onClick = { open(entry.route) })
        }
    }
}

// Keep literal version identifiers in source order even inside an RTL row.
private fun aboutMetadataToken(value: String): String = "\u2066$value\u2069"

@Composable private fun PortAbout() {
    val uri = LocalUriHandler.current
    GlasmioGroupedList {
        GlasmioListRow("WinGlass", detail = CatalogBuildInfo.version?.let(::aboutMetadataToken) ?: "Unavailable", showTopSeparator = false)
        GlasmioListRow("Glasmio reference", subtitle = aboutMetadataToken(GlasmioReferenceRevision), detail = aboutMetadataToken(GlasmioReferenceVersion))
        GlasmioListRow("Apache License 2.0", onClick = { uri.openUri("https://www.apache.org/licenses/LICENSE-2.0") })
        GlasmioListRow("GitHub", onClick = { uri.openUri("https://github.com/NEORUAA/Glasmio") })
    }
}

// Desktop adaptation of the pinned DemoSettings grouped catalogue.
@Composable private fun PortSettings(p: PortDemoPrefs, update: (PortDemoPrefs) -> Unit, open: (String) -> Unit) {
    val list = rememberLazyListState()
    GlasmioPinnedListPage("Settings", modifier = Modifier.portObservedScroll(list), listState = list,
        verticalArrangement = Arrangement.spacedBy(IosCardGroupSpacing)) {
        item(key = "settings-appearance") {
            PortSettingsGroup("Appearance") {
                PortSettingsSwitch("Dark Appearance", p.dark, { update(p.copy(dark = it)) }, first = true)
                GlasmioListRow(
                    "Liquid Glass",
                    modifier = Modifier.testTag("settings-liquid-glass"),
                    detail = liquidDiffusionLabel(p.diffusion),
                    onClick = { open("Liquid Glass") },
                )
                PortSettingsSwitch("Reduce Transparency", p.reduced, { update(p.copy(reduced = it)) })
                // Ordinary Compose windows still present SDR. Preserve the opt-in
                // precision preference, but don't represent it as monitor HDR.
                PortSettingsSwitch(
                    "Extended Precision", p.hdr && !p.reduced, { update(p.copy(hdr = it)) },
                    modifier = Modifier.testTag("settings-extended-precision"),
                    description = "16-bit glass buffers. Display output stays SDR.",
                    enabled = !p.reduced,
                )
            }
        }
        item(key = "settings-layout") {
            PortSettingsGroup("Layout") {
                PortSettingsSwitch("Right to Left", p.rtl, { update(p.copy(rtl = it)) }, first = true)
                PortSettingsSwitch("Separate Navigation Item", p.separateNavigationItem,
                    { update(p.copy(separateNavigationItem = it)) })
                PortSettingsSwitch("Always Expand Navigation Bar", p.alwaysExpandNavigationBar,
                    { update(p.copy(alwaysExpandNavigationBar = it)) })
            }
        }
        item(key = "settings-diagnostics") {
            PortSettingsGroup("Diagnostics") {
                PortSettingsSwitch("Draw Metrics", p.fps, { update(p.copy(fps = it)) },
                    modifier = Modifier.testTag("settings-draw-metrics"),
                    description = "App drawing activity, not display FPS.", first = true)
            }
        }
    }
}

@Composable private fun PortSettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        GlasmioPreferenceGroupTitle(title)
        GlasmioGroupedList(content = content)
    }
}

@Composable private fun PortSettingsSwitch(
    label: String, checked: Boolean, change: (Boolean) -> Unit, modifier: Modifier = Modifier,
    description: String? = null, first: Boolean = false, enabled: Boolean = true,
) {
    GlasmioSwitchPreference(modifier = modifier, title = { Text(label) }, description = description,
        checked = checked, onCheckedChange = change, isEnabled = enabled,
        showTopSeparator = !first, switchContentDescription = label)
}

// Adapted from Glasmio c0c1950, copyright 2026 NEORUAA, Apache-2.0.
// TypographyDemo: keep the actual lazy list, role spacing,
// named selector, and saveable scale rather than a flat gallery snapshot.
@Composable private fun PortTypography(title: String, back: () -> Unit) {
    var size by rememberSaveable { mutableStateOf(IosDynamicTypeSize.Large) }
    val scroll = rememberLazyListState()
    val styles = rememberGlasmioTextStyles(dynamicTypeSize = size)
    GlasmioPinnedListPage(title, modifier = Modifier.portObservedScroll(scroll), listState = scroll,
        onNavigateBack = back, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item(key = "dynamic-type-size") {
            GlasmioPopUpButton(IosDynamicTypeSize.entries, size, { size = it },
                label = { it.displayName },
                // Keep keyboard focus with this selector when its popup closes,
                // never when a Search overlay or a different entry owns input.
                restoreLauncherFocus = LocalPortHeaderActionBinding.current?.active != false,
                modifier = Modifier.padding(horizontal = 4.dp).semantics {
                    contentDescription = "Dynamic Type size"
                })
        }
        items(IosTextStyle.entries, key = { it.name }) { role ->
            Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                role.variants.forEach { variant -> Text(role.displayName, style = styles[role, variant]) }
            }
        }
    }
}

@Composable private fun PortSheets() {
    var sheet by rememberSaveable { mutableStateOf(false) }
    var actionSheet by rememberSaveable { mutableStateOf(false) }
    val pageActive = LocalPortHeaderActionBinding.current?.active != false
    val currentPageActive by rememberUpdatedState(pageActive)
    val sheetLauncher = remember { FocusRequester() }
    val actionsLauncher = remember { FocusRequester() }
    val launcherScope = rememberCoroutineScope()
    var focusSession by remember { mutableStateOf<SheetLauncherFocusSession?>(null) }
    LaunchedEffect(pageActive) {
        if (!pageActive) focusSession = null
    }
    fun launch(kind: SheetLauncherKind) {
        if (sheet || actionSheet || !currentPageActive) return
        focusSession = SheetLauncherFocusSession(kind)
        when (kind) {
            SheetLauncherKind.Sheet -> sheet = true
            SheetLauncherKind.Actions -> actionSheet = true
        }
    }
    val restoreLauncher: (SheetLauncherFocusSession) -> Unit = { closing ->
        launcherScope.launch {
            // The desktop uses a shared focus tree, unlike Android's separate dialog.
            // The unmount observer runs after the sheet has reached Hidden.
            androidx.compose.runtime.withFrameNanos { }
            if (focusSession === closing && currentPageActive && !sheet && !actionSheet) {
                focusSession = null
                when (closing.kind) {
                    SheetLauncherKind.Sheet -> sheetLauncher.requestFocus()
                    SheetLauncherKind.Actions -> actionsLauncher.requestFocus()
                }
            }
        }
    }
    var checked by rememberSaveable { mutableStateOf(true) }
    var sheetText by rememberSaveable { mutableStateOf("") }
    val sheetListState = rememberLazyListState()
    val sheetEdgeProgress = rememberGlasmioHeaderScrollEdgeState(sheetListState)
    GlasmioGroupedList {
        GlasmioListRow("Sheet", modifier = Modifier.focusRequester(sheetLauncher),
            showTopSeparator = false, onClick = { launch(SheetLauncherKind.Sheet) })
        GlasmioListRow("Action Sheet", modifier = Modifier.focusRequester(actionsLauncher),
            onClick = { launch(SheetLauncherKind.Actions) })
    }
    GlasmioSheetScrollSource(sheetListState) {
        GlasmioBottomSheet(
            visible = sheet,
            title = "Sheet",
            skipPartiallyExpanded = false,
            onDismissRequest = { sheet = false },
            topBarBlurProgress = sheetEdgeProgress.value,
            topBar = {
                GlasmioSheetTopToolbar("Sheet", actions = {
                    GlasmioSheetToolbarButton(onClick = { sheet = false }) { SfIcon("xmark", "Close") }
                })
            },
        ) {
            RestoreSheetLauncherOnUnmount(focusSession?.takeIf { it.kind == SheetLauncherKind.Sheet }, restoreLauncher)
            val sheetPadding = LocalGlasmioSheetContentPadding.current
            val doneHeight = GlasmioButtonDefaults.LargeHeight
            val footerPadding = 16.dp
            val bottomInset = sheetPadding.calculateBottomPadding()
            Box(Modifier.fillMaxWidth().weight(1f)) {
                GlasmioSheetCardList(
                    Modifier.fillMaxSize(),
                    state = sheetListState,
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        top = sheetPadding.calculateTopPadding() + 8.dp,
                        end = 16.dp,
                        bottom = bottomInset + doneHeight + footerPadding * 2,
                    ),
                ) {
                    item {
                        GlasmioGroupedList {
                            GlasmioTextField(
                                value = sheetText,
                                onValueChange = { sheetText = it },
                                placeholder = "Enter text",
                            )
                        }
                    }
                    item {
                        GlasmioGroupedList {
                            GlasmioSwitchPreference(
                                title = { GlasmioListRowText("Notifications", modifier = Modifier.fillMaxWidth()) },
                                checked = checked,
                                onCheckedChange = { checked = it },
                                showTopSeparator = false,
                            )
                            GlasmioListRow("Privacy", systemName = "lock", onClick = {})
                            GlasmioListRow("Appearance", systemName = "circle.lefthalf.filled", onClick = {})
                        }
                    }
                    item {
                        GlasmioGroupedList {
                            repeat(20) { index ->
                                GlasmioListRow("Item ${index + 1}", subtitle = if (index % 5 == 0) "Subtitle" else null,
                                    showTopSeparator = index > 0, onClick = {})
                            }
                        }
                    }
                }
                GlasmioButton(
                    onClick = { sheet = false },
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .padding(bottom = bottomInset + footerPadding)
                        .padding(horizontal = footerPadding)
                        .fillMaxWidth(),
                    emphasis = GlassEmphasis.Prominent,
                    size = GlasmioButtonSize.Large,
                ) {
                    Text("Done")
                }
            }
        }
    }
    GlasmioBottomSheet(visible = actionSheet, fitContent = true, title = "Actions", showDefaultTitle = false, onDismissRequest = { actionSheet = false }) {
        RestoreSheetLauncherOnUnmount(focusSession?.takeIf { it.kind == SheetLauncherKind.Actions }, restoreLauncher)
        GlasmioActionSheetContent("Actions", message = "Choose an action") {
            GlasmioListRow("Share", systemName = "square.and.arrow.up", showTopSeparator = false, onClick = { actionSheet = false })
            GlasmioListRow("Duplicate", systemName = "plus.square.on.square", onClick = { actionSheet = false })
            GlasmioListRow("Cancel", onClick = { actionSheet = false })
        }
    }
}

private enum class SheetLauncherKind { Sheet, Actions }

// Identity distinguishes an earlier outgoing sheet from any replacement or reopen.
private class SheetLauncherFocusSession(val kind: SheetLauncherKind)

@Composable
private fun RestoreSheetLauncherOnUnmount(
    session: SheetLauncherFocusSession?,
    restore: (SheetLauncherFocusSession) -> Unit,
) {
    if (session == null) return
    val onUnmount by rememberUpdatedState(restore)
    DisposableEffect(session) {
        onDispose { onUnmount(session) }
    }
}
