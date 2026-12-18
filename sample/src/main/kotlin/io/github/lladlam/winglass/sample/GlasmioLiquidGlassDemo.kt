package io.github.lladlam.winglass.sample

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.keyframesWithSpline
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.GlassBackdropHost
import io.github.lladlam.winglass.core.DefaultGlassDiffusion
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassAppearance
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.core.normalizeGlassDiffusion
import io.github.lladlam.winglass.geometry.ContinuousRoundedRectangle
import io.github.lladlam.winglass.glass.GlassSurface
import io.github.lladlam.winglass.glass.NavigationGlassMaterial
import io.github.lladlam.winglass.icons.SfIcon
import io.github.lladlam.winglass.scaffold.rememberGlasmioFlingBehavior
import io.github.lladlam.winglass.ui.GlasmioButton
import io.github.lladlam.winglass.ui.GlasmioButtonSize
import io.github.lladlam.winglass.ui.GlasmioCard
import io.github.lladlam.winglass.ui.GlasmioDiffusionSlider
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

// Interaction adapted from the Glasmio LiquidGlassDemo at c0c1950b (Apache-2.0).
// The Canvas illustrations are original desktop substitutes, not bundled Apple media.
internal const val LiquidSecret = "Moof!"
internal const val LiquidPullThresholdDp = 240f
private const val LiquidLetterStaggerMillis = 67L
private const val LiquidLetterBounceMillis = 680

internal data class LiquidPullState(val distance: Float = 0f, val unlocked: Boolean = false) {
    fun drag(pull: Float, atBottom: Boolean, isPressed: Boolean, threshold: Float): LiquidPullState {
        if (unlocked || !threshold.isFinite() || threshold <= 0f || !pull.isFinite()) return this
        if (!atBottom || !isPressed) return LiquidPullState()
        val next = (distance + pull).coerceIn(0f, threshold)
        return LiquidPullState(next, next >= threshold)
    }
}

internal enum class LiquidPreviewMouseIntent { Pending, Horizontal, Vertical }

internal fun liquidPreviewMouseIntent(travel: Offset, slop: Float): LiquidPreviewMouseIntent {
    val horizontal = abs(travel.x)
    val vertical = abs(travel.y)
    if (maxOf(horizontal, vertical) <= slop) return LiquidPreviewMouseIntent.Pending
    return if (horizontal >= vertical) LiquidPreviewMouseIntent.Horizontal else LiquidPreviewMouseIntent.Vertical
}

internal fun liquidVisibleLetters(distance: Float, threshold: Float, unlocked: Boolean): Int {
    if (unlocked) return LiquidSecret.length
    if (!distance.isFinite() || !threshold.isFinite() || threshold <= 0f) return 0
    return ((distance.coerceAtLeast(0f) / threshold) * LiquidSecret.length).toInt()
        .coerceIn(0, LiquidSecret.lastIndex)
}

internal fun liquidDiffusionLabel(value: Float): String {
    val normalized = normalizeGlassDiffusion(value)
    return when {
        abs(normalized - DefaultGlassDiffusion) < 0.025f -> "Default"
        normalized <= .15f -> "Clear"
        normalized >= .85f -> "Tinted"
        else -> "${(normalized * 100).roundToInt()}%"
    }
}

@Composable
internal fun GlasmioLiquidGlassDemo(diffusion: Float, onDiffusion: (Float) -> Unit) {
    val colors = LocalGlassColors.current
    val enabled = !LocalGlassAppearance.current.reduceTransparency
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize().portObservedScroll(scroll).verticalScroll(scroll).padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        LiquidPreviewCard()
        Text("Scroll through the illustrated campus. At the bottom, keep dragging upward to reveal a surprise.",
            color = colors.secondaryContent, style = IosTypography.footnote)
        GlasmioCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Material diffusion", style = IosTypography.headline)
                Row(Modifier.fillMaxWidth().height(52.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    DiffusionEndpoint("Clear", tinted = false, enabled = enabled) { onDiffusion(0f) }
                    GlasmioDiffusionSlider(diffusion, onDiffusion,
                        Modifier.weight(1f).testTag("liquid-glass-diffusion-slider").semantics {
                            contentDescription = "Material diffusion"
                            stateDescription = if (enabled) liquidDiffusionLabel(diffusion) else "Reduce Transparency is on"
                        }, enabled = enabled)
                    DiffusionEndpoint("Tinted", tinted = true, enabled = enabled) { onDiffusion(1f) }
                }
                Text(if (enabled) liquidDiffusionLabel(diffusion) else "Unavailable with Reduce Transparency",
                    color = colors.secondaryContent, style = IosTypography.footnote)
            }
        }
        Text("Desktop illustrations are procedural interpretations, not Apple photography.",
            color = colors.secondaryContent, style = IosTypography.footnote, modifier = Modifier.padding(bottom = 16.dp))
    }
}

