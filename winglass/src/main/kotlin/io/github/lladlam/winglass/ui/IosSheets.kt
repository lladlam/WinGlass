package io.github.lladlam.winglass.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.core.glasmioString
import io.github.lladlam.winglass.geometry.ContinuousRoundedRectangle
import io.github.lladlam.winglass.glass.ConvexCapsule
import io.github.lladlam.winglass.glass.GlassSurface
import io.github.lladlam.winglass.glass.LocalBlurBackdrop
import io.github.lladlam.winglass.glass.NavigationGlassMaterial
import io.github.lladlam.winglass.glass.render.Backdrop
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

val GlasmioModalSheetShape = ContinuousRoundedRectangle(34.dp)
val LocalGlasmioSheetContentPadding = staticCompositionLocalOf { PaddingValues(0.dp) }

@Composable
fun GlasmioModalOverlay(visible: Boolean, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    if (visible) Box(modifier.fillMaxSize().background(Color(0x3B29293A)), contentAlignment = Alignment.Center, content = content)
}

@Composable
fun GlasmioSheetSurface(
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBlurBackdrop.current,
    shape: Shape = GlasmioModalSheetShape,
    glassFraction: Float = 1f,
    content: @Composable BoxScope.() -> Unit,
) {
    val fill = LocalGlassColors.current.elevatedBackground
    GlassSurface(
        modifier, backdrop, NavigationGlassMaterial.RegularLarge, cornerRadius = 34.dp, shape = shape,
        tint = fill.copy(alpha = 1f - .51f * glassFraction.coerceIn(0f, 1f)), content = content,
    )
}

@Composable
fun GlasmioBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    skipPartiallyExpanded: Boolean = true,
    backdrop: Backdrop = LocalBlurBackdrop.current,
    contentWindowInsets: @Composable () -> WindowInsets = { WindowInsets(0, 0, 0, 0) },
    sheetState: GlasmioSheetState = rememberGlasmioSheetState(skipPartiallyExpanded),
    contentNavigationBarInsets: @Composable () -> WindowInsets = { WindowInsets(0, 0, 0, 0) },
    visible: Boolean = true,
    fitContent: Boolean = false,
    dismissOnClickOutside: Boolean = true,
    dismissOnBackPress: Boolean = true,
    title: String = "Sheet",
    topBar: (@Composable () -> Unit)? = null,
    contentBackground: (@Composable BoxScope.() -> Unit)? = null,
    edgeAttachedInCompactHeight: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dismiss by rememberUpdatedState(onDismissRequest)
    val scope = rememberCoroutineScope()
    LaunchedEffect(visible, sheetState.hasAnchors) {
        if (sheetState.hasAnchors) {
            if (visible) sheetState.show() else sheetState.hide()
        }
    }
    if (!visible && sheetState.currentValue == GlasmioSheetValue.Hidden) return
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val insets = contentWindowInsets()
    GlasmioOverlay(
        dismiss = { if (visible) dismiss() },
        pane = title,
        dismissOnEscape = dismissOnBackPress,
        dismissOnOutsideClick = dismissOnClickOutside,
        dim = Color.Black.copy(alpha = .22f * sheetState.presentationProgress.coerceIn(0f, 1f)),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (constraints.maxWidth <= 0 || constraints.maxHeight <= 0) return@BoxWithConstraints
            var fitHeight by remember { mutableIntStateOf(0) }
            val layout = IosSheetLayout.page(
                constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(),
                insets.getTop(density).toFloat(), insets.getLeft(density, direction).toFloat(),
                insets.getBottom(density).toFloat(), insets.getRight(density, direction).toFloat(),
                0f, density.density, !skipPartiallyExpanded && !fitContent, edgeAttachedInCompactHeight,
            )
            val anchors = layout.anchors(skipPartiallyExpanded || fitContent,
                if (fitContent && fitHeight > 0) fitHeight.toFloat() else null)
            SideEffect { sheetState.updateAnchors(anchors, density.density, layout.fullTop) }
            val first = anchors.medium ?: anchors.large
            val offset = if (sheetState.hasAnchors) sheetState.offset else anchors.hidden
            val frame = layout.frame(offset, first, fullHeightDetentAvailable = !fitContent)
            val panelWidth = with(density) { frame.visibleWidth.coerceAtLeast(1f).toDp() }
            val panelHeight = with(density) { frame.visibleHeight.coerceAtLeast(1f).toDp() }
            val drag = rememberDraggableState { amount -> sheetState.dragBy(amount) }
            GlasmioSheetSurface(
                modifier.offset { IntOffset(frame.visibleLeft.roundToInt(), frame.visibleTop.roundToInt()) }
                    .width(panelWidth).heightIn(max = panelHeight).blockOutsideTap(),
                backdrop,
            ) {
                contentBackground?.invoke(this)
                Column(
                    Modifier.fillMaxWidth().windowInsetsPadding(contentNavigationBarInsets())
                        .onSizeChanged { if (it.height > 0 && (fitHeight == 0 || !sheetState.isDragging)) fitHeight = it.height },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val expanded = sheetState.currentValue == GlasmioSheetValue.Large
                    val label = glasmioString(if (expanded && sheetState.hasMediumDetent) "collapse" else "expand")
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 24.dp)
                            .draggable(
                                drag, Orientation.Vertical,
                                onDragStarted = { sheetState.beginDrag() },
                                onDragStopped = { speed ->
                                    sheetState.endDrag(speed)
                                    if (sheetState.currentValue == GlasmioSheetValue.Hidden && visible) dismiss()
                                },
                            )
                            .semantics { contentDescription = label }
                            .clickable(role = Role.Button) {
                                scope.launch {
                                    if (expanded && sheetState.hasMediumDetent) sheetState.partialExpand() else sheetState.expand()
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(36.dp, 5.dp).background(LocalGlassColors.current.tertiaryContent, ConvexCapsule))
                    }
                    if (topBar != null) topBar()
                    else if (title.isNotEmpty()) Text(title, Modifier.padding(bottom = 8.dp), style = IosTypography.headline)
                    Column(Modifier.fillMaxWidth(), content = content)
                }
            }
        }
    }
}

@Composable
fun GlasmioSheetCardGroups(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

@Composable
fun GlasmioSheetCardList(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    GlasmioSheetCardGroups(modifier.verticalScroll(rememberScrollState()), content)
}

@Composable
fun GlasmioActionSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String,
    actions: List<GlasmioAlertButtonSpec>,
    modifier: Modifier = Modifier,
) {
    GlasmioBottomSheet(onDismissRequest, modifier, visible = visible, fitContent = true, title = title) {
        GlasmioActionSheetContent(actions)
    }
}

@Composable
fun GlasmioActionSheetContent(actions: List<GlasmioAlertButtonSpec>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.forEach { item ->
            GlasmioAlertButton(item.label, item.onClick, Modifier.fillMaxWidth(), item.role, item.enabled)
        }
    }
}

@Composable
fun GlasmioSheetTopToolbar(
    title: String, modifier: Modifier = Modifier,
    navigation: @Composable () -> Unit = {}, actions: @Composable () -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 46.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        navigation()
        Text(title, Modifier.weight(1f), style = IosTypography.headline)
        actions()
    }
}

@Composable
fun GlasmioSheetToolbarButton(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    GlasmioButton(onClick, modifier, size = GlasmioButtonSize.Medium) { content() }
}
