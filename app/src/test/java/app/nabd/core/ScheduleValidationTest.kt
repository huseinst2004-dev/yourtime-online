package app.nabd.core

import org.junit.Assert.*
import org.junit.Test

class ScheduleValidationTest {
    private val ok = Sched(0, "Work", Kind.ACTIVE, 0b11111, 540, 1020, 120, true)
    @Test fun validPasses() = assertTrue(ScheduleValidation.check(ok).isEmpty())
    @Test fun blankName() = assertEquals(listOf(ScheduleError.NAME_EMPTY), ScheduleValidation.check(ok.copy(name = "  ")))
    @Test fun noDays() = assertEquals(listOf(ScheduleError.NO_DAYS), ScheduleValidation.check(ok.copy(daysMask = 0)))
    @Test fun sameTime() = assertEquals(listOf(ScheduleError.SAME_TIME), ScheduleValidation.check(ok.copy(endMin = 540)))
    @Test fun limitOnIdleRejected() = assertEquals(listOf(ScheduleError.BAD_LIMIT), ScheduleValidation.check(ok.copy(kind = Kind.IDLE)))
    @Test fun limitRange() {
        assertTrue(ScheduleValidation.check(ok.copy(limitMin = 0)).isNotEmpty())
        assertTrue(ScheduleValidation.check(ok.copy(limitMin = 1441)).isNotEmpty())
        assertTrue(ScheduleValidation.check(ok.copy(limitMin = null)).isEmpty())
    }
    @Test fun overnightIsValid() = assertTrue(ScheduleValidation.check(ok.copy(kind = Kind.IDLE, limitMin = null, startMin = 1380, endMin = 420)).isEmpty())
}
