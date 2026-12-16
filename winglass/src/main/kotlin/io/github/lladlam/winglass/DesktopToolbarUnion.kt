// Continuously sampled toolbar action unions, adapted from Glasmio c0c1950 (Apache-2.0).
package io.github.lladlam.winglass

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import io.github.lladlam.winglass.glass.render.Backdrop
import org.jetbrains.skia.RuntimeShaderBuilder
import kotlin.math.abs

internal val LocalDesktopToolbarGroup = staticCompositionLocalOf<DesktopToolbarGroup?> { null }
internal const val MaxToolbarCapsules = 16

/** Coordinates are read from the original child layout; the material never participates in sizing. */
internal class DesktopToolbarGroup(
    val backdrop: Backdrop,
    val bottomLens: io.github.lladlam.winglass.glass.DesktopBottomLensSources? = null,
) {
    private data class Member(val coords: LayoutCoordinates, val livePress: () -> Float, val active: () -> Boolean)
    private val members = mutableStateMapOf<Any, Member>()
    var host: LayoutCoordinates? = null
    fun place(key: Any, coordinates: LayoutCoordinates, livePress: () -> Float, active: () -> Boolean = { true }) {
        members[key] = Member(coordinates, livePress, active)
    }
    fun release(key: Any) { members.remove(key) }
    fun clear() { members.clear(); host = null; bottomLens?.clear() }

    fun groups(gap: Float) = desktopToolbarRuns(geometry(), gap)

    fun geometry(): List<Rect> {
        val root = host?.takeIf { it.isAttached } ?: return emptyList()
        val origin = root.localToWindow(Offset.Zero)
        val bounds = members.values.mapNotNull { member ->
            if (!member.active()) return@mapNotNull null
            // Subscribe the group draw to members' layer animation, even when layout does not remeasure.
            member.livePress()
            val coord = member.coords
            if (!coord.isAttached) return@mapNotNull null
            // Use window-space transforms for a moving graphics layer; map all four corners.
            val w = coord.size.width.toFloat()
            val h = coord.size.height.toFloat()
            val points = listOf(Offset.Zero, Offset(w, 0f), Offset(0f, h), Offset(w, h))
                .map { coord.localToWindow(it) - origin }
            if (points.any { !it.isValid() }) null else Rect(
                points.minOf { it.x }, points.minOf { it.y }, points.maxOf { it.x }, points.maxOf { it.y },
            ).takeUnless { it.isEmpty }
        }.sortedBy { it.left }
        return bounds
    }
}

internal fun desktopToolbarRuns(bounds: List<Rect>, gap: Float): List<List<Rect>> = buildList {
    var run = mutableListOf<Rect>()
    for (item in bounds.sortedBy { it.left }) {
        val last = run.lastOrNull()
        val compatible = last != null && run.size < MaxToolbarCapsules &&
            abs(item.left - last.right - gap) <= gap.coerceAtLeast(2f) &&
            abs(item.center.y - last.center.y) <= 3f && abs(item.height - last.height) <= 4f
        if (!compatible && run.isNotEmpty()) {
            add(run)
            run = mutableListOf()
        }
        run.add(item)
    }
    if (run.isNotEmpty()) add(run)
}

internal data class DesktopToolbarUnion(val capsules: List<Rect>, val smoothness: Float) {
    init { require(capsules.isNotEmpty() && capsules.size <= MaxToolbarCapsules) }
    val paintBounds = Rect(capsules.minOf { it.left }, capsules.minOf { it.top }, capsules.maxOf { it.right },
        capsules.maxOf { it.bottom }).inflate(smoothness * .25f + 3f)
}

internal fun RuntimeShaderBuilder.bindToolbarUnion(union: DesktopToolbarUnion) {
    val elements = FloatArray(MaxToolbarCapsules * 4)
    union.capsules.forEachIndexed { i, r ->
        elements[i * 4] = r.center.x
        elements[i * 4 + 1] = r.center.y
        elements[i * 4 + 2] = r.width / 2
        elements[i * 4 + 3] = r.height / 2
    }
    uniform("toolbarElements", elements)
    uniform("toolbarMix", union.capsules.size.toFloat(), union.smoothness)
}

internal val DesktopToolbarUnionShader = DesktopMenuField.substringBefore("uniform float4 incoming;") + """
uniform float4 toolbarElements[16];
uniform float2 toolbarMix;
float3 glassBoundaryField(float2 p) {
    float3 a = float3(100000.0, 0.0, -1.0);
    for (int i = 0; i < 16; ++i) {
        if (float(i) >= toolbarMix.x) break;
        float4 capsule = toolbarElements[i];
        float r = min(capsule.z, capsule.w);
        float3 b = nativeGlassRoundedField(p - capsule.xy, capsule.zw, float2(r), 0.0);
        if (i == 0) a = b;
        else {
            float k = toolbarMix.y * clamp(.5 - .5 * dot(a.yz, b.yz), 0.0, 1.0);
            float h = k <= .000001 ? (a.x < b.x ? 1.0 : 0.0)
                : clamp(.5 + .5 * (b.x - a.x) / k, 0.0, 1.0);
            a = float3(mix(b.x, a.x, h) - k * h * (1.0 - h), mix(b.yz, a.yz, h));
        }
    }
    return a;
}
"""
