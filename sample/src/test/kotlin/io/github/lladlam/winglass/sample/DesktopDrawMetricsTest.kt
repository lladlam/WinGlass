package io.github.lladlam.winglass.sample

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DesktopDrawMetricsTest {
    @Test fun idleDoesNotCreatePhantomSamplesOrCarryAcrossBuckets() {
        val metrics = DesktopDrawMetrics(0L)
        repeat(4) { metrics.record(it * 10L + 1, 100) }
        assertEquals(4, metrics.read(1_000_000_000L).drawsPerSecond)
        assertEquals(0, metrics.read(2_000_000_000L).drawsPerSecond)
        assertNull(metrics.read(3_000_000_000L).slowestPercentCpuNanos)
    }

    @Test fun slowTailRequiresOneHundredRealDrawsAndExpires() {
        val metrics = DesktopDrawMetrics(0, horizonNanos = 1_500_000_000L)
        repeat(99) { metrics.record(1 + it * 10L, 1_000L) }
        assertNull(metrics.read(1_000_000_000).slowestPercentCpuNanos)
        metrics.record(1_100_000_000L, 19_000L)
        assertEquals(19_000.0, metrics.read(1_200_000_000).slowestPercentCpuNanos)
        assertNull(metrics.read(1_600_000_000).slowestPercentCpuNanos)
    }

    @Test fun overwrittenEntriesDoNotInfluenceTail() {
        val metrics = DesktopDrawMetrics(0, capacity = 100)
        metrics.record(1, 1_000_000)
        repeat(100) { metrics.record(2 + it * 10L, 1_000) }
        metrics.record(1002, 0)
        assertEquals(DesktopDrawSample(101, 1_000.0), metrics.read(1_000_000_000L))
    }
}
