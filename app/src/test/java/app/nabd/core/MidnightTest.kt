package app.nabd.core

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test

class MidnightTest {
    private val baghdad = ZoneId.of("Asia/Baghdad")
    private fun ms(z: ZoneId, y: Int, m: Int, d: Int, h: Int, mi: Int, s: Int = 0) = ZonedDateTime.of(y, m, d, h, mi, s, 0, z).toInstant().toEpochMilli()

    @Test fun noonIsTwelveHoursAway() = assertEquals(12 * 3_600_000L, Midnight.msUntilNextDay(ms(baghdad, 2026, 12, 26, 12, 0), baghdad))
    @Test fun oneSecondBeforeMidnight() = assertEquals(1_000L, Midnight.msUntilNextDay(ms(baghdad, 2026, 12, 26, 23, 59, 59), baghdad))
    @Test fun exactlyMidnightIsAFullDay() = assertEquals(24 * 3_600_000L, Midnight.msUntilNextDay(ms(baghdad, 2026, 12, 26, 0, 0), baghdad))
    @Test fun springForwardDayIsTwentyThreeHours() {
        val la = ZoneId.of("America/Los_Angeles")   // 2026-03-08: الساعة تقدّمت ساعة
        assertEquals(23 * 3_600_000L, Midnight.msUntilNextDay(ms(la, 2026, 3, 8, 0, 0), la))
    }
    @Test fun alwaysPositive() = assertTrue(Midnight.msUntilNextDay(ms(baghdad, 2026, 12, 31, 23, 59, 59), baghdad) > 0)
}
