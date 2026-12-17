// The moving source foreground follows Glasmio's source opacity, zoom and blur tracks.
// Reference: Glasmio c0c1950, Copyright 2026 NEORUAA (Apache-2.0).
package io.github.lladlam.winglass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import io.github.lladlam.winglass.glass.GlasmioMenuAnchorState
import androidx.compose.ui.layout.positionInWindow
import io.github.lladlam.winglass.glass.LiquidMenuMorphFrame
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Surface
import kotlin.math.roundToInt

internal val LocalMenuAnchorPortal = staticCompositionLocalOf<DesktopMenuAnchorPortal?> { null }

internal class DesktopMenuAnchorPortal(
    val wantsCapture: () -> Boolean,
    val paintsInOverlay: () -> Boolean,
    private val acceptsKey: (Any) -> Boolean = { true },
    external: Boolean = false,
    private val traceGroup: Boolean = false,
    private val completeKeys: Set<Any>? = null,
) : AutoCloseable {
    private val trace = external && java.lang.Boolean.getBoolean("winglass.qa.traceExternalForeground")
    private data class Layer(val surface: Surface, val topLeft: Offset)
    private val layers = LinkedHashMap<Any, Layer>()
    private val ready = mutableStateMapOf<Any, Unit>()
    fun hasAll(keys: Set<Any>): Boolean = keys.isNotEmpty() && keys.all { it in ready }

    fun capture(key: Any, scope: ContentDrawScope, origin: Offset): Boolean {
        val w = scope.size.width.roundToInt()
        val h = scope.size.height.roundToInt()
        if (w <= 0 || h <= 0 || w.toLong() * h > 1_048_576) return false
        val old = layers[key]?.surface
        val target = if (old != null && old.width == w && old.height == h) old else {
            old?.close()
            Surface.makeRasterN32Premul(w, h)
        }
        layers[key] = Layer(target, origin)
        target.canvas.clear(0)
        val canvas = scope.drawContext.canvas
        scope.drawContext.canvas = target.canvas.asComposeCanvas()
        try { scope.drawContent() } finally { scope.drawContext.canvas = canvas }
        if (key !in ready) ready[key] = Unit
        if (trace) println("EXTERNAL_FOREGROUND_CAPTURE $w $h ${origin.x} ${origin.y}")
        return true
    }

    fun draw(scope: DrawScope, source: Rect, frame: LiquidMenuMorphFrame, viewportOrigin: Offset) {
        val lobe = frame.sourceLobe ?: return
        if (completeKeys != null && !hasAll(completeKeys)) return
        if (frame.sourceOpacity < .004f || source.isEmpty || layers.isEmpty()) return
        val transform = desktopMenuContentTransform(source, lobe, frame.sourceZoom)
        val sx = transform.scale.x
        val sy = transform.scale.y
        val canvas = scope.drawContext.canvas.skiaCanvas
        for ((key, layer) in layers) {
            if (!acceptsKey(key)) continue
            val relative = layer.topLeft - source.topLeft
            val pos = transform.topLeft - viewportOrigin + Offset(relative.x * sx, relative.y * sy)
            val src = layer.surface
            if (traceGroup) println("GROUP_FOREGROUND_PAINT ${frame.sourceOpacity} ${pos.x} ${pos.y}")
            if (trace) println("EXTERNAL_FOREGROUND_PAINT ${frame.sourceOpacity} ${pos.x} ${pos.y} $sx $sy")
            canvas.save()
            try {
                canvas.translate(pos.x, pos.y)
                canvas.scale(sx, sy)
                src.makeImageSnapshot().use { image ->
                    Paint().use { paint ->
                        paint.alpha = (255 * frame.sourceOpacity).roundToInt().coerceIn(0, 255)
                        if (frame.sourceBlur > .08f) {
                            ImageFilter.makeBlur((frame.sourceBlur / sx).coerceAtMost(24f),
                                (frame.sourceBlur / sy).coerceAtMost(24f), FilterTileMode.DECAL).use {
                                paint.imageFilter = it
                                canvas.drawImage(image, 0f, 0f, paint)
                            }
                        } else canvas.drawImage(image, 0f, 0f, paint)
                    }
                }
            } finally { canvas.restore() }
        }
    }

    fun release(key: Any) { ready.remove(key); layers.remove(key)?.surface?.close() }

    override fun close() {
        layers.values.forEach { it.surface.close() }
        layers.clear()
        ready.clear()
    }
}

/** The grouped portal only captures button content; hover, focus, and glass stay outside it. */
@Composable
internal fun Modifier.retainToolbarMenuForeground(group: DesktopToolbarGroup, key: Any): Modifier {
    val position = remember(group, key) { MenuAnchorPosition() }
    val transfer = group.menuTransfer?.takeIf { key in it.keys } ?: return this
    DisposableEffect(transfer.portal, key) { onDispose { transfer.portal.release(key) } }
    return onGloballyPositioned { position.origin = it.positionInWindow() }.drawWithContent {
        val origin = position.origin
        val portal = transfer.portal
        val retained = origin != null && portal.wantsCapture() && portal.capture(key, this, origin)
        if (!retained) portal.release(key)
        if (!retained || !transfer.replacesLive) drawContent()
    }
}

private class MenuAnchorPosition { var origin: Offset? = null }

@Composable
internal fun Modifier.retainMenuAnchorForeground(): Modifier {
    val portal = LocalMenuAnchorPortal.current ?: return this
    val key = remember(portal) { Any() }
    val position = remember(portal) { MenuAnchorPosition() }
    DisposableEffect(portal, key) { onDispose { portal.release(key) } }
    return onGloballyPositioned { position.origin = it.positionInWindow() }.drawWithContent {
        val origin = position.origin
        if (!portal.wantsCapture() || origin == null) {
            portal.release(key)
            drawContent()
        } else {
            val retained = portal.capture(key, this, origin)
            if (!retained || !portal.paintsInOverlay()) drawContent()
        }
    }
}


/** Capture only the explicitly registered header glyph, never the button material or layout. */
@Composable
internal fun Modifier.retainExternalMenuAnchorForeground(state: GlasmioMenuAnchorState, owner: Any): Modifier {
    val portal = state.foregroundPortalFor(owner) ?: return this
    val position = remember(portal, owner) { MenuAnchorPosition() }
    DisposableEffect(portal, owner) { onDispose { portal.release(owner) } }
    return onGloballyPositioned { position.origin = it.positionInWindow() }.drawWithContent {
        val origin = position.origin
        if (origin == null || !portal.wantsCapture() || !state.ownsForeground(owner)) {
            portal.release(owner)
            drawContent()
        } else {
            val retained = portal.capture(owner, this, origin)
            if (!retained) portal.release(owner)
            // Only hand over the glyph after this draw actually produced a valid raster.
            if (!retained || !portal.paintsInOverlay()) drawContent()
        }
    }
}
