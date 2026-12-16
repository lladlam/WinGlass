// Adapted from Glasmio c0c1950 SheetContentOverscroll (Apache-2.0).
package io.github.lladlam.winglass.ui

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal fun desktopSheetReboundDistance(offset: Float, input: Float, extent: Float): Float {
    if (!offset.isFinite() || !input.isFinite() || !extent.isFinite() || extent <= 0f) return 0f
    val raw = IosSheetMotion.unconstrainedExcess(offset.coerceIn(0f, extent * .999f), extent)
    return IosSheetMotion.rubberBand((raw + input).coerceAtLeast(0f), extent)
}

internal class DesktopSheetContentOverscroll(
    private val scope: CoroutineScope,
    private val extent: Float,
) {
    private val owner = mutableStateOf<Effect?>(null)
    private val offset = mutableFloatStateOf(0f)
    private val mounted = LinkedHashSet<Effect>()
    private var motion: Job? = null
    private var dispatching: Effect? = null
    private var wheelTarget: Effect? = null
    private val trace = java.lang.Boolean.getBoolean("winglass.qa.traceTopTabOptics")

    fun factory(underlying: OverscrollFactory?): OverscrollFactory = Factory(this, underlying)

    private data class Factory(
        val sheet: DesktopSheetContentOverscroll,
        val underlying: OverscrollFactory?,
    ) : OverscrollFactory {
        override fun createOverscrollEffect(): OverscrollEffect =
            sheet.Effect(underlying?.createOverscrollEffect())
    }

    fun targetWheel(body: LayoutCoordinates?, position: Offset) {
        // MouseWheelScrollingLogic can skip the effect when the child is at an edge.
        // Pick only a mounted viewport hit by the pointer; never stretch an adjacent list.
        wheelTarget = if (body?.isAttached != true || !position.isSpecifiedInSheet()) null else mounted
            .mapNotNull { effect ->
                val c = effect.coordinates?.takeIf { it.isAttached } ?: return@mapNotNull null
                val p = runCatching { c.localPositionOf(body, position) }.getOrNull() ?: return@mapNotNull null
                if (p.x >= 0f && p.y >= 0f && p.x < c.size.width && p.y < c.size.height)
                    effect to c.size.width.toLong() * c.size.height
                else null
            }.minByOrNull { it.second }?.first
    }

    private fun target(wheel: Boolean): Effect? = dispatching ?: wheelTarget.takeIf { wheel }

    fun pull(delta: Float, wheel: Boolean): Float {
        val target = target(wheel) ?: return 0f
        if (!delta.isFinite() || delta <= 0f || extent <= 0f) return 0f
        motion?.cancel()
        motion = null
        val current = if (owner.value === target) offset.floatValue else 0f
        owner.value = target
        offset.floatValue = desktopSheetReboundDistance(current, delta, extent)
        if (trace) println("SHEET_CONTENT_REBOUND pull=${offset.floatValue} wheel=$wheel")
        return delta
    }

    fun pullBack(delta: Float, wheel: Boolean): Float {
        val target = target(wheel) ?: return 0f
        if (owner.value !== target || offset.floatValue <= 0f || !delta.isFinite() || delta >= 0f) return 0f
        val raw = IosSheetMotion.unconstrainedExcess(offset.floatValue, extent)
        val used = delta.coerceAtLeast(-raw)
        motion?.cancel()
        motion = null
        offset.floatValue = desktopSheetReboundDistance(offset.floatValue, used, extent)
        if (offset.floatValue <= .01f) resetEffect()
        if (trace) println("SHEET_CONTENT_REBOUND reverse=$used remainder=${delta - used}")
        return used
    }

    /** Read by the bounded strip that draws the same translated child. */
    val displacement: Float get() = offset.floatValue

    fun release() {
        val target = owner.value ?: return
        if (motion?.isActive != true) rebound(target, 0f)
    }

    private fun rebound(target: Effect, velocity: Float) {
        if (owner.value !== target) return
        motion?.cancel()
        val speed = if (velocity.isFinite()) velocity.coerceIn(0f, extent * 12f) else 0f
        if (trace) println("SHEET_CONTENT_REBOUND release=${offset.floatValue} velocity=$speed")
        motion = scope.launch {
            AnimationState(offset.floatValue, speed).animateTo(0f, IosSheetMotion.materialSpringSpec()) {
                offset.floatValue = value.coerceIn(0f, extent)
            }
            offset.floatValue = 0f
            owner.value = null
            if (trace) println("SHEET_CONTENT_REBOUND rest")
        }
    }

    fun reset() {
        wheelTarget = null
        resetEffect()
    }

    private fun resetEffect() {
        motion?.cancel()
        motion = null
        offset.floatValue = 0f
        owner.value = null
    }

    private fun detach(effect: Effect) {
        mounted -= effect
        effect.coordinates = null
        if (wheelTarget === effect) wheelTarget = null
        if (owner.value === effect) resetEffect()
    }

    private inner class Effect(private val underlying: OverscrollEffect?) : OverscrollEffect {
        var coordinates: LayoutCoordinates? = null
        override val isInProgress: Boolean get() = owner.value === this || underlying?.isInProgress == true
        private val underlyingNode = underlying?.node
        override val node: DelegatableNode = if (underlyingNode is LayoutModifierNode) {
            // The delegation can contain only one layout modifier. Other edges
            // keep their original node; the specialized leading edge draws locally.
            object : DelegatingNode(), DrawModifierNode, GlobalPositionAwareModifierNode {
                init { delegate(underlyingNode) }
                override fun onGloballyPositioned(coordinates: LayoutCoordinates) = place(coordinates)
                override fun ContentDrawScope.draw() {
                    clipRect { translate(top = distance()) { this@draw.drawContent() } }
                }
                override fun onDetach() { detach(this@Effect) }
            }
        } else {
            object : DelegatingNode(), LayoutModifierNode, DrawModifierNode, GlobalPositionAwareModifierNode {
                init { underlyingNode?.let { delegate(it) } }
                override fun onGloballyPositioned(coordinates: LayoutCoordinates) = place(coordinates)
                override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
                    val child = measurable.measure(constraints)
                    return layout(child.width, child.height) {
                        child.placeWithLayer(0, 0) { translationY = distance() }
                    }
                }
                override fun ContentDrawScope.draw() {
                    clipRect { this@draw.drawContent() }
                }
                override fun onDetach() { detach(this@Effect) }
            }
        }

        private fun place(c: LayoutCoordinates) {
            coordinates = c
            mounted += this
        }

        private fun distance(): Float = if (owner.value === this) offset.floatValue else 0f

        override fun applyToScroll(delta: Offset, source: NestedScrollSource, performScroll: (Offset) -> Offset): Offset {
            val dispatch: (Offset) -> Offset = { remaining ->
                val previous = dispatching
                dispatching = this
                try { performScroll(remaining) } finally { dispatching = previous }
            }
            return underlying?.applyToScroll(delta, source, dispatch) ?: dispatch(delta)
        }

        override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
            val dispatch: suspend (Velocity) -> Velocity = { available ->
                val consumed = performFling(available)
                if (owner.value === this && available.y.isFinite() && consumed.y.isFinite()) {
                    val trailing = (available.y - consumed.y).coerceIn(0f, available.y.coerceAtLeast(0f))
                    rebound(this, trailing)
                    consumed + Velocity(0f, trailing)
                } else consumed
            }
            if (underlying != null) underlying.applyToFling(velocity, dispatch) else dispatch(velocity)
        }
    }
}

private fun Offset.isSpecifiedInSheet(): Boolean = this != Offset.Unspecified && x.isFinite() && y.isFinite()
