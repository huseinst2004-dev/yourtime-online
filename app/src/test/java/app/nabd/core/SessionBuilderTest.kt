package app.nabd.core

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test

class SessionBuilderTest {
    private val z = ZoneId.of("Asia/Baghdad")
    private fun t(h: Int, m: Int = 0, day: Int = 10) =
        ZonedDateTime.of(2026, 12, day, h, m, 0, 0, z).toInstant().toEpochMilli()
    private fun ev(ts: Long, ty: EventType, p: String = "a") = RawEvent(ts, ty, p)

    @Test fun pairsResumeAndPause() {
        val r = SessionBuilder.build(listOf(ev(t(9), EventType.RESUMED), ev(t(9, 30), EventType.PAUSED)), z)
        assertEquals(1, r.appSpans.size)
        assertEquals(30 * 60_000L, r.appSpans[0].durationMs)
        assertTrue(r.open.apps.isEmpty())
    }

    @Test fun duplicateResumeIgnored() {
        val r = SessionBuilder.build(listOf(
            ev(t(9), EventType.RESUMED), ev(t(9, 10), EventType.RESUMED), ev(t(9, 20), EventType.PAUSED)), z)
        assertEquals(20 * 60_000L, r.appSpans.sumOf { it.durationMs })
    }

    @Test fun screenOffClosesDanglingApp() {
        val r = SessionBuilder.build(listOf(
            ev(t(8), EventType.SCREEN_ON, ""), ev(t(8, 1), EventType.RESUMED),
            ev(t(8, 20), EventType.SCREEN_OFF, "")), z)
        assertEquals(19 * 60_000L, r.appSpans.sumOf { it.durationMs })
        assertEquals(20 * 60_000L, r.screenSpans.sumOf { it.durationMs })
    }

    @Test fun splitsAcrossMidnight() {
        val r = SessionBuilder.build(listOf(
            ev(t(23, 30), EventType.RESUMED), ev(t(0, 30, day = 11), EventType.PAUSED)), z)
        assertEquals(2, r.appSpans.size)
        assertEquals(30 * 60_000L, r.appSpans[0].durationMs)
        assertEquals(30 * 60_000L, r.appSpans[1].durationMs)
        assertNotEquals(r.appSpans[0].dayKey, r.appSpans[1].dayKey)
    }

    @Test fun openStateCarriesAcrossBatches() {
        val a = SessionBuilder.build(listOf(ev(t(9), EventType.RESUMED)), z)
        assertEquals(1, a.open.apps.size)
        val b = SessionBuilder.build(listOf(ev(t(9, 15), EventType.PAUSED)), z, a.open)
        assertEquals(15 * 60_000L, b.appSpans.sumOf { it.durationMs })
    }

    @Test fun danglingCapped() {
        val r = SessionBuilder.build(listOf(ev(t(1), EventType.RESUMED), ev(t(23), EventType.PAUSED)), z)
        assertEquals(SessionBuilder.MAX_DANGLING_MS, r.appSpans.sumOf { it.durationMs })
    }

    @Test fun shutdownClosesEverything() {
        val r = SessionBuilder.build(listOf(
            ev(t(7), EventType.SCREEN_ON, ""), ev(t(7, 5), EventType.RESUMED), ev(t(7, 10), EventType.SHUTDOWN, "")), z)
        assertTrue(r.open.apps.isEmpty()); assertNull(r.open.screenOnAt)
        assertEquals(10 * 60_000L, r.screenSpans.sumOf { it.durationMs })
    }

    @Test fun overnightWindowCountsAcrossMidnight() {
        val spans = SessionBuilder.build(listOf(
            ev(t(23, 0), EventType.SCREEN_ON, ""), ev(t(23, 20), EventType.SCREEN_OFF, "")), z).screenSpans
        val map = MinuteMap.from(spans, z)
        assertEquals(20, map.onMinutesIn(23 * 60, 7 * 60))
        assertEquals(0, map.onMinutesIn(1 * 60, 6 * 60))
    }

    @Test fun longestOffStreak() {
        val map = MinuteMap(); map.set(600, 660)
        assertEquals(1440 - 660, map.longestOffStreak())
    }

    @Test fun dstSafeDaySplit() {
        val la = ZoneId.of("America/Los_Angeles")  // 2026-03-08 يوم 23 ساعة
        val s = ZonedDateTime.of(2026, 3, 7, 22, 0, 0, 0, la).toInstant().toEpochMilli()
        val e = ZonedDateTime.of(2026, 3, 9, 2, 0, 0, 0, la).toInstant().toEpochMilli()
        val spans = splitAtMidnight("a", s, e, la)
        assertEquals(3, spans.size)
        assertEquals(e - s, spans.sumOf { it.durationMs })
    }
}
