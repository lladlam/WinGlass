// Header spring constants adapted from Glasmio c0c1950, copyright 2026 NEORUAA (Apache-2.0).
package io.github.lladlam.winglass.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.hideFromAccessibility
import io.github.lladlam.winglass.LocalDesktopToolbarGroup
import io.github.lladlam.winglass.glass.LocalBottomControlContactMemberActive
import io.github.lladlam.winglass.glass.LocalDesktopToolbarPulse
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

class GlasmioToolbarSlot(
    val key: Any,
    val visualKey: Any = key,
    val content: @Composable () -> Unit,
)

internal val toolbarSlotOmega = (2.0 * PI / .416).toFloat()
internal const val toolbarSlotDamping = .75f

/** Positions are physical pixels along the logical axis; only placement mirrors for RTL. */
internal fun toolbarSlotOrigins(widths: List<Int>, gap: Int): List<Int> {
    var x = 0
    return widths.map { w -> x.also { x += w + gap } }
}

internal class ToolbarSlotTrack {
    var position by mutableFloatStateOf(0f)
        private set
    var velocity = 0f
        private set
    var target = 0f
        private set
    private var initialized = false
    val settled get() = abs(position - target) < .1f && abs(velocity) < 1f

    fun retarget(value: Float): Boolean {
        if (!initialized) {
            initialized = true
            snap(value)
            return false
        }
        if (target == value) return false
        target = value
        return true
    }

    fun snap(value: Float = target) {
        target = value
        position = value
        velocity = 0f
    }

    fun advance(dt: Float) {
        if (dt <= 0f || settled) {
            if (settled) snap()
            return
        }
        val w = toolbarSlotOmega
        val z = toolbarSlotDamping
        val x = position - target
        val v = velocity
        val decay = exp(-z * w * dt)
        val wd = w * sqrt(1f - z * z)
        val c = cos(wd * dt)
        val s = sin(wd * dt)
        position = target + decay * (x * c + (v + z * w * x) / wd * s)
        velocity = decay * (v * c - (z * w * v + w * w * x) / wd * s)
        if (settled) snap()
    }
}

internal class ToolbarSlotTracks {
    private val tracks = mutableMapOf<Any, ToolbarSlotTrack>()
    fun track(key: Any): ToolbarSlotTrack = tracks.getOrPut(key) { ToolbarSlotTrack() }
    fun retain(keys: List<Any>) { tracks.keys.retainAll(keys.toSet()) }
}

internal data class ToolbarSlotInterval(val left: Int, val width: Int) {
    val right get() = left + width
}

/** Existing actions win a collision. An unplaced slot cannot cover or intercept an existing button. */
internal fun toolbarSafePlacements(
    intervals: List<ToolbarSlotInterval>,
    order: List<Int>,
    viewport: Int,
    entryGap: Int,
    incumbents: Set<Int>,
): Set<Int> {
    val accepted = linkedSetOf<Int>()
    for (i in order) {
        val candidate = intervals[i]
        if (candidate.left < 0 || candidate.right > viewport || candidate.width <= 0) continue
        val gap = if (i in incumbents) 0 else entryGap
        if (accepted.none { j ->
                val other = intervals[j]
                candidate.right + gap > other.left && other.right + gap > candidate.left
            }) {
            accepted += i
        }
    }
    return accepted
}

private class ToolbarSlotPresentation(val ordinal: Long, startsVisible: Boolean) {
    val offset = ToolbarSlotTrack()
    val reveal = ToolbarSlotTrack().apply { retarget(if (startsVisible) 1f else 0f) }
    var placed by mutableStateOf(startsVisible)
    var incumbent = startsVisible
        private set

    fun show(allowed: Boolean): Boolean {
        placed = allowed
        if (!allowed) {
            // Drop the optical member and its real hit box on the same placement pass.
            reveal.snap(0f)
            return false
        }
        return reveal.retarget(1f)
    }

    fun advance(dt: Float) {
        offset.advance(dt)
        reveal.advance(dt)
        if (placed && reveal.settled && reveal.target == 1f) incumbent = true
    }

    fun settle() {
        offset.snap()
        reveal.snap()
        if (placed && reveal.target == 1f) incumbent = true
    }
}

