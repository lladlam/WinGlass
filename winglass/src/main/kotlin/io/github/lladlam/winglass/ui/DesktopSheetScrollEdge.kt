// Reveal channels and separable blur follow Glasmio c0c1950 (Apache-2.0).
package io.github.lladlam.winglass.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.BackdropFrame
import io.github.lladlam.winglass.GlassWorkingPrecision
import io.github.lladlam.winglass.LocalGlassDynamicRange
import io.github.lladlam.winglass.makeSurface
import io.github.lladlam.winglass.glass.render.Backdrop
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import kotlin.math.ceil
import kotlin.math.roundToInt

internal val desktopSheetScrollFeather = 34.dp
internal val desktopSheetScrollCaptureGuard = 48.dp

internal fun desktopSheetScrollBand(height: Float, header: Float, guard: Float): Int =
    if (!height.isFinite() || !header.isFinite() || !guard.isFinite() || header <= 0f || height <= 0f) 0
    else minOf(height, ceil(header + guard.coerceAtLeast(0f))).toInt()

internal fun desktopSheetScrollMaskStart(reveal: Float): Float =
    1f - .75f * (if (reveal.isFinite()) reveal.coerceIn(0f, 1f) else 0f)

private val LocalSheetScrollPosition = compositionLocalOf<(() -> Long)?> { null }

/**
 * Associate a [GlasmioBottomSheet] with its lazy list so direct calls such as
 * [LazyListState.scrollToItem] also update its top-bar optics. Wrap the sheet
 * and pass the same state to the LazyColumn inside. Gesture scrolling needs
 * no registration. The position is read only during active optical draws.
 */
@Composable
fun GlasmioSheetScrollSource(state: LazyListState, content: @Composable () -> Unit) {
    val position = remember(state) {
        { (state.firstVisibleItemIndex.toLong() shl 32) or (state.firstVisibleItemScrollOffset.toLong() and 0xffffffffL) }
    }
    CompositionLocalProvider(LocalSheetScrollPosition provides position, content = content)
}

/** Associate a sheet with its vertical [ScrollState] for programmatic scrolling. */
@Composable
fun GlasmioSheetScrollSource(state: ScrollState, content: @Composable () -> Unit) {
    val position = remember(state) { { state.value.toLong() } }
    CompositionLocalProvider(LocalSheetScrollPosition provides position, content = content)
}

internal class SheetScrollBand(
    private val precision: GlassWorkingPrecision,
    private val position: (() -> Long)?,
    private val rebound: DesktopSheetContentOverscroll,
    private val scope: CoroutineScope,
) : AutoCloseable {
    private val revision = mutableLongStateOf(0L)
    private var serial = 0L
    private val published = mutableLongStateOf(0L)
    private var publishedSerial = 0L
    private var sampledPosition: Long? = null
    private var sampledRebound = 0f
    private var pending: Job? = null

    fun observeScrollDrawRevision() {
        revision.longValue
        position?.invoke()
        rebound.displacement
    }

    fun invalidateIfMissing(position: Long?, displacement: Float) {
        // A child placement/layer can change without replaying this parent draw.
        // Schedule only changed visuals, including the final zero of the spring.
        if (position != sampledPosition || displacement != sampledRebound) revision.longValue = ++serial
    }

    private fun publishPosition() {
        val key = position?.invoke()
        val displacement = rebound.displacement
        if (key == sampledPosition && displacement == sampledRebound) return
        sampledPosition = key
        sampledRebound = displacement
        if (pending?.isActive == true) return
        // A direct jump can invalidate a retained control before the sheet
        // records the new backdrop. Notify it only after the new strip exists.
        // No observable write in the producer and no repeated idle polling.
        pending = scope.launch {
            yield()
            published.longValue = ++publishedSerial
        }
    }
    val scrollObserver = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (consumed.y.isFinite() && consumed.y != 0f) revision.longValue = ++serial
            return Offset.Zero
        }
    }
    private val frame = BackdropFrame(precision).apply {
        observeDrawRevision = {
            revision.longValue
            published.longValue
        }
    }
    val chromeBackdrop = Backdrop(frame)

    fun locate(coordinates: LayoutCoordinates) { frame.sourceCoordinates = coordinates }
    val coordinates get() = frame.sourceCoordinates
    private var lowResolution: Surface? = null
    private var horizontal: Surface? = null
    private var captures = 0
    private val trace = java.lang.Boolean.getBoolean("winglass.qa.traceTopTabOptics")

    fun clearFrame() { frame.releaseBuffer() }

    fun acquire(w: Int, h: Int): Surface {
        // Drop the published image before writing; avoid copy-on-write of the strip.
        frame.shader = null
        return frame.bufferFor(w, h)
    }

    fun blur(layer: Surface, canvas: org.jetbrains.skia.Canvas, sweep: Float, radius: Float, reveal: Float) {
        val start = if (trace) System.nanoTime() else 0L
        val w = layer.width
        val h = layer.height
        val sw = (w + 1) / 2
        val sh = (h + 1) / 2
        val sx = sw.toFloat() / w.toFloat()
        val sy = sh.toFloat() / h.toFloat()
        val low = reusable(lowResolution, sw, sh).also { lowResolution = it }
        val scratch = reusable(horizontal, sw, sh).also { horizontal = it }
        layer.makeImageSnapshot().use { original ->
            // Like Glasmio, the controls see the body before progressive blur. They
            // apply their own optics. The same snapshot feeds the displayed blur.
            // Publish in draw order without an observer writing Compose state.
            frame.shader = original.makeShader(FilterTileMode.DECAL, FilterTileMode.DECAL, SamplingMode.LINEAR)
            publishPosition()
            canvas.drawImage(original, 0f, 0f)
            // As on the reference platform, blur the band at half resolution.
            // The original still supplies all unfiltered edges and the reveal-off image.
            original.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR).use { input ->
                low.canvas.save()
                try {
                    low.canvas.scale(sx, sy)
                    paintStrip(low.canvas, input, w.toFloat(), h.toFloat(), replace = true)
                } finally {
                    low.canvas.restore()
                }
            }
        }
        low.makeImageSnapshot().use { coarse ->
            coarse.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR).use { input ->
                desktopSheetProgressiveShader(input, false, sw.toFloat(), sweep * sy, radius * sx, reveal).use { pass ->
                    paintStrip(scratch.canvas, pass, sw.toFloat(), sh.toFloat(), replace = true)
                }
            }
        }
        scratch.makeImageSnapshot().use { softened ->
            softened.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR).use { input ->
                desktopSheetProgressiveShader(input, true, sh.toFloat(), sweep * sy, radius * sy, reveal).use { pass ->
                    canvas.save()
                    try {
                        // Evaluate the vertical pass in the same coarse coordinates and
                        // let linear shader sampling reconstruct the image on the scene.
                        canvas.scale(1f / sx, 1f / sy)
                        paintStrip(canvas, pass, sw.toFloat(), sweep * sy, replace = false)
                    } finally {
                        canvas.restore()
                    }
                }
            }
        }
        if (trace) println("SHEET_SCROLL_BAND capture=${++captures} pixels=${w}x$h gaussian=${sw}x$sh ns=${System.nanoTime()-start}")
    }

    private fun reusable(old: Surface?, width: Int, height: Int): Surface {
        if (old != null && old.width == width && old.height == height) return old
        old?.close()
        return precision.makeSurface(width, height)
    }

    private fun paintStrip(
        canvas: org.jetbrains.skia.Canvas,
        shader: org.jetbrains.skia.Shader,
        width: Float,
        height: Float,
        replace: Boolean,
    ) {
        Paint().use { paint ->
            if (replace) paint.blendMode = org.jetbrains.skia.BlendMode.SRC
            paint.shader = shader
            canvas.drawRect(Rect.makeWH(width, height), paint)
        }
    }

    override fun close() {
        pending?.cancel()
        frame.sourceCoordinates = null
        clearFrame()
        lowResolution?.close(); lowResolution = null
        horizontal?.close(); horizontal = null
    }
}

