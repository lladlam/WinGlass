package io.github.lladlam.winglass.scaffold

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipPath
import io.github.lladlam.winglass.drawDesktopButtonGlow
import io.github.lladlam.winglass.standaloneToolbarPress
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import io.github.lladlam.winglass.ui.GlasmioIconButton
import io.github.lladlam.winglass.ui.GlasmioMenu
import io.github.lladlam.winglass.ui.GlasmioMenuItem
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.GlassColors
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.IosPageHorizontalPadding
import io.github.lladlam.winglass.DesktopButtonMotion
import io.github.lladlam.winglass.DesktopButtonPressOwner
import io.github.lladlam.winglass.desktopButtonSpring
import io.github.lladlam.winglass.desktopButtonTransform
import io.github.lladlam.winglass.core.LocalGlassAppearance
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.glass.ConvexCapsule
import io.github.lladlam.winglass.glass.GlasmioBackdropHost
import io.github.lladlam.winglass.glass.GlasmioMenuAnchorState
import io.github.lladlam.winglass.glass.GlassSurface
import io.github.lladlam.winglass.glass.glasmioMenuAnchor
import io.github.lladlam.winglass.glass.glasmioHeaderMenuAnchor
import io.github.lladlam.winglass.retainExternalMenuAnchorForeground
import io.github.lladlam.winglass.ui.GlasmioSearchBar
import io.github.lladlam.winglass.ui.GlasmioToolbarActionGroup
import io.github.lladlam.winglass.ui.GlasmioTopBarStyle

/** Navigation adapters publish play time separately from gesture progress. */
interface GlasmioHeaderMotion { val frame: State<GlasmioNavigationFrame> }

enum class GlasmioNavigationOperation { Push, Pop, Tab }
enum class GlasmioNavigationPhase { Idle, Tracking, Settling, Canceling }

data class GlasmioNavigationFrame(
    val transitionId: Long,
    val fromEntryKey: Any,
    val toEntryKey: Any,
    val operation: GlasmioNavigationOperation = GlasmioNavigationOperation.Push,
    val phase: GlasmioNavigationPhase = GlasmioNavigationPhase.Idle,
    val playTimeNanos: Long = 0L,
    val gestureProgress: Float = 0f,
    val gestureVelocity: Float = 0f,
)

class GlasmioHeaderScrollState(
    val collapseProgress: () -> Float,
    val scrollEdgeProgress: () -> Float = { 0f },
)

data class GlasmioHeaderSpec(
    val title: String,
    val subtitle: String? = null,
    val style: GlasmioTopBarStyle = GlasmioTopBarStyle.Default,
    val leading: List<GlasmioHeaderGroup> = emptyList(),
    val trailing: List<GlasmioHeaderGroup> = emptyList(),
    val scrollState: GlasmioHeaderScrollState? = null,
    val colors: GlassColors? = null,
)

enum class GlasmioToolbarActionStyle { Merged, Separated }

data class GlasmioHeaderGroup(
    val key: Any,
    val actions: List<GlasmioHeaderAction>,
    val style: GlasmioToolbarActionStyle = GlasmioToolbarActionStyle.Merged,
    val search: GlasmioHeaderSearchState? = null,
) {
    init { require(actions.map { it.key }.distinct().size == actions.size) { "Duplicate header action keys" } }
}

data class GlasmioHeaderAction(
    val key: Any,
    val visualKey: Any,
    val contentDescription: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val menuAnchor: GlasmioMenuAnchorState? = null,
    val overflowSystemName: String? = null,
    val onLongClick: (() -> Unit)? = null,
    val content: @Composable () -> Unit,
)

val LocalGlasmioSidebarInsets = staticCompositionLocalOf { WindowInsets(0, 0, 0, 0) }
private val LocalHeaderResolver = staticCompositionLocalOf<(@Composable (Any) -> GlasmioHeaderSpec)?> { null }

