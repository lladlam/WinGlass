package io.github.lladlam.winglass.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.IosTypography
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

internal data class DesktopDrawSample(val drawsPerSecond: Int, val slowestPercentCpuNanos: Double?)

internal class DesktopDrawMetrics(
    initialTimestamp: Long,
    private val horizonNanos: Long = 10_000_000_000L,
    capacity: Int = 2400,
) {
    init { require(capacity >= 100 && horizonNanos > 0L) }
    private val durations = LongArray(capacity)
    private val timestamps = LongArray(capacity)
    private var head = 0
    private var size = 0
    private var count = 0
    private var windowStart = initialTimestamp

    fun record(now: Long, durationNanos: Long) {
        if (durationNanos <= 0L || now < windowStart) return
        val slot = (head + size) % durations.size
        timestamps[slot] = now
        durations[slot] = durationNanos
        if (size < durations.size) size++ else head = (head + 1) % durations.size
        count++
    }

    fun read(now: Long): DesktopDrawSample {
        if (now <= windowStart) return DesktopDrawSample(0, null)
        val draws = (count * 1_000_000_000.0 / (now - windowStart)).roundToInt()
        windowStart = now
        count = 0
        while (size > 0 && now - timestamps[head] > horizonNanos) {
            head = (head + 1) % durations.size
            size--
        }
        val slow = if (size < 100) null else {
            val values = LongArray(size) { durations[(head + it) % durations.size] }.apply { sort() }
            val n = (size + 99) / 100
            var total = 0.0
            repeat(n) { total += values[values.lastIndex - it] }
            total / n
        }
        return DesktopDrawSample(draws, slow)
    }
}

/**
 * Observe actual Compose draw passes, not the frame clock. The once-a-second overlay update
 * can itself cause a draw. Draw duration is CPU recording time, not GPU present/refresh time.
 */
@Composable
internal fun DesktopDrawMetricsBox(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val active = enabled && LocalWindowInfo.current.isWindowFocused
    val metrics = remember(active) { DesktopDrawMetrics(System.nanoTime()) }
    var sample by remember(active) { mutableStateOf(DesktopDrawSample(0, null)) }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        while (true) {
            delay(1000)
            sample = metrics.read(System.nanoTime())
        }
    }
    Box(modifier) {
        val monitor = if (active) Modifier.drawWithContent {
            val start = System.nanoTime()
            drawContent()
            val end = System.nanoTime()
            metrics.record(end, end - start)
        } else Modifier
        Box(Modifier.matchParentSize().then(monitor), content = content)
        if (enabled) {
            val slow = sample.slowestPercentCpuNanos?.let { String.format(Locale.ROOT, "%.2f ms", it / 1e6) } ?: "—"
            Text(
                if (active) "Draw/s ${sample.drawsPerSecond} · CPU slowest 1% $slow" else "Draw metrics paused",
                Modifier.align(Alignment.TopEnd).padding(12.dp)
                    .background(Color.Black.copy(alpha = .7f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                color = Color.White,
                style = IosTypography.caption1.copy(fontFeatureSettings = "tnum"),
                maxLines = 1,
            )
        }
    }
}
