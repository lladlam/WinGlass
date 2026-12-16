// Timing and layout constants adapted from Glasmio c0c1950, copyright 2026 NEORUAA, Apache-2.0.
package io.github.lladlam.winglass.ui

internal data class DesktopSearchReveal(val editor: Float, val cancel: Float, val leading: Float)

internal fun desktopSearchReveal(progress: Float): DesktopSearchReveal {
    val p = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    return DesktopSearchReveal(
        editor = ((p - .25f) / .45f).coerceIn(0f, 1f),
        cancel = ((p - .35f) / .45f).coerceIn(0f, 1f),
        leading = ((p - .10f) / .35f).coerceIn(0f, 1f),
    )
}

internal data class DesktopToolbarCollapse(val alpha: Float, val scale: Float, val blurDp: Float)

internal fun desktopToolbarCollapse(progress: Float): DesktopToolbarCollapse {
    val p = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    return DesktopToolbarCollapse(p, .92f + .08f * p, 8f * (1f - p))
}

internal fun desktopToolbarFitsCentered(available: Float, text: Int, leading: Float, trailing: Float): Boolean {
    val start = (available - text) / 2f
    return start >= leading && start + text <= available - trailing
}