private class ToolbarRowPresentation {
    val width = ToolbarSlotTrack()
    private val slots = mutableMapOf<Any, ToolbarSlotPresentation>()
    private var order = 0L
    var didMeasure = false
    var lastSignature: List<Pair<Any,Any>>? = null
    var lastOffsets = emptyMap<Any,Int>()
    fun slot(key: Any) = slots.getOrPut(key) { ToolbarSlotPresentation(order++, !didMeasure) }
    fun retain(keys: List<Any>) { slots.keys.retainAll(keys.toSet()) }
}

internal const val toolbarRetirementSeconds = .24f

internal fun toolbarRetirementOpacity(alpha: Float, seconds: Float): Float =
    (alpha - seconds.coerceAtLeast(0f) / toolbarRetirementSeconds).coerceIn(0f, 1f)

/** Only recorded pixels outlive removed controls; never retain a Compose action or its callbacks. */
private class ToolbarExitLayers(private val graphics: GraphicsContext) {
    private class Recording(val layer: GraphicsLayer) {
        var at: Offset? = null
        var retireAlpha = 1f
        var isRetiring = false
        var stillVisible: () -> Boolean = { false }
    }

    private val live = mutableMapOf<Any, Recording>()
    private val retiring = mutableStateListOf<Recording>()
    var root: LayoutCoordinates? = null
    var fade by mutableFloatStateOf(0f)
        private set

    fun capture(key: Any, at: Offset?, stillVisible: () -> Boolean, draw: (GraphicsLayer) -> Unit): GraphicsLayer {
        val record = live.getOrPut(key) { Recording(graphics.createGraphicsLayer()) }
        record.layer.alpha = 1f
        record.at = at
        record.stillVisible = stillVisible
        draw(record.layer)
        return record.layer
    }

    fun retain(keys: Set<Any>) {
        val discard = mutableListOf<Any>()
        for ((key, record) in live) {
            if (key in keys && record.isRetiring) {
                // A revived key records fresh pixels. Do not display its last incarnation again.
                discard += key
            } else if (key !in keys && !record.isRetiring) {
                if (record.at == null || !record.stillVisible()) discard += key
                else {
                    record.isRetiring = true
                    record.stillVisible = { false }
                    record.retireAlpha = 1f
                    retiring.add(record)
                }
            }
        }
        for (key in discard) live.remove(key)?.let { record ->
            retiring.remove(record)
            graphics.releaseGraphicsLayer(record.layer)
        }
    }

    fun tick(seconds: Float) {
        if (retiring.isEmpty()) return
        retiring.forEach { it.retireAlpha = toolbarRetirementOpacity(it.retireAlpha, seconds) }
        fade += 1f
        val finished = retiring.filter { it.retireAlpha <= 0f }
        if (finished.isNotEmpty()) {
            retiring.removeAll(finished.toSet())
            live.entries.removeAll { item -> item.value in finished }
            finished.forEach { graphics.releaseGraphicsLayer(it.layer) }
        }
    }

    val running get() = retiring.isNotEmpty()

    fun render(scope: androidx.compose.ui.graphics.drawscope.DrawScope) = with(scope) {
        fade // invalidate draw, without asking for a new measure
        val origin = root?.takeIf { it.isAttached }?.positionInWindow() ?: return@with
        for (record in retiring) {
            val pos = record.at ?: continue
            val relative = pos - origin
            if (!relative.isValid()) continue
            record.layer.alpha = record.retireAlpha
            translate(relative.x, relative.y) { drawLayer(record.layer) }
        }
    }

    fun close() {
        live.values.forEach { graphics.releaseGraphicsLayer(it.layer) }
        live.clear()
        retiring.clear()
        root = null
    }
}

private class ToolbarCapturePosition { var coords: LayoutCoordinates? = null }

private val Modifier.blockPendingToolbarInput: Modifier
    get() = focusProperties { canFocus = false }.clearAndSetSemantics { hideFromAccessibility() }
        .pointerInput(Unit) {
            awaitEachGesture {
                var anyPressed: Boolean
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    anyPressed = event.changes.any { it.pressed }
                    event.changes.forEach { it.consume() }
                } while (anyPressed)
            }
        }

