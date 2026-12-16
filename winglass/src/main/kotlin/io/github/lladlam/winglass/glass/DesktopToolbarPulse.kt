// Header dynamics adapted from Glasmio c0c1950, copyright 2026 NEORUAA (Apache-2.0).
package io.github.lladlam.winglass.glass

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import kotlin.math.*

private data class ContourSpring(val duration: Float, val z: Float) {
    val w = (2 * PI / duration).toFloat()
}

private class ContourTrack(initial: Float) {
    var value = initial
        private set
    var speed = 0f
        private set
    var target = initial
    var spring = ContourSpring(.416f, .75f)
    var delay = 0f
    val settled get() = abs(value - target) < .001f && abs(speed) < .015f && delay <= 0f

    fun snap() { value = target; speed = 0f; delay = 0f }
    fun step(seconds: Float) {
        val dt = (seconds - delay).coerceAtLeast(0f)
        delay = (delay - seconds).coerceAtLeast(0f)
        if (dt == 0f) return
        val (w,z) = spring.w to spring.z
        val x = value - target
        val v = speed
        val decay = exp(-z * w * dt)
        if (z < 1f) {
            val wd = w * sqrt(1f - z * z)
            val c = cos(wd * dt)
            val s = sin(wd * dt)
            value = target + decay * (x * c + (v + z * w * x) / wd * s)
            speed = decay * (v * c - (z * w * v + w * w * x) / wd * s)
        } else {
            val b = v + w * x
            value = target + decay * (x + b * dt)
            speed = decay * (v - w * b * dt)
        }
        if (settled) snap()
    }
}

internal data class DesktopToolbarContour(val xScale: Float = 1f, val yScale: Float = 1f, val kickDp: Float = 0f)

internal class DesktopToolbarPulse {
    private val x = arrayOf(ContourTrack(0f), ContourTrack(1f))
    private val y = arrayOf(ContourTrack(0f), ContourTrack(1f))
    private val kick = ContourTrack(0f)
    private val tracks = x + y + arrayOf(kick)
    private var rising = 0
    private var returnIn = 0f
    private var kickWindow = false
    private var revision by mutableIntStateOf(0)
    val settled get() = tracks.all { it.settled } && returnIn <= 0f

    fun trigger() {
        val up = rising
        val down = 1 - up
        for (channels in listOf(x, y)) {
            channels[up].target = 1f
            channels[up].spring = ContourSpring(.292f, .5f)
            channels[up].delay = 0f
            channels[down].target = 0f
        }
        x[down].spring = ContourSpring(.416f, .5f)
        x[down].delay = .142f
        y[down].spring = ContourSpring(.416f, .584f)
        y[down].delay = .113f
        rising = down
        kickWindow = true
    }

    fun measuredOffsets(previous: Map<Any,Int>, next: Map<Any,Int>, density: Float) {
        if (!kickWindow) return
        kickWindow = false
        val offsets = previous.keys.intersect(next.keys).map { next.getValue(it) - previous.getValue(it) }
        kick.target = if (offsets.isEmpty()) 0f else (offsets.average().toFloat() / (6f * density)).coerceIn(-16f,16f)
        kick.spring = ContourSpring(.25f, 1f)
        kick.delay = .05f
        returnIn = .15f
    }

    fun snap() {
        for (track in x + y) track.snap()
        kick.target = 0f
        kick.snap()
        returnIn = 0f
        kickWindow = false
        revision++
    }

    fun step(seconds: Float) {
        val dt = seconds.coerceIn(0f,1f)
        for (track in tracks) track.step(dt)
        if (returnIn > 0f) {
            returnIn -= dt
            if (returnIn <= 0f) {
                kick.target = 0f
                kick.spring = ContourSpring(.5f,.834f)
                kick.delay = 0f
            }
        }
        revision++
    }

    fun pose(widthDp: Float, heightDp: Float): DesktopToolbarContour {
        revision
        fun scale(ch: Array<ContourTrack>, extent: Float): Float {
            val r = sqrt(min(1.2f, 1f + 16f / extent.coerceAtLeast(1f)))
            fun s(p: Float) = 1f / r + (r - 1f / r) * p
            return (s(ch[0].value) * s(ch[1].value)).coerceIn(1f / (r*r),r*r)
        }
        return if (settled) DesktopToolbarContour()
        else DesktopToolbarContour(scale(x,widthDp), scale(y,heightDp), kick.value)
    }
}

internal val LocalDesktopToolbarPulse = staticCompositionLocalOf<DesktopToolbarPulse?> { null }

internal fun desktopToolbarPulseRects(
    run: List<Rect>, pulse: DesktopToolbarContour, density: Float, rtl: Boolean,
): List<Rect> {
    if (run.isEmpty() || pulse == DesktopToolbarContour()) return run
    val cx = (run.minOf { it.left } + run.maxOf { it.right }) / 2
    val cy = (run.minOf { it.top } + run.maxOf { it.bottom }) / 2
    val kick = pulse.kickDp * density * if (rtl) -1f else 1f
    fun x(a: Float) = cx + (a-cx)*pulse.xScale + kick
    fun y(a: Float) = cy + (a-cy)*pulse.yScale
    return run.map { Rect(x(it.left),y(it.top),x(it.right),y(it.bottom)) }
}
