// Bottom navigation compact selection threshold and size interpolation from Glasmio (Apache-2.0).
package io.github.lladlam.winglass.ui

import kotlin.math.roundToInt

internal fun normalizedBottomCompact(value: Float): Float =
    value.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f

internal fun bottomCompactOwnsInput(value: Float): Boolean = normalizedBottomCompact(value) >= .74f

internal data class DesktopBottomCompactSize(val mainWidth: Int, val auxiliaryWidth: Int, val height: Int)

internal fun desktopBottomCompactSize(
    width: Int, expandedHeight: Int, compactSize: Int, gap: Int,
    progress: Float, detached: Boolean, expandedWidthLimit: Int = width,
): DesktopBottomCompactSize {
    val p = normalizedBottomCompact(progress)
    val space = width.coerceAtLeast(0)
    val compact = compactSize.coerceAtLeast(0)
    val fullHeight = expandedHeight.coerceAtLeast(0)
    val height = (fullHeight + (compact - fullHeight) * p).roundToInt()
    // Always keep room for both independent targets at a small viewport.
    val reserve = gap.coerceIn(0, space)
    val auxiliary = if (detached || p > 0f) height.coerceAtMost((space - reserve) / 2) else 0
    val roomWithNeighbor = (space - auxiliary - if (auxiliary == 0) 0 else reserve).coerceAtLeast(0)
    val available = if (detached) roomWithNeighbor else space // merged members may overlap during separation
    val fullOpen = (space - (if (detached && auxiliary > 0) minOf(fullHeight, (space - reserve) / 2) + reserve else 0))
        .coerceIn(0, expandedWidthLimit.coerceAtLeast(0))
    val target = compact.coerceAtMost(roomWithNeighbor)
    val main = (fullOpen + (target - fullOpen) * p).roundToInt().coerceIn(0, available)
    return DesktopBottomCompactSize(main, auxiliary, height)
}


// The artwork center is solved from endpoints, not from cells whose widths are
// already changing this frame. Slot identities stay stable during pointer handoff.
internal fun desktopBottomTabCenter(
    expandedWidth: Float, compactWidth: Float, index: Int, count: Int,
    progress: Float, selectedArtwork: Boolean,
): Float {
    val t = normalizedBottomCompact(progress)
    val slot = (index.coerceIn(0, count.coerceAtLeast(1) - 1) + .5f) / count.coerceAtLeast(1)
    val from = expandedWidth * slot
    val to = compactWidth * if (selectedArtwork) .5f else slot
    return from + (to - from) * t
}

internal fun desktopBottomLabelAlpha(progress: Float): Float = 1f - normalizedBottomCompact(progress)