/** Original vector endpoint silhouettes; no system or Apple artwork required. */
@Composable
private fun DiffusionEndpoint(label: String, tinted: Boolean, enabled: Boolean, click: () -> Unit) {
    val ink = LocalGlassColors.current.secondaryContent
    Box(Modifier.size(40.dp)
        .testTag("diffusion-endpoint-" + if (tinted) "tinted" else "clear")
        .semantics { contentDescription = label }
        .clickable(enabled = enabled, role = Role.Button, onClick = click),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(22.dp).alpha(if (enabled) 1f else .45f)) {
            val unit = size.width / 22f
            val stroke = Stroke(1.25f * unit)
            drawRoundRect(ink, Offset(1.5f * unit, 5f * unit), Size(19f * unit, 13.5f * unit),
                CornerRadius(3f * unit), style = stroke)
            val pillOrigin = Offset(5.5f * unit, 8.25f * unit)
            val pillSize = Size(11f * unit, 7f * unit)
            if (tinted) drawRoundRect(ink, pillOrigin, pillSize, CornerRadius(3.5f * unit))
            else drawRoundRect(ink, pillOrigin, pillSize, CornerRadius(3.5f * unit), style = stroke)
        }
    }
}

@Composable
private fun LiquidPreviewCard() {
    val colors = LocalGlassColors.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var trackPosition by remember { mutableFloatStateOf(0f) }
    var trackExtent by remember { mutableIntStateOf(0) }
    fun advance(delta: Float): Float {
        val previous = trackPosition
        trackPosition = (trackPosition + delta).coerceIn(0f, trackExtent.toFloat())
        return trackPosition - previous
    }
    suspend fun scrollTo(destination: Float, millis: Int, easing: androidx.compose.animation.core.Easing = androidx.compose.animation.core.FastOutSlowInEasing) {
        val target = destination.coerceIn(0f, trackExtent.toFloat())
        animate(trackPosition, target, animationSpec = tween(millis, easing = easing)) { next, _ ->
            trackPosition = next.coerceIn(0f, trackExtent.toFloat())
        }
    }
    val threshold = with(density) { LiquidPullThresholdDp.dp.toPx() }
    var lockedBottom by remember { mutableIntStateOf(0) }
    var touched by remember { mutableStateOf(false) }
    var pressed by remember { mutableStateOf(false) }
    var pull by remember { mutableStateOf(LiquidPullState()) }
    var cursor by remember { mutableStateOf(false) }
    val hero = remember { Animatable(0f) }
    val reveal = remember { Animatable(0f) }
    val scrollEasing = remember { CubicBezierEasing(.33f, 0f, .2f, 1f) }
    val unlock: () -> Unit = {
        if (!pull.unlocked) {
            lockedBottom = trackExtent
            pull = LiquidPullState(threshold, true)
        }
    }
    val applyTrackDrag by rememberUpdatedState<(Float) -> Float> { delta ->
        if (delta != 0f) touched = true
        if (pull.unlocked && reveal.value < 1f) delta
        else {
            val reducedPull = if (delta > 0f && pressed && !pull.unlocked) delta.coerceAtMost(pull.distance) else 0f
            if (reducedPull > 0f) pull = pull.drag(-reducedPull, atBottom = true, isPressed = true, threshold)
            val remaining = delta - reducedPull
            val consumed = -advance(-remaining)
            val unusedUpward = (consumed - remaining).coerceAtLeast(0f)
            if (pressed && !pull.unlocked && unusedUpward > 0f && trackPosition >= trackExtent - .5f) {
                val next = pull.drag(unusedUpward, atBottom = true, isPressed = true, threshold)
                if (next.unlocked) unlock() else pull = next
                delta
            } else consumed + reducedPull
        }
    }
    val dispatch = rememberScrollableState { applyTrackDrag(it) }
    LaunchedEffect(Unit) {
        delay(80L)
        hero.animateTo(1f, tween(260))
    }
    LaunchedEffect(touched) {
        if (!touched) {
            delay(1640L)
            scrollTo(with(density) { 112.dp.toPx() }, 720, scrollEasing)
            delay(850L)
            if (!touched) scrollTo(0f, 720, scrollEasing)
        }
    }
    LaunchedEffect(pressed, pull.unlocked) {
        if (!pressed && !pull.unlocked && pull.distance > 0f) {
            animate(pull.distance, 0f, animationSpec = spring(dampingRatio = .84f, stiffness = 460f)) { distance, _ ->
                pull = LiquidPullState(distance.coerceAtLeast(0f))
            }
            pull = LiquidPullState()
        }
    }
    val count = liquidVisibleLetters(pull.distance, threshold, pull.unlocked)
    LaunchedEffect(count > 0, pull.unlocked) {
        cursor = count > 0 && !pull.unlocked
        if (cursor) {
            delay(500L)
            while (true) { delay(300L); cursor = !cursor }
        }
    }
    LaunchedEffect(pull.unlocked) {
        if (pull.unlocked) {
            snapshotFlow { trackExtent }.first { it > lockedBottom }
            launch { scrollTo(trackExtent.toFloat(), 420) }
            reveal.animateTo(1f, tween(420))
        }
    }
    val cardBackground = if (colors.isDark) Color(0xFF211F1C) else Color(0xFFE8E4DE)
    GlassBackdropHost(
        modifier = Modifier.fillMaxWidth().height(360.dp).clip(ContinuousRoundedRectangle(32.dp))
            .testTag("liquid-glass-preview").semantics {
                contentDescription = "Liquid Glass campus preview"
                customActions = listOf(CustomAccessibilityAction("Reveal campus surprise") {
                    touched = true
                    unlock()
                    true
                })
            }.pointerInput(Unit) {
                awaitEachGesture {
                    val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    touched = true
                    pressed = true
                    var mouseTravel = Offset.Zero
                    var draggingWithMouse = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == first.id } ?: break
                            if (!change.pressed) {
                                if (draggingWithMouse) change.consume()
                                break
                            }
                            // Desktop scrollable handles wheel/trackpad and touch; explicitly
                            // accept a mouse drag to expose the same pull-and-rebound interaction.
                            if (change.type == PointerType.Mouse) {
                                if (change.isConsumed) break
                                val delta = change.positionChange()
                                if (draggingWithMouse) {
                                    if (delta.y != 0f) {
                                        applyTrackDrag(delta.y)
                                        change.consume()
                                    }
                                } else {
                                    mouseTravel += delta
                                    when (liquidPreviewMouseIntent(mouseTravel, viewConfiguration.touchSlop)) {
                                        // Give the ancestor's swipe-back observer the original event.
                                        LiquidPreviewMouseIntent.Horizontal -> break
                                        LiquidPreviewMouseIntent.Pending -> Unit
                                        LiquidPreviewMouseIntent.Vertical -> {
                                            draggingWithMouse = true
                                            applyTrackDrag(mouseTravel.y)
                                            change.consume()
                                        }
                                    }
                                }
                            }
                            awaitPointerEvent(PointerEventPass.Final)
                        }
                    } finally { pressed = false }
                }
            }.scrollable(dispatch, Orientation.Vertical, flingBehavior = rememberGlasmioFlingBehavior()),
        sampledContent = {
            Box(Modifier.fillMaxSize().background(cardBackground)) {
                LiquidPreviewTrack(
                    position = { trackPosition + if (pull.unlocked) 0f else pull.distance * .17f },
                    onExtent = { trackExtent = it },
                ) {
                    CampusArt(CampusScene.Ring, Modifier.fillMaxWidth().height(300.dp), hero.value, cardBackground)
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Welcome to Apple Park", style = IosTypography.title1, fontWeight = FontWeight.Bold, color = colors.content)
                            Text("Cupertino, California", style = IosTypography.title2, color = colors.secondaryContent)
                            Text("Explore Apple Park’s design and how the campus connects architecture with nature.",
                                style = IosTypography.subheadline, color = colors.content)
                        }
                        CampusSection(CampusScene.Architecture, "The Architecture",
                            "The campus was built for walking, with open paths and views connecting buildings and gardens.")
                        CampusSection(CampusScene.Pond, "The Pond",
                            "The trees and gently rippling water make this one of the quieter parts of the campus.")
                        CampusSection(CampusScene.Rainbow, "The Rainbow",
                            "A bright arch of colors marks the campus gathering space.")
                    }
                    if (pull.unlocked) {
                        CampusArt(CampusScene.Mascot, Modifier.fillMaxWidth().height(360.dp).offset {
                            IntOffset(0, (24.dp.toPx() * (1f - reveal.value)).roundToInt())
                        }.testTag("liquid-glass-oakridge"), reveal.value, cardBackground)
                    } else Spacer(Modifier.height(72.dp))
                }
            }
        },
        overlayContent = {
            BoxWithConstraints(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                // Reserve room for the complete prompt and animated letters before
                // squeezing the field. Keep the same controls, height and order.
                val compact = maxWidth < 204.dp
                val inset = if (compact) 8.dp else 16.dp
                val gap = if (compact) 6.dp else 10.dp
                val fieldInset = if (compact) 8.dp else 12.dp
                Row(Modifier.fillMaxWidth().padding(horizontal = inset, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.CenterVertically) {
                    GlasmioButton({
                        if (!pull.unlocked) {
                            // Keyboard and accessibility actions do not pass through the
                            // card's pointer observer. User intent supersedes the demo peek.
                            touched = true
                            scope.launch { scrollTo(trackExtent.toFloat(), 650) }
                        }
                    }, modifier = Modifier.onFocusChanged { focus ->
                        // The preview must not move underneath keyboard interaction.
                        if (focus.isFocused && !pull.unlocked) touched = true
                    }, size = GlasmioButtonSize.Medium) { SfIcon("line.3.horizontal.decrease", "Go to bottom") }
                    GlassSurface(
                        Modifier.weight(1f).height(48.dp).testTag("liquid-glass-oakridge-field")
                            .semantics { stateDescription = if (count == 0) "Search" else LiquidSecret.take(count) }
                            .then(if (pull.unlocked) Modifier.clickable { scope.launch { scrollTo(trackExtent.toFloat(), 650) } } else Modifier),
                        shape = ContinuousRoundedRectangle(24.dp), material = NavigationGlassMaterial.RegularMedium,
                    ) {
                        Row(Modifier.fillMaxSize().padding(horizontal = fieldInset),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            SfIcon("magnifyingglass", null, size = 17.dp)
                            if (count == 0) Text("Search", style = IosTypography.body, color = colors.tertiaryContent, maxLines = 1)
                            else Row(verticalAlignment = Alignment.CenterVertically) {
                                repeat(count) { LiquidLetter(it, pull.unlocked, colors.content) }
                                val blink by animateFloatAsState(if (cursor) 1f else 0f, tween(150), label = "Moof cursor")
                                Box(Modifier.padding(start = 1.dp).size(2.dp, 18.dp).alpha(blink).background(colors.accent))
                            }
                        }
                    }
                }
            }
        },
    )
}