@Composable
fun GlasmioPageTitle(entryKey: Any, modifier: Modifier = Modifier) {
    val spec = LocalHeaderResolver.current?.invoke(entryKey) ?: return
    Text(spec.title, modifier, style = IosTypography.largeTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
fun GlasmioNavigationScaffold(
    motion: GlasmioHeaderMotion,
    header: @Composable (Any) -> GlasmioHeaderSpec,
    modifier: Modifier = Modifier,
    bottomBar: @Composable BoxScope.() -> Unit = {},
    topBar: (@Composable (availableWidth: Dp) -> Unit)? = null,
    topBarPreferredWidth: Dp? = null,
    content: @Composable BoxScope.(PaddingValues) -> Unit,
) {
    val parentColors = LocalGlassColors.current
    val headerInsets = WindowInsets.glasmioPageHeaderInsets
    val headerTop = headerInsets.asPaddingValues().calculateTopPadding()
    val padding = remember(headerTop) { PaddingValues(start = 16.dp, top = headerTop + 72.dp, end = 16.dp) }
    GlasmioBackdropHost(
        modifier.fillMaxSize().windowInsetsPadding(LocalGlasmioSidebarInsets.current),
        sampledContent = {
            Box(Modifier.fillMaxSize().background(parentColors.groupedBackground)) {
                CompositionLocalProvider(LocalHeaderResolver provides header) { content(padding) }
            }
        },
        overlayContent = {
            val frame by motion.frame
            val source = key(frame.fromEntryKey) { header(frame.fromEntryKey) }
            val target = if (frame.toEntryKey == frame.fromEntryKey) source else key(frame.toEntryKey) { header(frame.toEntryKey) }
            val progress = rememberHeaderProgress(frame)
            val sourceInteractive = frame.phase == GlasmioNavigationPhase.Tracking || frame.phase == GlasmioNavigationPhase.Canceling
            val owner = if (sourceInteractive) source else target
            val colors = owner.colors ?: parentColors
            CompositionLocalProvider(LocalGlassColors provides colors) {
                val edge = (owner.scrollState?.scrollEdgeProgress?.invoke() ?: 0f).coerceIn(0f, 1f)
                if (edge > 0f) {
                    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(headerTop + 76.dp)
                        .background(Brush.verticalGradient(listOf(colors.groupedBackground.copy(alpha = edge * .8f), Color.Transparent))))
                }
                HeaderLayout(
                    source, target, progress, sourceInteractive, topBar, topBarPreferredWidth,
                    Modifier.align(Alignment.TopCenter).padding(top = headerTop + 6.dp).fillMaxWidth(),
                )
            }
            bottomBar()
        },
    )
}

/**
 * One stationary toolbar plane for applications with custom, independently anchored controls.
 * [interactiveEntry] is an additional ownership guard for the interval between the back-stack
 * update and the navigation effect publishing its next motion frame.
 *
 * Inactive endpoints may render visual controls, but must not mount focus targets or menu anchors.
 */
@Composable
fun GlasmioPinnedNavigationHeader(
    motion: GlasmioHeaderMotion,
    interactiveEntry: Any?,
    modifier: Modifier = Modifier,
    chrome: @Composable (entryKey: Any, interactive: Boolean) -> Unit,
) {
    val topInsets = WindowInsets.glasmioPageHeaderInsets
    val frame by motion.frame
    val progress = rememberHeaderProgress(frame)
    val endpoints = pinnedHeaderEndpoints(frame, progress, interactiveEntry)
    Box(modifier.fillMaxWidth().windowInsetsPadding(topInsets)) {
        for (endpoint in endpoints) key(endpoint.key) {
            Box(
                Modifier.fillMaxWidth().graphicsLayer { alpha = endpoint.alpha }
                    .then(if (endpoint.interactive) Modifier else Modifier.clearAndSetSemantics { hideFromAccessibility() }),
            ) { chrome(endpoint.key, endpoint.interactive) }
        }
    }
}

/** Visual identity joins a stationary group across pages without adopting an old event callback. */
data class GlasmioPinnedToolbarGroup(
    val key: Any,
    val visualKey: Any,
    val onMeasured: (Int) -> Unit = {},
    val content: @Composable RowScope.(interactive: Boolean) -> Unit,
)

data class GlasmioPinnedToolbarGroups(
    val leading: GlasmioPinnedToolbarGroup? = null,
    val trailing: GlasmioPinnedToolbarGroup? = null,
)

internal data class PinnedToolbarLayer(
    val presence: Float, val belongsToSource: Boolean, val belongsToTarget: Boolean, val interactive: Boolean,
)

internal fun pinnedToolbarLayers(
    hasSource: Boolean,
    hasTarget: Boolean,
    shared: Boolean,
    fromOwnsInput: Boolean,
    ownerMatches: Boolean,
    progress: Float,
): List<PinnedToolbarLayer> {
    val p = progress.coerceIn(0f, 1f)
    if (shared && hasSource && hasTarget)
        return listOf(PinnedToolbarLayer(1f, true, true, ownerMatches))
    return buildList {
        val sourceInteractive = fromOwnsInput && ownerMatches
        val targetInteractive = !fromOwnsInput && ownerMatches
        if (hasSource && (p < 1f || sourceInteractive))
            add(PinnedToolbarLayer(1f - p, true, false, sourceInteractive))
        if (hasTarget && (p > 0f || targetInteractive))
            add(PinnedToolbarLayer(p, false, true, targetInteractive))
    }
}

/**
 * Layout for the stationary leading/trailing groups. A matching action surface is mounted once
 * and remains opaque. Different groups keep separate live bounds, follow navigation presence
 * and become inert before their page can be detached.
 */
@Composable
fun GlasmioKeyedPinnedNavigationHeader(
    motion: GlasmioHeaderMotion,
    interactiveEntry: Any?,
    modifier: Modifier = Modifier,
    groups: @Composable (entryKey: Any, interactive: Boolean) -> GlasmioPinnedToolbarGroups,
) {
    val frame by motion.frame
    val fromOwnsInput = frame.phase == GlasmioNavigationPhase.Tracking ||
        frame.phase == GlasmioNavigationPhase.Canceling
    val ownerMatches = interactiveEntry != null &&
        interactiveEntry == (if (fromOwnsInput) frame.fromEntryKey else frame.toEntryKey)
    val sameEntry = frame.fromEntryKey == frame.toEntryKey
    val source = key(frame.fromEntryKey) { groups(frame.fromEntryKey, (sameEntry || fromOwnsInput) && ownerMatches) }
    val target = if (frame.fromEntryKey == frame.toEntryKey) source
        else key(frame.toEntryKey) { groups(frame.toEntryKey, !fromOwnsInput && ownerMatches) }
    val progress = rememberHeaderProgress(frame)
    Box(modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.glasmioPageHeaderInsets)
        .height(54.dp).padding(horizontal = IosPageHorizontalPadding)) {
        Box(Modifier.align(Alignment.CenterStart)) {
            PinnedToolbarSide(source.leading, target.leading, fromOwnsInput, ownerMatches, progress, true)
        }
        Box(Modifier.align(Alignment.CenterEnd)) {
            PinnedToolbarSide(source.trailing, target.trailing, fromOwnsInput, ownerMatches, progress, false)
        }
    }
}

