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
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import io.github.lladlam.winglass.glass.GlasmioMenuAnchorState
import io.github.lladlam.winglass.glass.LiquidMenuMorphFrame
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Matrix33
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
    private data class Layer(
        val surface: Surface, val topLeft: Offset, val livePlacement: (() -> ToolbarGlyphPlacement?)?,
        val sourceLight: (() -> ToolbarSharedPress?)?,
    )
    private val layers = LinkedHashMap<Any, Layer>()
    private val ready = mutableStateMapOf<Any, Unit>()
    fun hasAll(keys: Set<Any>): Boolean = keys.isNotEmpty() && keys.all { it in ready }
    fun paintsOwner(key: Any): Boolean = paintsInOverlay() && key in ready && acceptsKey(key)
    fun externalOpeningLight(): ToolbarSharedPress? =
        layers.entries.firstOrNull { paintsOwner(it.key) }?.value?.sourceLight?.invoke()
    fun hasExternalOpeningLightOwner(): Boolean = layers.entries.any {
        it.value.sourceLight != null && paintsOwner(it.key)
    }

    fun capture(
        key: Any, scope: ContentDrawScope, origin: Offset,
        sourceLight: (() -> ToolbarSharedPress?)? = null,
        livePlacement: (() -> ToolbarGlyphPlacement?)? = null,
    ): Boolean {
        val w = scope.size.width.roundToInt()
        val h = scope.size.height.roundToInt()
        if (w <= 0 || h <= 0 || w.toLong() * h > 1_048_576) return false
        val old = layers[key]?.surface
        val target = if (old != null && old.width == w && old.height == h) old else {
            old?.close()
            Surface.makeRasterN32Premul(w, h)
        }
        layers[key] = Layer(target, origin, livePlacement, sourceLight)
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
            val placement = if (layer.livePlacement != null) {
                layer.livePlacement() ?: continue
            } else ToolbarGlyphPlacement(layer.topLeft)
            val projected = placement.intoMenu(source, transform.topLeft - viewportOrigin, Offset(sx, sy))
            val pos = projected.origin
            val actualX = projected.xAxis.getDistance()
            val actualY = projected.yAxis.getDistance()
            if (actualX < .001f || actualY < .001f) continue
            val src = layer.surface
            if (traceGroup) println("GROUP_FOREGROUND_PAINT ${frame.sourceOpacity} ${pos.x} ${pos.y} $actualX $actualY")
            if (trace) println("EXTERNAL_FOREGROUND_PAINT ${frame.sourceOpacity} ${pos.x} ${pos.y} $actualX $actualY")
            canvas.save()
            try {
                if (layer.livePlacement == null) {
                    canvas.translate(pos.x, pos.y)
                    canvas.scale(sx, sy)
                } else canvas.concat(Matrix33(projected.xAxis.x, projected.yAxis.x, pos.x,
                    projected.xAxis.y, projected.yAxis.y, pos.y, 0f, 0f, 1f))
                src.makeImageSnapshot().use { image ->
                    Paint().use { paint ->
                        paint.alpha = (255 * frame.sourceOpacity).roundToInt().coerceIn(0, 255)
                        if (frame.sourceBlur > .08f) {
                            ImageFilter.makeBlur((frame.sourceBlur / actualX).coerceAtMost(24f),
                                (frame.sourceBlur / actualY).coerceAtMost(24f), FilterTileMode.DECAL).use {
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
    return onGloballyPositioned { position.coordinates = it }.drawWithContent {
        val coordinates = position.coordinates?.takeIf { it.isAttached }
        val origin = coordinates?.localToWindow(Offset.Zero)
        val portal = transfer.portal
        val d = density
        val retained = coordinates != null && origin != null && origin.isValid() && portal.wantsCapture() &&
            portal.capture(key, this, origin) { group.topGlyphPlacement(key, coordinates, d) }
        if (!retained) portal.release(key)
        if (!retained || !transfer.replacesLive) drawContent()
    }
}

private class MenuAnchorPosition {
    var coordinates: LayoutCoordinates? = null
}

/** The raster has local, unlifted pixels. Compose their live axes with the menu morph once. */
internal data class ToolbarGlyphPlacement(
    val origin: Offset, val xAxis: Offset = Offset(1f, 0f), val yAxis: Offset = Offset(0f, 1f),
) {
    fun lifted(center: Offset, transform: DesktopButtonTransform): ToolbarGlyphPlacement {
        fun project(p: Offset) = Offset(p.x * transform.scaleX, p.y * transform.scaleY)
        return ToolbarGlyphPlacement(center + transform.translation + project(origin - center),
            project(xAxis), project(yAxis))
    }

    fun intoMenu(source: Rect, destination: Offset, scale: Offset): ToolbarGlyphPlacement {
        fun project(p: Offset) = Offset(p.x * scale.x, p.y * scale.y)
        return ToolbarGlyphPlacement(destination + project(origin - source.topLeft), project(xAxis), project(yAxis))
    }
}

internal fun toolbarGlyphPlacement(coordinates: LayoutCoordinates): ToolbarGlyphPlacement? {
    if (!coordinates.isAttached) return null
    val origin = coordinates.localToWindow(Offset.Zero)
    // A longer basis avoids precision cancellation in large, high-DPI windows.
    val x = (coordinates.localToWindow(Offset(16f, 0f)) - origin) / 16f
    val y = (coordinates.localToWindow(Offset(0f, 16f)) - origin) / 16f
    return if (origin.isValid() && x.isValid() && y.isValid() &&
        kotlin.math.abs(x.x * y.y - x.y * y.x) > .00001f
    ) ToolbarGlyphPlacement(origin, x, y) else null
}

@Composable
internal fun Modifier.retainMenuAnchorForeground(): Modifier {
    val portal = LocalMenuAnchorPortal.current ?: return this
    val key = remember(portal) { Any() }
    val position = remember(portal) { MenuAnchorPosition() }
    DisposableEffect(portal, key) { onDispose { portal.release(key) } }
    return onGloballyPositioned { position.coordinates = it }.drawWithContent {
        val coords = position.coordinates?.takeIf { it.isAttached }
        val origin = coords?.localToWindow(Offset.Zero)?.takeIf { it.isValid() }
        if (!portal.wantsCapture() || origin == null) {
            portal.release(key)
            drawContent()
        } else {
            val retained = portal.capture(key, this, origin) { coords?.let(::toolbarGlyphPlacement) }
            if (!retained || !portal.paintsInOverlay()) drawContent()
        }
    }
}


/** Capture only the explicitly registered header glyph, never the button material or layout. */
@Composable
internal fun Modifier.retainExternalMenuAnchorForeground(
    state: GlasmioMenuAnchorState, owner: Any, light: (() -> ToolbarSharedPress?)? = null,
): Modifier {
    val portal = state.foregroundPortalFor(owner) ?: return this
    val position = remember(portal, owner) { MenuAnchorPosition() }
    DisposableEffect(portal, owner) { onDispose { portal.release(owner) } }
    return onGloballyPositioned { position.coordinates = it }.drawWithContent {
        val coords = position.coordinates?.takeIf { it.isAttached }
        val origin = coords?.localToWindow(Offset.Zero)?.takeIf { it.isValid() }
        if (origin == null || !portal.wantsCapture() || !state.ownsForeground(owner)) {
            portal.release(owner)
            drawContent()
        } else {
            val retained = portal.capture(owner, this, origin, sourceLight = light) { coords?.let(::toolbarGlyphPlacement) }
            if (!retained) portal.release(owner)
            // Only hand over the glyph after this draw actually produced a valid raster.
            if (!retained || !portal.paintsInOverlay()) drawContent()
        }
    }
}
