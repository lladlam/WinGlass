// Adapted from Glasmio IosToolbars.kt at c0c1950, copyright 2026 NEORUAA, Apache-2.0.
package io.github.lladlam.winglass.ui

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import io.github.lladlam.winglass.DesktopMenuGeometry
import io.github.lladlam.winglass.DesktopOptics
import io.github.lladlam.winglass.core.IosPageHorizontalPadding
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassAppearance
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.core.LocalGlassDimensions
import io.github.lladlam.winglass.drawGlass
import io.github.lladlam.winglass.glass.ConvexCapsule
import io.github.lladlam.winglass.glass.DesktopToolbarContactHost
import io.github.lladlam.winglass.glass.LiquidMenuMorphFrame
import io.github.lladlam.winglass.glass.LocalGlassBackdrop
import io.github.lladlam.winglass.glass.NavigationGlassMaterial
import io.github.lladlam.winglass.glass.navigationGlassGeometryProfile
import io.github.lladlam.winglass.glass.regularGlassDiffusionFaceFill
import io.github.lladlam.winglass.glass.regularGlassDiffusionFillWeights
import io.github.lladlam.winglass.BackdropFrame
import io.github.lladlam.winglass.LocalGlassDynamicRange
import io.github.lladlam.winglass.glass.render.PortableBackdropCapture
import io.github.lladlam.winglass.glass.render.backdrops.SearchResultsBackdrop
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.icons.SfIcon
import io.github.lladlam.winglass.scaffold.GlasmioToolbarActionStyle

/** Painter-only contrast floor for a title over unusually bright glass. */
internal val LocalDesktopToolbarTitleVeil = staticCompositionLocalOf { false }

private fun Modifier.desktopToolbarTitleVeil(textWidth: Int, alignment: TextAlign): Modifier = drawWithCache {
    val span = textWidth.toFloat().coerceAtMost(size.width)
    if (span <= 0f || size.height <= 0f) {
        onDrawBehind {}
    } else {
        val ltr = layoutDirection == LayoutDirection.Ltr
        val atLeft = alignment == TextAlign.Left || (ltr && alignment == TextAlign.Start) ||
            (!ltr && alignment == TextAlign.End)
        val atRight = alignment == TextAlign.Right || (ltr && alignment == TextAlign.End) ||
            (!ltr && alignment == TextAlign.Start)
        val cx = when {
            atLeft -> span * .5f
            atRight -> size.width - span * .5f
            else -> size.width * .5f
        }
        val center = Offset(cx, size.height * .5f)
        val rx = span * .5f + 112.dp.toPx()
        val ry = center.y + 24.dp.toPx()
        val floor = Color(0xE216181D)
        val halo = Brush.radialGradient(
            0f to floor, .72f to floor, .9f to floor.copy(alpha = .34f), 1f to Color.Transparent,
            center = center, radius = ry,
        )
        // Don't touch neighboring actions when the title has to scroll in a narrow toolbar.
        // This draws only an alpha feather behind ink, and never becomes a sampled glass layer.
        onDrawBehind {
            clipRect(left = 0f, top = center.y - minOf(ry, 28.dp.toPx()), right = size.width, bottom = center.y + ry) {
                scale(rx / ry, 1f, pivot = center) { drawCircle(halo, ry, center) }
            }
        }
    }
}