@Composable
private fun PinnedToolbarSide(
    source: GlasmioPinnedToolbarGroup?, target: GlasmioPinnedToolbarGroup?,
    fromOwnsInput: Boolean, ownerMatches: Boolean, progress: Float, leading: Boolean,
) {
    val shared = source != null && target != null && source.key == target.key && source.visualKey == target.visualKey
    val layers = pinnedToolbarLayers(source != null, target != null, shared, fromOwnsInput, ownerMatches, progress)
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val scaleMotion = remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        scaleMotion.value = coroutineContext[androidx.compose.ui.MotionDurationScale]?.scaleFactor != 0f
    }
    // Align each endpoint inside the overlap box, not to the maximum-width old endpoint.
    Box(contentAlignment = if (leading) Alignment.CenterStart else Alignment.CenterEnd) {
        for (layer in layers) {
            val group = (if (layer.belongsToSource && (!layer.belongsToTarget || fromOwnsInput)) source else target) ?: continue
            key(group.key, group.visualKey) {
                var measured by remember { mutableIntStateOf(-1) }
                val sourceReporter = source?.onMeasured.takeIf { layer.belongsToSource }
                val targetReporter = target?.onMeasured.takeIf { layer.belongsToTarget }
                // Read in composition: a SideEffect-only state read does not subscribe
                // to a later size change, leaving the tab slot stuck at the old width.
                val publishedWidth = measured
                if (publishedWidth >= 0) SideEffect {
                    sourceReporter?.invoke(publishedWidth)
                    if (targetReporter !== sourceReporter) targetReporter?.invoke(publishedWidth)
                }
                GlasmioToolbarActionGroup(
                    Modifier.onSizeChanged { measured = it.width }
                        .graphicsLayer {
                            alpha = layer.presence
                            val scale = if (scaleMotion.value) 1.2f - .2f * layer.presence else 1f
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                                if (leading xor rtl) 0f else 1f, .5f,
                            )
                        }
                        .then(if (layer.interactive) Modifier else Modifier.clearAndSetSemantics { hideFromAccessibility() }),
                ) { group.content(this, layer.interactive) }
            }
        }
    }
}