@Composable
internal fun rememberSheetScrollBand(rebound: DesktopSheetContentOverscroll): SheetScrollBand {
    val precision = LocalGlassDynamicRange.current.workingPrecision
    val position = LocalSheetScrollPosition.current
    val scope = rememberCoroutineScope()
    val band = remember(precision, position, rebound, scope) { SheetScrollBand(precision, position, rebound, scope) }
    LaunchedEffect(band) {
        snapshotFlow { position?.invoke() to rebound.displacement }.collect { (key, displacement) ->
            band.invalidateIfMissing(key, displacement)
        }
    }
    DisposableEffect(band) { onDispose { band.close() } }
    return band
}

internal fun Modifier.desktopSheetScrollEdge(
    band: SheetScrollBand,
    backdrop: Backdrop?,
    header: Dp,
    reveal: Float,
    solidBase: Color? = null,
): Modifier = nestedScroll(band.scrollObserver).onGloballyPositioned(band::locate).drawWithContent {
    // A LazyColumn can scroll by updating its own retained layer, without
    // redrawing this enclosing strip. Consume no motion, only observe it.
    band.observeScrollDrawRevision()
    val headerPx = header.toPx()
    val w = size.width.roundToInt()
    val h = desktopSheetScrollBand(size.height, headerPx, desktopSheetScrollCaptureGuard.toPx())
    val coords = band.coordinates
    val source = backdrop?.takeIf { it.canRead(coords) }
    if (w <= 0 || h <= 0 || w.toLong() * h > 2_097_152L || (source == null && solidBase == null)) {
        band.clearFrame()
        drawContent()
        return@drawWithContent
    }
    val height = h.toFloat()
    val canvas = drawContext.canvas
    // Only the upper strip gets a raster target. The rest stays in the scene
    // at full detail. The two draws have disjoint clip bounds.
    clipRect(top = height) { this@drawWithContent.drawContent() }
    val layer = band.acquire(w, h)
    layer.canvas.clear(0)
    val offscreen = layer.canvas.asComposeCanvas()
    try {
        drawContext.canvas = offscreen
        clipRect(bottom = height) {
            if (source != null) with(source) { drawBackdrop(this@drawWithContent, coords) }
            else if (solidBase != null) drawRect(solidBase, size = Size(w.toFloat(), height))
            val mask = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = desktopSheetScrollMaskStart(reveal)), Color.White),
                endY = headerPx,
            )
            // The mask reaches white at the header's lower edge and stays
            // white through the guard, so the foreground strip is drawn once.
            offscreen.saveLayer(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, height),
                androidx.compose.ui.graphics.Paint())
            try {
                this@drawWithContent.drawContent()
                drawRect(mask, size = Size(size.width, height), blendMode = BlendMode.DstIn)
            } finally {
                offscreen.restore()
            }
        }
    } finally {
        drawContext.canvas = canvas
    }
    band.blur(layer, canvas.skiaCanvas,
        sweep = minOf(height, headerPx + desktopSheetScrollFeather.toPx()), radius = 10.dp.toPx(), reveal = reveal)
}
