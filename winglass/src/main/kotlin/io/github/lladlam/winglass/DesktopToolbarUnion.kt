// Continuously sampled toolbar action unions, adapted from Glasmio c0c1950 (Apache-2.0).
package io.github.lladlam.winglass

import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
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
    private val menuSmoothnessDp: () -> Float = { 36f },
) {
    private data class Member(
        val coords: LayoutCoordinates, val livePress: () -> Float, val active: () -> Boolean,
        val press: () -> ToolbarContactPress?, val visualScale: () -> Float,
        val topDrive: (() -> DesktopToolbarLiftDrive)?,
    )
    private val members = mutableStateMapOf<Any, Member>()
    private val tracePlatter = java.lang.Boolean.getBoolean("winglass.qa.traceBottomPlatter")
    var host: LayoutCoordinates? = null
    var adaptiveTone: State<Float>? = null
    var menuTransfer by mutableStateOf<ToolbarMenuTransfer?>(null)
        private set
    fun acquireMenu(transfer: ToolbarMenuTransfer) { menuTransfer = transfer }
    fun releaseMenu(transfer: ToolbarMenuTransfer) {
        if (menuTransfer === transfer) menuTransfer = null
    }
    // Follow the same connected runs as the material painter, not everything in the Row.
    fun menuSource(source: Rect, gap: Float, density: Float): ToolbarMenuSource? {
        val root = host?.takeIf { it.isAttached } ?: return null
        val origin = root.localToWindow(Offset.Zero)
        if (!origin.isValid()) return null
        return toolbarMenuSource(keyedGroups(gap, density), source.translate(-origin))?.let {
            it.copy(bounds = it.bounds.translate(origin),
                smoothness = menuSmoothnessDp() * density, hostOrigin = origin)
        }
    }
    fun keyedGroups(gap: Float, density: Float): List<List<ToolbarMenuMember>> =
        desktopToolbarKeyedRuns(keyedGeometry(), gap).map { run ->
            val pose = topRunPose(run, density)
            run.map { member ->
                val local = pose?.forMember(member.slot) ?: drivenTransform(member, density)
                member.copy(bounds = local.bounds(member.slot))
            }
        }
    fun hidesMenuMaterial(run: List<ToolbarMenuMember>): Boolean =
        menuTransfer?.let { transfer ->
            transfer.replacesLive && run.map { it.key }.toSet() == transfer.keys
        } == true

    fun place(
        key: Any, coordinates: LayoutCoordinates, livePress: () -> Float, active: () -> Boolean = { true },
        press: () -> ToolbarContactPress? = { null }, visualScale: () -> Float = { 1f },
        topDrive: (() -> DesktopToolbarLiftDrive)? = null,
    ) { members[key] = Member(coordinates, livePress, active, press, visualScale, topDrive) }
    fun release(key: Any) { members.remove(key) }
    fun clear() { members.clear(); host = null; menuTransfer = null; bottomLens?.clear() }

    fun bottomRuns(reach: Float): List<List<ToolbarContactFrame>> =
        bottomContactMemberRuns(contactFrames(), reach) { it.bounds }

    fun topPress(run: List<ToolbarMenuMember>, density: Float, dark: Boolean): ToolbarSharedPress? =
        strongestToolbarPress(run.mapNotNull { item ->
            val p = members[item.key]?.press?.invoke() ?: return@mapNotNull null
            val slot = item.slot
            val actual = item.bounds
            val scale = Offset(actual.width / slot.width, actual.height / slot.height)
            val point = if (!p.point.isValid()) Offset.Unspecified else actual.topLeft +
                Offset(p.point.x * scale.x, p.point.y * scale.y)
            ToolbarContactFrame(item.key, actual, slot.size, scale, point, p)
        }, density, dark)

    fun topPress(keys: Set<Any>, density: Float, dark: Boolean): ToolbarSharedPress? =
        keyedGroups(8f * density, density).firstOrNull { it.map { m -> m.key }.toSet() == keys }
            ?.let { topPress(it, density, dark) }

    fun topButtonPose(key: Any, density: Float): DesktopButtonTransform? {
        val run = desktopToolbarKeyedRuns(keyedGeometry(), 8f * density)
            .firstOrNull { group -> group.any { it.key == key } } ?: return null
        val member = run.first { it.key == key }
        return topRunPose(run, density)?.forMember(member.slot) ?: drivenTransform(member, density)
    }

    fun topGlyphPlacement(key: Any, coordinates: LayoutCoordinates, density: Float): ToolbarGlyphPlacement? {
        val stationary = toolbarGlyphPlacement(coordinates) ?: return null
        val slot = members[key]?.coords?.takeIf { it.isAttached } ?: return null
        val center = slot.localToWindow(Offset(slot.size.width * .5f, slot.size.height * .5f))
        val pose = topButtonPose(key, density) ?: return null
        return stationary.lifted(center, pose)
    }

    private fun drivenTransform(member: ToolbarMenuMember, density: Float): DesktopButtonTransform =
        (members[member.key]?.topDrive?.invoke() ?: DesktopToolbarLiftDrive()).transform(member.slot.size, density)

    private fun topRunPose(run: List<ToolbarMenuMember>, density: Float): DesktopToolbarLiftPose? {
        if (run.size < 2 || menuSmoothnessDp() <= .001f) return null
        val driver = run.mapNotNull { members[it.key]?.topDrive?.invoke() }
            .maxWithOrNull(compareBy<DesktopToolbarLiftDrive> { it.glow }.thenBy { it.press }) ?: return null
        return desktopToolbarLiftPose(run.map { it.slot }, driver, density)
    }

    fun sharesTopPress(key: Any, density: Float): Boolean =
        bottomLens == null && menuSmoothnessDp() > 0f &&
            backdrop.frame?.shader != null && backdrop.frame.sourceCoordinates?.isAttached == true &&
            desktopToolbarKeyedRuns(keyedGeometry(), 8f * density).any { run -> run.size > 1 && run.any { it.key == key } }

    private fun contactFrames(keys: Set<Any>? = null): List<ToolbarContactFrame> {
        val root = host?.takeIf { it.isAttached } ?: return emptyList()
        return members.entries.mapNotNull { (key, member) ->
            val c = member.coords
            if ((keys != null && key !in keys) || !member.active() ||
                !c.isAttached || root.findRootCoordinates() !== c.findRootCoordinates())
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
    }

    fun sharesBottomPress(key: Any, density: Float): Boolean {
        val px = density * bottomPressReachDp()
        if (px <= .001f || backdrop.frame?.shader == null || backdrop.frame.sourceCoordinates?.isAttached != true)
            return false
        return bottomRuns(px).any { run -> run.size > 1 && run.any { it.key == key } }
    }

    private fun keyedGeometry(): List<ToolbarMenuMember> {
        val root = host?.takeIf { it.isAttached } ?: return emptyList()
        val origin = root.localToWindow(Offset.Zero)
        val bounds = members.entries.mapNotNull { (key, member) ->
            if (!member.active()) return@mapNotNull null
            // Top members register the stationary pointer/semantics layout, not the moving layer.
            val coord = member.coords
            if (!coord.isAttached || root.findRootCoordinates() !== coord.findRootCoordinates()) return@mapNotNull null
            // Use window-space transforms for a moving graphics layer; map all four corners.
            val w = coord.size.width.toFloat()
            val h = coord.size.height.toFloat()
            val corners = listOf(Offset.Zero, Offset(w, 0f), Offset(0f, h), Offset(w, h))
            fun bounds(points: List<Offset>): Rect? {
                val physical = points.map { coord.localToWindow(it) - origin }
                if (physical.any { !it.isValid() }) return null
                return Rect(physical.minOf { it.x }, physical.minOf { it.y },
                    physical.maxOf { it.x }, physical.maxOf { it.y }).takeUnless { it.isEmpty }
            }
            val slot = bounds(corners) ?: return@mapNotNull null
            ToolbarMenuMember(key, slot)
        }.sortedBy { it.bounds.left }
        return bounds
    }
}

// The contact topology follows layout cells, but the glass follows live, lifted members.
internal data class ToolbarMenuMember(val key: Any, val bounds: Rect, val slot: Rect = bounds)
internal data class ToolbarMenuSource(
    val keys: Set<Any>, val bounds: Rect, val capsules: List<Rect>, val smoothness: Float = 0f,
    val hostOrigin: Offset = Offset.Zero,
) {
    // [capsules] is in group-local window-pixel axes, relative to the group center.
    fun outline() = ToolbarMenuOutline(capsules, bounds.size, smoothness)
}
internal data class ToolbarMenuTransfer(val keys: Set<Any>, val portal: DesktopMenuAnchorPortal) {
    val replacesLive: Boolean get() = portal.paintsInOverlay() && portal.hasAll(keys)
    // A completed opening must never replay an old light on closing or on a quick reversal.
    val openingLight = ToolbarMenuOpeningLight()
}

internal fun toolbarMenuSource(runs: List<List<ToolbarMenuMember>>, source: Rect): ToolbarMenuSource? {
    if (source.isEmpty) return null
    // Pick the actual trigger by greatest overlap before checking its group; never select a
    // nearby fused run just because the anchor overlaps a sliver of its edge.
    val winner = runs.flatten().mapNotNull { member ->
        val overlap = member.slot.intersect(source)
        if (overlap.isEmpty) null else member.key to overlap.width * overlap.height
    }.maxByOrNull { it.second }?.first ?: return null
    val run = runs.first { group -> group.any { it.key == winner } }.takeIf { it.size > 1 } ?: return null
    val bounds = Rect(
        run.minOf { it.bounds.left }, run.minOf { it.bounds.top },
        run.maxOf { it.bounds.right }, run.maxOf { it.bounds.bottom },
    )
    return ToolbarMenuSource(run.map { it.key }.toSet(), bounds, run.map { it.bounds.translate(-bounds.center) })
}

internal fun desktopToolbarRuns(bounds: List<Rect>, gap: Float): List<List<Rect>> =
    desktopToolbarKeyedRuns(bounds.mapIndexed { i, bounds -> ToolbarMenuMember(i, bounds) }, gap)
        .map { run -> run.map { it.bounds } }

internal fun desktopToolbarKeyedRuns(bounds: List<ToolbarMenuMember>, gap: Float): List<List<ToolbarMenuMember>> = buildList {
    var run = mutableListOf<ToolbarMenuMember>()
    for (item in bounds.sortedBy { it.slot.left }) {
        val last = run.lastOrNull()?.slot
        val b = item.slot
        val compatible = last != null && run.size < MaxToolbarCapsules &&
            abs(b.left - last.right - gap) <= gap.coerceAtLeast(2f) &&
            abs(b.center.y - last.center.y) <= 3f && abs(b.height - last.height) <= 4f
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
    val sparsePaint: Boolean = false,
) {
    init { require(capsules.isNotEmpty() && capsules.size <= MaxToolbarCapsules) }
    val paintBounds = Rect(capsules.minOf { it.left }, capsules.minOf { it.top }, capsules.maxOf { it.right },
        capsules.maxOf { it.bottom }).let { bounds ->
        // The SDF support is transformed but the physical edge band is not.
        val contact = bounds.inflate(smoothness * .25f)
        (affine?.bounds(contact) ?: contact).inflate(3f)
    }

    /** Upper bound on where the union could leave a nonzero edge fragment.
     * Each pairwise CASDF operation lowers min(a,b) by at most k/4. Beyond
     * that possible cumulative reach, give the outward stroke its physical
     * width plus two device pixels for AA and clip quantization.
     */
    fun sparsePaintBounds(density: Float): List<Rect> {
        if (!sparsePaint || affine != null || capsules.size < 2 ||
            !density.isFinite() || density <= 0f) return emptyList()
        val outset = smoothness * (capsules.size - 1) * .25f + .533334f * density + 2f
        return capsules.map { it.inflate(outset).intersect(paintBounds) }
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

internal val DesktopToolbarUnionShader = NativeGlassSdfFunctions + NativeToolbarContactField + """
float3 glassBoundaryField(float2 p) { return toolbarContactField(p); }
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
