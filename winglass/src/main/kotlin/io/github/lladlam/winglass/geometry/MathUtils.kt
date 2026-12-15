// Adapted from Capsule 2.1.3 by Kyant (Apache-2.0).
package io.github.lladlam.winglass.geometry

@Suppress("NOTHING_TO_INLINE")
internal inline fun lerp(start: Double, stop: Double, fraction: Double): Double {
    return start + (stop - start) * fraction
}
