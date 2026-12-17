// Adapted from Glasmio c0c1950, Copyright 2026 NEORUAA (Apache-2.0).
package io.github.lladlam.winglass.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.github.lladlam.winglass.DesktopMaterialUnionShape
import io.github.lladlam.winglass.DesktopToolbarUnion
import io.github.lladlam.winglass.geometry.ContinuousRoundedRectangle
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

internal data class DesktopReactionLobe(val center: Offset, val radius: Float) {
    fun bounds(): Rect = Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius)
}

internal data class DesktopReactionGeometry(val pill: Rect, val lobes: List<DesktopReactionLobe>, val smoothness: Float) {
    val isNotEmpty: Boolean get() = !pill.isEmpty || lobes.any { it.radius > 0f }

    fun capsules(density: Density): List<Rect> = buildList {
        fun addPixels(rect: Rect) {
            val d = density.density
            val px = Rect(rect.left * d, rect.top * d, rect.right * d, rect.bottom * d)
            if (px.isFinite && !px.isEmpty) add(px)
        }
        addPixels(pill)
        lobes.forEach { if (it.radius > 0f) addPixels(it.bounds()) }
    }
}

private val pillShape = ContinuousRoundedRectangle(50)

/** The contour, material sampling and edge normal use a single union, not stacked lenses. */
internal class DesktopReactionBalloon(
    private val geometry: DesktopReactionGeometry,
    private val bridges: ReactionBridgeBuilder,
    override val opticalThicknessDp: Float,
) : DesktopMaterialUnionShape {
    override fun opticalUnion(density: Density): DesktopToolbarUnion? {
        val all = geometry.capsules(density)
        return if (all.isEmpty()) null else DesktopToolbarUnion(all, geometry.smoothness * density.density, sparsePaint = true)
    }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val all = geometry.capsules(density)
        val path = Path()
        all.forEachIndexed { i, r ->
            val piece = Path()
            if (i == 0 && !geometry.pill.isEmpty) {
                when (val outline = pillShape.createOutline(r.size, layoutDirection, Density(1f))) {
                    is Outline.Generic -> piece.addPath(outline.path, r.topLeft)
                    is Outline.Rounded -> piece.addPath(Path().apply { addRoundRect(outline.roundRect) }, r.topLeft)
                    is Outline.Rectangle -> piece.addRect(outline.rect.translate(r.topLeft))
                }
            } else piece.addOval(r)
            if (path.isEmpty) path.addPath(piece)
            else path.op(path, piece, PathOperation.Union)
        }
        val smoothness = geometry.smoothness * density.density
        for (i in all.indices) for (j in i + 1 until all.size) {
            bridges.patch(all[i], all[j], smoothness)?.let { path.op(path, it, PathOperation.Union) }
        }
        return Outline.Generic(path)
    }
}

/** Local zero-contour patches use the same normal-weighted CASDF union as navigation glass.
 * Only neighboring boundaries are sampled; the long pill and disconnected dots retain exact arcs.
 */
internal class ReactionBridgeBuilder {
    private var samples = FloatArray(0)
    private val first = FloatArray(3)
    private val second = FloatArray(3)

    private fun field(rect: Rect, x: Float, y: Float, result: FloatArray) {
        val r = min(rect.width, rect.height) * .5f
        val dx = x - rect.center.x
        val dy = y - rect.center.y
        val qx = abs(dx) - (rect.width * .5f - r)
        val qy = abs(dy) - (rect.height * .5f - r)
        val px = max(qx, 0f)
        val py = max(qy, 0f)
        val length = sqrt(px * px + py * py)
        result[0] = length + min(max(qx, qy), 0f) - r
        if (length > .000001f) {
            result[1] = px / length * if (dx < 0f) -1f else 1f
            result[2] = py / length * if (dy < 0f) -1f else 1f
        } else {
            result[1] = if (qx > qy) (if (dx < 0f) -1f else 1f) else 0f
            result[2] = if (qx > qy) 0f else (if (dy < 0f) -1f else 1f)
        }
    }

    private fun distance(a: Rect, b: Rect, clip: Rect, k: Float, x: Float, y: Float): Float {
        field(a, x, y, first)
        field(b, x, y, second)
        val radius = k * (.5f - .5f * (first[1] * second[1] + first[2] * second[2])).coerceIn(0f, 1f)
        val h = if (radius <= .000001f) (if (first[0] < second[0]) 1f else 0f)
            else (.5f + .5f * (second[0] - first[0]) / radius).coerceIn(0f, 1f)
        val union = second[0] + (first[0] - second[0]) * h - radius * h * (1f - h)
        // Intersect with a small neck window. Its straight cuts lie inside the exact base union.
        val window = max(max(clip.left - x, x - clip.right), max(clip.top - y, y - clip.bottom))
        return max(union, window)
    }

