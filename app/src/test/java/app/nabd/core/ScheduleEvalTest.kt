package app.nabd.core

import java.time.DayOfWeek
import org.junit.Assert.*
import org.junit.Test

class ScheduleEvalTest {
    private val all = 0b1111111
    private val sleep = Sched(1, "sleep", Kind.IDLE, all, 23 * 60, 7 * 60, null, true)
    private val work = Sched(2, "work", Kind.ACTIVE, 0b0011111, 9 * 60, 17 * 60, 60, true)

    @Test fun overnightSplitsAcrossDays() {
        assertEquals(listOf(23 * 60 to 1440), ScheduleEval.rangesForDay(sleep.copy(daysMask = 0b0000001), DayOfWeek.MONDAY))
        assertEquals(listOf(0 to 7 * 60), ScheduleEval.rangesForDay(sleep.copy(daysMask = 0b0000001), DayOfWeek.TUESDAY))
        assertTrue(ScheduleEval.rangesForDay(sleep.copy(daysMask = 0b0000001), DayOfWeek.WEDNESDAY).isEmpty())
    }

    @Test fun idleUseCountedAcrossBothParts() {
        val m = MinuteMap(); m.set(0, 30); m.set(23 * 60 + 30, 1440)   // 30 + 30 دقيقة داخل الخمول
        assertEquals(60, ScheduleEval.evaluate(m, listOf(sleep), DayOfWeek.TUESDAY).idleOnMin)
    }

    @Test fun limitExceededOnlyOnActiveDays() {
        val m = MinuteMap(); m.set(10 * 60, 12 * 60)   // 120 دقيقة
        assertTrue(ScheduleEval.evaluate(m, listOf(work), DayOfWeek.MONDAY).limitExceeded)
        assertFalse(ScheduleEval.evaluate(m, listOf(work), DayOfWeek.SATURDAY).limitExceeded)
    }

    @Test fun disabledScheduleIgnored() {
        val m = MinuteMap(); m.set(0, 600)
        assertEquals(0, ScheduleEval.evaluate(m, listOf(sleep.copy(enabled = false)), DayOfWeek.MONDAY).idleOnMin)
    }

    @Test fun overlappingIdleNotDoubleCounted() {
        val m = MinuteMap(); m.set(0, 60)
        val r = ScheduleEval.evaluate(m, listOf(sleep, sleep.copy(id = 3)), DayOfWeek.TUESDAY)
        assertEquals(60, r.idleOnMin)
    }
}
