// Continuously sampled toolbar action unions, adapted from Glasmio c0c1950 (Apache-2.0).
package io.github.lladlam.winglass

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.findRootCoordinates
import io.github.lladlam.winglass.glass.bottomContactMemberRuns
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
    private val bottomPressReachDp: () -> Float = { 0f },
) {
    private data class Member(
        val coords: LayoutCoordinates, val livePress: () -> Float, val active: () -> Boolean,
        val press: () -> ToolbarContactPress?, val visualScale: () -> Float,
    )
    private val members = mutableStateMapOf<Any, Member>()
    private val tracePlatter = java.lang.Boolean.getBoolean("winglass.qa.traceBottomPlatter")
    var host: LayoutCoordinates? = null
    fun place(
        key: Any, coordinates: LayoutCoordinates, livePress: () -> Float, active: () -> Boolean = { true },
        press: () -> ToolbarContactPress? = { null }, visualScale: () -> Float = { 1f },
    ) { members[key] = Member(coordinates, livePress, active, press, visualScale) }
    fun release(key: Any) { members.remove(key) }
    fun clear() { members.clear(); host = null; bottomLens?.clear() }

    fun bottomRuns(reach: Float): List<List<ToolbarContactFrame>> {
        val root = host?.takeIf { it.isAttached } ?: return emptyList()
        val frames = members.entries.mapNotNull { (key, member) ->
            val c = member.coords
            if (!member.active() || !c.isAttached || root.findRootCoordinates() !== c.findRootCoordinates())
                return@mapNotNull null
            member.livePress()
            val raw = Size(c.size.width.toFloat(), c.size.height.toFloat())
            if (raw.isEmpty()) return@mapNotNull null
            val origin = root.localPositionOf(c, Offset.Zero)
            val x = root.localPositionOf(c, Offset(1f, 0f)) - origin
            val y = root.localPositionOf(c, Offset(0f, 1f)) - origin
            if (!origin.isValid() || !x.isValid() || !y.isValid()) return@mapNotNull null
            val points = listOf(origin, origin + x * raw.width, origin + y * raw.height,
                origin + x * raw.width + y * raw.height)
            val base = Rect(points.minOf { it.x }, points.minOf { it.y }, points.maxOf { it.x }, points.maxOf { it.y })
            val scale = member.visualScale().takeIf { it.isFinite() && it > 0f } ?: 1f
            val pivot = base.center
            fun expand(value: Offset): Offset = pivot + (value - pivot) * scale
            val bounds = if (scale == 1f) base else Rect(expand(base.topLeft), expand(base.bottomRight))
            if (scale != 1f && tracePlatter) println(
                "BOTTOM_PLATTER ${base.width} ${base.height} ${bounds.width} ${bounds.height} $scale",
            )
            if (bounds.isEmpty) return@mapNotNull null
            val press = member.press()?.takeIf { it.progress > .001f }
            val pressCoords = press?.localTo ?: c
            val point = if (press != null && pressCoords.isAttached && press.point.isValid() &&
                root.findRootCoordinates() === pressCoords.findRootCoordinates()
            ) root.localPositionOf(pressCoords, press.point) else Offset.Unspecified
            ToolbarContactFrame(key, bounds, raw, Offset(x.getDistance() * scale, y.getDistance() * scale), point, press)
        }
        return bottomContactMemberRuns(frames, reach) { it.bounds }
    }

    fun sharesBottomPress(key: Any, density: Float): Boolean {
        val px = density * bottomPressReachDp()
        if (px <= .001f || backdrop.frame?.shader == null || backdrop.frame.sourceCoordinates?.isAttached != true)
            return false
        return bottomRuns(px).any { run -> run.size > 1 && run.any { it.key == key } }
    }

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

/** Common lens-source transform in the stationary toolbar host's local coordinates. */
internal data class DesktopToolbarAffine(val pivot: Offset, val scale: Offset, val reference: Offset) {
    val valid: Boolean get() = pivot.isValid() && reference.isValid() && scale.isValid() &&
        scale.x > .0001f && scale.y > .0001f

    fun point(value: Offset) = Offset(
        pivot.x + (value.x - pivot.x) * scale.x, pivot.y + (value.y - pivot.y) * scale.y,
    )
    fun bounds(rect: Rect): Rect = Rect(point(rect.topLeft), point(rect.bottomRight))
    fun highlight(press: ToolbarSharedPress): ToolbarSharedPress = press.copy(
        center = point(press.center), radius = Offset(press.radius.x * scale.x, press.radius.y * scale.y),
        washBounds = bounds(press.washBounds),
    )
}

internal data class DesktopToolbarUnion(
    val capsules: List<Rect>, val smoothness: Float,
    val press: ToolbarSharedPress? = null,
    val affine: DesktopToolbarAffine? = null,
) {
    init { require(capsules.isNotEmpty() && capsules.size <= MaxToolbarCapsules) }
    val paintBounds = Rect(capsules.minOf { it.left }, capsules.minOf { it.top }, capsules.maxOf { it.right },
        capsules.maxOf { it.bottom }).let { bounds ->
        // The SDF support is transformed but the physical edge band is not.
        val contact = bounds.inflate(smoothness * .25f)
        (affine?.bounds(contact) ?: contact).inflate(3f)
    }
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
    union.affine?.let { pose ->
        uniform("toolbarAffine", pose.pivot.x, pose.pivot.y, 1f / pose.scale.x, 1f / pose.scale.y)
        uniform("toolbarReferenceCenter", pose.reference.x, pose.reference.y)
    }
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

// Same contour before and after projection. Convert its signed distance back to
// host pixels using the inverse-transpose normal, as in NavigationContactRefraction.kt.
internal val DesktopToolbarAffineShader = DesktopToolbarUnionShader
    .replace("float3 glassBoundaryField", "float3 toolbarOriginalField") + """
uniform float4 toolbarAffine;
uniform float2 toolbarReferenceCenter;
float3 glassBoundaryField(float2 p) {
    float3 raw = toolbarOriginalField(toolbarAffine.xy + (p - toolbarAffine.xy) * toolbarAffine.zw);
    float2 transformed = raw.yz * toolbarAffine.zw;
    float m = max(length(transformed), .0001);
    return float3(raw.x / m, transformed / m);
}
float2 toolbarOpticalNormal(float2 p, float2 normal) {
    float2 depth = p - toolbarReferenceCenter;
    depth /= max(length(depth), .0001);
    float2 blended = normal + depth * max(dot(normal, depth), 0.0);
    return blended / max(length(blended), .0001);
}
"""
