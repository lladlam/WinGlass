// Adapted from Glasmio c0c1950, copyright 2026 NEORUAA, Apache-2.0.
package io.github.lladlam.winglass.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isFinite
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalDensity
import io.github.lladlam.winglass.glass.LiquidMenuSpring
import io.github.lladlam.winglass.glass.LiquidMenuSpringSpec
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.tanh

internal val LocalDesktopMenuPanel = androidx.compose.runtime.staticCompositionLocalOf<MenuPanelFlex?> { null }
internal const val MenuPanelReadyProgress = 0.5f

internal data class MenuPanelTransform(
    val scale: Offset = Offset(1f, 1f),
    val translation: Offset = Offset.Zero,
)

internal fun menuPanelTarget(
    translation: Offset,
    internalTranslation: Offset,
    size: Size,
    verticalVelocity: Float,
    pivotY: Float,
    density: Float,
): MenuPanelTransform {
    fun stretch(distance: Float, internal: Float, dimension: Float): Float =
        if (distance == 0f) 0f
        else (abs(distance) - abs(internal) + abs(internal) / dimension * 40f * density) / (6000f * density)

    fun soften(scale: Float): Float {
        val edge = scale.coerceIn(0.9f, 1.1f)
        val shoulder = 0.2f / 3f
        return edge + shoulder * tanh((scale - edge) * 0.55f / shoulder)
    }

    val dx = stretch(translation.x, internalTranslation.x, size.width)
    val dy = stretch(translation.y, internalTranslation.y, size.height)
    val pivotDirection = 1f - 2f * pivotY
    val pulse = verticalVelocity * pivotDirection / (8000f * density)
    val verticalPulse = pulse * 32f * density
    return MenuPanelTransform(
        scale = Offset(
            soften((1f + dx - dy) * (1f - pulse * 50f * density / size.width)),
            soften((1f + dy - dx) * (1f + verticalPulse / size.height)),
        ),
        translation = Offset(
            size.width * dx * sign(translation.x),
            size.height * dy * sign(translation.y) + verticalPulse * pivotDirection * 0.7f,
        ),
    )
}

internal class MenuPanelFlex(private val density: Float) {
    var opensAbove by mutableStateOf(false)
    val pivot get() = TransformOrigin(0.5f, if (opensAbove) 1f else 0f)
    var bounds by mutableStateOf(Rect.Zero)
    var isSettled by mutableStateOf(true)
        private set
    private var frame by mutableStateOf(MenuPanelTransform())
    private val scaleX = LiquidMenuSpring(0.0002f, 0.002f)
    private val scaleY = LiquidMenuSpring(0.0002f, 0.002f)
    private val translationX = LiquidMenuSpring(0.1f * density, density)
    private val translationY = LiquidMenuSpring(0.1f * density, density)
    private val verticalTracking = LiquidMenuSpring(0.1f * density, density)
    private val channels = listOf(scaleX, scaleY, translationX, translationY)

    private var input: MenuPanelInput? = null

    fun transform(progress: Float = 1f): MenuPanelTransform {
        val sx = 1f + (frame.scale.x - 1f) * progress
        val sy = 1f + (frame.scale.y - 1f) * progress
        // Match the source native matrix, which scales the drift with the contour.
        return MenuPanelTransform(Offset(sx, sy),
            Offset(frame.translation.x * sx * progress, frame.translation.y * sy * progress))
    }

    fun applyTo(layer: GraphicsLayerScope, progress: Float, entranceScale: Float, entrancePivotX: Float) {
        val t = transform(progress)
        // Compose the entrance and the drag without changing the no-drag pivot.
        layer.transformOrigin = TransformOrigin(entrancePivotX, 0f)
        layer.scaleX = entranceScale * t.scale.x
        layer.scaleY = entranceScale * t.scale.y
        layer.translationX = entranceScale *
            (t.translation.x + (1f - t.scale.x) * (0.5f - entrancePivotX) * layer.size.width)
        layer.translationY = entranceScale *
            (t.translation.y + (1f - t.scale.y) * pivot.pivotFractionY * layer.size.height)
    }

    fun update(next: MenuPanelInput?) {
        if (input == next) return
        if (next != null) {
            if (input?.origin != next.origin) verticalTracking.reset(0f)
            verticalTracking.target(next.translation.y, PulseSpring)
        } else {
            verticalTracking.reset(0f)
        }
        input = next
        retarget()
        isSettled = next == null && channels.all { it.isSettled }
    }

