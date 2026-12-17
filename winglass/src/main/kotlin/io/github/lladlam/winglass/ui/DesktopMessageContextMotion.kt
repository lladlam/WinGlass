package io.github.lladlam.winglass.ui

import androidx.compose.animation.core.FloatSpringSpec
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Rect
import kotlin.coroutines.coroutineContext
import androidx.compose.ui.MotionDurationScale
import kotlin.math.max
import kotlin.math.min

/** Presentation spring from Glasmio c0c1950's _UIRapidClickPresentationAssistant comparison. */
internal enum class MessagePresentationMotion(val damping: Float, val stiffness: Float, val target: Float) {
    Open(.8f, 385.5314f, 1f),
    ActionExit(.85f, 322.2728f, 0f),
    OutsideExit(.85f, 246.7401f, 0f),
    ;

    val spec = FloatSpringSpec(dampingRatio = damping, stiffness = stiffness, visibilityThreshold = .01f)

    fun finishAtNanos(initial: Float, velocity: Float, hasReactions: Boolean): Long =
        max(spec.getDurationNanos(initial, target, velocity),
            if (this != Open && hasReactions) MessageContextMotion.ExitRetentionMillis * 1_000_000 else 0L)
}

/** A serial token prevents an obsolete exit from dispatching a callback after reopen. */
internal class DesktopMessageContextTransition {
    private var generation = 0L
    private var pending: (() -> Unit)? = null
    private var closeRequested = false

    var mounted by mutableStateOf(false)
        private set
    var progress by mutableStateOf(0f)
        private set
    private var velocity = 0f
    private var elapsed by mutableLongStateOf(0L)
    private var from by mutableStateOf(emptyMap<MessageContextMotion.Channel, Float>())
    private var entering by mutableStateOf(false)

    fun requestClose(action: (() -> Unit)?): Boolean {
        if (closeRequested) return false
        closeRequested = true
        pending = action
        return true
    }

    fun channel(channel: MessageContextMotion.Channel): Float {
        val sampled = MessageContextMotion.value(channel, elapsed, entering)
        val initial = from[channel] ?: 0f
        return if (entering) initial + (1f - initial) * sampled else initial * sampled
    }

    suspend fun animate(expanded: Boolean, hasReactions: Boolean) {
        if (!expanded && !mounted) return
        val ticket = ++generation
        if (expanded) {
            pending = null
            closeRequested = false
        }
        val commit = pending
        val mode = if (expanded) MessagePresentationMotion.Open
            else if (commit != null) MessagePresentationMotion.ActionExit else MessagePresentationMotion.OutsideExit
        val initial = progress
        val initialVelocity = velocity
        val finish = mode.finishAtNanos(initial, initialVelocity, hasReactions)
        val presentationFinish = mode.spec.getDurationNanos(initial, mode.target, initialVelocity)
        val channelsFinish = if (expanded && hasReactions) MessageContextMotion.EnterDurationMillis * 1_000_000L else 0L
        val capture = MessageContextMotion.Channel.entries.associateWith { channel(it) }
        from = capture
        entering = expanded
        elapsed = 0L
        mounted = true

        val durationScale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        if (durationScale > 0f) {
            val start = withFrameNanos { it }
            do {
                elapsed = withFrameNanos { now -> ((now - start).coerceAtLeast(0L) / durationScale.toDouble()).toLong() }
                if (elapsed < presentationFinish) {
                    progress = mode.spec.getValueFromNanos(elapsed, initial, mode.target, initialVelocity)
                    velocity = mode.spec.getVelocityFromNanos(elapsed, initial, mode.target, initialVelocity)
                } else {
                    progress = mode.target
                    velocity = 0f
                }
            } while (elapsed < max(finish, channelsFinish) && generation == ticket)
        }
        if (generation != ticket) return
        progress = mode.target
        velocity = 0f
        elapsed = max(finish, channelsFinish)
        if (!expanded) {
            mounted = false
            pending = null
            closeRequested = false
            commit?.invoke()
        }
    }
}