@Composable
fun GlasmioToolbarTitle(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = LocalGlassColors.current.content,
    textAlign: TextAlign = TextAlign.Center,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val measurer = rememberTextMeasurer()
        val natural = remember(text, style, measurer) {
            measurer.measure(AnnotatedString(text), style, maxLines = 1, softWrap = false).size.width
        }
        val overflowing = natural > with(LocalDensity.current) { maxWidth.toPx() } + .5f
        val fade = if (overflowing) Modifier.graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
        }.drawWithCache {
            val width = size.width.coerceAtLeast(1f)
            val edge = (minOf(14.dp.toPx(), width / 2f) / width).coerceIn(0f, .5f)
            val mask = Brush.horizontalGradient(0f to Color.Transparent, edge to Color.White,
                1f - edge to Color.White, 1f to Color.Transparent)
            onDrawWithContent { drawContent(); drawRect(mask, blendMode = BlendMode.DstIn) }
        } else Modifier
        val veil = if (LocalDesktopToolbarTitleVeil.current) Modifier.desktopToolbarTitleVeil(natural, textAlign)
            else Modifier
        Box(Modifier.fillMaxWidth().then(veil).then(fade)) {
            Text(text, Modifier.fillMaxWidth().then(
                if (overflowing) Modifier.basicMarquee(iterations = Int.MAX_VALUE,
                    repeatDelayMillis = 1800, initialDelayMillis = 650) else Modifier,
            ), color = color, style = style, textAlign = textAlign,
                maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
        }
    }
}

