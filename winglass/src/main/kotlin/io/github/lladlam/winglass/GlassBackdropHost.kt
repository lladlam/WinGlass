package io.github.lladlam.winglass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import io.github.lladlam.winglass.glass.LocalBlurBackdrop
import io.github.lladlam.winglass.glass.LocalGlassBackdrop
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.ui.GlasmioOverlayHost
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Shader
import org.jetbrains.skia.Surface
import kotlin.math.roundToInt

internal class BackdropFrame(
    val workingRange: GlassWorkingPrecision = GlassWorkingPrecision.Sdr8,
    val retainMenuPaint: Boolean = false,
) {
    // A bounded producer can invalidate its retained consumers before the scene
    // draw. Raster uploads themselves never write observable state.
    var observeDrawRevision: (() -> Unit)? = null
    var hostContentChanges: GlassHostContentChanges? = null
    var sourceCoordinates: LayoutCoordinates? = null
    // Local pixel origin within a consumer raster that includes an optical margin.
    var sampleOffset: androidx.compose.ui.geometry.Offset = androidx.compose.ui.geometry.Offset.Zero
    var shader: Shader? = null
        set(value) {
            opticalMips.clearFrame()
            field?.close()
            field = value
        }
    private var buffer: Surface? = null
    private var drawnHostSnapshots = 0
    private val hostObservers = LinkedHashSet<() -> Unit>()

    fun observeHostFrame(observer: () -> Unit): () -> Unit {
        hostObservers += observer
        return { hostObservers -= observer }
    }

    fun publishHostFrame() {
        if (TraceHostCapture) println("WG_HOST_CAPTURE host=${System.identityHashCode(this)} count=${++drawnHostSnapshots}")
        if (hostObservers.isNotEmpty()) hostObservers.toList().forEach { it() }
    }
    val opticalMips = DesktopGlassMipPyramid()

    fun sourceLevel(): DesktopGlassLevel? {
        val source = shader ?: return null
        val surface = buffer ?: return null
        return DesktopGlassLevel(source, surface.width, surface.height, workingRange)
    }

    fun bufferFor(width: Int, height: Int): Surface {
        val current = buffer
        if (current != null && current.width == width && current.height == height) return current
        val replacement = workingRange.makeSurface(width, height)
        current?.close()
        buffer = replacement
        return replacement
    }

    fun releaseBuffer() {
        shader = null
        opticalMips.close()
        buffer?.close()
        buffer = null
    }
}

internal val LocalBackdropFrame = staticCompositionLocalOf<BackdropFrame?> { null }

/**
 * Captures application content so the overlay's glass can sample it.
 * Use an opaque background in [sampledContent]. Place glass only in [overlayContent].
 * The source and overlay must be in the same window and draw pass.
 */
@Composable
fun GlassBackdropHost(
    modifier: Modifier = Modifier,
    sampledContent: @Composable BoxScope.() -> Unit,
    overlayContent: @Composable BoxScope.() -> Unit,
) = GlassBackdropHostImpl(modifier, null, sampledContent, overlayContent)

/**
 * Retain menu paint separately from this explicitly tracked source. In [observeSourceMotion],
 * read any state that changes a sampled child's graphics-layer properties without making it redraw.
 * Ordinary draw and composition changes still use the normal capture path. Pass an empty callback
 * only if the source has no independently animated descendant layer properties.
 */
@Composable
fun GlassBackdropHostWithTrackedSource(
    modifier: Modifier = Modifier,
    observeSourceMotion: () -> Unit,
    sampledContent: @Composable BoxScope.() -> Unit,
    overlayContent: @Composable BoxScope.() -> Unit,
) = GlassBackdropHostImpl(modifier, observeSourceMotion, sampledContent, overlayContent)

@Composable
private fun GlassBackdropHostImpl(
    modifier: Modifier,
    observeSourceMotion: (() -> Unit)?,
    sampledContent: @Composable BoxScope.() -> Unit,
    overlayContent: @Composable BoxScope.() -> Unit,
) {
    val workingRange = LocalGlassDynamicRange.current.workingPrecision
    val tracked = observeSourceMotion != null
    val frame = remember(workingRange, tracked) { BackdropFrame(workingRange, retainMenuPaint = tracked) }
    val backdrop = remember(frame) { Backdrop(frame) }
    val scope = rememberCoroutineScope()
    val contentChanges = remember(frame, scope) { GlassHostContentChanges(scope) }
    DisposableEffect(frame, contentChanges) {
        frame.hostContentChanges = contentChanges
        onDispose { frame.hostContentChanges = null; contentChanges.close() }
    }
    val sample = !LocalGlassAppearance.current.reduceTransparency
    DisposableEffect(frame, sample) {
        onDispose { frame.releaseBuffer() }
    }
    GlasmioOverlayHost(modifier) {
        Box(
            Modifier.onGloballyPositioned { frame.sourceCoordinates = it }
                .drawWithContent {
                    if (sample && size.width > 0f && size.height > 0f) {
                        observeSourceMotion?.invoke()
                        val canvas = drawContext.canvas
                        val buffer = frame.bufferFor(size.width.roundToInt(), size.height.roundToInt())
                        buffer.canvas.clear(0)
                        drawContext.canvas = buffer.canvas.asComposeCanvas()
                        try {
                            contentChanges.record { drawContent() }
                        } finally {
                            drawContext.canvas = canvas
                        }
                        buffer.makeImageSnapshot().use { image ->
                            frame.shader = image.makeShader(
                                FilterTileMode.CLAMP,
                                FilterTileMode.CLAMP,
                                SamplingMode.LINEAR,
                            )
                        }
                        frame.publishHostFrame()
                        contentChanges.publish()
                    }
                    // The snapshot is the optical input only. Drawing sampled content into
                    // the Compose scene keeps retained child layers (e.g. scroll and text)
                    // visible and connected to the scene's own invalidation machinery.
                    drawContent()
                },
            propagateMinConstraints = true,
        ) {
            CompositionLocalProvider(LocalBlurBackdrop provides backdrop) { sampledContent() }
        }
        CompositionLocalProvider(
            LocalBackdropFrame provides frame,
            LocalGlassBackdrop provides backdrop,
            LocalBlurBackdrop provides backdrop,
        ) {
            Box(Modifier.matchParentSize(), content = overlayContent)
        }
    }
}

private val TraceHostCapture = java.lang.Boolean.getBoolean("winglass.qa.traceHostCapture")