// Put the long preview at its translated layout position instead of nesting a
// separate scroll render layer inside the host's offscreen backdrop recording.
@Composable
private fun LiquidPreviewTrack(
    position: () -> Float,
    onExtent: (Int) -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Layout(content = { Column(Modifier.fillMaxWidth(), content = content) }) { children, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val contentHeight = children.single().measure(Constraints(minWidth = width, maxWidth = width))
        onExtent((contentHeight.height - height).coerceAtLeast(0))
        layout(width, height) {
            contentHeight.place(0, -position().roundToInt())
        }
    }
}

@Composable
private fun LiquidLetter(index: Int, animateEntrance: Boolean, foreground: Color) {
    val lift = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }
    val color = remember { Animatable(0f) }
    val accents = listOf(Color(0xFF4085FF), Color(0xFF6B3DE6), Color(0xFFB333A6), Color(0xFFE0406B), Color(0xFFFF6B38))
    LaunchedEffect(animateEntrance) {
        if (animateEntrance) {
            delay(index * LiquidLetterStaggerMillis)
            launch { color.animateTo(0f, keyframes { durationMillis = 820; 0f at 35; 1f at 150; 1f at 630 }) }
            launch {
                scale.animateTo(1f, keyframesWithSpline {
                    durationMillis = LiquidLetterBounceMillis
                    1.15f at 165; 1.15f at 240; 1f at 350; .94f at 420; 1f at 585
                })
            }
            lift.animateTo(0f, keyframesWithSpline {
                durationMillis = LiquidLetterBounceMillis
                -2.2f at 50; -9.6f at 150; -10f at 185; -9.6f at 250; .3f at 350; 3f at 450; 1.6f at 560
            })
        }
    }
    Text(LiquidSecret[index].toString(), style = IosTypography.body,
        color = lerp(foreground, accents[index], color.value), modifier = Modifier.graphicsLayer {
            translationY = lift.value.dp.toPx()
            scaleX = scale.value
            scaleY = scale.value
        })
}

