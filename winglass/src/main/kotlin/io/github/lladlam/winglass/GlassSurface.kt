package io.github.lladlam.winglass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.MotionDurationScale
import kotlin.coroutines.coroutineContext
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableLongStateOf
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.glass.render.LocalPortableBackdrop
import io.github.lladlam.winglass.glass.render.PortableBackdropCapture
import io.github.lladlam.winglass.glass.render.DesktopLuminanceProbe
import io.github.lladlam.winglass.glass.render.LocalAdaptiveDesktopTone
import io.github.lladlam.winglass.glass.render.LocalGlassAdaptiveLuminanceRange
import io.github.lladlam.winglass.glass.render.adaptiveDarkTarget
import io.github.lladlam.winglass.glass.render.adaptiveDesktopInk
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.core.LocalGlassContentColor
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.glass.DesktopBottomLensSources
import io.github.lladlam.winglass.glass.NavigationGlassMaterial
import io.github.lladlam.winglass.glass.NativeControlLensStyle
import io.github.lladlam.winglass.glass.clearGlassDiffusionBlurRadius
import io.github.lladlam.winglass.glass.clearGlassDiffusionFillRadius
import io.github.lladlam.winglass.glass.clearGlassDiffusionFillWeights
import io.github.lladlam.winglass.glass.navigationGlassGeometryProfile
import io.github.lladlam.winglass.glass.regularGlassDiffusionFillWeights
import io.github.lladlam.winglass.glass.regularGlassDiffusionRollOff

private class ControlContentFrame : AutoCloseable {
    private var buffer: org.jetbrains.skia.Surface? = null
    fun bufferFor(width: Int, height: Int): org.jetbrains.skia.Surface {
        buffer?.let { if (it.width == width && it.height == height) return it }
        return org.jetbrains.skia.Surface.makeRasterN32Premul(width, height).also {
            buffer?.close()
            buffer = it
        }
    }
    override fun close() { buffer?.close(); buffer = null }
}

private data class AdaptiveSurfacePose(val origin: Offset, val xAxis: Offset, val yAxis: Offset)

private class SurfacePlacement(observable: Boolean) {
    private val liveCoordinates = if (observable) mutableStateOf<LayoutCoordinates?>(null) else null
    private var passiveCoordinates: LayoutCoordinates? = null
    var coordinates: LayoutCoordinates?
        get() = if (liveCoordinates != null) liveCoordinates.value else passiveCoordinates
        set(value) { if (liveCoordinates != null) liveCoordinates.value = value else passiveCoordinates = value }
}

/** Draws an in-window glass material, with an opaque theme surface when sampling is unavailable. */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    blurRadius: Dp = 4.dp,
    refraction: Dp = 14.dp,
    tint: Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.30f),
    shape: Shape = RoundedCornerShape(cornerRadius),
    fallbackColor: Color = MaterialTheme.colorScheme.surface,
    magnification: Float = 1f,
    sampleTarget: Offset? = null,
    adaptiveAppearance: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    OpticalGlassSurface(modifier, cornerRadius, blurRadius, refraction, tint, shape, fallbackColor,
        magnification, sampleTarget, adaptiveAppearance, null, null, content = content)
}

/** An empty material layer whose optical edge covers several animated capsules.
 * Hit targets and foreground content are laid out separately.
 */
internal interface DesktopMaterialUnionShape : Shape {
    val opticalThicknessDp: Float
    fun opticalUnion(density: Density): DesktopToolbarUnion?
}

