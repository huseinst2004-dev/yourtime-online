package app.nabd.core

import java.time.DayOfWeek
import org.junit.Assert.*
import org.junit.Test

class NudgeDeciderTest {
    private val work = Sched(1, "Work", Kind.ACTIVE, 0b0011111, 540, 1020, 60, true)
    private val sleep = Sched(2, "Sleep", Kind.IDLE, 0b1111111, 1380, 420, null, true)
    private fun map(vararg r: Pair<Int, Int>) = MinuteMap().also { m -> r.forEach { m.set(it.first, it.second) } }
    private fun decide(m: MinuteMap, s: List<Sched>, now: Int, sent: Set<String> = emptySet(), dow: DayOfWeek = DayOfWeek.MONDAY) =
        NudgeDecider.decide(m, s, dow, now, 20261210, sent)

    @Test fun limitExceededTriggers() {
        val r = decide(map(600 to 700), listOf(work), 700)       // 100 دقيقة > 60
        assertEquals(NudgeType.LIMIT, r.single().type); assertEquals(100, r.single().minutes)
    }
    @Test fun limitNotExceededQuiet() = assertTrue(decide(map(600 to 640), listOf(work), 700).isEmpty())
    @Test fun limitOnOffDayQuiet() = assertTrue(decide(map(600 to 700), listOf(work), 700, dow = DayOfWeek.SATURDAY).isEmpty())
    @Test fun sentTodaySuppressed() {
        val key = Nudge(1, "Work", NudgeType.LIMIT, 100).key(20261210)
        assertTrue(decide(map(600 to 700), listOf(work), 700, setOf(key)).isEmpty())
    }
    @Test fun idleUseNowTriggers() {
        val r = decide(map(1400 to 1410), listOf(sleep), 1412)    // 23:20–23:30، الآن 23:32
        assertEquals(NudgeType.IDLE_USE, r.single().type)
    }
    @Test fun idleUseLongAgoQuiet() = assertTrue(decide(map(1400 to 1410), listOf(sleep), 1439).isEmpty())  // آخر لمسة قبل >20 دقيقة
    @Test fun idleBlipBelowThresholdQuiet() = assertTrue(decide(map(1400 to 1402), listOf(sleep), 1402).isEmpty())
    @Test fun outsideIdleWindowQuiet() = assertTrue(decide(map(600 to 620), listOf(sleep), 620).isEmpty())
    @Test fun afterMidnightPartCounts() = assertEquals(1, decide(map(10 to 30), listOf(sleep), 35, dow = DayOfWeek.TUESDAY).size)
    @Test fun onlyOnePerRun() = assertEquals(1, decide(map(600 to 700, 1400 to 1410), listOf(work, sleep), 1412).size)
    @Test fun disabledIgnored() = assertTrue(decide(map(600 to 700), listOf(work.copy(enabled = false)), 700).isEmpty())
}