internal data class PinnedHeaderEndpoint(val key: Any, val alpha: Float, val interactive: Boolean)

internal fun pinnedHeaderEndpoints(
    frame: GlasmioNavigationFrame,
    progress: Float,
    interactiveEntry: Any?,
): List<PinnedHeaderEndpoint> {
    val from = frame.fromEntryKey
    val to = frame.toEntryKey
    val fromOwnsInput = frame.phase == GlasmioNavigationPhase.Tracking ||
        frame.phase == GlasmioNavigationPhase.Canceling
    val owner = (if (fromOwnsInput) from else to).takeIf { it == interactiveEntry }
    if (frame.phase == GlasmioNavigationPhase.Idle || from == to)
        return listOf(PinnedHeaderEndpoint(to, 1f, to == owner))
    val p = progress.coerceIn(0f, 1f)
    return listOf(
        PinnedHeaderEndpoint(from, 1f - p, from == owner),
        PinnedHeaderEndpoint(to, p, to == owner),
    ).filter { it.alpha > 0f || it.interactive }
}

@Composable
private fun rememberHeaderProgress(frame: GlasmioNavigationFrame): Float {
    val motion = remember(frame.transitionId) {
        Animatable(if (frame.phase == GlasmioNavigationPhase.Idle || frame.fromEntryKey == frame.toEntryKey) 1f
            else frame.gestureProgress.coerceIn(0f, 1f))
    }
    LaunchedEffect(frame.phase, if (frame.phase == GlasmioNavigationPhase.Tracking) frame.gestureProgress else Unit) {
        val spring = spring<Float>(dampingRatio = .78f, stiffness = 228f)
        when (frame.phase) {
            GlasmioNavigationPhase.Idle -> motion.snapTo(1f)
            GlasmioNavigationPhase.Tracking -> motion.snapTo(frame.gestureProgress.coerceIn(0f, 1f))
            GlasmioNavigationPhase.Settling -> motion.animateTo(1f, spring, frame.gestureVelocity.takeIf(Float::isFinite)?.coerceIn(-8f, 8f) ?: 0f)
            GlasmioNavigationPhase.Canceling -> motion.animateTo(0f, spring, frame.gestureVelocity.takeIf(Float::isFinite)?.coerceIn(-8f, 8f) ?: 0f)
        }
    }
    return when (frame.phase) {
        GlasmioNavigationPhase.Idle -> 1f
        GlasmioNavigationPhase.Tracking -> frame.gestureProgress.coerceIn(0f, 1f)
        else -> motion.value.coerceIn(0f, 1f)
    }
}

internal data class HeaderCenterPlacement(val start: Float, val width: Float)

/** Leave space for the larger endpoint on each side, but only displace the center when necessary. */
internal fun headerCenterPlacement(viewport: Float, leading: Float, trailing: Float, preferred: Float?): HeaderCenterPlacement {
    val available = (viewport - leading - trailing).coerceAtLeast(0f)
    val symmetric = (viewport - 2 * maxOf(leading, trailing)).coerceAtLeast(0f)
    val width = (preferred ?: symmetric).coerceIn(0f, available)
    val start = ((viewport - width) / 2f).coerceIn(leading, (viewport - trailing - width).coerceAtLeast(leading))
    return HeaderCenterPlacement(start, width)
}

