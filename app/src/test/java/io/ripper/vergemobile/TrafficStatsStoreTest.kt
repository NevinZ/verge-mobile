package io.ripper.vergemobile

import io.ripper.vergemobile.core.TrafficStatsAccumulator
import org.junit.Assert.assertEquals
import org.junit.Test

class TrafficStatsStoreTest {
    @Test
    fun aggregatesAcrossDaysMonthsAndAllTime() {
        val acc = TrafficStatsAccumulator()
        // Previous month
        acc.addSample("2026-11-30", upBytes = 100L, downBytes = 400L)
        // Earlier in current month, outside last 7 days
        acc.addSample("2026-12-05", upBytes = 200L, downBytes = 800L)
        // Inside last 7 days
        acc.addSample("2026-12-20", upBytes = 50L, downBytes = 150L)
        acc.addSample("2026-12-24", upBytes = 30L, downBytes = 70L)
        acc.addSample("2026-12-24", upBytes = 20L, downBytes = 30L)
        // Non-positive values ignored
        acc.addSample("2026-12-24", upBytes = -5L, downBytes = 0L)

        val recent = listOf(
            "2026-12-18",
            "2026-12-19",
            "2026-12-20",
            "2026-12-21",
            "2026-12-22",
            "2026-12-23",
            "2026-12-24"
        )
        val snap = acc.snapshot(todayDate = "2026-12-24", recentDates = recent)

        assertEquals(50L, snap.todayUp)
        assertEquals(100L, snap.todayDown)
        assertEquals(100L, snap.weekUp)
        assertEquals(250L, snap.weekDown)
        assertEquals(300L, snap.monthUp)
        assertEquals(1050L, snap.monthDown)
        assertEquals(400L, snap.totalUp)
        assertEquals(1450L, snap.totalDown)
        assertEquals(7, snap.recentDays.size)
        assertEquals(200L, snap.recentDays[2].totalBytes)
        assertEquals(150L, snap.recentDays[6].totalBytes)
    }

    @Test
    fun serializesAndDeserializesRoundTrip() {
        val acc = TrafficStatsAccumulator()
        acc.addSample("2026-12-22", upBytes = 123L, downBytes = 456L)
        acc.addSample("2026-12-24", upBytes = 789L, downBytes = 1000L)

        val encoded = acc.serialize()
        val restored = TrafficStatsAccumulator.deserialize(encoded)
        val snap = restored.snapshot(
            todayDate = "2026-12-24",
            recentDates = listOf("2026-12-22", "2026-12-23", "2026-12-24")
        )

        assertEquals(789L, snap.todayUp)
        assertEquals(1000L, snap.todayDown)
        assertEquals(912L, snap.totalUp)
        assertEquals(1456L, snap.totalDown)
    }

    @Test
    fun resetClearsAllCounters() {
        val acc = TrafficStatsAccumulator()
        acc.addSample("2026-12-24", upBytes = 500L, downBytes = 1500L)
        acc.reset()

        val snap = acc.snapshot(
            todayDate = "2026-12-24",
            recentDates = listOf("2026-12-24")
        )
        assertEquals(0L, snap.todayTotal)
        assertEquals(0L, snap.weekTotal)
        assertEquals(0L, snap.monthTotal)
        assertEquals(0L, snap.allTimeTotal)
    }
}