    suspend fun animate() {
        val durationScale = coroutineContext[MotionDurationScale]
        var animationTime = 0L
        while (channels.any { !it.isSettled } || !verticalTracking.isSettled) {
            withFrameNanos { now ->
                val factor = durationScale?.scaleFactor ?: 1f
                if (factor <= 0f) {
                    verticalTracking.finish()
                    retarget()
                    channels.forEach { it.finish() }
                } else if (animationTime != 0L) {
                    val seconds = (now - animationTime) / 1_000_000_000f / factor
                    verticalTracking.advance(seconds)
                    retarget()
                    channels.forEach { it.advance(seconds) }
                }
                animationTime = now
                publish()
            }
        }
        // Avoid leaving a subpixel transform when a release already falls inside the tolerance.
        channels.forEach { it.finish() }
        publish()
        isSettled = input == null
    }

    private fun retarget() {
        val drag = input
        val target = if (drag == null) MenuPanelTransform() else {
            menuPanelTarget(
                drag.translation, drag.internalTranslation, drag.bounds.size,
                verticalTracking.velocity, pivot.pivotFractionY, density,
            )
        }
        val spring = if (drag == null) ReleaseSpring else TrackingSpring
        // AnimationKit adds stiffness * target delta * 16 ms to the current velocity.
        scaleX.target(target.scale.x - 1f, spring, RetargetImpulse)
        scaleY.target(target.scale.y - 1f, spring, RetargetImpulse)
        translationX.target(target.translation.x, spring, RetargetImpulse)
        translationY.target(target.translation.y, spring, RetargetImpulse)
    }

    private fun publish() {
        frame = MenuPanelTransform(
            Offset(1f + scaleX.value, 1f + scaleY.value),
            Offset(translationX.value, translationY.value),
        )
    }

    private companion object {
        const val RetargetImpulse = 0.016f
        val TrackingSpring = LiquidMenuSpringSpec(0.5f, 0.15f)
        val ReleaseSpring = LiquidMenuSpringSpec(0.5f, 0.60f)
        val PulseSpring = LiquidMenuSpringSpec(0.548f, 0.574f)
    }
}

internal data class MenuPanelInput(val origin: Offset, val position: Offset, val bounds: Rect) {
    val translation: Offset get() = position - origin
    val internalTranslation: Offset get() = clamp(position) - clamp(origin)

    // Some Glasmio popups have their trigger entirely outside the resting panel.
    private fun clamp(point: Offset) = Offset(
        point.x.coerceIn(bounds.left, bounds.right),
        point.y.coerceIn(bounds.top, bounds.bottom),
    )
}

@Composable
internal fun rememberMenuPanelFlex(
    session: DesktopMenuDragSession?,
    visible: Boolean,
    isReady: () -> Boolean,
): MenuPanelFlex {
    val density = LocalDensity.current.density
    val latestReady by rememberUpdatedState(isReady)
    val panel = remember(session, density) { MenuPanelFlex(density) }
    DisposableEffect(session, panel, visible) {
        if (visible) session?.addPanel(panel)
        onDispose { if (visible) session?.removePanel(panel) }
    }
    LaunchedEffect(session, panel) {
        var animation: Job? = null
        snapshotFlow {
            val origin = session?.origin
            val position = session?.position
            val bounds = panel.bounds
            if (session?.activePanel === panel && origin != null && position != null &&
                bounds.topLeft.isFinite && bounds.bottomRight.isFinite && !bounds.isEmpty && latestReady()
            ) {
                MenuPanelInput(origin, position, bounds)
            } else null
        }.collect { input ->
            panel.update(input)
            if (animation?.isActive != true) animation = launch { panel.animate() }
        }
    }
    return panel
}

/** Apply the same pixel-space affine map to the face, clip, portal, shadow and row placement. */
internal fun elasticMenuFrame(
    morph: io.github.lladlam.winglass.glass.LiquidMenuMorphFrame,
    transform: MenuPanelTransform,
    pivotY: Float,
): io.github.lladlam.winglass.glass.LiquidMenuMorphFrame {
    if (transform == MenuPanelTransform()) return morph
    val b = morph.bounds
    val x = b.center.x
    val y = b.top + b.height * pivotY
    val sx = transform.scale.x
    val sy = transform.scale.y
    val dx = transform.translation.x
    val dy = transform.translation.y
    // The outgoing source lobe remains attached to the stationary trigger.
    return morph.copy(bounds = Rect(
        x + (b.left - x) * sx + dx, y + (b.top - y) * sy + dy,
        x + (b.right - x) * sx + dx, y + (b.bottom - y) * sy + dy,
    ), radiusX = morph.radiusX * sx, radiusY = morph.radiusY * sy)
}