@Composable
private fun HeaderLayout(
    source: GlasmioHeaderSpec,
    target: GlasmioHeaderSpec,
    progress: Float,
    sourceInteractive: Boolean,
    topBar: (@Composable (Dp) -> Unit)?,
    preferred: Dp?,
    modifier: Modifier,
) {
    val density = LocalDensity.current
    var leadingWidth by remember { mutableIntStateOf(0) }
    var trailingWidth by remember { mutableIntStateOf(0) }
    val owner = if (sourceInteractive) source else target
    BoxWithConstraints(modifier.heightIn(min = 56.dp).padding(horizontal = 12.dp)) {
        val viewport = maxWidth.value
        val measuredStart = with(density) { leadingWidth.toDp() }.value
        val measuredEnd = with(density) { trailingWidth.toDp() }.value
        val naturalStart = maxOf(naturalHeaderSide(source.leading), naturalHeaderSide(target.leading), measuredStart)
        val naturalEnd = maxOf(naturalHeaderSide(source.trailing), naturalHeaderSide(target.trailing), measuredEnd)
        val minCenter = if (topBar != null) (preferred?.value ?: 80f) else 70f
        val fold = naturalStart + naturalEnd + minCenter > viewport
        val foldStart = fold && naturalStart > 46f
        val foldEnd = fold && naturalEnd > 46f
        val left = if (foldStart) 50f else naturalStart
        val right = if (foldEnd) 50f else naturalEnd
        val placement = headerCenterPlacement(viewport, left, right, preferred?.value)
        val animatedWidth = animateDpAsState(placement.width.dp, spring(dampingRatio = .75f, stiffness = 228f), label = "HeaderCenterWidth")
        val animatedStart = animateDpAsState(placement.start.dp, spring(dampingRatio = .75f, stiffness = 228f), label = "HeaderCenterStart")
        Box(
            Modifier.align(Alignment.CenterStart).offset { IntOffset(animatedStart.value.roundToPx(), 0) }
                .width(animatedWidth.value.coerceIn(0.dp, maxWidth)),
            contentAlignment = Alignment.Center,
        ) {
            if (topBar != null) {
                if (placement.width >= 44f) topBar(animatedWidth.value)
            } else if (source.title == target.title && source.subtitle == target.subtitle && source.style == target.style) {
                HeaderTitle(owner, 1f, 0f, true)
            } else {
                HeaderTitle(source, 1f - progress, -12f * progress, sourceInteractive)
                HeaderTitle(target, progress, 12f * (1f - progress), !sourceInteractive)
            }
        }
        Box(Modifier.align(Alignment.CenterStart).onSizeChanged { leadingWidth = it.width }) {
            if (foldStart) HeaderOverflow(owner.leading)
            else HeaderEndpointGroups(source.leading, target.leading, progress, sourceInteractive)
        }
        Box(Modifier.align(Alignment.CenterEnd).onSizeChanged { trailingWidth = it.width }) {
            if (foldEnd) HeaderOverflow(owner.trailing)
            else HeaderEndpointGroups(source.trailing, target.trailing, progress, sourceInteractive)
        }
    }
}

private fun naturalHeaderSide(groups: List<GlasmioHeaderGroup>): Float =
    groups.sumOf { group ->
        if (group.search?.configuration?.value?.active == true) 245
        else group.actions.size * 40 + (if (group.style == GlasmioToolbarActionStyle.Separated) (group.actions.size - 1).coerceAtLeast(0) * 5 else 0)
    }.toFloat().let { if (it > 0f) it + 6f else 0f }