@Composable
internal fun OpticalGlassSurface(
    modifier: Modifier,
    cornerRadius: Dp,
    blurRadius: Dp,
    refraction: Dp,
    tint: Color,
    shape: Shape,
    fallbackColor: Color,
    magnification: Float,
    sampleTarget: Offset?,
    adaptiveAppearance: Boolean,
    spec: DesktopMaterialSpec?,
    bottomSources: DesktopBottomLensSources? = null,
    liftedLabels: Backdrop? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val appearance = LocalGlassAppearance.current
    val frame = LocalBackdropFrame.current
    val customSource = LocalPortableBackdrop.current
    val environment = LocalGlassColors.current
    val inheritedTone = LocalAdaptiveDesktopTone.current.takeIf { adaptiveAppearance && !appearance.reduceTransparency }
    val range = LocalGlassAdaptiveLuminanceRange.current
    val localAdaptive = adaptiveAppearance && !appearance.reduceTransparency &&
        (frame != null || customSource != null) && !DisableAdaptiveProbeForQa
    val ownsTone = localAdaptive && inheritedTone == null
    var animated by remember { mutableStateOf(false) }
    if (ownsTone) LaunchedEffect(Unit) {
        val scale = coroutineContext[MotionDurationScale]
        snapshotFlow { (scale?.scaleFactor ?: 1f) > 0f }.collect { animated = it }
    }
    val probe = if (ownsTone && animated) remember(frame, customSource) { DesktopLuminanceProbe() } else null
    val probePose = remember(probe) { mutableStateOf<AdaptiveSurfacePose?>(null) }
    val probeFrame = remember(probe) { mutableLongStateOf(0L) }
    if (probe != null) DisposableEffect(probe, frame) {
        var revision = 0L
        val detach = frame?.observeHostFrame { probeFrame.longValue = ++revision }
        onDispose { detach?.invoke(); probe.close() }
    }
    var darkTarget by remember(environment.isDark, range, probe) { mutableStateOf(environment.isDark) }
    val tone = if (ownsTone) animateFloatAsState(
        if (darkTarget) 1f else 0f, spring(dampingRatio = 1f, stiffness = 157.91367f, visibilityThreshold = .001f),
        label = "DesktopAdaptiveMaterial",
    ) else inheritedTone
    val precision = LocalGlassDynamicRange.current.workingPrecision
    val customCapture = remember(customSource, precision) {
        customSource?.let { PortableBackdropCapture(precision) }
    }
    val customEpoch = remember(customSource) { mutableLongStateOf(0L) }
    DisposableEffect(customSource, customCapture) {
        var serial = 0L
        val detach = customSource?.observeSourceChanges { customEpoch.longValue = ++serial }
        onDispose { detach?.invoke(); customCapture?.close() }
    }
    val labelsEpoch = if (liftedLabels != null) {
        val epoch = remember(liftedLabels) { mutableLongStateOf(0L) }
        DisposableEffect(liftedLabels) {
            var serial = 0L
            val detach = liftedLabels.observeSourceChanges { epoch.longValue = ++serial }
            onDispose { detach() }
        }
        epoch
    } else null
    val earlyPlacement = spec?.controlStyle == NativeControlLensStyle.SliderThumb && customSource != null
    val placement = remember(earlyPlacement) { SurfacePlacement(earlyPlacement) }
    val controlContent = remember { ControlContentFrame() }
    val capturesControl = spec?.controlStyle == NativeControlLensStyle.SegmentedIndicator ||
        spec?.controlStyle == NativeControlLensStyle.TabBarIndicator
    val activeControl = capturesControl && spec.lift > 0f && appearance.liquidGlassEnabled &&
        !appearance.reduceTransparency
    DisposableEffect(controlContent, activeControl) { onDispose { controlContent.close() } }
    // A small, newly mounted lens can draw before the global-position callback.
    // Observe its local placement so an opaque first paint cannot be retained.
    val pose = if (earlyPlacement) Modifier.onPlaced { placement.coordinates = it } else Modifier
    val surface = modifier.then(pose).onGloballyPositioned {
        if (!earlyPlacement) placement.coordinates = it
        if (probe != null) probePose.value = AdaptiveSurfacePose(
            it.localToWindow(Offset.Zero), it.localToWindow(Offset(1f, 0f)), it.localToWindow(Offset(0f, 1f)),
        )
    }.drawWithCache {
            val radius = cornerRadius.toPx().coerceIn(0f, size.minDimension / 2f)
            val unionShape = shape as? DesktopMaterialUnionShape
            val materialUnion = if (spec != null) unionShape?.opticalUnion(this) else null
            val surfaceSize = size
            val surfaceDirection = layoutDirection
            val surfaceDensity = Density(density, fontScale)
            val outline by lazy { shape.createOutline(surfaceSize, surfaceDirection, surfaceDensity) }
            val radii = spec?.takeIf { materialUnion == null }
                ?.let { desktopGlassCornerRadii(shape, outline, size, layoutDirection, this) }
            val nativeStroke = spec != null && materialUnion == null &&
                (shape is CornerBasedShape || outline !is Outline.Generic)
            val optics = spec?.let {
                val profile = navigationGlassGeometryProfile(unionShape?.opticalThicknessDp ?: size.minDimension / density, it.material)
                val clear = it.material == NavigationGlassMaterial.Clear
                val blur = if (clear) clearGlassDiffusionBlurRadius(profile.blurRadius * density, it.diffusion)
                    else profile.blurRadius * density
                val fillRadius = if (!it.useNativeFace) 0f else if (clear)
                    clearGlassDiffusionFillRadius(density, it.diffusion) else blur * (8f / 5f)
                val fillWeights = if (clear) clearGlassDiffusionFillWeights(1f, it.diffusion)
                    else regularGlassDiffusionFillWeights(if (it.dark) 1f else 0f, 1f, it.diffusion)
                val innerAmount = if (!appearance.liquidGlassEnabled) 0f
                    else if (refraction.value.isFinite()) refraction.toPx() else profile.innerAmount * density
                val wide = it.material == NavigationGlassMaterial.RegularMedium ||
                    it.material == NavigationGlassMaterial.RegularLarge
                val rollOff = if (!clear && it.dark) (if (wide) .65f else .4f) else 0f
                val base = DesktopOptics(
                    profile.innerHeight * density, -innerAmount, profile.outerHeight * density,
                    profile.outerAmount * density, if (!clear && innerAmount != 0f) .6f else 0f,
                    profile.mainBlurDistance0, profile.mainBlurAlpha0, profile.mainBlurAlpha1,
                    blur, fillRadius, fillWeights,
                    if (!it.useNativeFace) 0f else if (clear) 1.06f else if (it.dark) 1.3f else 1.2f,
                    if (clear || it.dark) .125f else .4f,
                    if (clear) 1.08f else if (it.dark) 1.125f else 1.03f,
                    regularGlassDiffusionRollOff(rollOff, diffusion = it.diffusion),
                    dark = it.dark,
                    clear = clear,
                )
                val style = it.controlStyle
                if (style == null) base else {
                    val lift = if (appearance.liquidGlassEnabled && it.lift.isFinite())
                        it.lift.coerceIn(0f, 1.15f) else 0f
                    val small = style == NativeControlLensStyle.SwitchThumb || style == NativeControlLensStyle.SliderThumb
                    val rest = (1f - lift).coerceIn(0f, 1f)
                    base.copy(
                        innerHeight = ((if (small) .18f else .10f) * size.height * lift).coerceAtLeast(.001f),
                        innerAmount = (if (small) -.30f else -.15f) * size.height * lift,
                        outerOpacity = 0f, fillRadius = 0f,
                        blurRadius = if (small && lift > 0f) 6f * density * rest
                            else if (style == NativeControlLensStyle.TabBarIndicator) 2f * density else 0f,
                        controlKind = if (small) 1f else 2f,
                        lift = lift,
                        belowAmount = when (style) {
                            NativeControlLensStyle.SwitchThumb -> if (lift > 0f) (50f - 41f * lift) * density else 0f
                            NativeControlLensStyle.SliderThumb -> 0f
                            else -> 9f * lift * density
                        },
                        aberration = if (small) 0f else size.height / 19f * lift,
                    )
                }
            }
            val mask by lazy {
                when (val geometry = outline) {
                    is Outline.Rectangle -> Path().apply { addRect(geometry.rect) }
                    is Outline.Rounded -> Path().apply { addRoundRect(geometry.roundRect) }
                    is Outline.Generic -> geometry.path
                }
            }
            onDrawWithContent {
                val coordinates = placement.coordinates
                val activeFrame = if (frame == null && !appearance.reduceTransparency && customCapture != null && customSource != null) {
                    customEpoch.longValue // Observe application source recordings in this draw.
                    customCapture.capture(customSource, this, coordinates)
                } else frame
                activeFrame?.observeDrawRevision?.invoke()
                val shader = activeFrame?.shader
                val source = activeFrame?.sourceCoordinates
                val sample = !appearance.reduceTransparency && shader != null &&
                    source?.isAttached == true && coordinates?.isAttached == true
                if (sample && probe != null && activeFrame != null && coordinates != null) {
                    // Layout-only moves can preserve the old display list. Observe the
                    // new basis and source publication rather than waiting for ink to change.
                    probePose.value
                    probeFrame.longValue
                    val value = probe.sample(activeFrame, coordinates)
                    if (value != null) {
                        darkTarget = adaptiveDarkTarget(value, darkTarget, environment.isDark, range)
                        if (TraceAdaptiveProbe) println("WG_ADAPTIVE_PROBE sample=$value dark=$darkTarget count=${probe.sampledCount}")
                    }
                }
                fun paintGlass(control: org.jetbrains.skia.Shader? = null, padding: Float = 0f): Boolean {
                    if (sample && (materialUnion == null || activeFrame?.sourceLevel() != null)) {
                        val darkFraction = tone?.value
                        if (TraceAdaptiveProbe && probe != null && darkFraction != null && darkFraction in .005f.. .995f) {
                            println("WG_ADAPTIVE_TRANSITION darkFraction=$darkFraction")
                        }
                        return drawGlass(
                            backdrop = shader,
                            source = source,
                            surface = coordinates,
                            corner = radius,
                            blur = blurRadius.toPx().coerceAtLeast(0f),
                            refraction = if (appearance.liquidGlassEnabled && refraction.value.isFinite())
                                refraction.toPx() else 0f,
                            tint = tint,
                            magnification = magnification,
                            sampleTarget = sampleTarget,
                            adaptiveAppearance = adaptiveAppearance,
                            adaptiveDarkFraction = darkFraction,
                            optics = optics,
                            cornerRadii = radii,
                            allowOuterStroke = (nativeStroke || materialUnion != null) && optics?.controlKind == 0f,
                            frame = activeFrame,
                            controlContent = control,
                            controlContentPadding = padding,
                            toolbar = materialUnion,
                        )
                    } else {
                        clipPath(mask) { drawRect(fallbackColor) }
                        return false
                    }
                }
                if (sample && activeControl && optics?.lift?.let { it > 0f } == true &&
                    size.width in 1f..1024f && size.height in 1f..512f
                ) {
                    // Rays can reach beyond the laid-out lens, including a neighboring glyph.
                    // A transparent guard band permits that without enlarging the hit area.
                    val pad = if (bottomSources != null || liftedLabels != null) 36.dp.roundToPx() else 0
                    labelsEpoch?.longValue
                    val buffer = controlContent.bufferFor(kotlin.math.ceil(size.width).toInt() + pad * 2,
                        kotlin.math.ceil(size.height).toInt() + pad * 2)
                    val canvas = drawContext.canvas
                    buffer.canvas.clear(0)
                    drawContext.canvas = buffer.canvas.asComposeCanvas()
                    buffer.canvas.save()
                    try {
                        buffer.canvas.translate(pad.toFloat(), pad.toFloat())
                        bottomSources?.drawNeighbors(this@onDrawWithContent, coordinates)
                        if (liftedLabels != null && liftedLabels.canRead(coordinates)) {
                            with(liftedLabels) {
                                drawBackdrop(Density(density, fontScale), coordinates)
                            }
                        } else this@onDrawWithContent.drawContent()
                    } finally {
                        buffer.canvas.restore()
                        drawContext.canvas = canvas
                    }
                    val warped = buffer.makeImageSnapshot().use { image ->
                        image.makeShader(org.jetbrains.skia.FilterTileMode.DECAL,
                            org.jetbrains.skia.FilterTileMode.DECAL, org.jetbrains.skia.SamplingMode.LINEAR).use {
                            var rendered = false
                            if (nativeStroke) rendered = paintGlass(it, pad.toFloat())
                            else clipPath(mask) { rendered = paintGlass(it, pad.toFloat()) }
                            rendered
                        }
                    }
                    if (!warped) clipPath(mask) { this@onDrawWithContent.drawContent() }
                } else {
                    if (materialUnion != null) {
                        paintGlass()
                        drawContent()
                    } else {
                        if (nativeStroke) paintGlass() else clipPath(mask) { paintGlass() }
                        clipPath(mask) { this@onDrawWithContent.drawContent() }
                    }
                }
            }
        }
    if (ownsTone && tone != null) {
        val resolved = adaptiveDesktopInk(environment, tone.value)
        val outerInk = LocalGlassContentColor.current
        val inheritedContent = LocalContentColor.current
        val materialInk = MaterialTheme.colorScheme.onSurface
        fun resolveInk(ink: Color?): Color = when (ink) {
            environment.secondaryContent -> resolved.secondaryContent
            environment.tertiaryContent -> resolved.tertiaryContent
            environment.content, null -> resolved.content
            else -> ink
        }
        CompositionLocalProvider(
            LocalAdaptiveDesktopTone provides tone,
            LocalGlassColors provides resolved,
            LocalGlassContentColor provides resolveInk(outerInk),
            LocalContentColor provides resolveInk(outerInk ?: inheritedContent.takeUnless { it == materialInk }),
        ) {
            Box(surface, content = content)
        }
    } else {
        CompositionLocalProvider(
            LocalContentColor provides (LocalGlassContentColor.current.takeIf { inheritedTone != null } ?: MaterialTheme.colorScheme.onSurface),
        ) {
            Box(surface, content = content)
        }
    }
}

private val DisableAdaptiveProbeForQa = java.lang.Boolean.getBoolean("winglass.qa.disableAdaptiveProbe")
private val TraceAdaptiveProbe = java.lang.Boolean.getBoolean("winglass.qa.traceAdaptiveProbe")
