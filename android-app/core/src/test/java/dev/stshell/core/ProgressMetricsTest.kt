// SPDX-License-Identifier: AGPL-3.0-only
package dev.stshell.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressMetricsTest {
    @Test fun bytesAreRenderedAtHumanScale() {
        assertEquals("0 B", ProgressMetrics.formatBytes(0))
        assertEquals("512 B", ProgressMetrics.formatBytes(512))
        assertEquals("2 KB", ProgressMetrics.formatBytes(2048))
        assertEquals("1.5 MB", ProgressMetrics.formatBytes(1024L * 1024 * 3 / 2))
        assertEquals("1.50 GB", ProgressMetrics.formatBytes(1024L * 1024 * 1024 * 3 / 2))
        // A negative counter is a bug upstream, never a negative size on screen.
        assertEquals("0 B", ProgressMetrics.formatBytes(-5))
    }

    @Test fun percentIsClampedAndUnknownWithoutATotal() {
        assertNull(ProgressMetrics.percentOf(5, 0))
        assertNull(ProgressMetrics.percentOf(-1, 10))
        assertEquals(0, ProgressMetrics.percentOf(0, 10))
        assertEquals(50, ProgressMetrics.percentOf(5, 10))
        assertEquals(100, ProgressMetrics.percentOf(10, 10))
        // Byte counters can overshoot a Content-Length; the bar must not.
        assertEquals(100, ProgressMetrics.percentOf(11, 10))
        assertEquals(33, ProgressMetrics.percentOf(1_000_000, 3_000_000))
    }

    @Test fun progressCarriesWhatItCounts() {
        assertEquals(ProgressUnit.ITEMS, ProgressUnit.from(null))
        assertEquals(ProgressUnit.ITEMS, ProgressUnit.from("nonsense"))
        assertEquals(ProgressUnit.BYTES, ProgressUnit.from("bytes"))
        assertEquals(ProgressUnit.ITEMS, Progress().unit)
        assertEquals(75, Progress(3, 4).percent)
        assertNull(Progress(3, 0, ProgressUnit.BYTES).percent)
        assertFalse(Progress(3, 0).known)
    }

    @Test fun largeCountsDoNotOverflow() {
        assertEquals(99, ProgressMetrics.percentOf(Int.MAX_VALUE - 1, Int.MAX_VALUE))
        assertEquals(100, ProgressMetrics.percentOf(Int.MAX_VALUE, 1))
        assertTrue(Progress(1, 2, ProgressUnit.BYTES).known)
    }

    @Test fun serviceStateMachineKeepsTheUnitWithTheCounters() {
        val machine = ServiceStateMachine(currentSession = 1)
        assertTrue(machine.transition(1, "downloading", "ST", 1024, 4096,
            isProgress = true, progressUnit = ProgressUnit.BYTES))
        assertEquals(ProgressUnit.BYTES, machine.unit)
        assertEquals(1024, machine.done)
        assertTrue(machine.transition(1, "verifying", "tree", 3, 9, isProgress = true))
        assertEquals(ProgressUnit.ITEMS, machine.unit)
    }
}
