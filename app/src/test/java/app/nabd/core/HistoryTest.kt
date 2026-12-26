package app.nabd.core

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class HistoryTest {
    @Test fun dayKeysOrderedAndCrossMonth() {
        val k = History.dayKeys(LocalDate.of(2026, 3, 2), 4)
        assertEquals(listOf(20260227, 20260228, 20260301, 20260302), k)
    }
    @Test fun dayKeysLeapYear() = assertEquals(20240229, History.dayKeys(LocalDate.of(2024, 3, 1), 2)[0])
    @Test fun fillMissingDaysWithZero() =
        assertEquals(listOf(5L, 0L, 7L), History.fill(listOf(1, 2, 3), mapOf(1 to 5L, 3 to 7L)))
    @Test fun hourlyCountsPerHour() {
        val m = MinuteMap(); m.set(50, 70)    // 10 دقيقة في الساعة 0 و10 في الساعة 1
        val h = History.hourly(m)
        assertEquals(10, h[0]); assertEquals(10, h[1]); assertEquals(0, h[2]); assertEquals(24, h.size)
    }
    @Test fun statsBasics() {
        val s = History.stats(listOf(10L, 30L, 20L))
        assertEquals(60L, s.total); assertEquals(20L, s.avgPerDay); assertEquals(30L, s.peak); assertEquals(1, s.peakIndex)
    }
    @Test fun statsAllZeroHasNoPeak() = assertEquals(-1, History.stats(listOf(0L, 0L)).peakIndex)
    @Test fun statsEmpty() = assertEquals(0L, History.stats(emptyList()).total)
    @Test fun changePct() {
        assertEquals(50, History.changePct(150, 100)); assertEquals(-50, History.changePct(50, 100)); assertNull(History.changePct(5, 0))
    }
    @Test fun dateRoundTrip() = assertEquals(LocalDate.of(2026, 12, 26), History.dateOf(History.keyOf(LocalDate.of(2026, 12, 26))))
}