/**
 * Measurements drive the group width and the true action nodes' positions. A newcomer
 * only starts fading in once the real gap can accept its entire hit rectangle, in either direction.
 */
/** Endpoint's actual resting width, not the animated or retiring footprint. */
val LocalGlasmioToolbarNaturalWidth = staticCompositionLocalOf<((Int) -> Unit)?> { null }

@Composable
fun GlasmioRetainedToolbarActions(slots: List<GlasmioToolbarSlot>, modifier: Modifier = Modifier) {
    val reportNaturalWidth = LocalGlasmioToolbarNaturalWidth.current
    var naturalWidth by remember { mutableIntStateOf(-1) }
    if (reportNaturalWidth != null) {
        val resolvedWidth = naturalWidth
        if (resolvedWidth >= 0) SideEffect { reportNaturalWidth(resolvedWidth) }
    }
    val keys = slots.map { it.key }
    val signature = slots.map { it.key to it.visualKey }
    val pulse = LocalDesktopToolbarPulse.current
    require(keys.distinct().size == keys.size) { "Duplicate toolbar slot keys" }
    val store = remember { ToolbarRowPresentation() }
    val graphics = LocalGraphicsContext.current
    val exit = remember(graphics) { ToolbarExitLayers(graphics) }
    DisposableEffect(exit) { onDispose(exit::close) }
    val entries = keys.map(store::slot)
    var revision by remember { mutableIntStateOf(0) }
    SideEffect {
        store.retain(keys)
        exit.retain(keys.toSet())
    }
    LaunchedEffect(revision, signature, pulse) {
        val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        fun moving() = pulse?.settled == false || exit.running || !store.width.settled || entries.any { !it.offset.settled || !it.reveal.settled }
        if (scale <= 0f) {
            store.width.snap()
            entries.forEach { it.settle() }
            exit.tick(toolbarRetirementSeconds)
            pulse?.snap()
        } else if (moving()) {
            var last = withFrameNanos { it }
            while (moving()) {
                val now = withFrameNanos { it }
                val dt = ((now - last) / 1_000_000_000f / scale).coerceIn(0f, 1f)
                store.width.advance(dt)
                entries.forEach { it.advance(dt) }
                exit.tick(dt)
                pulse?.step(dt)
                last = now
            }
        }
    }
    Layout(modifier = modifier.onGloballyPositioned { exit.root = it }
        .drawWithContent { exit.render(this); drawContent() }, content = {
        slots.forEachIndexed { index, slot -> key(slot.key) {
            val entry = entries[index]
            val coordinates = remember { ToolbarCapturePosition() }
            // Keep an entering button's own material until it can join the toolbar union.
            val group = LocalDesktopToolbarGroup.current
            val parentActive = LocalBottomControlContactMemberActive.current
            val fullyShown by remember(entry) {
                androidx.compose.runtime.derivedStateOf { entry.placed && entry.reveal.position >= .995f }
            }
            CompositionLocalProvider(
                LocalDesktopToolbarGroup provides group.takeIf { fullyShown },
                LocalBottomControlContactMemberActive provides { parentActive() && entry.placed },
            ) {
                Box(
                    Modifier.then(if (fullyShown) Modifier else Modifier.blockPendingToolbarInput)
                        .graphicsLayer { alpha = entry.reveal.position.coerceIn(0f, 1f) }
                        .onGloballyPositioned { coordinates.coords = it }
                        .drawWithContent {
                            val at = coordinates.coords?.takeIf { it.isAttached }?.positionInWindow()
                            // Limit occupied recording to this button. A surface larger than a toolbar
                            // slot should not silently allocate another full-window offscreen target.
                            if (!fullyShown || at == null || size.width < 1f || size.height < 1f ||
                                size.width > 420.dp.toPx() || size.height > 92.dp.toPx()) {
                                drawContent()
                            } else {
                                val original = this
                                val context = Density(density, fontScale)
                                val bounds = IntSize(size.width.roundToInt(), size.height.roundToInt())
                                val saved = exit.capture(slot.key, at, {
                                    entry.placed && entry.reveal.position >= .995f
                                }) { layer ->
                                    layer.record(context, layoutDirection, bounds) {
                                        val canvas = original.drawContext.canvas
                                        original.drawContext.canvas = drawContext.canvas
                                        try { original.drawContent() } finally { original.drawContext.canvas = canvas }
                                    }
                                }
                                drawLayer(saved)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) { slot.content() }
            }
        } }
    }) { ms, constraints ->
        val child = constraints.copy(minWidth = 0, minHeight = 0)
        val parts = ms.map { it.measure(child) }
        val gap = 8.dp.roundToPx()
        val origins = toolbarSlotOrigins(parts.map { it.width }, gap)
        val oldSignature = store.lastSignature
        val offsets = keys.zip(origins).toMap()
        val shapeChanged = pulse != null && oldSignature != null && oldSignature != signature
        if (shapeChanged) {
            pulse?.trigger()
            pulse?.measuredOffsets(store.lastOffsets, offsets, density)
        }
        store.lastSignature = signature
        store.lastOffsets = offsets
        val width = (origins.lastOrNull()?.plus(parts.last().width) ?: 0).coerceIn(constraints.minWidth, constraints.maxWidth)
        if (reportNaturalWidth != null) naturalWidth = width
        var changed = store.width.retarget(width.toFloat()) || shapeChanged
        origins.forEachIndexed { i, x -> if (entries[i].offset.retarget(x.toFloat())) changed = true }
        store.didMeasure = true
        if (changed) revision++
        // During shrink, don't cut off the old controls while they catch up with the moving edge.
        val incumbentsRight = parts.indices.filter { entries[it].incumbent }.maxOfOrNull {
            entries[it].offset.position.roundToInt().coerceAtLeast(0) + parts[it].width
        } ?: 0
        val w = maxOf(store.width.position.roundToInt(), incumbentsRight)
            .coerceIn(constraints.minWidth, constraints.maxWidth)
        val h = (parts.maxOfOrNull { it.height } ?: 0).coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(w, h) {
            val bounds = parts.indices.map { ToolbarSlotInterval(
                entries[it].offset.position.roundToInt().coerceAtLeast(0), parts[it].width,
            ) }
            val incumbents = entries.indices.filter { entries[it].incumbent }.toSet()
            val priority = entries.indices.sortedWith(compareBy({ it !in incumbents }, { entries[it].ordinal }))
            val safe = toolbarSafePlacements(bounds, priority, w, gap, incumbents)
            var visibilityChanged = false
            parts.forEachIndexed { i, item ->
                val allowed = i in safe
                if (entries[i].show(allowed)) visibilityChanged = true
                if (allowed) item.placeRelative(bounds[i].left, (h - item.height) / 2)
            }
            if (visibilityChanged) revision++
        }
    }
}

/** The single interactive button lives outside this draw-only glyph transition. */
@Composable
fun BoxScope.GlasmioToolbarGlyphTransition(
    visualKey: String,
    glyph: @Composable BoxScope.(String) -> Unit,
) {
    AnimatedContent(
        visualKey, modifier = Modifier.fillMaxSize().clearAndSetSemantics {},
        transitionSpec = {
            val spec = spring<Float>(dampingRatio = toolbarSlotDamping, stiffness = toolbarSlotOmega * toolbarSlotOmega)
            fadeIn(spec) togetherWith fadeOut(spec)
        }, label = "ToolbarVisualKey",
    ) { visual -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { glyph(visual) } }
}

/** Glyph replacement never duplicates pointer, focus or accessibility ownership. */
@Composable
fun GlasmioToolbarVisualIconButton(
    icon: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    GlasmioIconButton(onClick, modifier.then(
        Modifier.toolbarIconDescription(description),
    ), enabled = enabled) {
        GlasmioToolbarGlyphTransition(icon) { visual ->
            io.github.lladlam.winglass.icons.SfIcon(visual, null, Modifier.align(Alignment.Center),
                androidx.compose.material3.LocalContentColor.current, 20.dp)
        }
    }
}

private fun Modifier.toolbarIconDescription(description: String): Modifier =
    semantics { contentDescription = description }