@Composable private fun HeaderTitle(spec: GlasmioHeaderSpec, opacity: Float, displacement: Float, interactive: Boolean) {
    val collapsed = (spec.scrollState?.collapseProgress?.invoke() ?: 1f).coerceIn(0f, 1f)
    Column(
        Modifier.fillMaxWidth().graphicsLayer { alpha = opacity; translationX = displacement.dp.toPx() }
            .then(if (interactive) Modifier else Modifier.clearAndSetSemantics { hideFromAccessibility() }),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(spec.title, style = if (spec.style == GlasmioTopBarStyle.LargeTitle && collapsed < .5f) IosTypography.title2 else IosTypography.headline,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        spec.subtitle?.let { Text(it, style = IosTypography.caption, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

@Composable private fun HeaderEndpointGroups(
    source: List<GlasmioHeaderGroup>, target: List<GlasmioHeaderGroup>, progress: Float, sourceInteractive: Boolean,
) {
    val sameEndpoints = source.map { it.key to it.actions.map { action -> action.key to action.visualKey } } ==
        target.map { it.key to it.actions.map { action -> action.key to action.visualKey } }
    if (sameEndpoints) {
        HeaderGroups(if (sourceInteractive) source else target)
    } else {
        if (progress < 1f || sourceInteractive) Row(Modifier.graphicsLayer { alpha = 1f - progress }
            .then(if (sourceInteractive) Modifier else Modifier.clearAndSetSemantics { hideFromAccessibility() })) {
            HeaderGroups(source, sourceInteractive)
        }
        if (progress > 0f || !sourceInteractive) Row(Modifier.graphicsLayer { alpha = progress }
            .then(if (!sourceInteractive) Modifier else Modifier.clearAndSetSemantics { hideFromAccessibility() })) {
            HeaderGroups(target, !sourceInteractive)
        }
    }
}

@Composable private fun HeaderOverflow(groups: List<GlasmioHeaderGroup>) {
    val actions = groups.flatMap { it.actions }
    var open by remember(groups.map { it.key }) { mutableStateOf(false) }
    if (actions.isNotEmpty()) {
        GlasmioMenu(
            expanded = open, onExpandedChange = { open = it }, itemCount = actions.size,
            anchor = { GlasmioIconButton("ellipsis", "More actions", { open = true }) },
        ) { backdrop, close ->
            actions.forEach { action ->
                GlasmioMenuItem(action.contentDescription, {
                    close()
                    action.onClick()
                }, systemName = action.overflowSystemName, backdrop = backdrop, enabled = action.enabled)
            }
        }
    }
}

@Composable
private fun HeaderGroups(groups: List<GlasmioHeaderGroup>, interactive: Boolean = true) {
    groups.forEach { group ->
        val search = group.search
        if (search != null && search.configuration.value.active && interactive) {
            val config = search.configuration.value
            GlasmioSearchBar(
                search.query, search::updateQuery, active = true, onActiveChange = {},
                onClose = config.onDismiss, placeholder = config.placeholder,
                closeContentDescription = config.cancelLabel, onSearch = config.onSearch,
                modifier = Modifier.size(width = 245.dp, height = 42.dp),
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(if (group.style == GlasmioToolbarActionStyle.Merged) 0.dp else 5.dp)) {
                for (action in group.actions) {
                    androidx.compose.runtime.key(action.key, action.visualKey) {
                        val longClick = action.onLongClick ?: action.menuAnchor?.let { action.onClick }
                        val enabled = interactive && action.enabled
                        val ownsMenuGesture = action.menuAnchor != null && enabled && longClick != null
                        val foregroundOwner = remember(action.menuAnchor) { Any() }
                        val scope = rememberCoroutineScope()
                        val press = remember(foregroundOwner, scope) { DesktopButtonMotion(scope) }
                        val refracts = LocalGlassAppearance.current.usesRefraction
                        val dark = LocalGlassColors.current.isDark
                        val density = LocalDensity.current
                        val trace = remember { java.lang.Boolean.getBoolean("winglass.qa.traceExternalForeground") }
                        LaunchedEffect(refracts, ownsMenuGesture) {
                            if (!refracts || !ownsMenuGesture) press.cancel()
                        }
                        val target = action.menuAnchor?.takeIf { enabled }?.let { anchor ->
                            if (ownsMenuGesture && longClick != null)
                                Modifier.glasmioHeaderMenuAnchor(anchor, foregroundOwner, longClick) { point ->
                                    if (point == null) press.up(DesktopButtonPressOwner.Pointer,
                                        desktopButtonSpring(false, false, 40f))
                                    else if (refracts) press.down(DesktopButtonPressOwner.Pointer, point,
                                        desktopButtonSpring(true, false, 40f))
                                }
                            else Modifier.glasmioMenuAnchor(anchor)
                        } ?: Modifier
                        Box(
                            target.size(40.dp).drawWithContent {
                                if (ownsMenuGesture && refracts && press.glowProgress > .001f &&
                                    action.menuAnchor?.foregroundPortalFor(foregroundOwner)?.paintsOwner(foregroundOwner) != true
                                ) {
                                    val shape = Path().apply { addOval(androidx.compose.ui.geometry.Rect(
                                        androidx.compose.ui.geometry.Offset.Zero, size)) }
                                    clipPath(shape) {
                                        drawDesktopButtonGlow(press.position, press.glowProgress, press.dissipationProgress, dark, null)
                                    }
                                    if (trace) println("EXTERNAL_SOURCE_PRESS ${press.glowProgress} ${press.position.x} ${press.position.y}")
                                }
                                drawContent()
                            }.semantics {
                                contentDescription = action.contentDescription
                                if (ownsMenuGesture && longClick != null) onLongClick(action = { longClick(); true })
                            }.combinedClickable(
                                enabled = enabled, role = Role.Button,
                                onClick = action.onClick, onLongClick = if (ownsMenuGesture) null else longClick,
                            ),
                            contentAlignment = Alignment.Center,
                        ) {
                            val anchor = action.menuAnchor
                            if (ownsMenuGesture && anchor != null) {
                                Box(Modifier.graphicsLayer {
                                    val side = 40.dp.toPx()
                                    val pose = desktopButtonTransform(androidx.compose.ui.geometry.Size(side, side),
                                        this.density, if (refracts) press.pressProgress else 0f,
                                        androidx.compose.ui.geometry.Offset.Zero, false)
                                    scaleX = pose.scaleX
                                    scaleY = pose.scaleY
                                }.retainExternalMenuAnchorForeground(anchor, foregroundOwner) {
                                    val side = with(density) { 40.dp.toPx() }
                                    if (!refracts) null else standaloneToolbarPress(
                                        androidx.compose.ui.geometry.Size(side, side), press.position, press.glowProgress,
                                        press.dissipationProgress, density.density, dark)
                                }) { action.content() }
                            } else action.content()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GlasmioPageBody(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 68.dp, bottom = 80.dp),
    content: LazyListScope.() -> Unit,
) = LazyColumn(modifier.fillMaxSize(), state = state, contentPadding = contentPadding, content = content)

@Stable
class GlasmioHeaderSearchState internal constructor(
    initialQuery: TextFieldValue,
    internal val configuration: State<HeaderSearchConfiguration>,
    private val transition: GlasmioSearchTransition,
) {
    val progress: State<Float> get() = transition.progressState
    var query by mutableStateOf(initialQuery)
        private set

    fun updateQuery(value: TextFieldValue) {
        query = value
        configuration.value.onQueryChange(value)
    }
}

internal data class HeaderSearchConfiguration(
    val active: Boolean,
    val onQueryChange: (TextFieldValue) -> Unit,
    val onSearch: (String) -> Unit,
    val onDismiss: () -> Unit,
    val placeholder: String,
    val cancelLabel: String,
    val autoFocus: Boolean,
)

@Composable
fun rememberGlasmioHeaderSearch(
    active: Boolean,
    initialQuery: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    onSearch: (String) -> Unit,
    onDismiss: () -> Unit,
    placeholder: String,
    cancelLabel: String,
    autoFocus: Boolean = true,
): GlasmioHeaderSearchState {
    val config = rememberUpdatedState(HeaderSearchConfiguration(
        active, onQueryChange, onSearch, onDismiss, placeholder, cancelLabel, autoFocus,
    ))
    val transition = rememberGlasmioSearchTransition(active)
    return remember { GlasmioHeaderSearchState(initialQuery, config, transition) }
}