/** Portable action slots; preserves child focus while material/group spacing changes. */
@Composable
fun GlasmioToolbarActionGroup(
    modifier: Modifier = Modifier,
    style: GlasmioToolbarActionStyle = GlasmioToolbarActionStyle.Merged,
    separationProgress: Float? = null,
    content: @Composable RowScope.() -> Unit,
) {
    GlasmioToolbarActionHost(modifier, style, separationProgress) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

@Composable
fun GlasmioToolbarActionHost(
    modifier: Modifier = Modifier,
    style: GlasmioToolbarActionStyle = GlasmioToolbarActionStyle.Merged,
    separationProgress: Float? = null,
    content: @Composable () -> Unit,
) {
    val target = if (style == GlasmioToolbarActionStyle.Separated) 1f else 0f
    val progress by animateFloatAsState(target, spring(dampingRatio = .75f, stiffness = 228.125102f),
        visibilityThreshold = .0005f, label = "ToolbarActionSeparation")
    DesktopToolbarContactHost(modifier, LocalGlassBackdrop.current,
        separation = { separationProgress ?: progress }, content = content)
}

/** Measured action-group width in the current toolbar's physical pixels. */
val LocalGlasmioToolbarMeasureSide = staticCompositionLocalOf<((leading: Boolean, width: Int) -> Unit)?> { null }

@Composable
fun GlasmioSceneToolbarTitle(
    title: String,
    subtitle: String?,
    collapse: () -> Float,
    leadingWidth: Int,
    trailingWidth: Int,
    modifier: Modifier = Modifier,
) {
    val colors = LocalGlassColors.current
    val density = LocalDensity.current
    val leading = with(density) { leadingWidth.toDp() } + if (leadingWidth > 0) 8.dp else 0.dp
    val trailing = with(density) { trailingWidth.toDp() } + if (trailingWidth > 0) 8.dp else 0.dp
    val textMeasurer = rememberTextMeasurer()
    val titleStyle = IosTypography.headline
    val subtitleStyle = IosTypography.caption
    val atStart = leadingWidth == 0
    BoxWithConstraints(modifier.fillMaxWidth().height(54.dp).padding(horizontal = IosPageHorizontalPadding)) {
        val inner = maxWidth
        val safeStart = leading.coerceAtMost(inner)
        val safeEnd = trailing.coerceAtMost((inner - safeStart).coerceAtLeast(0.dp))
        if (inner - safeStart - safeEnd <= 0.dp) return@BoxWithConstraints
        Column(Modifier.align(Alignment.Center).fillMaxWidth().graphicsLayer {
            alpha = collapse().coerceIn(0f, 1f)
        }) {
            fun fits(text: String, style: TextStyle): Boolean = with(density) {
                val width = textMeasurer.measure(AnnotatedString(text), style, maxLines = 1, softWrap = false).size.width
                desktopToolbarFitsCentered(inner.toPx(), width, safeStart.toPx(), safeEnd.toPx())
            }
            fun widthFor(squeezed: Boolean) = if (atStart || squeezed)
                Modifier.fillMaxWidth().padding(start = safeStart, end = safeEnd) else Modifier.fillMaxWidth()
            fun alignText(squeezed: Boolean) = if (atStart) TextAlign.Start
                else if (squeezed) TextAlign.End else TextAlign.Center
            val titleSqueezed = !atStart && !fits(title, titleStyle)
            GlasmioToolbarTitle(title, titleStyle, widthFor(titleSqueezed), color = colors.content,
                textAlign = alignText(titleSqueezed))
            subtitle?.let {
                val subtitleSqueezed = !atStart && !fits(it, subtitleStyle)
                GlasmioToolbarTitle(it, subtitleStyle, widthFor(subtitleSqueezed), color = colors.secondaryContent,
                    textAlign = alignText(subtitleSqueezed))
            }
        }
    }
}

@Composable
internal fun DesktopTopToolbar(
    title: String,
    modifier: Modifier,
    subtitle: String?,
    style: GlasmioTopBarStyle,
    progress: () -> Float,
    navigationStyle: GlasmioToolbarActionStyle,
    actionsStyle: GlasmioToolbarActionStyle,
    separation: Float?,
    navigation: @Composable RowScope.() -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    val colors = LocalGlassColors.current
    val sideMeasure = LocalGlasmioToolbarMeasureSide.current
    CompositionLocalProvider(LocalContentColor provides colors.content) {
        when (style) {
            GlasmioTopBarStyle.LargeTitle ->
                Column(modifier.padding(horizontal = IosPageHorizontalPadding, vertical = 10.dp)) {
                    Row(Modifier.fillMaxWidth().height(54.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { GlasmioToolbarActionGroup(style = navigationStyle, content = navigation) }
                        GlasmioToolbarActionGroup(style = actionsStyle, separationProgress = separation, content = actions)
                    }
                    Column(Modifier.offset(y = (-10).dp)) {
                        Text(title, style = IosTypography.largeTitle, color = colors.content)
                        subtitle?.let { Text(it, style = IosTypography.subheadline, color = colors.secondaryContent) }
                    }
                }
            GlasmioTopBarStyle.CompactLargeTitle ->
                Row(modifier.fillMaxWidth().height(54.dp).padding(horizontal = IosPageHorizontalPadding),
                    verticalAlignment = Alignment.CenterVertically) {
                    GlasmioToolbarTitle(title, IosTypography.largeTitle, Modifier.weight(1f), textAlign = TextAlign.Start)
                    GlasmioToolbarActionGroup(style = actionsStyle, separationProgress = separation, content = actions)
                }
            else -> {
                var leading by remember { mutableIntStateOf(0) }
                var trailing by remember { mutableIntStateOf(0) }
                val density = LocalDensity.current
                val leadingPad = with(density) { leading.toDp() }
                val trailingPad = with(density) { trailing.toDp() }
                val leadingGap = leadingPad + if (leading > 0) 8.dp else 0.dp
                val trailingGap = trailingPad + if (trailing > 0) 8.dp else 0.dp
                val startsLeading = style == GlasmioTopBarStyle.TwoLineLeading
                val titleStyle = if (subtitle == null) IosTypography.headline
                    else IosTypography.subheadline.copy(fontWeight = FontWeight.SemiBold)
                val subtitleStyle = IosTypography.caption
                val measurer = rememberTextMeasurer()
                val titleW = remember(title, titleStyle, measurer) {
                    measurer.measure(AnnotatedString(title), titleStyle, maxLines = 1, softWrap = false).size.width
                }
                val subtitleW = remember(subtitle, subtitleStyle, measurer) {
                    subtitle?.let { measurer.measure(AnnotatedString(it), subtitleStyle, maxLines = 1, softWrap = false).size.width }
                }
                BoxWithConstraints(modifier.fillMaxWidth().height(54.dp).padding(horizontal = IosPageHorizontalPadding)) {
                    fun fits(w: Int) = with(density) {
                        desktopToolbarFitsCentered(maxWidth.toPx(), w, leadingGap.toPx(), trailingGap.toPx())
                    }
                    val squeezeTitle = !startsLeading && !fits(titleW)
                    val squeezeSubtitle = !startsLeading && subtitleW?.let { !fits(it) } == true
                    val safe = Modifier.fillMaxWidth().padding(start = leadingGap, end = trailingGap)
                    GlasmioToolbarActionGroup(Modifier.align(Alignment.CenterStart).onSizeChanged { leading = it.width; sideMeasure?.invoke(true, it.width) },
                        style = navigationStyle, content = navigation)
                    Column(
                        Modifier.align(if (startsLeading) Alignment.CenterStart else Alignment.Center).fillMaxWidth()
                            .then(if (startsLeading) Modifier.padding(start = leadingPad, end = trailingPad) else Modifier)
                            .graphicsLayer {
                                val motion = desktopToolbarCollapse(progress())
                                alpha = motion.alpha
                                scaleX = motion.scale
                                scaleY = motion.scale
                                val radius = motion.blurDp.dp.toPx()
                                clip = radius >= .5f
                                renderEffect = if (radius >= .5f) BlurEffect(radius, radius, TileMode.Clamp) else null
                            },
                        horizontalAlignment = if (startsLeading) Alignment.Start else Alignment.CenterHorizontally,
                    ) {
                        fun textAlignment(squeezed: Boolean) = when {
                            startsLeading -> TextAlign.Start
                            squeezed -> TextAlign.End
                            else -> TextAlign.Center
                        }
                        GlasmioToolbarTitle(title, titleStyle, if (squeezeTitle) safe else Modifier.fillMaxWidth(),
                            textAlign = textAlignment(squeezeTitle))
                        subtitle?.let {
                            Text(it, if (squeezeSubtitle) safe else Modifier.fillMaxWidth(),
                                color = colors.secondaryContent, style = subtitleStyle,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = textAlignment(squeezeSubtitle))
                        }
                    }
                    GlasmioToolbarActionGroup(Modifier.align(Alignment.CenterEnd).onSizeChanged { trailing = it.width; sideMeasure?.invoke(false, it.width) },
                        actionsStyle, separation, actions)
                }
            }
        }
    }
}

private class SearchToolbarPlacement {
    var host: LayoutCoordinates? = null
    var field by mutableStateOf(Rect.Zero)
    var button by mutableStateOf(Rect.Zero)
}

private data class SearchOpticalKey(
    val position: Offset, val size: Size, val padding: Int,
    val resultRevision: Long, val coverage: Float, val pageShader: org.jetbrains.skia.Shader?,
)
private class SearchOpticalCache {
    var key: SearchOpticalKey? = null
    var frame: BackdropFrame? = null
}

/** The controls keep one editor and share the sampled material when their glass touches. */
@Composable
fun GlasmioSearchToolbar(
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    onSearch: (String) -> Unit,
    onCancel: () -> Unit,
    cancelLabel: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() },
    autoFocus: Boolean = true,
    morphProgress: Float = 1f,
    collapsedContent: (@Composable BoxScope.() -> Unit)? = null,
    enabled: Boolean = true,
    glassFusion: Boolean = true,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    leadFromCenter: Boolean = false,
) {
    val colors = LocalGlassColors.current
    val appearance = LocalGlassAppearance.current
    val controlHeight = LocalGlassDimensions.current.iconButtonSize
    val reveal = desktopSearchReveal(morphProgress)
    val place = remember { SearchToolbarPlacement() }
    val cancelInteractions = remember { MutableInteractionSource() }
    val pressed by cancelInteractions.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, spring(dampingRatio = .8f, stiffness = 460f))
    val baseFrame = backdrop.frame
    val resultsSource = (backdrop as? SearchResultsBackdrop).takeUnless { appearance.reduceTransparency }
    val precision = LocalGlassDynamicRange.current.workingPrecision
    val capture = remember(resultsSource, precision) { resultsSource?.let { PortableBackdropCapture(precision) } }
    val cache = remember(capture) { SearchOpticalCache() }
    val trace = remember { java.lang.Boolean.getBoolean("winglass.qa.traceSearchOptics") }
    if (capture != null) DisposableEffect(capture) { onDispose { capture.close() } }
    Row(
        modifier.height(controlHeight).onGloballyPositioned { place.host = it }.drawWithContent {
            val host = place.host
            if (host?.isAttached == true && !place.field.isEmpty) {
                val origin = host.positionInWindow()
                val field = place.field.translate(-origin)
                val button = place.button.takeUnless { it.isEmpty || reveal.cancel <= .001f }?.translate(-origin)
                val p = navigationGlassGeometryProfile(controlHeight.value, NavigationGlassMaterial.RegularSmall)
                baseFrame?.observeDrawRevision?.invoke()
                val frame = if (capture != null && resultsSource != null && resultsSource.hasResults(host)) {
                    // The replay is bounded to these two capsules and their optical overscan.
                    val padding = (p.blurRadius * 2f + kotlin.math.abs(p.innerAmount) + 4f).dp.roundToPx()
                    val key = SearchOpticalKey(origin, size, padding, resultsSource.revision, resultsSource.alpha, baseFrame?.shader)
                    if (cache.key != key) {
                        cache.frame = capture.capture(resultsSource, this, host, padding)
                        cache.key = key
                        if (trace && cache.frame != null) println("WG_SEARCH_OPTICS size=$size pad=$padding alpha=${key.coverage}")
                    }
                    cache.frame ?: baseFrame
                } else {
                    cache.key = null
                    cache.frame = null
                    baseFrame
                }
                val source = frame?.sourceCoordinates
                val sampled = frame?.shader
                val rr = field.size.minDimension / 2f
                val br = button?.size?.minDimension?.div(2f) ?: 0f
                if (!appearance.reduceTransparency && source?.isAttached == true && sampled != null) {
                    val diffusion = appearance.resolvedGlassDiffusion
                    val dark = colors.isDark
                    val amount = if (appearance.usesRefraction) -p.innerAmount * density else 0f
                    val optics = DesktopOptics(p.innerHeight * density, amount, p.outerHeight * density,
                        p.outerAmount * density, if (amount != 0f) .6f else 0f,
                        p.mainBlurDistance0, p.mainBlurAlpha0, p.mainBlurAlpha1,
                        p.blurRadius * density, p.blurRadius * density * 1.6f,
                        regularGlassDiffusionFillWeights(if (dark) 1f else 0f, 1f, diffusion),
                        if (dark) 1.3f else 1.2f, if (dark) .125f else .4f,
                        if (dark) 1.125f else 1.03f, if (dark) .4f else 0f, dark, false)
                    val smoothing = if (glassFusion && reveal.cancel >= 1f && appearance.usesRefraction)
                        6.dp.toPx() else 0f
                    val geometry = DesktopMenuGeometry(
                        LiquidMenuMorphFrame(field, rr, rr, 1f, 0f, button, br, br, smoothing), Offset.Zero,
                    )
                    drawGlass(sampled, source, host, 0f, 0f, 0f,
                        regularGlassDiffusionFaceFill(dark, diffusion), optics = optics,
                        allowOuterStroke = true, frame = frame, menu = geometry)
                } else {
                    drawRoundRect(colors.elevatedBackground, field.topLeft, field.size, CornerRadius(rr))
                    button?.let { drawRoundRect(colors.elevatedBackground, it.topLeft, it.size, CornerRadius(br)) }
                }
            }
            drawContent()
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f).height(controlHeight).testTag("GlasmioSearchFieldSurface")
            .onGloballyPositioned { place.field = it.boundsInWindow() }) {
            Row(Modifier.fillMaxSize().padding(horizontal = 12.dp).graphicsLayer {
                alpha = if (collapsedContent == null) 1f else reveal.leading
            }, verticalAlignment = Alignment.CenterVertically) {
                if (leadFromCenter) Spacer(Modifier.size(16.dp))
                else SfIcon("magnifyingglass", null, size = 16.dp, tint = colors.secondaryContent)
                Spacer(Modifier.width(8.dp))
                BasicTextField(query, onQueryChange, enabled = enabled && reveal.editor > .05f,
                    modifier = Modifier.weight(1f).focusProperties { canFocus = reveal.editor > .05f }
                        .focusRequester(focusRequester).graphicsLayer { alpha = reveal.editor }
                        .onPreviewKeyEvent {
                            if (it.type != KeyEventType.KeyDown) false
                            else when (it.key) {
                                Key.Escape -> { onCancel(); true }
                                Key.Enter, Key.NumPadEnter -> { onSearch(query.text); true }
                                else -> false
                            }
                        },
                    singleLine = true, textStyle = IosTypography.body.copy(color = colors.content),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch(query.text) }),
                    decorationBox = { input ->
                        Box {
                            if (query.text.isEmpty()) Text(placeholder, style = IosTypography.body,
                                color = colors.tertiaryContent, maxLines = 1)
                            input()
                        }
                    },
                )
                if (query.text.isNotEmpty() && reveal.editor > .05f) Box(
                    Modifier.size(32.dp).graphicsLayer { alpha = reveal.editor }
                        .semantics { contentDescription = "Clear search" }
                        .clickable(enabled = enabled, role = Role.Button) { onQueryChange(TextFieldValue()) },
                    contentAlignment = Alignment.Center,
                ) { SfIcon("xmark.circle", null, size = 18.dp, tint = colors.secondaryContent) }
            }
            if (leadFromCenter) {
                val t = reveal.leading
                Layout(
                    modifier = Modifier.matchParentSize(),
                    content = {
                        SfIcon("magnifyingglass", null, size = 22.dp - 6.dp * t,
                            tint = androidx.compose.ui.graphics.lerp(colors.content, colors.secondaryContent, t))
                    },
                ) { children, constraints ->
                    val w = constraints.maxWidth
                    val h = constraints.maxHeight
                    val icon = children.single().measure(Constraints(maxWidth = w, maxHeight = h))
                    val center = (w - icon.width) / 2f
                    val leading = 12.dp.roundToPx().coerceAtMost(w - icon.width)
                    val x = (center + (leading - center) * t).roundToInt()
                    layout(w, h) { icon.placeRelative(x, (h - icon.height) / 2) }
                }
            }
            if (!leadFromCenter && collapsedContent != null && morphProgress < .3f) {
                Box(Modifier.fillMaxSize().graphicsLayer {
                    alpha = (1f - morphProgress / .3f).coerceIn(0f, 1f)
                }.clearAndSetSemantics {}, content = collapsedContent)
            }
        }
        Spacer(Modifier.width(8.dp * reveal.cancel))
        Box(
            Modifier.width(controlHeight * reveal.cancel).height(controlHeight)
                .graphicsLayer {
                    alpha = reveal.cancel
                    scaleX = .85f + .15f * reveal.cancel + .12f * press
                    scaleY = .85f + .15f * reveal.cancel + .08f * press
                    translationX = -4.dp.toPx() * press * reveal.cancel
                }.clip(ConvexCapsule)
                .onGloballyPositioned { place.button = it.boundsInWindow() }
                .testTag("GlasmioSearchCancelSurface")
                .semantics { contentDescription = cancelLabel }
                .clickable(interactionSource = cancelInteractions, indication = null,
                    enabled = enabled && reveal.cancel > .5f, role = Role.Button, onClick = onCancel),
            contentAlignment = Alignment.Center,
        ) { SfIcon("xmark", null, size = 20.dp, tint = colors.content) }
    }
    LaunchedEffect(autoFocus, enabled, reveal.editor > .05f) {
        if (autoFocus && enabled && reveal.editor > .05f) focusRequester.requestFocus()
    }
}