    fun patch(a: Rect, b: Rect, k: Float): Path? {
        if (k <= .000001f) return null
        val guard = k + 1f
        val clip = Rect(max(a.left, b.left) - guard, max(a.top, b.top) - guard,
            min(a.right, b.right) + guard, min(a.bottom, b.bottom) + guard)
        if (clip.width <= 0f || clip.height <= 0f) return null
        // No smoothing is possible when the nearest exterior gap exceeds k/4.
        val r = min(a.width, a.height) * .5f
        val axisLeft = a.left + r
        val axisRight = a.right - r
        val axisTop = a.top + r
        val axisBottom = a.bottom - r
        val cx = b.center.x.coerceIn(min(axisLeft, axisRight), max(axisLeft, axisRight))
        val cy = b.center.y.coerceIn(min(axisTop, axisBottom), max(axisTop, axisBottom))
        val dx = b.center.x - cx
        val dy = b.center.y - cy
        if (sqrt(dx * dx + dy * dy) > min(a.width, a.height) * .5f + min(b.width, b.height) * .5f + k * .25f) return null
        val step = .75f
        val bounds = Rect(clip.left - step, clip.top - step, clip.right + step, clip.bottom + step)
        val columns = ceil(bounds.width / step).toInt().coerceAtLeast(2)
        val rows = ceil(bounds.height / step).toInt().coerceAtLeast(2)
        val stride = columns + 1
        val count = stride * (rows + 1)
        if (samples.size < count) samples = FloatArray(count)
        val sx = bounds.width / columns
        val sy = bounds.height / rows
        for (y in 0..rows) for (x in 0..columns) {
            samples[y * stride + x] = distance(a, b, clip, k, bounds.left + x * sx, bounds.top + y * sy)
        }
        val vertices = HashMap<Long, Offset>()
        val neighbors = HashMap<Long, MutableList<Long>>()
        fun link(firstKey: Long, secondKey: Long) {
            neighbors.getOrPut(firstKey) { ArrayList(2) }.add(secondKey)
            neighbors.getOrPut(secondKey) { ArrayList(2) }.add(firstKey)
        }
        val indices = IntArray(4)
        val keys = LongArray(4)
        val crossings = IntArray(4)
        for (y in 0 until rows) for (x in 0 until columns) {
            indices[0] = y * stride + x; indices[1] = indices[0] + 1
            indices[3] = (y + 1) * stride + x; indices[2] = indices[3] + 1
            keys[0] = indices[0].toLong() * 2; keys[1] = indices[1].toLong() * 2 + 1
            keys[2] = indices[3].toLong() * 2; keys[3] = keys[0] + 1
            var crossingCount = 0
            for (edge in 0..3) {
                val start = indices[edge]
                val end = indices[(edge + 1) % 4]
                val d0 = samples[start]
                val d1 = samples[end]
                if ((d0 < 0f) == (d1 < 0f)) continue
                crossings[crossingCount++] = edge
                val key = keys[edge]
                if (key !in vertices) {
                    val t = (d0 / (d0 - d1)).coerceIn(0f, 1f)
                    val ax = bounds.left + (start % stride) * sx
                    val ay = bounds.top + (start / stride) * sy
                    val bx = bounds.left + (end % stride) * sx
                    val by = bounds.top + (end / stride) * sy
                    vertices[key] = Offset(ax + (bx - ax) * t, ay + (by - ay) * t)
                }
            }
            if (crossingCount == 2) link(keys[crossings[0]], keys[crossings[1]])
            else if (crossingCount == 4) {
                val centerInside = distance(a, b, clip, k, bounds.left + (x + .5f) * sx, bounds.top + (y + .5f) * sy) < 0f
                for (corner in 0..3) if ((samples[indices[corner]] < 0f) != centerInside) {
                    link(keys[(corner + 3) % 4], keys[corner])
                }
            }
        }
        if (vertices.isEmpty()) return null
        val visited = HashSet<Long>()
        return Path().apply {
            for (start in vertices.keys) {
                if (start in visited) continue
                val origin = vertices.getValue(start)
                moveTo(origin.x, origin.y)
                var previous = -1L
                var current = start
                while (visited.add(current)) {
                    val next = neighbors[current]?.firstOrNull { it != previous } ?: break
                    if (next == start) { close(); break }
                    val point = vertices.getValue(next)
                    lineTo(point.x, point.y)
                    previous = current
                    current = next
                }
            }
        }
    }
}
