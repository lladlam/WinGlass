// Adapted from Glasmio c0c1950 GlassSurface.kt and InteractiveHighlight.kt.
// Copyright 2026 NEORUAA, Apache-2.0.
package io.github.lladlam.winglass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal data class DesktopButtonSpring(val dampingRatio: Float, val stiffness: Float)

internal fun desktopButtonSpring(pressed: Boolean, navigationFlex: Boolean, widthDp: Float): DesktopButtonSpring {
    if (!navigationFlex) return DesktopButtonSpring(.5f, 300f)
    val t = if (widthDp < 120f || !widthDp.isFinite()) 0.0
        else ((widthDp.toDouble() - 44.0) / 116.0).coerceIn(0.0, 1.0)
    val response = if (pressed) .262 + (.314 - .262) * t else .4 + (.36 - .4) * t
    val damping = if (pressed) .625f else (.375 + (.6 - .375) * t).toFloat()
    return DesktopButtonSpring(damping, (4.0 * PI * PI / (response * response)).toFloat())
}

internal fun desktopButtonSizeProgress(size: Size, density: Float): Float =
    if (size.maxDimension / density < 120f) 0f
    else ((size.minDimension / density - 44f) / 116f).coerceIn(0f, 1f)

internal data class DesktopButtonTransform(val translation: Offset, val scaleX: Float, val scaleY: Float)

internal fun desktopButtonTransform(
    size: Size,
    density: Float,
    pressProgress: Float,
    offset: Offset,
    allowPressOvershoot: Boolean,
): DesktopButtonTransform {
    val progress = if (allowPressOvershoot) pressProgress else pressProgress.coerceIn(0f, 1f)
    val height = size.height.coerceAtLeast(1f)
    val maxDimension = size.maxDimension.coerceAtLeast(1f)
    val maxOffset = size.minDimension.coerceAtLeast(1f)
    val lift = (16f - 12f * desktopButtonSizeProgress(size, density)) * density / maxDimension
    val scale = 1f + lift * progress
    val dragScale = 4f * density / height
    val angle = atan2(offset.y, offset.x)
    return DesktopButtonTransform(
        Offset(maxOffset * tanh(.05f * offset.x / maxOffset), maxOffset * tanh(.05f * offset.y / maxOffset)),
        scale + dragScale * abs(cos(angle) * offset.x / maxDimension) * (size.width / height).coerceAtMost(1f),
        scale + dragScale * abs(sin(angle) * offset.y / maxDimension) * (height / size.width.coerceAtLeast(1f)).coerceAtMost(1f),
    )
}

internal fun desktopUnpressPoint(point: Offset, pivot: Offset, transform: DesktopButtonTransform): Offset {
    val local = point - pivot - transform.translation
    return pivot + Offset(local.x / transform.scaleX, local.y / transform.scaleY)
}

internal data class DesktopToolbarLiftDrive(
    val press: Float = 0f, val offset: Offset = Offset.Zero, val glow: Float = 0f,
    val allowOvershoot: Boolean = false,
) {
    fun transform(size: Size, density: Float): DesktopButtonTransform =
        desktopButtonTransform(size, density, press, offset, allowOvershoot)
}

internal data class DesktopToolbarLiftPose(
    val center: Offset, val transform: DesktopButtonTransform,
) {
    fun forMember(slot: androidx.compose.ui.geometry.Rect): DesktopButtonTransform {
        val delta = slot.center - center
        return transform.copy(translation = transform.translation +
            Offset(delta.x * (transform.scaleX - 1f), delta.y * (transform.scaleY - 1f)))
    }
}

internal fun desktopToolbarLiftPose(
    slots: List<androidx.compose.ui.geometry.Rect>, drive: DesktopToolbarLiftDrive, density: Float,
): DesktopToolbarLiftPose {
    val bounds = androidx.compose.ui.geometry.Rect(slots.minOf { it.left }, slots.minOf { it.top },
        slots.maxOf { it.right }, slots.maxOf { it.bottom })
    return DesktopToolbarLiftPose(bounds.center, drive.transform(bounds.size, density))
}

internal fun DesktopButtonTransform.bounds(slot: androidx.compose.ui.geometry.Rect): androidx.compose.ui.geometry.Rect {
    val center = slot.center + translation
    val half = Offset(slot.width * scaleX * .5f, slot.height * scaleY * .5f)
    return androidx.compose.ui.geometry.Rect(center - half, center + half)
}

internal enum class DesktopButtonPressOwner { Pointer, Keyboard }

/** Input activation remains with Compose; this controller animates only the visual channels. */
internal class DesktopButtonMotion(private val scope: CoroutineScope) {
    private val press = Animatable(0f, .001f)
    private val glow = Animatable(0f, .001f)
    private val dissipation = Animatable(0f, .001f)
    private val settlingPosition = Animatable(Offset.Zero, Offset.VectorConverter, Offset.VisibilityThreshold)
    private var positionJob: Job? = null
    private var pressingPosition by mutableStateOf(Offset.Zero)
    private var origin by mutableStateOf(Offset.Zero)
    private var useSettling by mutableStateOf(false)
    private var reset by mutableStateOf(false)
    private var owner: DesktopButtonPressOwner? = null

    val pressProgress: Float get() = if (reset) 0f else press.value
    val glowProgress: Float get() = if (reset) 0f else glow.value
    val dissipationProgress: Float get() = if (reset) 0f else dissipation.value
    val position: Offset get() = if (useSettling) settlingPosition.value else pressingPosition
    val offset: Offset get() = if (reset) Offset.Zero else position - origin

    fun down(kind: DesktopButtonPressOwner, location: Offset, spec: DesktopButtonSpring) {
        if (owner == kind || (owner == DesktopButtonPressOwner.Pointer && kind == DesktopButtonPressOwner.Keyboard)) return
        owner = kind
        positionJob?.cancel()
        useSettling = false
        reset = false
        origin = location
        pressingPosition = location
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            launch(start = CoroutineStart.UNDISPATCHED) { press.animateTo(1f, spring(spec.dampingRatio, spec.stiffness, .001f)) }
            launch(start = CoroutineStart.UNDISPATCHED) { glow.animateTo(1f, spring(1f, 3947.8418f, .001f)) }
            launch(start = CoroutineStart.UNDISPATCHED) { dissipation.snapTo(0f) }
        }
    }

    fun move(location: Offset) {
        if (owner == DesktopButtonPressOwner.Pointer) pressingPosition = location
    }

    fun up(kind: DesktopButtonPressOwner, spec: DesktopButtonSpring) {
        if (owner != kind) return
        owner = null
        positionJob?.cancel()
        val last = pressingPosition
        positionJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            settlingPosition.snapTo(last)
            useSettling = true
            settlingPosition.animateTo(origin, spring(.5f, 300f, Offset.VisibilityThreshold))
        }
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            launch(start = CoroutineStart.UNDISPATCHED) { press.animateTo(0f, spring(spec.dampingRatio, spec.stiffness, .001f)) }
            launch(start = CoroutineStart.UNDISPATCHED) { glow.animateTo(0f, spring(1f, 157.91367f, .001f)) }
            launch(start = CoroutineStart.UNDISPATCHED) { dissipation.animateTo(1f, spring(1f, 157.91367f, .001f)) }
        }
    }

    fun cancel() {
        owner = null
        reset = true
        useSettling = false
        positionJob?.cancel()
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            press.snapTo(0f)
            glow.snapTo(0f)
            dissipation.snapTo(0f)
        }
    }
}