internal data class DesktopMessageContextPlacement(val preview: Rect, val menu: Rect, val reactions: Rect?, val previewScale: Float)

/** Glasmio c0c1950 placement, with the desktop action row height supplied by its caller. */
internal fun placeDesktopMessageContext(
    source: Rect,
    viewport: Rect,
    requestedMenuHeight: Float,
    reactions: Boolean,
    tailOnRight: Boolean,
    density: Float,
    pickerScale: Float = 1f,
    bottomOcclusion: Float = 0f,
): DesktopMessageContextPlacement {
    val avoidedBottom = (bottomOcclusion.takeIf(Float::isFinite) ?: 0f)
        .coerceIn(0f, (viewport.height - 16f * density - 1f).coerceAtLeast(0f))
    val area = Rect(viewport.left + 8f * density, viewport.top + 8f * density,
        viewport.right - 8f * density, viewport.bottom - 8f * density - avoidedBottom)
    val width = area.width.coerceAtLeast(1f)
    val height = area.height.coerceAtLeast(1f)
    val requestedPickerHeight = MessageContextMotion.PickerHeight * density * pickerScale
    val showReactions = reactions && height >= requestedPickerHeight + 59f * density
    val pickerHeight = if (showReactions) requestedPickerHeight else 0f
    val pickerReserve = if (showReactions) pickerHeight + 5f * density else 0f
    val menuGap = 8f * density
    val available = (height - pickerReserve - menuGap).coerceAtLeast(1f)
    val tailFloor = if (showReactions) (MessageContextMotion.TailExtent - 5f) * density else 0f
    val requestedHeight = requestedMenuHeight.coerceIn(1f, 520f * density)
    val proportionalCap = min(available * .6f, available - tailFloor)
    // When a compact desktop reserves its dock, keep the final action visible if
    // the complete menu and a legible lifted bubble fit. Otherwise rows scroll.
    val previewFloor = max(tailFloor, min(source.height, 56f * density))
    val fullMenuFits = avoidedBottom > 0f && requestedHeight <= available - previewFloor
    val menuHeight = min(requestedHeight, if (fullMenuFits) requestedHeight else proportionalCap.coerceAtLeast(1f))
    val menuWidth = min(238f * density, width)
    val edge = max(source.width, source.height).coerceAtLeast(1f)
    val liftScale = min(1.15f, (edge + 26f * density) / edge)
    val previewScale = min(liftScale, min((width - if (showReactions) 61f * density else 0f).coerceAtLeast(1f) / source.width.coerceAtLeast(1f),
        (height - pickerReserve - menuHeight - menuGap).coerceAtLeast(1f) / source.height.coerceAtLeast(1f)))
    val previewWidth = source.width * previewScale
    val previewHeight = source.height * previewScale
    val stackHeight = max(previewHeight, tailFloor)
    val left = (if (tailOnRight) source.right - previewWidth else source.left).coerceIn(area.left, (area.right - previewWidth).coerceAtLeast(area.left))
    val top = source.top.coerceIn(area.top + pickerReserve, (area.bottom - menuHeight - menuGap - stackHeight).coerceAtLeast(area.top + pickerReserve))
    val preview = Rect(left, top, left + previewWidth, top + previewHeight)
    val menuLeft = (if (tailOnRight) preview.right - menuWidth else preview.left).coerceIn(area.left, (area.right - menuWidth).coerceAtLeast(area.left))
    val menu = Rect(menuLeft, preview.top + stackHeight + menuGap, menuLeft + menuWidth, preview.top + stackHeight + menuGap + menuHeight)
    val bar = if (showReactions) Rect(area.left, preview.top - 5f * density - pickerHeight, area.right, preview.top - 5f * density + MessageContextMotion.TailExtent * density) else null
    return DesktopMessageContextPlacement(preview, menu, bar, previewScale)
}