private enum class CampusScene { Ring, Architecture, Pond, Rainbow, Mascot }

@Composable
private fun CampusSection(scene: CampusScene, title: String, text: String) {
    val colors = LocalGlassColors.current
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        CampusArt(scene, Modifier.fillMaxWidth().aspectRatio(if (scene == CampusScene.Rainbow) 1.20f else 1.68f)
            .clip(ContinuousRoundedRectangle(18.dp)))
        Text(title, style = IosTypography.headline, color = colors.content)
        Text(text, style = IosTypography.subheadline, color = colors.content)
    }
}

@Composable
private fun CampusArt(
    scene: CampusScene, modifier: Modifier = Modifier,
    visibility: Float = 1f, cover: Color = Color.Transparent,
) {
    Canvas(modifier) {
        when (scene) {
            CampusScene.Ring -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF0B332E), Color(0xFF335D3F), Color(0xFF879E65))))
                for (i in 0..110) {
                    val x = ((i * 131 + 71) % 1199) / 1199f; val y = ((i * 97 + 43) % 1277) / 1277f
                    drawCircle(if (i % 3 == 0) Color(0xFF6A8F59) else Color(0xFF477148), size.height * (.007f + (i % 5) * .003f), xy(x, y))
                }
                drawOval(Color(0xFF203F2B), xy(.177f, .205f), boxSize(.66f, .59f))
                drawOval(Color(0xFFD5DBCF), xy(.17f, .184f), boxSize(.66f, .59f), style = Stroke(size.height * .06f))
                drawOval(Color(0xFFFFFFFF).copy(alpha = .5f), xy(.17f, .184f), boxSize(.66f, .59f), style = Stroke(size.height * .009f))
                drawOval(Color(0xFF658049), xy(.31f, .31f), boxSize(.35f, .32f))
            }
            CampusScene.Architecture -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFFA8D2DE), Color(0xFFE8E3C9), Color(0xFF677052))))
                drawRect(Color(0xFFDADED6), xy(0f, .24f), Size(size.width, size.height * .12f))
                drawRect(Color(0xFF3C6668), xy(0f, .36f), Size(size.width, size.height * .38f))
                for (i in 0..19) {
                    drawLine(Color(0xFFA5C7BE), xy(i / 19f, .36f), xy(i / 19f, .74f), size.height * .014f)
                }
                drawRect(Color(0xFFF4F0DB), xy(0f, .74f), Size(size.width, size.height * .025f))
            }
            CampusScene.Pond -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF789D69), Color(0xFF48644A), Color(0xFF29534B))))
                drawOval(Color(0xFF528D8C), xy(-.25f, .34f), boxSize(1.35f, .8f))
                for (i in 0..13) {
                    val y = .45f + (i / 13f) * .52f
                    drawLine(Color(0xFFB4CABE).copy(alpha = .13f + (i % 3) * .05f), xy(.11f + (i % 6) * .05f, y),
                        xy(.88f - (i % 5) * .04f, y), size.height * .009f, cap = StrokeCap.Round)
                }
            }
            CampusScene.Rainbow -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFFB2D7E7), Color(0xFFE5F0E6), Color(0xFF5F8772))))
                val rainbow = listOf(0xFFE15A59, 0xFFF9A968, 0xFFF8D56A, 0xFF58B08A, 0xFF60A4CE, 0xFF856CAD)
                rainbow.forEachIndexed { i, ink ->
                    val inset = i * .035f
                    drawArc(Color(ink), 180f, 180f, false, xy(.16f + inset, .16f + inset),
                        boxSize(.68f - 2 * inset, 1.04f - 2 * inset), style = Stroke(size.height * .032f))
                }
            }
            CampusScene.Mascot -> {
                drawRect(Brush.linearGradient(listOf(Color(0xFF544ED0), Color(0xFFC85A90), Color(0xFFF3AE74))))
                val step = size.width / 20f
                for (i in 1..19) for (j in 1..10) {
                    if ((i * 19 + j * 5) % 7 < 2) drawCircle(Color.White.copy(alpha = .17f), step * .075f, Offset(step * i, size.height * j / 11f))
                }
                // An original abstract pair of bubbles, not Clarus artwork.
                drawCircle(Color(0xFF1A1748), size.height * .25f, xy(.44f, .51f))
                drawCircle(Color(0xFF221C52), size.height * .15f, xy(.59f, .57f))
                drawCircle(Color(0xFFF7CEE6), size.height * .056f, xy(.46f, .44f))
                drawCircle(Color(0xFFF6CBDD), size.height * .043f, xy(.61f, .52f))
                drawLine(Color(0xFFF6D3F2), xy(.36f, .67f), xy(.43f, .73f), size.height * .022f, StrokeCap.Round)
            }
        }
        if (visibility < 1f) drawRect(cover.copy(alpha = 1f - visibility.coerceIn(0f, 1f)))
    }
}

private fun DrawScope.xy(x: Float, y: Float) = Offset(size.width * x, size.height * y)

private fun DrawScope.boxSize(w: Float, h: Float) = Size(size.width * w, size.height * h)
